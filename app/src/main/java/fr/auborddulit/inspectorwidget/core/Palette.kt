package fr.auborddulit.inspectorwidget.core

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.data.Look
import io.github.auborddulit.kit.base.R as Kit

/**
 * Une couleur d'accent du kit et ses déclinaisons : [doux] pour un fond de pastille ou d'encadré,
 * [texteDoux] pour le texte posé dessus, [surAccent] pour le texte posé sur l'accent.
 * Chaque couleur a sa version claire et sa version sombre (values-night).
 */
class Accent(
    val key: String,
    @ColorRes val color: Int,
    @ColorRes val doux: Int,
    @ColorRes val texteDoux: Int,
    @ColorRes val surAccent: Int,
    @StringRes val name: Int,
)

object Palette {
    /** « Système » : la couleur principale du téléphone (fond d'écran). */
    val SYSTEME = Accent(
        Look.COULEUR_SYSTEME, R.color.accent_systeme, R.color.accent_systeme_doux,
        R.color.accent_systeme_texte_doux, R.color.accent_systeme_sur, Kit.string.kit_accent_systeme,
    )

    /** Les 6 accents du kit, dans l'ordre de [Look.ACCENTS]. */
    val ACCENTS = listOf(
        Accent(
            "sarcelle", Kit.color.kit_sarcelle, Kit.color.kit_sarcelle_doux, Kit.color.kit_sarcelle_texte_doux,
            Kit.color.kit_sarcelle_sur_accent, Kit.string.kit_accent_sarcelle,
        ),
        Accent(
            "bleu", Kit.color.kit_bleu, Kit.color.kit_bleu_doux, Kit.color.kit_bleu_texte_doux,
            Kit.color.kit_bleu_sur_accent, Kit.string.kit_accent_bleu,
        ),
        Accent(
            "prune", Kit.color.kit_prune, Kit.color.kit_prune_doux, Kit.color.kit_prune_texte_doux,
            Kit.color.kit_prune_sur_accent, Kit.string.kit_accent_prune,
        ),
        Accent(
            "cuivre", Kit.color.kit_cuivre, Kit.color.kit_cuivre_doux, Kit.color.kit_cuivre_texte_doux,
            Kit.color.kit_cuivre_sur_accent, Kit.string.kit_accent_cuivre,
        ),
        Accent(
            "ocre", Kit.color.kit_ocre, Kit.color.kit_ocre_doux, Kit.color.kit_ocre_texte_doux,
            Kit.color.kit_ocre_sur_accent, Kit.string.kit_accent_ocre,
        ),
        Accent(
            "vert", Kit.color.kit_vert, Kit.color.kit_vert_doux, Kit.color.kit_vert_texte_doux,
            Kit.color.kit_vert_sur_accent, Kit.string.kit_accent_vert,
        ),
    )

    /** L'accent d'une clé ([Look.ACCENTS]) ; « Système » pour toute autre valeur. */
    fun of(key: String): Accent = ACCENTS.firstOrNull { it.key == key } ?: SYSTEME
}
