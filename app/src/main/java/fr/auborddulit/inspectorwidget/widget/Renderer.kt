package fr.auborddulit.inspectorwidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.agenda.AgendaBuilder
import fr.auborddulit.inspectorwidget.agenda.AgendaItem
import fr.auborddulit.inspectorwidget.agenda.Kind
import fr.auborddulit.inspectorwidget.agenda.Row
import fr.auborddulit.inspectorwidget.agenda.Sources
import fr.auborddulit.inspectorwidget.agenda.TimeUntil
import fr.auborddulit.inspectorwidget.agenda.Titles
import fr.auborddulit.inspectorwidget.core.dpi
import fr.auborddulit.inspectorwidget.core.inLanguage
import fr.auborddulit.inspectorwidget.core.localeOf
import fr.auborddulit.inspectorwidget.core.withAlpha
import fr.auborddulit.inspectorwidget.data.ConfigStore
import fr.auborddulit.inspectorwidget.data.WidgetConfig
import fr.auborddulit.inspectorwidget.format.CharSymbols
import fr.auborddulit.inspectorwidget.format.DatePattern
import fr.auborddulit.inspectorwidget.format.RelativeWords
import fr.auborddulit.inspectorwidget.settings.ConfigActivity
import fr.auborddulit.inspectorwidget.sources.AgendulaSource
import fr.auborddulit.inspectorwidget.sources.TaskNorrisSource
import fr.auborddulit.inspectorwidget.sources.CalendarSource
import fr.auborddulit.inspectorwidget.sources.TasksOrgSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/** Mots relatifs dans la langue d'un contexte (voir [inLanguage]). */
fun Context.relativeWords() = RelativeWords(
    getString(R.string.today),
    getString(R.string.tomorrow),
    getString(R.string.yesterday),
)

/** Construit l'affichage d'un widget : lecture des sources, rangement en lignes, mise en forme. */
object Renderer {
    // Tailles de base (sp), multipliées par le réglage « taille du texte ».
    private const val HEADER_SP = 15f
    private const val TITLE_SP = 20f

    private const val DETAILS_SP = 16f
    private const val UNTIL_SP = 15f

    private const val END_SP = 16f

    fun render(context: Context, widgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_agenda)
        val config = ConfigStore.load(context, widgetId)
        views.setEmptyView(R.id.list, R.id.empty)
        views.setOnClickPendingIntent(R.id.empty, configIntent(context, widgetId))
        if (config == null) {
            return empty(views, context.getString(R.string.empty_setup))
        }
        val colors = WidgetColors(context, config)
        views.setInt(R.id.root, "setBackgroundResource", colors.background)
        // Sur un fond (opaque ou semi-transparent), un peu de marge pour les coins arrondis.
        val pad = if (colors.background != 0) context.dpi(10f) else 0
        views.setViewPadding(R.id.root, pad, pad, pad, pad)
        views.tint(R.id.empty, "setTextColor", colors.text)

