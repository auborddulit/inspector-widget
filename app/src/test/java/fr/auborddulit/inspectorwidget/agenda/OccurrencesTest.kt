package fr.auborddulit.inspectorwidget.agenda

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OccurrencesTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2027, 2, 6)

    private fun at(day: Int, hour: Int): Long =
        LocalDateTime.of(2027, 2, day, hour, 0).atZone(paris).toInstant().toEpochMilli()

    private fun utcMidnight(day: Int): Long =
        LocalDate.of(2027, 2, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun recurringKeepsTodayAndLater() {
        // Aujourd'hui, même déjà passée (9 h, il est plus tard) : gardée.
        assertTrue(Occurrences.keep(true, at(6, 0), false, today, paris))
        assertTrue(Occurrences.keep(true, at(6, 23), false, today, paris))
        assertTrue(Occurrences.keep(true, at(9, 8), false, today, paris))
        // Journée entière (minuit UTC) d'aujourd'hui : gardée, quel que soit le fuseau.
        assertTrue(Occurrences.keep(true, utcMidnight(6), true, today, paris))
        assertTrue(Occurrences.keep(true, utcMidnight(6), true, today, ZoneId.of("America/Los_Angeles")))
    }

    @Test
    fun recurringDropsPastOccurrences() {
        assertFalse(Occurrences.keep(true, at(5, 23), false, today, paris))
        assertFalse(Occurrences.keep(true, utcMidnight(5), true, today, paris))
        assertFalse(Occurrences.keep(true, at(1, 9), false, today, paris))
    }

    @Test
    fun nonRecurringAndUndatedAlwaysKept() {
        // En retard : le widget l'affiche aujourd'hui.
        assertTrue(Occurrences.keep(false, at(1, 9), false, today, paris))
        assertTrue(Occurrences.keep(false, null, false, today, paris))
        assertTrue(Occurrences.keep(true, null, false, today, paris))
    }
}
