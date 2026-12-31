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
            "grenat", Kit.color.kit_grenat, Kit.color.kit_grenat_doux, Kit.color.kit_grenat_texte_doux,
            Kit.color.kit_grenat_sur_accent, Kit.string.kit_accent_grenat,
        ),
        Accent(
            "abricot", Kit.color.kit_abricot, Kit.color.kit_abricot_doux, Kit.color.kit_abricot_texte_doux,
            Kit.color.kit_abricot_sur_accent, Kit.string.kit_accent_abricot,
        ),
        Accent(
            "genet", Kit.color.kit_genet, Kit.color.kit_genet_doux, Kit.color.kit_genet_texte_doux,
            Kit.color.kit_genet_sur_accent, Kit.string.kit_accent_genet,
        ),
        Accent(
            "sapin", Kit.color.kit_sapin, Kit.color.kit_sapin_doux, Kit.color.kit_sapin_texte_doux,
            Kit.color.kit_sapin_sur_accent, Kit.string.kit_accent_sapin,
        ),
        Accent(
            "torrent", Kit.color.kit_torrent, Kit.color.kit_torrent_doux, Kit.color.kit_torrent_texte_doux,
            Kit.color.kit_torrent_sur_accent, Kit.string.kit_accent_torrent,
        ),
        Accent(
            "gentiane", Kit.color.kit_gentiane, Kit.color.kit_gentiane_doux, Kit.color.kit_gentiane_texte_doux,
            Kit.color.kit_gentiane_sur_accent, Kit.string.kit_accent_gentiane,
        ),
    )

    /** L'accent d'une clé ([Look.ACCENTS]) ; « Système » pour toute autre valeur. */
    fun of(key: String): Accent = ACCENTS.firstOrNull { it.key == key } ?: SYSTEME
}
