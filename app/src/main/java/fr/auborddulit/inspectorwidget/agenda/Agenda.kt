package fr.auborddulit.inspectorwidget.agenda

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class Kind { EVENT, TASK }

/**
 * Un événement d'agenda ou une tâche, tel que lu dans les sources.
 * - Événement : [start] et [end] (fin exclue). Journée entière : minuit UTC, comme Android les range.
 * - Tâche : [end] = échéance (null = sans date), [start] inutilisé ; [allDay] = échéance sans heure.
 */
data class AgendaItem(
    val kind: Kind,
    val id: Long,
    val title: String,
    val start: Long?,
    val end: Long?,
    val allDay: Boolean,
    val color: Int,
    val location: String? = null,
    /** Agenda ou liste d'origine ([Sources.calendar] / [Sources.taskList] / [Sources.agendulaList] / [Sources.taskNorrisList]). */
    val source: String = "",
    /** Tâche répétée d'Agendula : l'occurrence (son ancre RECURRENCE-ID), pour l'ouvrir. */
    val occurrence: Long? = null,
)

/** Clés des agendas et des listes de tâches (Tasks.org, Agendula, Task Norris), pour les réglages par source (symbole…). */
object Sources {
    fun calendar(id: Long) = "cal:$id"
    fun taskList(id: Long) = "list:$id"
    fun agendulaList(id: Long) = "agendula:$id"
    fun isAgendula(source: String) = source.startsWith("agendula:")
    fun taskNorrisList(id: Long) = "tasknorris:$id"

    /** Numéro de la liste de Task Norris d'une clé [taskNorrisList], ou null pour une autre source. */
    fun taskNorrisListId(source: String): Long? = source.removePrefix("tasknorris:").takeIf { it != source }?.toLongOrNull()
}

/** Une ligne du widget. */
sealed class Row {
    data class Header(val date: LocalDate) : Row()

    /**
     * [date] : jour où la ligne est affichée (null : tâche sans date, en haut de la liste).
     * [dayIndex]/[dayCount] : « jour 2 sur 3 » d'un événement sur plusieurs jours.
     */
    data class Entry(
        val item: AgendaItem,
        val date: LocalDate?,
        val dayIndex: Int = 1,
        val dayCount: Int = 1,
        val ongoing: Boolean = false,
        val overdue: Boolean = false,
    ) : Row()

    object EndOfList : Row()
}

data class AgendaOptions(
    /** Nombre de jours affichés, aujourd'hui compris. */
    val days: Int = 90,
    /** Masquer les événements déjà terminés aujourd'hui. */
    val hideEnded: Boolean = true,
    /** Tâches sans date : en haut de la liste (au-dessus de la date du jour) ; sinon masquées. */
    val undatedTasks: Boolean = true,
    val showHeaders: Boolean = true,
    val endOfList: Boolean = true,
)

/** Range les événements et les tâches en lignes : dates, puis éléments de chaque jour. */
object AgendaBuilder {

    fun build(items: List<AgendaItem>, now: ZonedDateTime, options: AgendaOptions): List<Row> {
        val zone = now.zone
        val today = now.toLocalDate()
        val lastDay = today.plusDays((options.days - 1).coerceAtLeast(0).toLong())
        val nowMillis = now.toInstant().toEpochMilli()

        val top = ArrayList<Row.Entry>()
        val byDay = sortedMapOf<LocalDate, MutableList<Row.Entry>>()
        fun add(date: LocalDate, e: Row.Entry) = byDay.getOrPut(date) { ArrayList() }.add(e)

        for (item in items) {
            when (item.kind) {
                Kind.TASK -> {
                    val due = item.end
                    if (due == null) {
                        if (options.undatedTasks) top += Row.Entry(item, null)
                        continue
                    }
                    val date = dateOf(due, item.allDay, zone)
                    when {
                        date.isBefore(today) -> add(today, Row.Entry(item, today, overdue = true))
                        !date.isAfter(lastDay) -> add(date, Row.Entry(item, date))
                    }
                }
                Kind.EVENT -> {
                    val start = item.start ?: continue
                    val end = (item.end ?: start).coerceAtLeast(start)
                    if (options.hideEnded && !item.allDay && end <= nowMillis && end > start) continue
                    if (options.hideEnded && !item.allDay && end == start && start < nowMillis) continue
                    val first = dateOf(start, item.allDay, zone)
                    // Fin exclue : un événement de 10 h à minuit, ou une journée entière, s'arrête la veille.
                    val last = if (end > start) dateOf(end - 1, item.allDay, zone) else first
                    val count = (ChronoUnit.DAYS.between(first, last) + 1).toInt()
                    var d = maxOf(first, today)
                    while (!d.isAfter(minOf(last, lastDay))) {
                        val ongoing = !item.allDay && d == today && start <= nowMillis && nowMillis < end
                        add(d, Row.Entry(item, d, (ChronoUnit.DAYS.between(first, d) + 1).toInt(), count, ongoing))
                        d = d.plusDays(1)
                    }
                }
            }
        }

        val rows = ArrayList<Row>()
        rows += top.sortedBy { it.item.title.lowercase() }
        for ((date, entries) in byDay) {
            if (options.showHeaders) rows += Row.Header(date)
            rows += entries.sortedWith(dayOrder)
        }
        if (options.endOfList) rows += Row.EndOfList
        return rows
    }

    /**
     * Dans une journée : journée entière d'abord (événements puis tâches), ensuite par heure
     * (début d'un événement, échéance d'une tâche). La suite d'un événement de la veille compte
     * comme commençant à minuit.
     */
    private val dayOrder = compareBy<Row.Entry>(
        { if (it.item.allDay || it.overdue) 0 else 1 },
        { if (it.item.allDay || it.overdue) (if (it.item.kind == Kind.EVENT) 0 else 1) else 0 },
        { if (it.item.allDay || it.dayIndex > 1) 0L else (if (it.item.kind == Kind.EVENT) it.item.start else it.item.end) ?: 0L },
        { it.item.title.lowercase() },
    )

    /** Jour d'un instant : en UTC pour une journée entière (règle d'Android), sinon dans le fuseau local. */
    fun dateOf(millis: Long, allDay: Boolean, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(if (allDay) ZoneOffset.UTC else zone).toLocalDate()
}
