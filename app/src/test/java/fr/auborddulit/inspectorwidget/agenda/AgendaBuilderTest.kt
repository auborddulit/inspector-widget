package fr.auborddulit.inspectorwidget.agenda

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaBuilderTest {
    private val paris = ZoneId.of("Europe/Paris")

    /** Samedi 6 février 2027, 10 h, à Paris. */
    private val now = ZonedDateTime.of(2027, 2, 6, 10, 0, 0, 0, paris)
    private val today: LocalDate = now.toLocalDate()

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2027, 2, day, hour, minute).atZone(paris).toInstant().toEpochMilli()

    private fun utcMidnight(day: Int): Long =
        LocalDate.of(2027, 2, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun event(title: String, start: Long, end: Long, allDay: Boolean = false) =
        AgendaItem(Kind.EVENT, title.hashCode().toLong(), title, start, end, allDay, 0)

    private fun task(title: String, due: Long?, allDay: Boolean = false) =
        AgendaItem(Kind.TASK, title.hashCode().toLong(), title, null, due, allDay, 0)

    private fun describe(rows: List<Row>): List<String> = rows.map {
        when (it) {
            is Row.Header -> "# ${it.date}"
            is Row.Entry -> it.item.title +
                (if (it.dayCount > 1) " ${it.dayIndex}/${it.dayCount}" else "") +
                (if (it.ongoing) " (en cours)" else "") +
                (if (it.overdue) " (en retard)" else "")
            Row.EndOfList -> "(fin)"
        }
    }

    @Test
    fun undatedTasksOnTopThenDaysWithHeaders() {
        val rows = AgendaBuilder.build(
            listOf(
                event("Marché", at(13, 8), at(13, 13)),
                task("Commander le malt", null),
                event("Anniversaire Mike", utcMidnight(6), utcMidnight(7), allDay = true),
                event("Brassage", at(6, 14), at(6, 18)),
                task("Facture", at(6, 9)),
                task("Ancienne facture", at(4, 12), allDay = true),
            ),
            now, AgendaOptions(),
        )
        assertEquals(
            listOf(
                "Commander le malt",
                "# 2027-02-06",
                "Anniversaire Mike",
                "Ancienne facture (en retard)",
                "Facture",
                "Brassage",
                "# 2027-02-13",
                "Marché",
                "(fin)",
            ),
            describe(rows),
        )
    }

    @Test
    fun endedEventsAreHiddenOngoingAreMarked() {
        val rows = AgendaBuilder.build(
            listOf(
                event("Petit-déjeuner", at(6, 7), at(6, 8)),
                event("Réunion", at(6, 9, 30), at(6, 11)),
            ),
            now, AgendaOptions(endOfList = false),
        )
        assertEquals(listOf("# 2027-02-06", "Réunion (en cours)"), describe(rows))

        val all = AgendaBuilder.build(listOf(event("Petit-déjeuner", at(6, 7), at(6, 8))), now, AgendaOptions(hideEnded = false, endOfList = false))
        assertEquals(listOf("# 2027-02-06", "Petit-déjeuner"), describe(all))
    }

    @Test
    fun multiDayEventsAppearEachDayFromToday() {
        val rows = AgendaBuilder.build(
            listOf(
                // Salon du jeudi 4 au samedi 6 inclus (journées entières, fin exclue le 7).
                event("Salon", utcMidnight(4), utcMidnight(7), allDay = true),
                // Du samedi 20 h au lundi 2 h.
                event("Week-end", at(6, 20), at(8, 2)),
            ),
            now, AgendaOptions(endOfList = false),
        )
        assertEquals(
            listOf(
                "# 2027-02-06", "Salon 3/3", "Week-end 1/3",
                "# 2027-02-07", "Week-end 2/3",
                "# 2027-02-08", "Week-end 3/3",
            ),
            describe(rows),
        )
    }

    @Test
    fun rangeLimitsAndOptions() {
        val items = listOf(
            event("Dans 3 jours", at(9, 10), at(9, 11)),
            event("Dans 30 jours", at(6, 10).plus(30L * 86_400_000), at(6, 11).plus(30L * 86_400_000)),
            task("Sans date", null),
        )
        val week = AgendaBuilder.build(items, now, AgendaOptions(days = 7, undatedTasks = false, showHeaders = false))
        assertEquals(listOf("Dans 3 jours", "(fin)"), describe(week))
    }

    @Test
    fun allDayDatesUseUtcWhateverTheZone() {
        // Journée entière du 6 : reste le 6 même à Tokyo ou à Los Angeles.
        for (zone in listOf("Asia/Tokyo", "America/Los_Angeles")) {
            val z = ZoneId.of(zone)
            assertEquals(today, AgendaBuilder.dateOf(utcMidnight(6), true, z))
        }
        assertTrue(AgendaBuilder.dateOf(at(6, 0, 30), false, paris) == today)
    }
}
