package fr.auborddulit.inspectorwidget.sources

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import fr.auborddulit.inspectorwidget.agenda.AgendaItem
import fr.auborddulit.inspectorwidget.agenda.Kind
import fr.auborddulit.inspectorwidget.agenda.Sources

/** Un agenda du téléphone (synchronisé par DAVx5, par exemple). */
data class CalendarInfo(val id: Long, val title: String, val account: String, val color: Int, val visible: Boolean)

/** Événements des agendas d'Android (fournisseur com.android.calendar). */
object CalendarSource {

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): List<CalendarInfo> {
        if (!hasPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE,
        )
        val list = ArrayList<CalendarInfo>()
        try {
            context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    list += CalendarInfo(
                        id = c.getLong(0),
                        title = c.getString(1).orEmpty(),
                        account = c.getString(2).orEmpty(),
                        color = c.getInt(3),
                        visible = c.getInt(4) != 0,
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Agendas illisibles", e)
        }
        return list.sortedWith(compareBy({ it.account.lowercase() }, { it.title.lowercase() }))
    }

    /** Occurrences des événements des agendas [calendarIds] qui touchent [from, to[. */
    fun events(context: Context, calendarIds: Set<Long>, from: Long, to: Long): List<AgendaItem> {
        if (calendarIds.isEmpty() || !hasPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.STATUS,
        )
        val list = ArrayList<AgendaItem>()
        try {
            CalendarContract.Instances.query(context.contentResolver, projection, from, to)?.use { c ->
                while (c.moveToNext()) {
                    if (c.getLong(6) !in calendarIds) continue
                    if (!c.isNull(8) && c.getInt(8) == CalendarContract.Instances.STATUS_CANCELED) continue
                    list += AgendaItem(
                        kind = Kind.EVENT,
                        id = c.getLong(0),
                        title = c.getString(3).orEmpty(),
                        start = c.getLong(1),
                        end = c.getLong(2),
                        allDay = c.getInt(5) != 0,
                        color = c.getInt(7),
                        location = c.getString(4)?.takeIf { it.isNotBlank() },
                        source = Sources.calendar(c.getLong(6)),
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InspectorWidget", "Événements illisibles", e)
        }
        return list
    }
}
