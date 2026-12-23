package fr.auborddulit.inspectorwidget.settings

import android.content.Context
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.data.Look
import fr.auborddulit.inspectorwidget.data.SettingsBackup
import fr.auborddulit.inspectorwidget.data.SourceType
import fr.auborddulit.inspectorwidget.data.WidgetConfig
import io.github.auborddulit.kit.base.R as KitR

/** Un widget en une ligne : « 3 agendas · 2 listes de tâches · fond opaque ». */
fun Context.widgetSummary(config: WidgetConfig): String = widgetSummary(
    calendars = config.calendars.size,
    lists = config.taskLists.size + config.agendulaLists.size + config.taskNorrisLists.size,
    background = config.background,
)

/** La même ligne, pour un widget du fichier de réglages. */
fun Context.widgetSummary(widget: SettingsBackup.SavedWidget): String {
    val shown = widget.sources.filter { it.shown }
    val calendars = shown.count { it.type == SourceType.CALENDAR }
    return widgetSummary(calendars, shown.size - calendars, widget.config.background)
}

private fun Context.widgetSummary(calendars: Int, lists: Int, background: String): String {
    val parts = ArrayList<String>()
    if (calendars > 0) parts += resources.getQuantityString(R.plurals.calendars_count, calendars, calendars)
    if (lists > 0) parts += resources.getQuantityString(R.plurals.task_lists_count, lists, lists)
    if (parts.isEmpty()) parts += getString(R.string.main_no_source)
    when (background) {
        Look.FOND_OPAQUE -> parts += getString(R.string.main_background, getString(KitR.string.kit_fond_opaque).lowercase())
        Look.FOND_SEMI -> parts += getString(R.string.main_background, getString(KitR.string.kit_fond_semi).lowercase())
    }
    return parts.joinToString(" · ")
}
