package fr.auborddulit.inspectorwidget.settings

import android.Manifest
import android.app.LocaleManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.data.AppPrefs
import fr.auborddulit.inspectorwidget.data.ConfigStore
import fr.auborddulit.inspectorwidget.data.SettingsBackup
import fr.auborddulit.inspectorwidget.data.SourceRef
import fr.auborddulit.inspectorwidget.data.SourceType
import fr.auborddulit.inspectorwidget.data.WidgetConfig
import fr.auborddulit.inspectorwidget.sources.AgendulaSource
import fr.auborddulit.inspectorwidget.sources.CalendarSource
import fr.auborddulit.inspectorwidget.sources.TaskNorrisSource
import fr.auborddulit.inspectorwidget.sources.TasksOrgSource
import fr.auborddulit.inspectorwidget.widget.Scheduler
import fr.auborddulit.inspectorwidget.widget.Updater
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.time.LocalDate
import org.json.JSONObject

/** Relie [SettingsBackup] au téléphone : le fichier choisi, les agendas et les listes, les réglages de l'appli. */
object SettingsTransfer {
    /** Un fichier de réglages pèse quelques Ko : au-delà, ce n'en est pas un (et il ne passerait pas d'un écran à l'autre). */
    private const val MAX_BYTES = 200_000

    // ------------------------------------------------------------------ fichier

    /** Choix du fichier à lire. Tous les types : certains clouds ne reconnaissent pas le .json. */
    fun openIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")

    /** Choix du fichier à créer. Son nom ne cite pas l'appli, qui peut changer de nom. */
    fun createIntent(): Intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("application/json")
        .putExtra(Intent.EXTRA_TITLE, "${SettingsBackup.FORMAT}-${LocalDate.now()}.json")

    /** Contenu du fichier choisi ; un fichier « virtuel » (certains clouds) est demandé en copie. */
    private fun read(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val bytes = try {
            resolver.openInputStream(uri)?.use { it.readLimited() }
        } catch (e: FileNotFoundException) {
            null
        } ?: resolver.openTypedAssetFileDescriptor(uri, "*/*", null)?.use { afd ->
            afd.createInputStream().use { it.readLimited() }
        } ?: throw FileNotFoundException(uri.toString())
        if (bytes.size > MAX_BYTES) throw SettingsBackup.NotABackup()
        return bytes.decodeToString().removePrefix("\uFEFF")
    }

