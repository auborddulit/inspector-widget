package fr.auborddulit.inspectorwidget.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Les clés des listes : chaque appli garde les siennes, sans confusion entre leurs numéros. */
class SourcesTest {
    @Test
    fun taskNorrisKeyGivesBackItsList() {
        val key = Sources.taskNorrisList(1_000_000_002L)
        assertEquals("tasknorris:1000000002", key)
        assertEquals(1_000_000_002L, Sources.taskNorrisListId(key))
        assertFalse(Sources.isAgendula(key))
    }

    @Test
    fun otherKeysAreNotTaskNorris() {
        assertNull(Sources.taskNorrisListId(Sources.agendulaList(4)))
        assertNull(Sources.taskNorrisListId(Sources.taskList(4)))
        assertNull(Sources.taskNorrisListId(Sources.calendar(4)))
        assertNull(Sources.taskNorrisListId(""))
    }
}
