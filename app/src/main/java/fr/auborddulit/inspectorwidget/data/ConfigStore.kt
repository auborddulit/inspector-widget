package fr.auborddulit.inspectorwidget.data

import android.content.Context
import android.util.Log
import org.json.JSONObject

/** Réglages de chaque widget, en JSON dans les préférences de l'app (une entrée par widget). */
object ConfigStore {
    private const val FILE = "widgets"
    private const val PREFIX = "widget_"
    private const val KEY_MIGRATED = "migrated_version"

    @Volatile
    private var migrated = false

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun key(widgetId: Int) = "$PREFIX$widgetId"

    /** null : widget jamais configuré. */
    fun load(context: Context, widgetId: Int): WidgetConfig? {
        migrate(context)
        val text = prefs(context).getString(key(widgetId), null) ?: return null
        return parse(text, widgetId)
    }

    private fun parse(text: String, widgetId: Int): WidgetConfig? = try {
        WidgetConfig.fromJson(JSONObject(text))
    } catch (e: Exception) {
        Log.w("InspectorWidget", "Réglages illisibles pour le widget $widgetId", e)
        null
    }

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        prefs(context).edit().putString(key(widgetId), config.toJson().toString()).apply()
    }

    fun delete(context: Context, widgetIds: IntArray) {
        val e = prefs(context).edit()
        widgetIds.forEach { e.remove(key(it)) }
        e.apply()
    }

    /**
     * Une seule fois, au premier lancement de cette version : les réglages d'avant le kit
     * sont convertis et réenregistrés, et la fréquence d'actualisation (avant : une par widget)
     * devient celle de l'appli, avec la plus petite valeur des widgets.
     */
    @Synchronized
    fun migrate(context: Context) {
        if (migrated) return
        val p = prefs(context)
        if (p.getInt(KEY_MIGRATED, 0) >= WidgetConfig.VERSION) {
            migrated = true
            return
        }
        val e = p.edit()
        var refresh: Int? = null
        for ((k, v) in p.all) {
            if (!k.startsWith(PREFIX) || v !is String) continue
            val o = try {
                JSONObject(v)
            } catch (ex: Exception) {
                continue
            }
            if (o.has("refreshMinutes")) {
                val m = o.optInt("refreshMinutes", AppPrefs.DEFAULT_REFRESH)
                refresh = minOf(refresh ?: m, m)
            }
            if (WidgetConfig.isLegacy(o)) {
                parse(v, -1)?.let { e.putString(k, it.toJson().toString()) }
            }
        }
        if (refresh != null && !AppPrefs.hasRefresh(context)) AppPrefs.setRefreshMinutes(context, refresh)
        e.putInt(KEY_MIGRATED, WidgetConfig.VERSION)
        e.commit()
        migrated = true
    }
}
