package fr.auborddulit.inspectorwidget.data

/**
 * L'apparence d'un widget dans le modèle commun du kit : un fond (opaque, semi-transparent
 * ou transparent), un texte clair ou sombre sur fond transparent, une couleur pour les dates
 * et l'événement en cours (Système, un des 6 accents du kit, ou une couleur perso).
 */
object Look {
    const val FOND_OPAQUE = "opaque"
    const val FOND_SEMI = "semi"
    const val FOND_TRANSPARENT = "transparent"
    val FONDS = listOf(FOND_OPAQUE, FOND_SEMI, FOND_TRANSPARENT)

    const val TEXTE_CLAIR = "light"
    const val TEXTE_SOMBRE = "dark"

    const val COULEUR_SYSTEME = "system"
    const val COULEUR_PERSO = "custom"

    /** Les accents du kit, dans l'ordre du guide de style (noms des couleurs kit_<accent>). */
    val ACCENTS = listOf("grenat", "abricot", "genet", "sapin", "torrent", "gentiane")

    /** Accents de l'ancienne palette du kit → ceux qui les remplacent (guide de style du kit, § 3). */
    private val ANCIENS_ACCENTS = mapOf(
        "sarcelle" to "torrent",
        "bleu" to "gentiane",
        "prune" to "grenat",
        "cuivre" to "abricot",
        "ocre" to "genet",
        "vert" to "sapin",
    )

    /**
     * Couleur enregistrée (réglage, widget déjà posé ou sauvegarde) → couleur d'aujourd'hui.
     * Une valeur qui n'est pas un ancien accent revient telle quelle.
     */
    fun couleurActuelle(enregistree: String?): String? = ANCIENS_ACCENTS[enregistree] ?: enregistree

    /** Couleurs de l'ancienne version (avant le kit) quand un réglage manquait. */
    const val ANCIEN_TEXTE = 0xFFFFFFFF.toInt()
    const val ANCIENNES_DATES = 0xFFCCCCCC.toInt()
    const val ANCIEN_FOND = 0x00000000

    /** Le résultat de la conversion des anciennes couleurs. */
    data class Converted(val background: String, val textTone: String, val headerColor: String, val headerCustom: Int)

    /**
     * Conversion des anciennes couleurs libres, pour qu'un widget déjà posé ne change pas d'un coup :
     * - opacité du fond ≥ 90 % → opaque ; de 40 à 89 % → semi-transparent ; moins de 40 % → transparent ;
     * - texte clair si l'ancienne couleur du texte est claire, sombre sinon ;
     * - les dates gardent leur couleur, en « Perso » (même le gris #CCCCCC d'origine).
     */
    fun fromLegacy(textColor: Int, headerColor: Int, backgroundColor: Int): Converted {
        val alpha = (backgroundColor ushr 24) and 0xFF
        val background = when {
            alpha * 100 >= 90 * 255 -> FOND_OPAQUE
            alpha * 100 >= 40 * 255 -> FOND_SEMI
            else -> FOND_TRANSPARENT
        }
        val tone = if (isLight(textColor)) TEXTE_CLAIR else TEXTE_SOMBRE
        return Converted(background, tone, COULEUR_PERSO, headerColor or 0xFF000000.toInt())
    }

    /** Couleur claire : sa luminosité perçue dépasse la moitié. */
    fun isLight(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return 299 * r + 587 * g + 114 * b > 500 * 255
    }
}
