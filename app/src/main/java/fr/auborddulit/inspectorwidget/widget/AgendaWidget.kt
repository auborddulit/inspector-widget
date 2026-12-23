package fr.auborddulit.inspectorwidget.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import fr.auborddulit.inspectorwidget.data.ConfigStore
import java.util.concurrent.Executors

/** Le fournisseur du widget : mises à jour demandées par Android, par nos alarmes, ou au changement d'heure. */
class AgendaWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        Updater.update(context, appWidgetIds) { pending.finish() }
        Scheduler.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        ConfigStore.delete(context, appWidgetIds)
    }

    override fun onEnabled(context: Context) = Scheduler.schedule(context)

    override fun onDisabled(context: Context) = Scheduler.cancel(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                val pending = goAsync()
                Updater.update(context) { pending.finish() }
                Scheduler.schedule(context)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "fr.auborddulit.inspectorwidget.REFRESH"
    }
}

/** Mises à jour des widgets, une à la fois, hors du fil de l'interface (lecture des agendas). */
object Updater {
    private val executor = Executors.newSingleThreadExecutor()

    fun allIds(context: Context): IntArray = AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context, AgendaWidget::class.java))

    fun update(context: Context, ids: IntArray = allIds(context), done: () -> Unit = {}) {
        val app = context.applicationContext
        executor.execute {
            try {
                val awm = AppWidgetManager.getInstance(app)
                for (id in ids) {
                    try {
                        awm.updateAppWidget(id, Renderer.render(app, id))
                    } catch (e: Exception) {
                        Log.w("InspectorWidget", "Widget $id non mis à jour", e)
                    }
                }
            } finally {
                done()
            }
        }
    }
}
