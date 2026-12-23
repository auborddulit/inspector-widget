package fr.auborddulit.inspectorwidget.agenda

import org.junit.Assert.assertEquals
import org.junit.Test

class TitlesTest {

    @Test
    fun removesLeadingEmojiOnly() {
        assertEquals("Mike Boutillier (1980)", Titles.stripLeadingEmoji("🎂 Mike Boutillier (1980)"))
        assertEquals("Mike (1980)", Titles.stripLeadingEmoji("🎂Mike (1980)"))
        // Emoji composés (variante, ZWJ, drapeaux) et plusieurs à la suite.
        assertEquals("Fête", Titles.stripLeadingEmoji("👨‍👩‍👧 🎉 Fête"))
        assertEquals("Paris", Titles.stripLeadingEmoji("🇫🇷 Paris"))
        assertEquals("Rappel", Titles.stripLeadingEmoji("⏰️ Rappel"))
        // Le reste du titre ne bouge pas, ni un titre sans emoji.
        assertEquals("Apéro 🍺 au bord du lit", Titles.stripLeadingEmoji("Apéro 🍺 au bord du lit"))
        assertEquals("Samedi des producteurs", Titles.stripLeadingEmoji("Samedi des producteurs"))
        assertEquals("(1980)", Titles.stripLeadingEmoji("(1980)"))
        // Un titre fait seulement d'emoji reste tel quel.
        assertEquals("🎂", Titles.stripLeadingEmoji("🎂"))
    }
}
