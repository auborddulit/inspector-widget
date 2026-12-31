package fr.auborddulit.inspectorwidget.data

import fr.auborddulit.inspectorwidget.agenda.Sources
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Un agenda ou une liste de tâches présent sur le téléphone. */
data class SourceRef(val id: Long, val title: String, val account: String)

/** D'où vient un agenda ou une liste. [key] est écrit dans le fichier de réglages : ne pas le changer. */
enum class SourceType(val key: String) {
    CALENDAR("calendar"),
    TASKS_ORG("tasks.org"),
    AGENDULA("agendula"),
    TASK_NORRIS("task-norris");

    /** Clé d'une source pour les réglages par source (symboles) : voir [Sources]. */
    fun sourceKey(id: Long): String = when (this) {
        CALENDAR -> Sources.calendar(id)
        TASKS_ORG -> Sources.taskList(id)
        AGENDULA -> Sources.agendulaList(id)
        TASK_NORRIS -> Sources.taskNorrisList(id)
    }

    fun ids(config: WidgetConfig): Set<Long> = when (this) {
        CALENDAR -> config.calendars
        TASKS_ORG -> config.taskLists
        AGENDULA -> config.agendulaLists
        TASK_NORRIS -> config.taskNorrisLists
    }
}

/**
 * Le fichier de réglages (« Mes données ») : les réglages de l'appli et la configuration de chaque widget.
 *
 * Il ne contient ni le nom ni l'identifiant de l'appli, pour rester lisible si elle en change.
 * Les agendas et les listes y sont écrits avec leur nom et leur compte, jamais par leur seul numéro :
 * les numéros changent d'un téléphone à l'autre.
 */
object SettingsBackup {
    /** Reconnaît le fichier. Ne jamais changer : les anciens fichiers ne seraient plus lus. */
    const val FORMAT = "reglages-widget-agenda"

    /** À augmenter seulement si une ancienne version de l'appli ne peut plus lire le fichier correctement. */
    const val FORMAT_VERSION = 1

    /** Réglages de l'appli ; null : absent du fichier ou inconnu, le réglage actuel est gardé. */
    data class App(
        val refreshMinutes: Int? = null,
        val theme: String? = null,
        val accent: String? = null,
        /** Langue de l'appli, "" = celle du téléphone ; null aussi avant Android 13, où elle ne se choisit pas. */
        val language: String? = null,
    )

    /** Un agenda ou une liste du fichier. [type] null : une sorte de source que cette version ne connaît pas. */
    data class SavedSource(val type: SourceType?, val ref: SourceRef, val shown: Boolean, val symbol: String?)

    /** La configuration d'un widget du fichier, sans ses sources, encore à retrouver : voir [resolve]. */
    data class SavedWidget(val config: WidgetConfig, val sources: List<SavedSource>)

    data class Backup(val app: App, val widgets: List<SavedWidget>)

    /** [unreadable] : les applis dont les listes choisies n'ont pas pu être lues, et manquent dans le fichier. */
    class Exported(val json: String, val unreadable: Set<SourceType>)

    /** [missing] : les agendas et les listes affichés par le widget, mais introuvables sur ce téléphone. */
    class Resolved(val config: WidgetConfig, val missing: List<String>)

    /** Ce n'est pas un fichier de réglages. */
    class NotABackup : IllegalArgumentException("not a settings file")

    /** Le fichier vient d'une version plus récente de l'appli. */
    class TooRecent : IllegalArgumentException("settings file from a newer version")

    // ------------------------------------------------------------------ export

    /** [available] : les agendas et les listes du téléphone, par sorte. */
    fun export(app: App, widgets: List<WidgetConfig>, available: Map<SourceType, List<SourceRef>>): Exported {
        val unreadable = LinkedHashSet<SourceType>()
        val array = JSONArray()
        for (config in widgets) {
            val sources = JSONArray()
            for (type in SourceType.entries) {
                val refs = available[type].orEmpty()
                val shown = type.ids(config)
                // Rien de lisible alors que des listes sont choisies : accès retiré ou appli absente.
                // Une seule source absente parmi d'autres a été supprimée du téléphone : elle est oubliée.
                if (refs.isEmpty() && shown.isNotEmpty()) unreadable += type
                for (ref in refs) {
                    val symbol = config.symbolOf(type.sourceKey(ref.id))
                    if (ref.id !in shown && symbol == null) continue
                    sources.put(
                        JSONObject()
                            .put("type", type.key)
                            .put("id", ref.id)
                            .put("title", ref.title)
                            .put("account", ref.account)
                            .put("shown", ref.id in shown)
                            .apply { if (symbol != null) put("symbol", symbol) },
                    )
                }
            }
            val display = config.toJson()
            SOURCE_KEYS.forEach { display.remove(it) }
            array.put(JSONObject().put("display", display).put("sources", sources))
        }
        val root = JSONObject()
            .put("format", FORMAT)
            .put("formatVersion", FORMAT_VERSION)
            .put("app", appToJson(app))
            .put("widgets", array)
        return Exported(root.toString(2), unreadable)
    }

