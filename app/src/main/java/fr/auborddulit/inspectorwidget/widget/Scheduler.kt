package fr.auborddulit.inspectorwidget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.CalendarContract
import fr.auborddulit.inspectorwidget.data.AppPrefs
import fr.auborddulit.inspectorwidget.sources.AgendulaSource
import fr.auborddulit.inspectorwidget.sources.TaskNorrisSource
import java.time.LocalDate
import java.time.ZoneId

/**
 * Quand rafraîchir les widgets :
 * - toutes les N minutes (réglage de l'appli, commun aux widgets), sans réveiller le téléphone ;
 * - juste après minuit, pour passer au jour suivant ;
 * - dès qu'un agenda ou une tâche change ([ChangeJob]).
 */
object Scheduler {
    private const val REQ_PERIODIC = 1
    private const val REQ_MIDNIGHT = 2

    fun schedule(context: Context) {
        val ids = Updater.allIds(context)
        if (ids.isEmpty()) {
            cancel(context)
            return
        }
        val minutes = AppPrefs.refreshMinutes(context)
        val interval = minutes * 60_000L
        val am = context.getSystemService(AlarmManager::class.java)
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + interval,
            interval,
            refresh(context, REQ_PERIODIC),
        )
        val zone = ZoneId.systemDefault()
        val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        am.setWindow(AlarmManager.RTC, midnight + 30_000L, 10 * 60_000L, refresh(context, REQ_MIDNIGHT))
        ChangeJob.schedule(context)
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(refresh(context, REQ_PERIODIC))
        am.cancel(refresh(context, REQ_MIDNIGHT))
        ChangeJob.cancel(context)
    }

    private fun refresh(context: Context, request: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        request,
        Intent(context, AgendaWidget::class.java).setAction(AgendaWidget.ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Tâche relancée par Android quand un agenda (ou Tasks.org) change. */
class ChangeJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        Updater.update(this) {
            jobFinished(params, false)
            schedule(this)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        private const val JOB_ID = 4201

        fun schedule(context: Context) {
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, ChangeJob::class.java))
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(CalendarContract.CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS),
                )
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(Uri.parse("content://org.tasks"), JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS),
                )
                .apply {
                    for (uri in AgendulaSource.CHANGE_URIS + TaskNorrisSource.CHANGE_URIS) {
                        addTriggerContentUri(JobInfo.TriggerContentUri(uri, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                    }
                }
                .setTriggerContentUpdateDelay(3_000L)
                .setTriggerContentMaxDelay(15_000L)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }

        fun cancel(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
    }
}
