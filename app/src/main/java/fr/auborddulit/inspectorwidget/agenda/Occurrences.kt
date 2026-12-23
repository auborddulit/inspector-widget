package fr.auborddulit.inspectorwidget.agenda

import java.time.LocalDate
import java.time.ZoneId

/**
 * Quelles occurrences d'une tâche répétée montrer. Agendula publie chaque occurrence
 * (un an en arrière, deux ans en avant) : on garde celles d'aujourd'hui et des jours
 * suivants, pas tout l'historique non coché, qui remplirait « aujourd'hui » de retards.
 * Une tâche qui ne se répète pas est toujours gardée (en retard : affichée aujourd'hui).
 */
object Occurrences {
    fun keep(recurring: Boolean, due: Long?, allDay: Boolean, today: LocalDate, zone: ZoneId): Boolean {
        if (!recurring || due == null) return true
        return !AgendaBuilder.dateOf(due, allDay, zone).isBefore(today)
    }
}