    /** Tout le fichier, ou un peu plus de [MAX_BYTES] octets s'il est trop gros (InputStream.readNBytes n'existe qu'à partir d'Android 13). */
    private fun InputStream.readLimited(): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() <= MAX_BYTES) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    /** Le fichier lu et vérifié ([text]), ou la phrase qui dit pourquoi il ne convient pas ([error]). */
    class Opened(val text: String?, val error: Int)

    /** À appeler hors de l'écran : un fichier dans un cloud peut mettre du temps à arriver. */
    fun open(context: Context, uri: Uri): Opened = try {
        val text = read(context, uri)
        SettingsBackup.parse(text)
        Opened(text, 0)
    } catch (e: SettingsBackup.NotABackup) {
        Opened(null, R.string.import_not_settings)
    } catch (e: SettingsBackup.TooRecent) {
        Opened(null, R.string.import_too_recent)
    } catch (e: Exception) {
        Opened(null, R.string.import_unreadable)
    }

    /**
     * Écrit tous les réglages dans [uri]. Rend les applis dont les listes n'ont pas pu être lues,
     * ou lève une exception si le fichier ne peut pas être écrit. À appeler hors de l'écran.
     */
    fun export(context: Context, uri: Uri): Set<SourceType> {
        val widgets = Updater.allIds(context).toList().mapNotNull { ConfigStore.load(context, it) }
        val exported = SettingsBackup.export(currentApp(context), widgets, available(context))
        // « wt » : un fichier existant est remplacé en entier.
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString())
        out.use { it.write(exported.json.toByteArray()) }
        return exported.unreadable
    }

    // ------------------------------------------------------------------ agendas et listes

    private fun available(context: Context): Map<SourceType, List<SourceRef>> = mapOf(
        SourceType.CALENDAR to CalendarSource.calendars(context).map { SourceRef(it.id, it.title, it.account) },
        SourceType.TASKS_ORG to TasksOrgSource.lists(context).map { SourceRef(it.id, it.title, it.account) },
        SourceType.AGENDULA to AgendulaSource.lists(context).map { SourceRef(it.id, it.title, it.account) },
        SourceType.TASK_NORRIS to TaskNorrisSource.lists(context).map { SourceRef(it.id, it.title, it.account) },
    )

    /** Autorisations qui manquent pour retrouver les agendas et les listes de [widgets] (applis installées seulement). */
    fun permissionsNeeded(context: Context, widgets: List<SettingsBackup.SavedWidget>): Array<String> =
        SettingsBackup.typesShown(widgets).mapNotNull { type ->
            when (type) {
                SourceType.CALENDAR -> Manifest.permission.READ_CALENDAR.takeIf { !CalendarSource.hasPermission(context) }
                SourceType.TASKS_ORG -> TasksOrgSource.PERMISSION
                    .takeIf { TasksOrgSource.isInstalled(context) && !TasksOrgSource.hasPermission(context) }
                SourceType.AGENDULA -> AgendulaSource.permissionToRequest(context)
                    ?.takeIf { !AgendulaSource.hasPermission(context) }
                SourceType.TASK_NORRIS -> TaskNorrisSource.permissionToRequest(context)
                    ?.takeIf { TaskNorrisSource.sharesLists(context) && !TaskNorrisSource.hasPermission(context) }
            }
        }.toTypedArray()

    fun sourceName(context: Context, type: SourceType): String = context.getString(
        when (type) {
            SourceType.CALENDAR -> R.string.source_calendars
            SourceType.TASKS_ORG -> R.string.source_tasks_org
            SourceType.AGENDULA -> R.string.source_agendula
            SourceType.TASK_NORRIS -> R.string.source_task_norris
        },
    )

    fun resolve(context: Context, widget: SettingsBackup.SavedWidget): SettingsBackup.Resolved =
        SettingsBackup.resolve(widget, available(context))

    // ------------------------------------------------------------------ import

    /** [undo] : de quoi remettre les réglages d'avant, voir [undo]. */
    class Applied(val missing: List<String>, val undo: String)

    /** Applique les réglages de l'appli [app] (null : gardés) et donne à chaque widget sa configuration du fichier. */
    fun apply(context: Context, app: SettingsBackup.App?, widgets: Map<Int, SettingsBackup.SavedWidget>): Applied {
        val before = JSONObject()
        for (id in widgets.keys) {
            before.put(id.toString(), ConfigStore.load(context, id)?.toJson() ?: JSONObject.NULL)
        }
        val undo = JSONObject().put(UNDO_WIDGETS, before)
        if (app != null) undo.put(UNDO_APP, SettingsBackup.appToJson(currentApp(context)))

        val available = available(context)
        val missing = LinkedHashSet<String>()
        for ((id, widget) in widgets) {
            val resolved = SettingsBackup.resolve(widget, available)
            missing += resolved.missing
            ConfigStore.save(context, id, resolved.config)
        }
        if (app != null) applyApp(context, app)
        refresh(context)
        return Applied(missing.toList(), undo.toString())
    }

    fun undo(context: Context, undo: String) {
        val o = JSONObject(undo)
        val widgets = o.getJSONObject(UNDO_WIDGETS)
        val placed = Updater.allIds(context)
        for (key in widgets.keys()) {
            // Un widget retiré entre-temps n'a plus de réglages à retrouver.
            val id = key.toInt().takeIf { it in placed } ?: continue
            val config = widgets.optJSONObject(key)
            if (config != null) ConfigStore.save(context, id, WidgetConfig.fromJson(config)) else ConfigStore.delete(context, intArrayOf(id))
        }
        o.optJSONObject(UNDO_APP)?.let { applyApp(context, SettingsBackup.appFromJson(it)) }
        refresh(context)
    }

    private fun refresh(context: Context) {
        Scheduler.schedule(context)
        Updater.update(context)
    }

    // ------------------------------------------------------------------ réglages de l'appli

    private fun currentApp(context: Context) = SettingsBackup.App(
        refreshMinutes = AppPrefs.refreshMinutes(context),
        theme = AppPrefs.theme(context),
        accent = AppPrefs.accent(context),
        language = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) appLanguage(context) else null,
    )

    private fun applyApp(context: Context, app: SettingsBackup.App) {
        app.refreshMinutes?.let { AppPrefs.setRefreshMinutes(context, it) }
        app.accent?.let { AppPrefs.setAccent(context, it) }
        app.theme?.let { setTheme(context, it) }
        app.language?.let { setAppLanguage(context, it) }
    }

    /** Thème de l'appli : Android 12 et plus le retient et redessine les écrans. */
    fun setTheme(context: Context, theme: String) {
        AppPrefs.setTheme(context, theme)
        val mode = when (theme) {
            AppPrefs.THEME_CLAIR -> UiModeManager.MODE_NIGHT_NO
            AppPrefs.THEME_SOMBRE -> UiModeManager.MODE_NIGHT_YES
            else -> UiModeManager.MODE_NIGHT_AUTO
        }
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
    }

    /** Langue de l'appli (Android 13 et plus) ; "" = celle du téléphone. */
    fun appLanguage(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return ""
        val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
        return if (locales.isEmpty) "" else locales[0].language
    }

    fun setAppLanguage(context: Context, language: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            if (language.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language)
    }

    private const val UNDO_WIDGETS = "widgets"
    private const val UNDO_APP = "app"
}
