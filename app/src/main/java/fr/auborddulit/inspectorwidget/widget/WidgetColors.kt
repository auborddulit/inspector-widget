package fr.auborddulit.inspectorwidget.widget

import android.content.Context
import android.content.res.Configuration
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.core.Palette
import fr.auborddulit.inspectorwidget.core.withAlpha
import fr.auborddulit.inspectorwidget.data.Look
import fr.auborddulit.inspectorwidget.data.WidgetConfig
import io.github.auborddulit.kit.base.R as Kit

/**
 * Une couleur du widget : soit une couleur du kit ([Res], que le téléphone prend en version
 * claire ou sombre selon son mode), soit une couleur fixe ([Fixed], une pour le mode clair,
 * une pour le mode sombre).
 */
sealed interface Tint {
    class Res(@ColorRes val res: Int) : Tint
    class Fixed(val day: Int, val night: Int = day) : Tint
}

/** Applique une couleur à une vue du widget, par sa méthode (« setTextColor », « setBackgroundColor »). */
fun RemoteViews.tint(viewId: Int, method: String, t: Tint) = when (t) {
    is Tint.Res -> setColor(viewId, method, t.res)
    is Tint.Fixed -> setColorInt(viewId, method, t.day, t.night)
}

/**
 * Les couleurs d'un widget, selon son fond :
 * - opaque ou semi-transparent : les couleurs du kit (kit_texte, kit_texte_secondaire…), qui suivent
 *   le mode clair ou sombre du téléphone, sur la couleur des cartes du kit ;
 * - transparent : le texte reste clair ou sombre (réglage « Texte »), quel que soit le mode,
 *   pour rester lisible sur le fond d'écran.
 * La couleur des dates (Système, un accent ou perso) sert aussi, en teinte douce, au fond de
 * l'événement en cours.
 */
class WidgetColors(context: Context, config: WidgetConfig) {
    private val transparent = config.background == Look.FOND_TRANSPARENT

    /** Sur fond transparent : les couleurs du kit en version sombre (texte clair) ou claire (texte sombre). */
    private val fixedPalette: Context? = if (transparent) forcedMode(context, config.textTone == Look.TEXTE_CLAIR) else null

    private fun kit(@ColorRes res: Int, alpha: Int = 0xFF): Tint =
        fixedPalette?.let { Tint.Fixed(withAlpha(it.getColor(res), alpha)) } ?: Tint.Res(res)

    /**
     * Sur fond transparent, le texte clair reste blanc (comme avant le kit), le texte sombre prend
     * le texte du kit en thème clair ; le texte secondaire est le même, un peu transparent.
     */
    private val fixedText: Int? = fixedPalette?.let {
        if (config.textTone == Look.TEXTE_CLAIR) WHITE else it.getColor(Kit.color.kit_texte)
    }

    val text: Tint = fixedText?.let { Tint.Fixed(it) } ?: Tint.Res(Kit.color.kit_texte)
    val soft: Tint = fixedText?.let { Tint.Fixed(withAlpha(it, 0xC0)) } ?: Tint.Res(Kit.color.kit_texte_secondaire)

    /** Repère d'un agenda sans couleur. */
    val neutralMark: Tint = fixedText?.let { Tint.Fixed(withAlpha(it, 0x80)) } ?: Tint.Res(Kit.color.kit_texte_attenue)

    private val custom = config.headerColor == Look.COULEUR_PERSO
    private val accent = Palette.of(config.headerColor)

    /** Les dates en en-tête (et leur trait, à moitié transparent dans la mise en page). */
    val header: Tint = if (custom) Tint.Fixed(config.headerCustom) else kit(accent.color)

    /** Le fond de l'événement en cours : la couleur des dates, en teinte douce. */
    val ongoing: Tint = when {
        custom -> Tint.Fixed(withAlpha(config.headerCustom, 0x40))
        // Sur le fond d'écran, la teinte douce garde un peu de transparence.
        transparent -> kit(accent.doux, 0xCC)
        else -> Tint.Res(accent.doux)
    }

    /** Le fond du widget (0 : aucun). */
    @DrawableRes
    val background: Int = when (config.background) {
        Look.FOND_OPAQUE -> R.drawable.w_fond_opaque
        Look.FOND_SEMI -> R.drawable.w_fond_semi
        else -> 0
    }

    companion object {
        private const val WHITE = 0xFFFFFFFF.toInt()

        /** Un contexte en mode sombre ([night]) ou clair, pour lire une couleur dans sa version fixe. */
        fun forcedMode(context: Context, night: Boolean): Context {
            val c = Configuration(context.resources.configuration)
            c.uiMode = (c.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            return context.createConfigurationContext(c)
        }
    }
}
