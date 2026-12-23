package fr.auborddulit.inspectorwidget.sources

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import fr.auborddulit.inspectorwidget.agenda.AgendaItem
import fr.auborddulit.inspectorwidget.agenda.Kind
import fr.auborddulit.inspectorwidget.agenda.Sources
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Une liste de tâches de Tasks.org. */
data class TaskListInfo(val id: Long, val title: String, val account: String, val color: Int)

/**
 * Tâches de Tasks.org, par l'accès qu'il ouvre aux widgets d'agenda (content://org.tasks/todoagenda).
 * Une échéance sans heure est enregistrée par Tasks.org à une minute ronde (midi) ;
 * avec une heure, à une seconde près : c'est ainsi qu'on les distingue.
 */
object TasksOrgSource {
    const val PACKAGE = "org.tasks"
    const val PERMISSION = "org.tasks.permission.READ_TASKS"
    private const val BASE = "content://org.tasks"
    private val TASKS = Uri.parse("$BASE/todoagenda")
    private val LISTS = Uri.parse("$BASE/lists")
    private val VIEW = Uri.parse("$BASE/tasks")

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun viewUri(taskId: Long): Uri = ContentUris.withAppendedId(VIEW, taskId)

    fun lists(context: Context): List<TaskListInfo> {
        if (!isInstalled(context) || !hasPermission(context)) return emptyList()
        val list = ArrayList<TaskListInfo>()
        try {
            context.contentResolver.query(LISTS, null, null, null, null)?.use { c ->
                val id = c.getColumnIndex("cdl_id")
                val name = c.getColumnIndex("cdl_name")
                val color = c.getColumnIndex("cdl_color")
                val account = c.getColumnIndex("cda_name")
                if (id < 0 || name < 0) return emptyList()
                while (c.moveToNext()) {
                    list += TaskListInfo(
                        id = c.getLong(id),
                        title = c.getString(name).orEmpty(),
                        account = if (account >= 0) c.getString(account).orEmpty() else "",
                        color = if (color >= 0) c.getInt(color) else 0,
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Listes Tasks.org illisibles", e)
        }
        return list.sortedBy { it.title.lowercase() }
    }

    /** Tâches non terminées des listes [listIds], avec la couleur de leur liste. */
    fun tasks(context: Context, listIds: Set<Long>, zone: ZoneId): List<AgendaItem> {
        if (listIds.isEmpty() || !isInstalled(context) || !hasPermission(context)) return emptyList()
        val colors = lists(context).associate { it.id to it.color }
        val where = "completed=0 AND cdl_id IN (${listIds.joinToString(",")})"
        val list = ArrayList<AgendaItem>()
        try {
            context.contentResolver.query(TASKS, null, where, null, null)?.use { c ->
                val id = c.getColumnIndex("_id")
                val title = c.getColumnIndex("title")
                val due = c.getColumnIndex("dueDate")
                val listId = c.getColumnIndex("cdl_id")
                if (id < 0 || title < 0) return emptyList()
                while (c.moveToNext()) {
                    val raw = if (due >= 0 && !c.isNull(due)) c.getLong(due).takeIf { it > 0 } else null
                    val allDay = raw != null && raw % 60_000 == 0L
                    // Sans heure : ramenée à minuit UTC de ce jour, comme les journées entières d'Android.
                    val dueMillis = if (raw != null && allDay) {
                        Instant.ofEpochMilli(raw).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    } else {
                        raw
                    }
                    list += AgendaItem(
                        kind = Kind.TASK,
                        id = c.getLong(id),
                        title = c.getString(title).orEmpty(),
                        start = null,
                        end = dueMillis,
                        allDay = allDay,
                        color = if (listId >= 0) colors[c.getLong(listId)] ?: 0 else 0,
                        source = if (listId >= 0) Sources.taskList(c.getLong(listId)) else "",
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Tâches Tasks.org illisibles", e)
        }
        return list
    }
}
