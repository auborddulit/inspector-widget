package fr.auborddulit.inspectorwidget.sources

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import fr.auborddulit.inspectorwidget.agenda.AgendaItem
import fr.auborddulit.inspectorwidget.agenda.Kind
import fr.auborddulit.inspectorwidget.agenda.Occurrences
import fr.auborddulit.inspectorwidget.agenda.Sources
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tâches d'Agendula (codeberg.org/jlmakiola/agendula), par le fournisseur qu'il ouvre aux
 * autres applis, au format d'OpenTasks : content://<paquet>.tasks, permission
 * <paquet>.permission.READ_TASKS. Deux versions s'installent côte à côte (normale et
 * « offline ») : on lit la première installée.
 *
 * Quand Agendula travaille au-dessus de Tasks.org ou d'OpenTasks, son fournisseur est vide :
 * ses tâches se lisent alors dans Tasks.org.
 */
object AgendulaSource {
    /** Paquets d'Agendula, dans l'ordre de préférence. */
    val PACKAGES = listOf("de.jeanlucmakiola.agendula", "de.jeanlucmakiola.agendula.offline")
    private const val MAIN_ACTIVITY = "de.jeanlucmakiola.agendula.MainActivity"
    private const val EXTRA_TASK_ID = "de.jeanlucmakiola.agendula.extra.TASK_ID"
    private const val EXTRA_OCCURRENCE_START = "de.jeanlucmakiola.agendula.extra.OCCURRENCE_START"
    private const val NO_OCCURRENCE = -1L

    fun authority(pkg: String) = "$pkg.tasks"
    fun permission(pkg: String) = "$pkg.permission.READ_TASKS"

    /** Adresses à surveiller pour rafraîchir le widget, toutes versions comprises. */
    val CHANGE_URIS: List<Uri> get() = PACKAGES.map { Uri.parse("content://${authority(it)}") }

    /** Paquet d'Agendula installé, ou null. */
    fun installed(context: Context): String? = PACKAGES.firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isInstalled(context: Context): Boolean = installed(context) != null

    fun hasPermission(context: Context): Boolean {
        val pkg = installed(context) ?: return false
        return context.checkSelfPermission(permission(pkg)) == PackageManager.PERMISSION_GRANTED
    }

    /** Permission à demander, pour la version installée. */
    fun permissionToRequest(context: Context): String? = installed(context)?.let { permission(it) }

    /** Ouvre la tâche [taskId] (l'occurrence [occurrence] d'une tâche répétée) dans Agendula. */
    fun viewIntent(pkg: String, taskId: Long, occurrence: Long?): Intent =
        Intent().setClassName(pkg, MAIN_ACTIVITY)
            .putExtra(EXTRA_TASK_ID, taskId)
            .putExtra(EXTRA_OCCURRENCE_START, occurrence ?: NO_OCCURRENCE)

    private fun uri(pkg: String, table: String) = Uri.parse("content://${authority(pkg)}/$table")

    fun lists(context: Context): List<TaskListInfo> {
        val pkg = installed(context) ?: return emptyList()
        if (!hasPermission(context)) return emptyList()
        val list = ArrayList<TaskListInfo>()
        try {
            context.contentResolver.query(uri(pkg, "tasklists"), null, null, null, null)?.use { c ->
                val id = c.getColumnIndex("_id")
                val name = c.getColumnIndex("list_name")
                val color = c.getColumnIndex("list_color")
                val account = c.getColumnIndex("account_name")
                if (id < 0 || name < 0) return emptyList()
                while (c.moveToNext()) {
                    list += TaskListInfo(
                        id = c.getLong(id),
                        title = c.getString(name).orEmpty(),
                        account = if (account >= 0) c.getString(account).orEmpty() else "",
                        color = if (color >= 0 && !c.isNull(color)) c.getInt(color) else 0,
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Listes Agendula illisibles", e)
        }
        return list.sortedBy { it.title.lowercase() }
    }

    /**
     * Tâches non terminées des listes [listIds], une ligne par occurrence (table « instances »),
     * avec la couleur de leur liste. Échéance, ou à défaut début ; une journée entière est déjà
     * enregistrée à minuit UTC, comme les journées entières d'Android.
     */
    fun tasks(context: Context, listIds: Set<Long>, zone: ZoneId): List<AgendaItem> {
        if (listIds.isEmpty()) return emptyList()
        val pkg = installed(context) ?: return emptyList()
        if (!hasPermission(context)) return emptyList()
        val today = LocalDate.now(zone)
        val where = "is_closed=0 AND _deleted=0 AND list_id IN (${listIds.joinToString(",")})"
        val list = ArrayList<AgendaItem>()
        try {
            context.contentResolver.query(uri(pkg, "instances"), null, where, null, null)?.use { c ->
                val taskId = c.getColumnIndex("task_id")
                val title = c.getColumnIndex("title")
                val due = c.getColumnIndex("instance_due")
                val start = c.getColumnIndex("instance_start")
                val allDay = c.getColumnIndex("is_allday")
                val recurring = c.getColumnIndex("is_recurring")
                val original = c.getColumnIndex("instance_original_time")
                val listId = c.getColumnIndex("list_id")
                val listColor = c.getColumnIndex("list_color")
                val location = c.getColumnIndex("location")
                if (taskId < 0 || title < 0) return emptyList()
                fun long(i: Int): Long? = if (i >= 0 && !c.isNull(i)) c.getLong(i) else null
                while (c.moveToNext()) {
                    val date = long(due) ?: long(start)
                    val isAllDay = date != null && long(allDay) == 1L
                    if (!Occurrences.keep(long(recurring) == 1L, date, isAllDay, today, zone)) continue
                    val lid = long(listId)
                    list += AgendaItem(
                        kind = Kind.TASK,
                        id = c.getLong(taskId),
                        title = c.getString(title).orEmpty(),
                        start = null,
                        end = date,
                        allDay = isAllDay,
                        color = long(listColor)?.toInt() ?: 0,
                        location = if (location >= 0) c.getString(location)?.takeIf { it.isNotBlank() } else null,
                        source = if (lid != null) Sources.agendulaList(lid) else "",
                        occurrence = long(original),
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Tâches Agendula illisibles", e)
        }
        return list
    }
}
