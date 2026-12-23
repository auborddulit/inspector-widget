package fr.auborddulit.inspectorwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import fr.auborddulit.inspectorwidget.data.ConfigStore
import fr.auborddulit.inspectorwidget.settings.AppSettingsActivity
import fr.auborddulit.inspectorwidget.settings.ConfigActivity
import fr.auborddulit.inspectorwidget.settings.widgetSummary
import fr.auborddulit.inspectorwidget.ui.KitActivity
import fr.auborddulit.inspectorwidget.widget.Updater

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
            kit.row(card, getString(R.string.widget_n, i + 1), ConfigStore.load(this, id)?.let { widgetSummary(it) } ?: getString(R.string.main_not_set_up)) {
                startActivity(Intent(this, ConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            }
        }
        kit.help(body, getString(R.string.main_tap_widget))
        kit.help(body, getString(R.string.main_add_another))
        kit.help(body, getString(R.string.main_what_it_does))
    }
}
