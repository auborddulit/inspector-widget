package fr.auborddulit.inspectorwidget.core

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import java.util.Locale
import kotlin.math.roundToInt

fun Context.dpi(v: Float): Int = (v * resources.displayMetrics.density).roundToInt()

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

/** Langue du widget : "" = celle du téléphone. */
fun localeOf(language: String): Locale =
    if (language.isBlank()) Locale.getDefault() else Locale.forLanguageTag(language)

/** Contexte dont les textes (traductions) sont dans la langue donnée. */
fun Context.inLanguage(language: String): Context {
    if (language.isBlank()) return this
    val config = Configuration(resources.configuration)
    config.setLocale(localeOf(language))
    return createConfigurationContext(config)
}

/** Même couleur, autre opacité (0–255). */
fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
