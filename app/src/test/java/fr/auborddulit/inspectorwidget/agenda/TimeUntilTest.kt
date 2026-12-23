package fr.auborddulit.inspectorwidget.agenda

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeUntilTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val now = ZonedDateTime.of(2027, 2, 6, 22, 0, 0, 0, paris)

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2027, 2, day, hour, minute).atZone(paris).toInstant().toEpochMilli()

    private fun utc(day: Int) = LocalDate.of(2027, 2, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun minutesHoursDays() {
        assertEquals(TimeUntil.Minutes(25), TimeUntil.of(at(6, 22, 25), false, now))
        assertEquals(TimeUntil.Hours(1), TimeUntil.of(at(6, 23, 30), false, now))
        // Demain à 0 h 30 : c'est déjà « demain », même si c'est dans 2 h 30.
        assertEquals(TimeUntil.Days(1), TimeUntil.of(at(7, 0, 30), false, now))
        assertEquals(TimeUntil.Days(16), TimeUntil.of(at(22, 10), false, now))
        assertEquals(TimeUntil.Days(7), TimeUntil.of(utc(13), true, now))
    }

    @Test
    fun nothingForPastOrToday() {
        assertNull(TimeUntil.of(at(6, 21), false, now))
        assertNull(TimeUntil.of(utc(6), true, now))
    }
}