    fun appToJson(app: App): JSONObject = JSONObject().apply {
        app.refreshMinutes?.let { put("refreshMinutes", it) }
        app.theme?.let { put("theme", it) }
        app.accent?.let { put("accent", it) }
        app.language?.let { put("language", it) }
    }

    // ------------------------------------------------------------------ import

    /** Lit le fichier. Lève [NotABackup] ou [TooRecent]. */
    fun parse(text: String): Backup {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw NotABackup()
        }
        if (root.optString("format") != FORMAT) throw NotABackup()
        val version = root.optInt("formatVersion", 0)
        if (version < 1) throw NotABackup()
        if (version > FORMAT_VERSION) throw TooRecent()

        val widgets = root.optJSONArray("widgets") ?: JSONArray()
        return Backup(
            app = appFromJson(root.optJSONObject("app") ?: JSONObject()),
            widgets = (0 until widgets.length()).mapNotNull { widgets.optJSONObject(it) }.map { w ->
                val display = w.optJSONObject("display") ?: JSONObject()
                SOURCE_KEYS.forEach { display.remove(it) }
                SavedWidget(WidgetConfig.fromJson(display), readSources(w.optJSONArray("sources") ?: JSONArray()))
            },
        )
    }

    /** Lecture tolérante : une valeur absente ou inconnue vaut null. */
    fun appFromJson(o: JSONObject) = App(
        refreshMinutes = o.optInt("refreshMinutes", 0).takeIf { it > 0 }?.coerceAtMost(1440),
        theme = o.optString("theme").takeIf { it in AppPrefs.THEMES },
        accent = Look.couleurActuelle(o.optString("accent"))?.takeIf { it == Look.COULEUR_SYSTEME || it in Look.ACCENTS },
        language = if (o.has("language")) o.optString("language").takeIf { it in AppPrefs.LANGUAGES } else null,
    )

    private fun readSources(array: JSONArray): List<SavedSource> =
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }.map { s ->
            SavedSource(
                type = SourceType.entries.firstOrNull { it.key == s.optString("type") },
                ref = SourceRef(s.optLong("id", -1), s.optString("title"), s.optString("account")),
                shown = s.optBoolean("shown", true),
                symbol = s.optString("symbol").ifEmpty { null },
            )
        }

    /** Les sortes de sources affichées par ces widgets : celles dont il faut demander l'accès. */
    fun typesShown(widgets: List<SavedWidget>): Set<SourceType> =
        widgets.flatMap { it.sources }.filter { it.shown }.mapNotNull { it.type }.toSet()

    /** Retrouve sur ce téléphone les agendas et les listes de [widget]. */
    fun resolve(widget: SavedWidget, available: Map<SourceType, List<SourceRef>>): Resolved {
        val ids = SourceType.entries.associateWith { LinkedHashSet<Long>() }
        val symbols = LinkedHashMap<String, String>()
        val missing = ArrayList<String>()
        for (s in widget.sources) {
            val id = s.type?.let { match(s.ref, available[it].orEmpty()) }
            if (s.type == null || id == null) {
                // Un simple symbole gardé pour une source non affichée ne mérite pas d'être signalé.
                if (s.shown) missing += label(s.ref)
                continue
            }
            if (s.shown) ids.getValue(s.type) += id
            if (s.symbol != null) symbols[s.type.sourceKey(id)] = s.symbol
        }
        return Resolved(
            widget.config.copy(
                calendars = ids.getValue(SourceType.CALENDAR),
                taskLists = ids.getValue(SourceType.TASKS_ORG),
                agendulaLists = ids.getValue(SourceType.AGENDULA),
                taskNorrisLists = ids.getValue(SourceType.TASK_NORRIS),
                symbols = symbols,
            ),
            missing,
        )
    }

    /** Même nom et même compte (et même numéro s'il y en a plusieurs) ; sinon même nom, s'il est unique. */
    private fun match(wanted: SourceRef, available: List<SourceRef>): Long? {
        val sameTitle = available.filter { it.title == wanted.title }
        val sameAccount = sameTitle.filter { it.account == wanted.account }
        return (sameAccount.firstOrNull { it.id == wanted.id } ?: sameAccount.firstOrNull() ?: sameTitle.singleOrNull())?.id
    }

    private fun label(s: SourceRef) = if (s.account.isEmpty() || s.account == s.title) s.title else "${s.title} (${s.account})"

    /** Dans [WidgetConfig.toJson], les réglages qui dépendent des numéros de ce téléphone. */
    private val SOURCE_KEYS = listOf("calendars", "taskLists", "agendulaLists", "taskNorrisLists", "symbols")
}
