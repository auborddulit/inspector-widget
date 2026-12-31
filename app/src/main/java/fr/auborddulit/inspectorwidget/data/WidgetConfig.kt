package fr.auborddulit.inspectorwidget.data

import fr.auborddulit.inspectorwidget.agenda.AgendaOptions
import fr.auborddulit.inspectorwidget.agenda.Sources
import fr.auborddulit.inspectorwidget.format.CharSymbols
import fr.auborddulit.inspectorwidget.format.DatePattern
import org.json.JSONArray
import org.json.JSONObject

/**
 * Réglages d'un widget. Les valeurs par défaut reprennent ta configuration de Todo Agenda :
 * fond transparent, texte clair à 80 %, en-têtes « SATURDAY, FEBRUARY 6, 2027 », 90 jours.
 * La fréquence d'actualisation est commune à tous les widgets : voir AppPrefs.
 */
data class WidgetConfig(
    // ------------------------------------------------------------------ sources
    val calendars: Set<Long> = emptySet(),
    val taskLists: Set<Long> = emptySet(),
    /** Listes d'Agendula (leurs numéros ne sont pas ceux de Tasks.org). */
    val agendulaLists: Set<Long> = emptySet(),
    /** Listes de Task Norris (synchro intégrée ; leurs numéros commencent à 1 000 000 000). */
    val taskNorrisLists: Set<Long> = emptySet(),
    val days: Int = 90,
    // ------------------------------------------------------------------ dates en en-tête
    val showHeaders: Boolean = true,
    val headerPattern: String = DatePattern.DEFAULT,
    val headerUppercase: Boolean = true,
    val headerLine: Boolean = true,
    /** Langue du widget (dates, « Today », « in 2 days »…) : "en", "fr"… ; "" = celle du téléphone. */
    val language: String = "en",
    // ------------------------------------------------------------------ éléments
    val showEndTime: Boolean = true,
    val showLocation: Boolean = true,
    val showTimeUntil: Boolean = true,
    val multilineTitle: Boolean = false,
    val endOfList: Boolean = true,
    val hideEnded: Boolean = true,
    val undatedTasks: Boolean = true,
    // ------------------------------------------------------------------ apparence
    /** Taille du texte, en % de la taille normale. */
    val textScale: Int = 80,
    /** Fond : [Look.FOND_OPAQUE], [Look.FOND_SEMI] ou [Look.FOND_TRANSPARENT]. */
    val background: String = Look.FOND_TRANSPARENT,
    /** Sur fond transparent : texte [Look.TEXTE_CLAIR] ou [Look.TEXTE_SOMBRE] (sinon, couleurs du kit). */
    val textTone: String = Look.TEXTE_CLAIR,
    /** Couleur des dates et de l'événement en cours : [Look.COULEUR_SYSTEME], un de [Look.ACCENTS], ou [Look.COULEUR_PERSO]. */
    val headerColor: String = Look.COULEUR_SYSTEME,
    /** La couleur perso des dates (opaque), utilisée avec [Look.COULEUR_PERSO]. */
    val headerCustom: Int = Look.ANCIENNES_DATES,
    // ------------------------------------------------------------------ couleur de l'agenda, symboles
    /** Couleur de l'agenda montrée par la barre ([MARK_BAR]) ou par le symbole ([MARK_SYMBOL]), pas les deux. */
    val colorMark: String = MARK_BAR,
    /** Épaisseur de la barre, en dp. */
    val barWidth: Int = 5,
    /**
     * Symbole par agenda ou liste (clé : Sources.calendar / Sources.taskList / Sources.agendulaList) → caractère (★, ♥, ☐…),
     * utilisé avec [MARK_SYMBOL] ; sans symbole choisi : [DEFAULT_SYMBOL].
     */
    val symbols: Map<String, String> = emptyMap(),
) {
    fun withLook(c: Look.Converted) = copy(
        background = c.background,
        textTone = c.textTone,
        headerColor = c.headerColor,
        headerCustom = c.headerCustom,
    )

    /** Symbole d'une source, ou null. */
    fun symbolOf(source: String): String? = symbols[source]?.takeIf { it.isNotEmpty() }

    /** Symboles des agendas et des listes affichés, [DEFAULT_SYMBOL] compris s'il sert. */
    fun shownSymbols(): Set<String> {
        val sources = calendars.map(Sources::calendar) + taskLists.map(Sources::taskList) +
            agendulaLists.map(Sources::agendulaList) + taskNorrisLists.map(Sources::taskNorrisList)
        return sources.map { symbolOf(it) ?: DEFAULT_SYMBOL }.toSet()
    }

    fun agendaOptions() = AgendaOptions(
        days = days,
        hideEnded = hideEnded,
        undatedTasks = undatedTasks,
        showHeaders = showHeaders,
        endOfList = endOfList,
    )

    fun toJson(): JSONObject = JSONObject()
        .put("version", VERSION)
        .put("calendars", JSONArray(calendars.sorted()))
        .put("taskLists", JSONArray(taskLists.sorted()))
        .put("agendulaLists", JSONArray(agendulaLists.sorted()))
        .put("taskNorrisLists", JSONArray(taskNorrisLists.sorted()))
        .put("days", days)
        .put("showHeaders", showHeaders)
        .put("headerPattern", headerPattern)
        .put("headerUppercase", headerUppercase)
        .put("headerLine", headerLine)
        .put("language", language)
        .put("showEndTime", showEndTime)
        .put("showLocation", showLocation)
        .put("showTimeUntil", showTimeUntil)
        .put("multilineTitle", multilineTitle)
        .put("endOfList", endOfList)
        .put("hideEnded", hideEnded)
        .put("undatedTasks", undatedTasks)
        .put("textScale", textScale)
        .put("background", background)
        .put("textTone", textTone)
        .put("headerAccent", headerColor)
        .put("headerCustom", headerCustom)
        .put("colorMark", colorMark)
        .put("barWidth", barWidth)
        .put("symbols", JSONObject().apply { symbols.toSortedMap().forEach { (k, v) -> put(k, v) } })

    companion object {
        const val MARK_BAR = "bar"
        const val MARK_SYMBOL = "symbol"
        const val DEFAULT_SYMBOL = "●"

        /** 2 : apparence du kit (fond, ton du texte, couleur des dates) ; 1 : couleurs libres. */
        const val VERSION = 2

        /** Réglages enregistrés avant le kit (couleurs libres) : à convertir. */
        fun isLegacy(o: JSONObject): Boolean =
            !o.has("background") && (o.has("textColor") || o.has("backgroundColor") || o.optInt("version", 0) == 1)

        private const val OPAQUE = 0xFF000000.toInt()

        /**
         * Lecture tolérante : une valeur absente ou abîmée garde sa valeur par défaut.
         * Des réglages d'avant le kit sont convertis (voir [Look.fromLegacy]).
         */
        fun fromJson(o: JSONObject): WidgetConfig {
            val config = read(o)
            if (!isLegacy(o)) return config
            val c = Look.fromLegacy(
                textColor = o.optInt("textColor", Look.ANCIEN_TEXTE),
                headerColor = o.optInt("headerColor", Look.ANCIENNES_DATES),
                backgroundColor = o.optInt("backgroundColor", Look.ANCIEN_FOND),
            )
            return config.withLook(c)
        }

        private fun read(o: JSONObject): WidgetConfig {
            val d = WidgetConfig()
            fun ids(key: String, def: Set<Long>): Set<Long> {
                val a = o.optJSONArray(key) ?: return def
                return (0 until a.length()).mapNotNull { a.optLong(it, -1).takeIf { id -> id >= 0 } }.toSet()
            }
            return WidgetConfig(
                calendars = ids("calendars", d.calendars),
                taskLists = ids("taskLists", d.taskLists),
                agendulaLists = ids("agendulaLists", d.agendulaLists),
                taskNorrisLists = ids("taskNorrisLists", d.taskNorrisLists),
                days = o.optInt("days", d.days).coerceIn(1, 3650),
                showHeaders = o.optBoolean("showHeaders", d.showHeaders),
                headerPattern = o.optString("headerPattern", d.headerPattern).ifBlank { d.headerPattern },
                headerUppercase = o.optBoolean("headerUppercase", d.headerUppercase),
                headerLine = o.optBoolean("headerLine", d.headerLine),
                language = o.optString("language", d.language),
                showEndTime = o.optBoolean("showEndTime", d.showEndTime),
                showLocation = o.optBoolean("showLocation", d.showLocation),
                showTimeUntil = o.optBoolean("showTimeUntil", d.showTimeUntil),
                multilineTitle = o.optBoolean("multilineTitle", d.multilineTitle),
                endOfList = o.optBoolean("endOfList", d.endOfList),
                hideEnded = o.optBoolean("hideEnded", d.hideEnded),
                undatedTasks = o.optBoolean("undatedTasks", d.undatedTasks),
                textScale = o.optInt("textScale", d.textScale).coerceIn(30, 300),
                background = o.optString("background").takeIf { it in Look.FONDS } ?: d.background,
                textTone = if (o.optString("textTone") == Look.TEXTE_SOMBRE) Look.TEXTE_SOMBRE else Look.TEXTE_CLAIR,
                headerColor = Look.couleurActuelle(o.optString("headerAccent"))
                    ?.takeIf { it == Look.COULEUR_SYSTEME || it == Look.COULEUR_PERSO || it in Look.ACCENTS } ?: d.headerColor,
                headerCustom = (if (o.has("headerCustom")) o.optInt("headerCustom", d.headerCustom) else d.headerCustom) or OPAQUE,
                // « dot » (v0.2) : la pastille est devenue le symbole par défaut, ●.
                colorMark = when (o.optString("colorMark", d.colorMark)) {
                    MARK_SYMBOL, "dot" -> MARK_SYMBOL
                    else -> MARK_BAR
                },
                barWidth = o.optInt("barWidth", d.barWidth).coerceIn(1, 16),
                symbols = o.optJSONObject("symbols")?.let { m ->
                    m.keys().asSequence()
                        .mapNotNull { k -> CharSymbols.migrate(m.optString(k))?.let { k to it } }
                        .toMap()
                } ?: d.symbols,
            )
        }
    }
}
