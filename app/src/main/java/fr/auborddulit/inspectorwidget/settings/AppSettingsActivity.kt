package fr.auborddulit.inspectorwidget.settings

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.core.Palette
import fr.auborddulit.inspectorwidget.data.AppPrefs
import fr.auborddulit.inspectorwidget.data.Look
import fr.auborddulit.inspectorwidget.ui.Kit
import fr.auborddulit.inspectorwidget.ui.KitActivity
import fr.auborddulit.inspectorwidget.widget.Scheduler
import fr.auborddulit.inspectorwidget.widget.Updater
import io.github.auborddulit.kit.base.R as KitR

/**
 * Réglages de l'appli (roue ⚙) : ce qui vaut pour tous les widgets, puis Apparence, Langue,
 * Mes données (export et import des réglages), L'appli (À propos) et la version tout en bas. Chaque changement s'applique tout de suite.
 */
class AppSettingsActivity : KitActivity() {

    private lateinit var screen: Kit.Screen

    /** Le résultat du dernier import, tant que son bandeau est affiché : le thème, l'accent ou la langue importés redessinent l'écran. */
    private var imported: Intent? = null

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        imported = savedInstanceState?.getParcelable(STATE_IMPORTED)
        build()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(STATE_IMPORTED, imported)
    }

    @Suppress("DEPRECATION")
    private fun build() {
        screen = kit.screen(this, kit.subHeader(getString(KitR.string.kit_reglages)) { finish() })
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
        kit.segmented(look, themes, AppPrefs.theme(this), description = getString(KitR.string.kit_theme)) { SettingsTransfer.setTheme(this, it) }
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
            kit.segmented(lang, languages, SettingsTransfer.appLanguage(this), description = getString(KitR.string.kit_section_langue)) { setAppLanguage(it) }
            kit.help(lang, getString(R.string.app_language_help))
        }

        // ---------------------------------------------------------- Mes données
        kit.section(body, getString(KitR.string.kit_section_mes_donnees))
        val data = kit.card(body)
        kit.row(data, getString(R.string.export_settings), getString(R.string.export_settings_help)) {
            startActivityForResult(SettingsTransfer.createIntent(), REQ_EXPORT)
        }
        kit.row(data, getString(R.string.import_settings), getString(R.string.import_settings_help)) {
            startActivityForResult(SettingsTransfer.openIntent(), REQ_OPEN)
        }
        kit.help(body, getString(R.string.my_data_help))

        // ---------------------------------------------------------- L'appli
        kit.section(body, getString(KitR.string.kit_section_l_appli))
        val app = kit.card(body)
        kit.row(app, getString(KitR.string.kit_a_propos)) { startActivity(Intent(this, AboutActivity::class.java)) }

        kit.foot(body, getString(R.string.settings_footer, getString(R.string.app_name), AboutActivity.version(this)))
        showImported()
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

    private fun setAppLanguage(language: String) {
        SettingsTransfer.setAppLanguage(this, language)
        // Les widgets en « langue du téléphone » suivent la langue de l'appli.
        Updater.update(this)
    }

    // ------------------------------------------------------------------ Mes données

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            REQ_EXPORT -> data.data?.let { export(it) }
            REQ_OPEN -> data.data?.let { open(it) }
            REQ_IMPORT -> {
                imported = data
                // Redessine tout : l'actualisation, le thème… ont pu changer.
                build()
            }
        }
    }

    /** Lecture et écriture hors de l'écran : un dossier dans un cloud peut mettre du temps à répondre. */
    private fun export(uri: Uri) {
        val app = applicationContext
        Thread {
            val unreadable = try {
                SettingsTransfer.export(app, uri)
            } catch (e: Exception) {
                Log.w("InspectorWidget", "Réglages non exportés", e)
                null
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                imported = null
                screen.banner.show(
                    when {
                        unreadable == null -> getString(R.string.export_failed)
                        unreadable.isEmpty() -> getString(R.string.export_done)
                        else -> getString(R.string.export_done_partial, unreadable.joinToString(", ") { SettingsTransfer.sourceName(this, it) })
                    },
                )
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun open(uri: Uri) {
        val app = applicationContext
        Thread {
            val opened = SettingsTransfer.open(app, uri)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                imported = null
                if (opened.text == null) {
                    screen.banner.show(getString(opened.error))
                } else {
                    screen.banner.hide()
                    startActivityForResult(ImportActivity.intent(this, opened.text), REQ_IMPORT)
                }
            }
        }.start()
    }

    /** L'import se défait : « Annuler » remet les réglages d'avant. */
    private fun showImported() {
        val result = imported ?: return
        val undo = result.getStringExtra(ImportActivity.EXTRA_UNDO) ?: return
        val missing = result.getStringArrayExtra(ImportActivity.EXTRA_MISSING).orEmpty()
        val message = if (missing.isEmpty()) {
            getString(R.string.import_done)
        } else {
            getString(R.string.import_done_missing, missing.joinToString(", "))
        }
        screen.banner.show(message, getString(KitR.string.kit_annuler), onDismiss = { imported = null }) {
            imported = null
            SettingsTransfer.undo(this, undo)
            // L'accent n'est lu qu'à l'ouverture de l'écran.
            recreate()
        }
    }

    private companion object {
        const val STATE_IMPORTED = "imported"
        const val REQ_EXPORT = 1
        const val REQ_OPEN = 2
        const val REQ_IMPORT = 3
    }
}
