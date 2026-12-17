package fr.auborddulit.fridgedoor.settings

import android.app.AlertDialog
import android.app.LocaleManager
import android.app.UiModeManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import fr.auborddulit.fridgedoor.R
import fr.auborddulit.fridgedoor.core.Palette
import fr.auborddulit.fridgedoor.data.AppPrefs
import fr.auborddulit.fridgedoor.data.Look
import fr.auborddulit.fridgedoor.ui.KitActivity
import fr.auborddulit.fridgedoor.widget.Scheduler
import fr.auborddulit.fridgedoor.widget.Updater
import io.github.auborddulit.kit.base.R as KitR

/**
 * Réglages de l'appli (roue ⚙) : ce qui vaut pour tous les widgets, puis Apparence, Langue,
 * L'appli (À propos) et la version tout en bas. Chaque changement s'applique tout de suite.
 */
class AppSettingsActivity : KitActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        build()
    }

    private fun build() {
        val screen = kit.screen(this, kit.subHeader(getString(KitR.string.kit_reglages)) { finish() })
        val body = screen.body

        // ---------------------------------------------------------- Widgets
        kit.section(body, getString(R.string.settings_widgets), top = 6f)
        val widgets = kit.card(body)
        val minutes = AppPrefs.refreshMinutes(this)
        kit.row(widgets, getString(R.string.refresh_every), getString(R.string.refresh_help), getString(R.string.minutes_short, minutes)) {
            chooseRefresh(minutes)
        }

        // ---------------------------------------------------------- Apparence
        kit.section(body, getString(KitR.string.kit_section_apparence))
        val look = kit.card(body, padded = true)
        kit.label(look, getString(KitR.string.kit_theme))
        val themes = listOf(
            AppPrefs.THEME_SYSTEME to getString(KitR.string.kit_theme_systeme),
            AppPrefs.THEME_CLAIR to getString(KitR.string.kit_theme_clair),
            AppPrefs.THEME_SOMBRE to getString(KitR.string.kit_theme_sombre),
        )
        kit.segmented(look, themes, AppPrefs.theme(this), description = getString(KitR.string.kit_theme)) { chooseTheme(it) }
        kit.help(look, getString(KitR.string.kit_theme_aide))
        kit.label(look, getString(KitR.string.kit_accent), top = 12f)
        kit.swatches(look, AppPrefs.accent(this), null, onSelect = { key ->
            AppPrefs.setAccent(this, key)
            recreate()
        })
        val accent = AppPrefs.accent(this)
        kit.help(
            look,
            if (accent == Look.COULEUR_SYSTEME) {
                getString(KitR.string.kit_accent_aide_systeme)
            } else {
                getString(Palette.of(accent).name)
            },
        )

        // ---------------------------------------------------------- Langue (Android 13 et plus)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            kit.section(body, getString(KitR.string.kit_section_langue))
            val lang = kit.card(body, padded = true)
            val languages = listOf(
                "" to getString(KitR.string.kit_langue_systeme),
                "fr" to getString(R.string.language_fr),
                "en" to getString(R.string.language_en),
            )
            kit.segmented(lang, languages, appLanguage(), description = getString(KitR.string.kit_section_langue)) { setAppLanguage(it) }
            kit.help(lang, getString(R.string.app_language_help))
        }

        // ---------------------------------------------------------- L'appli
        kit.section(body, getString(KitR.string.kit_section_l_appli))
        val app = kit.card(body)
        kit.row(app, getString(KitR.string.kit_a_propos)) { startActivity(Intent(this, AboutActivity::class.java)) }

        kit.foot(body, getString(R.string.settings_footer, getString(R.string.app_name), AboutActivity.version(this)))
    }

    /** « Actualiser toutes les » : 6 choix, donc une liste (règle du guide : 4 choix ou plus). */
    private fun chooseRefresh(current: Int) {
        val choices = AppPrefs.REFRESH_CHOICES.let { if (current in it) it else (it + current).sorted() }
        AlertDialog.Builder(this)
            .setTitle(R.string.refresh_every)
            .setSingleChoiceItems(choices.map { getString(R.string.minutes_short, it) }.toTypedArray(), choices.indexOf(current)) { d, i ->
                AppPrefs.setRefreshMinutes(this, choices[i])
                Scheduler.schedule(this)
                d.dismiss()
                build()
            }
            .setNegativeButton(R.string.action_close, null)
            .show()
    }

    /** Thème de l'appli : Android 12 et plus le retient et redessine les écrans. */
    private fun chooseTheme(theme: String) {
        AppPrefs.setTheme(this, theme)
        applyTheme(this, theme)
    }

    private fun appLanguage(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return ""
        val locales = getSystemService(LocaleManager::class.java).applicationLocales
        return if (locales.isEmpty) "" else locales[0].language
    }

    private fun setAppLanguage(language: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        getSystemService(LocaleManager::class.java).applicationLocales =
            if (language.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language)
        // Les widgets en « langue du téléphone » suivent la langue de l'appli.
        Updater.update(this)
    }

    companion object {
        fun applyTheme(context: android.content.Context, theme: String) {
            val mode = when (theme) {
                AppPrefs.THEME_CLAIR -> UiModeManager.MODE_NIGHT_NO
                AppPrefs.THEME_SOMBRE -> UiModeManager.MODE_NIGHT_YES
                else -> UiModeManager.MODE_NIGHT_AUTO
            }
            context.getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
        }
    }
}
