package fr.auborddulit.inspectorwidget.agenda

object Titles {
    /**
     * Retire les emoji et symboles en tête d'un titre (« 🎂 Mike (1980) » → « Mike (1980) ») :
     * quand l'agenda a son propre symbole, il remplace celui écrit dans le titre.
     */
    fun stripLeadingEmoji(title: String): String {
        var i = 0
        while (i < title.length) {
            val cp = title.codePointAt(i)
            if (!isDecoration(cp)) break
            i += Character.charCount(cp)
        }
        return if (i == 0) title else title.substring(i).ifBlank { title }
    }

    private fun isDecoration(cp: Int): Boolean =
        Character.isWhitespace(cp) ||
            cp == 0x200D || cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 ||
            cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2B00..0x2BFF ||
            cp in 0x1F1E6..0x1F1FF || cp in 0xE0020..0xE007F ||
            Character.getType(cp) == Character.OTHER_SYMBOL.toInt()
}