        return when (val c = content(context, config, colors)) {
            is Content.Message -> empty(views, c.text)
            is Content.Rows -> {
                val builder = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(3)
                c.rows.forEachIndexed { i, row -> builder.addItem(i.toLong(), row) }
                views.setRemoteAdapter(R.id.list, builder.build())
                views.setPendingIntentTemplate(R.id.list, OpenActivity.template(context, widgetId))
                views
            }
        }
    }

    /** Ce que montre un widget : ses lignes, ou un message quand il n'y a rien à montrer. */
    sealed interface Content {
        class Message(val text: String) : Content
        class Rows(val rows: List<RemoteViews>) : Content
    }

    /**
     * Les lignes d'un widget avec ces réglages (au plus [limit]), à partir des vrais agendas
     * et des vraies tâches. Sert au widget et à l'aperçu de ses réglages.
     */
    fun content(context: Context, config: WidgetConfig, colors: WidgetColors = WidgetColors(context, config), limit: Int = Int.MAX_VALUE): Content {
        val lc = context.inLanguage(config.language)
        if (config.calendars.isNotEmpty() && !CalendarSource.hasPermission(context)) {
            return Content.Message(lc.getString(R.string.empty_permission))
        }
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val today = now.toLocalDate()
        val from = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(config.days + 1L).atStartOfDay(zone).toInstant().toEpochMilli()
        val items = CalendarSource.events(context, config.calendars, from, to) +
            TasksOrgSource.tasks(context, config.taskLists, zone) +
            AgendulaSource.tasks(context, config.agendulaLists, zone) +
            TaskNorrisSource.tasks(context, config.taskNorrisLists)
        val rows = AgendaBuilder.build(items, now, config.agendaOptions())
        if (rows.none { it is Row.Entry }) return Content.Message(lc.getString(R.string.empty_nothing))
        val style = Style(context, lc, config, colors, now)
        return Content.Rows(rows.take(limit).map { style.row(it) })
    }

    private fun empty(views: RemoteViews, text: String): RemoteViews {
        views.setTextViewText(R.id.empty, text)
        views.setRemoteAdapter(R.id.list, RemoteViews.RemoteCollectionItems.Builder().build())
        return views
    }

    /** Toucher le widget vide : ouvrir ses réglages. */
    private fun configIntent(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, ConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .setData(Uri.parse("inspectorwidget://widget/$widgetId"))
        return PendingIntent.getActivity(
            context, widgetId, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Mise en forme des lignes ; [lc] : contexte dans la langue du widget. */
    private class Style(
        context: Context,
        private val lc: Context,
        private val config: WidgetConfig,
        private val colors: WidgetColors,
        private val now: ZonedDateTime,
    ) {
        private val pkg = context.packageName
        private val zone = now.zone
        private val today = now.toLocalDate()
        private val locale: Locale = localeOf(config.language)
        private val words = lc.relativeWords()
        private val scale = config.textScale / 100f
        private val metrics = context.resources.displayMetrics

        /**
         * Largeur (px) de la colonne des symboles : celle du plus large des symboles du widget.
         * Les titres commencent ainsi tous au même endroit, sans vide inutile.
         */
        private val symbolColumn: Int by lazy {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TITLE_SP * scale, metrics)
            }
            ceil(config.shownSymbols().maxOfOrNull { paint.measureText(CharSymbols.display(it)) } ?: 0f).toInt()
        }
        private val timeFormat = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", locale)

        fun row(row: Row): RemoteViews = when (row) {
            is Row.Header -> header(row.date)
            is Row.Entry -> entry(row)
            Row.EndOfList -> RemoteViews(pkg, R.layout.row_end).apply {
                setTextViewText(R.id.end, lc.getString(R.string.end_of_list))
                tint(R.id.end, "setTextColor", colors.soft)
                setTextViewTextSize(R.id.end, TypedValue.COMPLEX_UNIT_SP, END_SP * scale)
            }
        }

        private fun header(date: LocalDate) = RemoteViews(pkg, R.layout.row_header).apply {
            val text = try {
                DatePattern.format(config.headerPattern, date, today, locale, words, config.headerUppercase)
            } catch (e: Exception) {
                DatePattern.format(DatePattern.DEFAULT, date, today, locale, words, config.headerUppercase)
            }
            setTextViewText(R.id.header, text)
            tint(R.id.header, "setTextColor", colors.header)
            setTextViewTextSize(R.id.header, TypedValue.COMPLEX_UNIT_SP, HEADER_SP * scale)
            setViewVisibility(R.id.line, if (config.headerLine) View.VISIBLE else View.GONE)
            tint(R.id.line, "setBackgroundColor", colors.header)
            // Toucher une date : ce jour dans l'agenda.
            val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
            setOnClickFillInIntent(R.id.row, OpenActivity.fillIn(Uri.parse("content://com.android.calendar/time/$dayStart")))
        }

        private fun entry(e: Row.Entry) = RemoteViews(pkg, R.layout.row_entry).apply {
            val item = e.item
            val chosen = config.symbolOf(item.source)
            val withSymbol = config.colorMark == WidgetConfig.MARK_SYMBOL
            // Le symbole choisi pour l'agenda remplace l'emoji écrit en tête du titre (🎂 des anniversaires…).
            setTextViewText(R.id.title, if (withSymbol && chosen != null) Titles.stripLeadingEmoji(item.title) else item.title)
            tint(R.id.title, "setTextColor", colors.text)
            setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, TITLE_SP * scale)
            setInt(R.id.title, "setMaxLines", if (config.multilineTitle) 5 else 1)

            val details = listOfNotNull(
                timeText(e).takeIf { it.isNotEmpty() },
                item.location?.takeIf { config.showLocation },
            ).joinToString(" · ")
            setTextViewText(R.id.details, details)
            setViewVisibility(R.id.details, if (details.isEmpty()) View.GONE else View.VISIBLE)
            tint(R.id.details, "setTextColor", colors.soft)
            setTextViewTextSize(R.id.details, TypedValue.COMPLEX_UNIT_SP, DETAILS_SP * scale)

            val until = if (config.showTimeUntil) untilText(e) else ""
            setTextViewText(R.id.until, until)
            setViewVisibility(R.id.until, if (until.isEmpty()) View.GONE else View.VISIBLE)
            tint(R.id.until, "setTextColor", colors.soft)
            setTextViewTextSize(R.id.until, TypedValue.COMPLEX_UNIT_SP, UNTIL_SP * scale)

            markColor(item, if (withSymbol) chosen ?: WidgetConfig.DEFAULT_SYMBOL else null)
            if (e.ongoing) tint(R.id.row, "setBackgroundColor", colors.ongoing) else setInt(R.id.row, "setBackgroundColor", 0)
            setOnClickFillInIntent(R.id.row, openItem(item))
        }

        /** Couleur de l'agenda : la barre, ou le symbole ([symbol] non nul) dans la couleur de l'agenda. */
        private fun RemoteViews.markColor(item: AgendaItem, symbol: String?) {
            // Les couleurs des agendas restent celles des agendas.
            val color = if (item.color != 0) Tint.Fixed(withAlpha(item.color, 0xFF)) else colors.neutralMark
            setViewVisibility(R.id.bar, if (symbol == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.symbol, if (symbol != null) View.VISIBLE else View.GONE)
            if (symbol == null) {
                tint(R.id.bar, "setBackgroundColor", color)
                setViewLayoutWidth(R.id.bar, config.barWidth.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
            } else {
                setTextViewText(R.id.symbol, CharSymbols.display(symbol))
                tint(R.id.symbol, "setTextColor", color)
                setTextViewTextSize(R.id.symbol, TypedValue.COMPLEX_UNIT_SP, TITLE_SP * scale)
                setInt(R.id.symbol, "setMinWidth", symbolColumn)
            }
        }

        private fun time(millis: Long): String = Instant.ofEpochMilli(millis).atZone(zone).format(timeFormat)

        private fun dayOf(i: Int, n: Int) = lc.getString(R.string.day_x_of_y, i, n)

        private fun timeText(e: Row.Entry): String {
            val item = e.item
            if (item.kind == Kind.TASK) {
                return when {
                    e.overdue -> lc.getString(R.string.overdue)
                    item.end == null || item.allDay -> ""
                    else -> time(item.end)
                }
            }
            val start = item.start ?: return ""
            val end = item.end ?: start
            if (item.allDay) return if (e.dayCount > 1) dayOf(e.dayIndex, e.dayCount) else ""
            return when {
                e.dayCount == 1 -> if (config.showEndTime && end > start) "${time(start)} - ${time(end)}" else time(start)
                e.dayIndex == 1 -> "${time(start)} →"
                e.dayIndex == e.dayCount -> "→ ${time(end)}"
                else -> dayOf(e.dayIndex, e.dayCount)
            }
        }

        private fun untilText(e: Row.Entry): String {
            if (e.dayIndex > 1 || e.overdue || e.date == null) return ""
            val item = e.item
            val start = (if (item.kind == Kind.EVENT) item.start else item.end) ?: return ""
            val r = lc.resources
            return when (val t = TimeUntil.of(start, item.allDay, now)) {
                is TimeUntil.Minutes -> r.getQuantityString(R.plurals.until_minutes, t.n, t.n)
                is TimeUntil.Hours -> r.getQuantityString(R.plurals.until_hours, t.n, t.n)
                is TimeUntil.Days -> r.getQuantityString(R.plurals.until_days, t.n, t.n)
                null -> ""
            }
        }

        private fun openItem(item: AgendaItem): Intent = when (item.kind) {
            Kind.EVENT -> OpenActivity.fillIn(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, item.id))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, item.start ?: 0L)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, item.end ?: 0L)
                .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, item.allDay)
            Kind.TASK -> {
                val taskNorrisList = Sources.taskNorrisListId(item.source)
                when {
                    taskNorrisList != null -> OpenActivity.fillInTaskNorris(taskNorrisList)
                    Sources.isAgendula(item.source) -> OpenActivity.fillInAgendula(item.id, item.occurrence)
                    else -> OpenActivity.fillIn(TasksOrgSource.viewUri(item.id))
                }
            }
        }
    }
}
