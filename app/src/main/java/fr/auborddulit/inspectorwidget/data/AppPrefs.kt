package fr.auborddulit.inspectorwidget.data

import android.content.Context

/** Réglages de l'appli, communs à tous les widgets (écran ⚙). */
object AppPrefs {
    private const val FILE = "app"
    private const val KEY_REFRESH = "refresh_minutes"
    private const val KEY_THEME = "theme"
    private const val KEY_ACCENT = "accent"

    const val THEME_SYSTEME = "system"
    const val THEME_CLAIR = "light"
    const val THEME_SOMBRE = "dark"
    val THEMES = listOf(THEME_SYSTEME, THEME_CLAIR, THEME_SOMBRE)

    /** Langues de l'appli : "" = celle du téléphone (Android 13 et plus, qui la retient lui-même). */
    val LANGUAGES = listOf("", "fr", "en")

    /** Choix proposés pour « Actualiser toutes les », en minutes. */
    val REFRESH_CHOICES = listOf(5, 10, 15, 30, 60, 120)
    const val DEFAULT_REFRESH = 10

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Toutes les combien de minutes les widgets sont actualisés. */
    fun refreshMinutes(context: Context): Int {
        ConfigStore.migrate(context)
        return prefs(context).getInt(KEY_REFRESH, DEFAULT_REFRESH)
    }

    fun setRefreshMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_REFRESH, minutes.coerceIn(1, 1440)).apply()
    }

    internal fun hasRefresh(context: Context) = prefs(context).contains(KEY_REFRESH)

    fun theme(context: Context): String = prefs(context).getString(KEY_THEME, THEME_SYSTEME) ?: THEME_SYSTEME

    fun setTheme(context: Context, theme: String) = prefs(context).edit().putString(KEY_THEME, theme).apply()

    /** Accent de l'appli : [Look.COULEUR_SYSTEME] ou un de [Look.ACCENTS]. */
    fun accent(context: Context): String =
        Look.couleurActuelle(prefs(context).getString(KEY_ACCENT, null))
            ?.takeIf { it == Look.COULEUR_SYSTEME || it in Look.ACCENTS }
            ?: Look.COULEUR_SYSTEME

    fun setAccent(context: Context, accent: String) = prefs(context).edit().putString(KEY_ACCENT, accent).apply()
}
