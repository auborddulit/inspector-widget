package fr.auborddulit.inspectorwidget.settings

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.data.SettingsBackup
import fr.auborddulit.inspectorwidget.ui.Kit
import fr.auborddulit.inspectorwidget.ui.KitActivity
import fr.auborddulit.inspectorwidget.widget.Updater

/**
 * Import depuis les réglages de l'appli : ce qu'on reprend du fichier, et pour quel widget.
 * Rien ne change avant « Importer ». Les réglages de l'appli affichent ensuite le résultat,
 * avec de quoi l'annuler ([EXTRA_MISSING], [EXTRA_UNDO]).
 */
class ImportActivity : KitActivity() {
    private lateinit var backup: SettingsBackup.Backup
    private lateinit var screen: Kit.Screen

    /** Pour chaque widget posé : le rang de sa configuration dans le fichier, ou [KEEP]. */
    private val choices = LinkedHashMap<Int, Int>()
    private var withApp = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Déjà vérifié par l'écran précédent, avant d'ouvrir celui-ci.
        backup = SettingsBackup.parse(intent.getStringExtra(EXTRA_TEXT).orEmpty())
        Updater.allIds(this).forEachIndexed { i, id -> choices[id] = if (i < backup.widgets.size) i else KEEP }
        if (savedInstanceState != null) {
            withApp = savedInstanceState.getBoolean(STATE_WITH_APP, true)
            savedInstanceState.getBundle(STATE_CHOICES)?.let { saved ->
                for (id in choices.keys.toList()) choices[id] = saved.getInt(id.toString(), choices.getValue(id))
            }
        }
        build()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_WITH_APP, withApp)
        outState.putBundle(STATE_CHOICES, Bundle().apply { choices.forEach { (id, choice) -> putInt(id.toString(), choice) } })
    }

    private fun build() {
        screen = kit.screen(this, kit.subHeader(getString(R.string.import_settings)) { finish() })
        val body = screen.body

        val hasApp = backup.app != SettingsBackup.App()
        if (hasApp) {
            kit.section(body, getString(R.string.import_app), top = 6f)
            kit.switchRow(kit.card(body), getString(R.string.import_app_too), getString(R.string.import_app_help), withApp) { withApp = it }
        }

        kit.section(body, getString(R.string.main_widgets), top = if (hasApp) 18f else 6f)
        when {
            backup.widgets.isEmpty() -> kit.help(body, getString(R.string.import_file_no_widget), top = 0f)
            choices.isEmpty() -> kit.notice(body, getString(R.string.main_no_widget), getString(R.string.import_no_widget_help))
            else -> {
                val card = kit.card(body)
                choices.entries.forEachIndexed { i, (id, choice) ->
                    val subtitle = if (choice == KEEP) {
                        getString(R.string.import_widget_keeps)
                    } else {
                        getString(R.string.import_widget_takes, choice + 1, widgetSummary(backup.widgets[choice]))
                    }
                    kit.row(card, getString(R.string.widget_n, i + 1), subtitle) { choose(id, i + 1, choice) }
                }
                kit.help(body, getString(R.string.import_choices_help))
            }
        }
        kit.primaryButton(body, getString(R.string.action_import)) { start() }
    }

    /** Quelle configuration du fichier donner au widget [id], ou garder ses réglages. */
    private fun choose(id: Int, number: Int, current: Int) {
        val items = backup.widgets.mapIndexed { i, w -> kit.twoLines(getString(R.string.configuration_n, i + 1), widgetSummary(w)) } +
            getString(R.string.import_keep)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.widget_n, number))
            .setSingleChoiceItems(items.toTypedArray(), if (current == KEEP) items.lastIndex else current) { d, i ->
                choices[id] = if (i == items.lastIndex) KEEP else i
                d.dismiss()
                build()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun chosen(): Map<Int, SettingsBackup.SavedWidget> =
        choices.filterValues { it != KEEP }.mapValues { backup.widgets[it.value] }

    private fun app(): SettingsBackup.App? = backup.app.takeIf { withApp && it != SettingsBackup.App() }

    /** « Importer » : demande d'abord les accès qui manquent, sinon les agendas ne seraient pas retrouvés. */
    private fun start() {
        val widgets = chosen()
        if (widgets.isEmpty() && app() == null) {
            screen.banner.show(getString(R.string.import_nothing))
            return
        }
        val permissions = SettingsTransfer.permissionsNeeded(this, widgets.values.toList())
        if (permissions.isEmpty()) apply() else requestPermissions(permissions, REQ_ACCESS)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // Demande interrompue : rien n'est importé. Accès refusé : ce qui manque est signalé.
        if (requestCode == REQ_ACCESS && grantResults.isNotEmpty()) apply()
    }

    private fun apply() {
        if (isFinishing) return
        val applied = SettingsTransfer.apply(this, app(), chosen())
        setResult(
            RESULT_OK,
            Intent().putExtra(EXTRA_MISSING, applied.missing.toTypedArray()).putExtra(EXTRA_UNDO, applied.undo),
        )
        finish()
    }

    companion object {
        const val EXTRA_MISSING = "missing"
        const val EXTRA_UNDO = "undo"
        private const val EXTRA_TEXT = "text"
        private const val STATE_CHOICES = "choices"
        private const val STATE_WITH_APP = "with_app"
        private const val REQ_ACCESS = 1
        private const val KEEP = -1

        /** [text] : un fichier de réglages déjà vérifié (voir [SettingsTransfer.open]). */
        fun intent(context: Context, text: String): Intent = Intent(context, ImportActivity::class.java).putExtra(EXTRA_TEXT, text)
    }
}
