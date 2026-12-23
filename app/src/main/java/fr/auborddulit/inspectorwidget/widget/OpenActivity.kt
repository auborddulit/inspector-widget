package fr.auborddulit.inspectorwidget.widget

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.sources.AgendulaSource
import fr.auborddulit.inspectorwidget.sources.TaskNorrisSource

/**
 * Relais invisible : le widget ne peut pas ouvrir directement l'agenda, Tasks.org, Agendula ou Task Norris
 * (Android 14+ refuse les liens modifiables sans destinataire). Il ouvre cette activité,
 * qui ouvre à son tour l'événement, la tâche ou le jour touché, puis se ferme.
 */
class OpenActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent.data
        val agendulaTask = intent.getLongExtra(EXTRA_AGENDULA_TASK, -1L)
        val taskNorrisList = intent.getLongExtra(EXTRA_TASK_NORRIS_LIST, -1L)
        if (taskNorrisList >= 0) {
            openTaskNorris(taskNorrisList)
        } else if (agendulaTask >= 0) {
            openAgendula(agendulaTask, intent.getLongExtra(EXTRA_AGENDULA_OCCURRENCE, -1L).takeIf { it >= 0 })
        } else if (data != null) {
            val view = Intent(Intent.ACTION_VIEW, data).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            for (key in listOf(CalendarContract.EXTRA_EVENT_BEGIN_TIME, CalendarContract.EXTRA_EVENT_END_TIME)) {
                if (intent.hasExtra(key)) view.putExtra(key, intent.getLongExtra(key, 0L))
            }
            if (intent.hasExtra(CalendarContract.EXTRA_EVENT_ALL_DAY)) {
                view.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false))
            }
            try {
                startActivity(view)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
            } catch (e: SecurityException) {
                Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }

    /** Task Norris n'a pas d'écran par élément : on l'ouvre sur la liste de l'élément touché. */
    private fun openTaskNorris(listId: Long) {
        val pkg = TaskNorrisSource.installed(this)
        if (pkg == null) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(TaskNorrisSource.viewIntent(pkg, listId))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
        }
    }

    /** Agendula n'ouvre pas de lien vers une tâche : on lance son écran principal avec le numéro de la tâche. */
    private fun openAgendula(taskId: Long, occurrence: Long?) {
        val pkg = AgendulaSource.installed(this)
        if (pkg == null) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(AgendulaSource.viewIntent(pkg, taskId, occurrence).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val EXTRA_AGENDULA_TASK = "fr.auborddulit.inspectorwidget.extra.AGENDULA_TASK"
        private const val EXTRA_AGENDULA_OCCURRENCE = "fr.auborddulit.inspectorwidget.extra.AGENDULA_OCCURRENCE"
        private const val EXTRA_TASK_NORRIS_LIST = "fr.auborddulit.inspectorwidget.extra.TASK_NORRIS_LIST"

        /** Modèle commun à toutes les lignes ; chaque ligne y ajoute son adresse ([fillIn]). */
        fun template(context: Context, widgetId: Int): PendingIntent = PendingIntent.getActivity(
            context,
            widgetId,
            Intent(context, OpenActivity::class.java),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun fillIn(uri: Uri): Intent = Intent().setData(uri)

        /** Une tâche d'Agendula ([occurrence] : celle d'une tâche répétée). */
        fun fillInAgendula(taskId: Long, occurrence: Long?): Intent = Intent()
            .putExtra(EXTRA_AGENDULA_TASK, taskId)
            .apply { if (occurrence != null) putExtra(EXTRA_AGENDULA_OCCURRENCE, occurrence) }

        /** Une liste de Task Norris (on l'ouvre, il n'a pas d'écran par élément). */
        fun fillInTaskNorris(listId: Long): Intent = Intent().putExtra(EXTRA_TASK_NORRIS_LIST, listId)
    }
}
