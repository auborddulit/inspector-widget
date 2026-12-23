package fr.auborddulit.inspectorwidget.sources

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import fr.auborddulit.inspectorwidget.agenda.AgendaItem
import fr.auborddulit.inspectorwidget.agenda.Kind
import fr.auborddulit.inspectorwidget.agenda.Sources

/**
 * Listes de Task Norris (github.com/auborddulit/task-norris), par le fournisseur en lecture
 * seule qu'il ouvre en synchro intégrée : content://<paquet>.tasks, permission
 * <paquet>.permission.READ_TASKS. Contrat : docs/reference/fournisseur-task-norris.md
 * dans le dépôt de Task Norris.
 *
 * Quand Task Norris passe par Agendula, son fournisseur est vide : ses listes se lisent
 * alors dans Agendula. Ses éléments n'ont jamais de date : ils vont en haut du widget,
 * avec les autres tâches sans date.
 */
object TaskNorrisSource {
    /** Paquets de Task Norris, dans l'ordre de préférence (la version de test en dernier). */
    val PACKAGES = listOf("io.github.auborddulit.tasknorris", "io.github.auborddulit.tasknorris.debug")
    private const val MAIN_ACTIVITY = "io.github.auborddulit.tasknorris.MainActivity"
    private const val EXTRA_LIST_ID = "io.github.auborddulit.tasknorris.extra.LIST_ID"

    fun authority(pkg: String) = "$pkg.tasks"
    fun permission(pkg: String) = "$pkg.permission.READ_TASKS"

    /** Adresses à surveiller pour rafraîchir le widget, toutes versions comprises. */
    val CHANGE_URIS: List<Uri> get() = PACKAGES.map { Uri.parse("content://${authority(it)}") }

    /** Paquet de Task Norris installé, ou null. */
    fun installed(context: Context): String? = PACKAGES.firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isInstalled(context: Context): Boolean = installed(context) != null

    /** Faux pour une version de Task Norris d'avant le partage des listes : il faut la mettre à jour. */
    fun sharesLists(context: Context): Boolean {
        val pkg = installed(context) ?: return false
        return context.packageManager.resolveContentProvider(authority(pkg), 0) != null
    }

    fun hasPermission(context: Context): Boolean {
        val pkg = installed(context) ?: return false
        return context.checkSelfPermission(permission(pkg)) == PackageManager.PERMISSION_GRANTED
    }

    /** Permission à demander, pour la version installée. */
    fun permissionToRequest(context: Context): String? = installed(context)?.let { permission(it) }

    /** Ouvre Task Norris sur la liste [listId], dans une tâche neuve (l'onglet s'ouvre au premier dessin). */
    fun viewIntent(pkg: String, listId: Long): Intent =
        Intent().setClassName(pkg, MAIN_ACTIVITY)
            .putExtra(EXTRA_LIST_ID, listId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    private fun uri(pkg: String, table: String, listIds: Set<Long> = emptySet()): Uri =
        Uri.parse("content://${authority(pkg)}/$table").buildUpon()
            .apply { listIds.sorted().forEach { appendQueryParameter("list_id", it.toString()) } }
            .build()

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
            Log.w("InspectorWidget", "Listes Task Norris illisibles", e)
        }
        return list.sortedBy { it.title.lowercase() }
    }

    /** Éléments non cochés des listes [listIds], sans date (rangés par titre, comme les autres tâches sans date). */
    fun tasks(context: Context, listIds: Set<Long>): List<AgendaItem> {
        if (listIds.isEmpty()) return emptyList()
        val pkg = installed(context) ?: return emptyList()
        if (!hasPermission(context)) return emptyList()
        val list = ArrayList<AgendaItem>()
        try {
            context.contentResolver.query(uri(pkg, "tasks", listIds), null, null, null, null)?.use { c ->
                val id = c.getColumnIndex("_id")
                val title = c.getColumnIndex("title")
                val closed = c.getColumnIndex("is_closed")
                val listId = c.getColumnIndex("list_id")
                val listColor = c.getColumnIndex("list_color")
                if (id < 0 || title < 0 || listId < 0) return emptyList()
                while (c.moveToNext()) {
                    if (closed >= 0 && c.getInt(closed) != 0) continue
                    val lid = c.getLong(listId)
                    if (lid !in listIds) continue
                    list += AgendaItem(
                        kind = Kind.TASK,
                        id = c.getLong(id),
                        title = c.getString(title).orEmpty(),
                        start = null,
                        end = null,
                        allDay = false,
                        color = if (listColor >= 0 && !c.isNull(listColor)) c.getInt(listColor) else 0,
                        source = Sources.taskNorrisList(lid),
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Éléments Task Norris illisibles", e)
        }
        return list
    }
}
