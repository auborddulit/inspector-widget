package fr.auborddulit.inspectorwidget.agenda

import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Étiquette « in 25 min » / « in 3 h » / « in 2 days » : la valeur, le texte vient des traductions. */
sealed class TimeUntil {
    data class Minutes(val n: Int) : TimeUntil()
    data class Hours(val n: Int) : TimeUntil()
    data class Days(val n: Int) : TimeUntil()

    companion object {
        /**
         * Délai avant [startMillis], ou null s'il est déjà passé. Moins d'une heure : minutes ;
         * le jour même : heures ; ensuite : jours de calendrier (demain = 1 jour).
         */
        fun of(startMillis: Long, allDay: Boolean, now: ZonedDateTime): TimeUntil? {
            val start = Instant.ofEpochMilli(startMillis)
            val nowInstant = now.toInstant()
            if (!start.isAfter(nowInstant) && !allDay) return null
            val date = AgendaBuilder.dateOf(startMillis, allDay, now.zone)
            val days = ChronoUnit.DAYS.between(now.toLocalDate(), date)
            if (days > 0) return Days(days.toInt())
            if (allDay || days < 0) return null
            val minutes = ChronoUnit.MINUTES.between(nowInstant, start)
            return if (minutes < 60) Minutes(minutes.toInt().coerceAtLeast(1)) else Hours((minutes / 60).toInt())
        }
    }
}
