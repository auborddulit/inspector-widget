package fr.auborddulit.inspectorwidget.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharSymbolsTest {

    @Test
    fun paletteHasUniqueSingleCharacters() {
        assertEquals(60, CharSymbols.PALETTE.size)
        assertEquals(CharSymbols.PALETTE.size, CharSymbols.PALETTE.toSet().size)
        for (s in CharSymbols.PALETTE) assertEquals(s, 1, s.codePointCount(0, s.length))
    }

    @Test
    fun cleanKeepsAFewCharacters() {
        assertEquals("★", CharSymbols.clean("  ★ "))
        assertEquals("✈", CharSymbols.clean("✈️"))
        assertEquals("ABC", CharSymbols.clean("ABCDEF"))
        assertEquals("🍺", CharSymbols.clean("🍺"))
        assertNull(CharSymbols.clean("   "))
        assertNull(CharSymbols.clean(""))
    }

    @Test
    fun displayForcesTextPresentation() {
        assertEquals("✈︎", CharSymbols.display("✈"))
        assertEquals("✈︎", CharSymbols.display("✈️"))
        // Lettres et chiffres : rien à ajouter.
        assertEquals("A1", CharSymbols.display("A1"))
        assertTrue(CharSymbols.display("★☆").endsWith("︎"))
    }

    @Test
    fun migratesV02IconNames() {
        assertEquals("♥", CharSymbols.migrate("heart"))
        assertEquals("☐", CharSymbols.migrate("task"))
        assertNull(CharSymbols.migrate("cake"))
        assertEquals("●", CharSymbols.migrate("●"))
    }
}
