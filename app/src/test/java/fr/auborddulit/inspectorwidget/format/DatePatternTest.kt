package fr.auborddulit.inspectorwidget.format

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DatePatternTest {
    private val today = LocalDate.of(2027, 2, 6)
    private val en = RelativeWords("Today", "Tomorrow", "Yesterday")
    private val fr = RelativeWords("Aujourd'hui", "Demain", "Hier")

    @Test
    fun defaultPatternLikeTodoAgenda() {
        assertEquals(
            "SATURDAY, FEBRUARY 6, 2027",
            DatePattern.format(DatePattern.DEFAULT, today, today, Locale.ENGLISH, en, uppercase = true),
        )
        assertEquals(
            "Monday, February 22, 2027",
            DatePattern.format(DatePattern.DEFAULT, LocalDate.of(2027, 2, 22), today, Locale.ENGLISH, en),
        )
    }

    @Test
    fun relativeWordsAndDayCount() {
        val p = "BBB, EEEE d MMMM"
        assertEquals("Today, Saturday 6 February", DatePattern.format(p, today, today, Locale.ENGLISH, en))
        assertEquals("Tomorrow, Sunday 7 February", DatePattern.format(p, today.plusDays(1), today, Locale.ENGLISH, en))
        // Ni aujourd'hui ni demain : pas de virgule orpheline.
        assertEquals("Monday 8 February", DatePattern.format(p, today.plusDays(2), today, Locale.ENGLISH, en))
        assertEquals("16 d · lundi 22 février", DatePattern.format("b 'd' · EEEE d MMMM", today.plusDays(16), today, Locale.FRENCH, fr))
    }

    @Test
    fun apostrophesInWordsAndQuotedText() {
        assertEquals("Aujourd'hui", DatePattern.format("BBB", today, today, Locale.FRENCH, fr))
        assertEquals("le 6 février", DatePattern.format("'le' d MMMM", today, today, Locale.FRENCH, fr))
        assertEquals("l'an 2027", DatePattern.format("'l''an' yyyy", today, today, Locale.FRENCH, fr))
        // « b » et « BBB » entre apostrophes restent du texte.
        assertEquals("bBBB 6", DatePattern.format("'bBBB' d", today, today, Locale.FRENCH, fr))
    }

    @Test
    fun checkReportsInvalidPatterns() {
        for (p in DatePattern.EXAMPLES) assertNull(p, DatePattern.check(p, Locale.ENGLISH))
        assertNotNull(DatePattern.check("'non fermé", Locale.ENGLISH))
        assertNotNull(DatePattern.check("EEEE {", Locale.ENGLISH))
    }
}
