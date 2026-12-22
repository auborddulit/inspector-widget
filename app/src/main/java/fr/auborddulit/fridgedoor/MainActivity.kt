package fr.auborddulit.fridgedoor

import android.appwidget.AppWidgetManager
import android.content.Intent
import fr.auborddulit.fridgedoor.data.ConfigStore
import fr.auborddulit.fridgedoor.data.Look
import fr.auborddulit.fridgedoor.data.WidgetConfig
import fr.auborddulit.fridgedoor.settings.AppSettingsActivity
import fr.auborddulit.fridgedoor.settings.ConfigActivity
import fr.auborddulit.fridgedoor.ui.KitActivity
import fr.auborddulit.fridgedoor.widget.Updater
import io.github.auborddulit.kit.base.R as KitR

/** Écran d'accueil : une carte par widget posé (elle ouvre ses réglages), ou comment en poser un. */
class MainActivity : KitActivity() {

    override fun onResume() {
        super.onResume()
        val screen = kit.screen(this, kit.homeHeader { startActivity(Intent(this, AppSettingsActivity::class.java)) })
        val body = screen.body
        kit.section(body, getString(R.string.main_widgets), top = 6f)
        val ids = Updater.allIds(this)
        if (ids.isEmpty()) {
            kit.notice(body, getString(R.string.main_no_widget), getString(R.string.main_how_to_add))
            kit.help(body, getString(R.string.main_settings_where), top = 14f)
            return
        }
        ids.forEachIndexed { i, id ->
            val card = kit.card(body, bottom = 12f)
            kit.row(card, getString(R.string.widget_n, i + 1), summary(ConfigStore.load(this, id))) {
                startActivity(Intent(this, ConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            }
        }
        kit.help(body, getString(R.string.main_tap_widget))
        kit.help(body, getString(R.string.main_add_another))
        kit.help(body, getString(R.string.main_what_it_does))
    }

    /** « 3 agendas · 2 listes de tâches · fond opaque ». */
    private fun summary(config: WidgetConfig?): String {
        if (config == null) return getString(R.string.main_not_set_up)
        val r = resources
        val parts = ArrayList<String>()
        val calendars = config.calendars.size
        val lists = config.taskLists.size + config.agendulaLists.size + config.taskNorrisLists.size
        if (calendars > 0) parts += r.getQuantityString(R.plurals.calendars_count, calendars, calendars)
        if (lists > 0) parts += r.getQuantityString(R.plurals.task_lists_count, lists, lists)
        if (parts.isEmpty()) parts += getString(R.string.main_no_source)
        when (config.background) {
            Look.FOND_OPAQUE -> parts += getString(R.string.main_background, getString(KitR.string.kit_fond_opaque).lowercase())
            Look.FOND_SEMI -> parts += getString(R.string.main_background, getString(KitR.string.kit_fond_semi).lowercase())
        }
        return parts.joinToString(" · ")
    }
}
