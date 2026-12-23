package fr.auborddulit.inspectorwidget.format

/**
 * Symboles des agendas et des listes : des caractères de police (● ★ ♥ ✓ ☐ ✈…), pas des images.
 * Ils prennent la couleur du texte ou de l'agenda comme n'importe quelle lettre.
 */
object CharSymbols {
    /** Palette proposée dans les réglages (on peut aussi taper n'importe quel caractère). */
    val PALETTE: List<String> = listOf(
        "●", "○", "◆", "◇", "■", "□", "▲", "△", "▶", "▷",
        "★", "☆", "✦", "✧", "✱", "✿", "❀", "♥", "♡", "♣",
        "♠", "♦", "✓", "✔", "✗", "☐", "☑", "☒", "⚑", "⚐",
        "♪", "♫", "☀", "☁", "☂", "☃", "☾", "✈", "☎", "✉",
        "✎", "✂", "⌘", "⌂", "☕", "⚓", "⚛", "♻", "∞", "§",
        "→", "↻", "†", "•", "·", "∶", "≡", "∴", "⁂", "※",
    )

    /** Longueur maximale d'un symbole tapé à la main, en caractères (points de code). */
    private const val MAX_CODE_POINTS = 3

    private const val TEXT_PRESENTATION = 0xFE0E
    private const val EMOJI_PRESENTATION = 0xFE0F

    /**
     * Symbole tapé par l'utilisateur : espaces retirés, au plus [MAX_CODE_POINTS] caractères
     * (sans compter les sélecteurs de variante). null s'il ne reste rien.
     */
    fun clean(input: String): String? {
        val cps = input.trim().codePoints().toArray()
            .filter { !Character.isWhitespace(it) && it != TEXT_PRESENTATION && it != EMOJI_PRESENTATION }
            .take(MAX_CODE_POINTS)
        if (cps.isEmpty()) return null
        return String(cps.toIntArray(), 0, cps.size)
    }

    /**
     * Texte à afficher : chaque caractère est suivi du sélecteur « version texte » (U+FE0E),
     * pour qu'Android n'en fasse pas un emoji en couleur (✈ ☂ ☎ ☀…) et qu'il prenne la couleur voulue.
     */
    fun display(symbol: String): String {
        val sb = StringBuilder()
        for (cp in symbol.codePoints().toArray()) {
            if (cp == TEXT_PRESENTATION || cp == EMOJI_PRESENTATION) continue
            sb.appendCodePoint(cp)
            if (cp >= 0x2000) sb.appendCodePoint(TEXT_PRESENTATION)
        }
        return sb.toString()
    }

    /** Noms des icônes dessinées de la v0.2 → caractère équivalent (ou rien). */
    private val LEGACY = mapOf(
        "heart" to "♥", "star" to "★", "task" to "☐", "check" to "✓", "phone" to "☎",
        "music" to "♪", "travel" to "✈", "home" to "⌂", "calendar" to "▦", "work" to "■",
        "food" to "☕", "health" to "✚", "pin" to "⚑", "leaf" to "❀", "bell" to "♫",
        "cake" to "", "gift" to "", "beer" to "", "people" to "", "car" to "", "sport" to "", "book" to "",
    )

    /** Symbole lu dans des réglages : convertit les anciens noms d'icônes ; null = aucun. */
    fun migrate(stored: String): String? = (LEGACY[stored] ?: stored).takeIf { it.isNotEmpty() }?.let { clean(it) }
}
