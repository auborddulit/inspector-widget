package fr.auborddulit.fridgedoor.settings

import fr.auborddulit.fridgedoor.data.Look
import fr.auborddulit.fridgedoor.data.WidgetConfig
import fr.auborddulit.fridgedoor.format.DatePattern
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sauvegarde Todo Agenda réelle, anonymisée (noms d'agendas et comptes remplacés). */
class TodoAgendaImportTest {
    private val backup = File("src/test/resources/todoagenda-backup.json").readText()

    // Sur ce téléphone, les identifiants ont changé : il faut retrouver les agendas par leur nom.
    private val calendars = listOf(
        SourceRef(11, "Anniversaires", "compte@exemple.org"),
        SourceRef(12, "Maison", "compte@exemple.org"),
        SourceRef(3, "Travail", "travail@exemple.org"),
        SourceRef(14, "Jours fériés", null),
    )
    private val taskLists = listOf(SourceRef(1, "Travail", "travail@exemple.org"), SourceRef(2, "Courses", null))

    @Test
    fun importsSourcesByIdThenByName() {
        val r = TodoAgendaImport.import(backup, WidgetConfig(), calendars, taskLists)
        assertEquals(setOf(11L, 12L, 3L), r.config.calendars)
        assertEquals(setOf(1L), r.config.taskLists)
        assertEquals(listOf("Vacances (compte@exemple.org)"), r.missing)
    }

    @Test
    fun importsDisplayOptions() {
        val r = TodoAgendaImport.import(backup, WidgetConfig(language = "fr"), calendars, taskLists)
        val c = r.config
        assertEquals(90, c.days)
        assertEquals(10, r.refreshMinutes)
        assertEquals(80, c.textScale)
        assertTrue(c.showHeaders)
        assertEquals(DatePattern.DEFAULT, c.headerPattern)
        assertTrue(c.headerUppercase)
        assertTrue(c.headerLine)
        assertTrue(c.showEndTime)
        assertTrue(c.showLocation)
        assertTrue(c.showTimeUntil)
        assertFalse(c.multilineTitle)
        assertTrue(c.endOfList)
        assertTrue(c.hideEnded)
        assertTrue(c.undatedTasks)
        // Fond transparent (0), texte blanc (-1), dates grises #CCCCCC (-3355444) : convertis dans le modèle du kit.
        assertEquals(Look.FOND_TRANSPARENT, c.background)
        assertEquals(Look.TEXTE_CLAIR, c.textTone)
        assertEquals(Look.COULEUR_PERSO, c.headerColor)
        assertEquals(-3355444, c.headerCustom)
        // Ce que Todo Agenda ne connaît pas reste tel quel.
        assertEquals("fr", c.language)
    }

    @Test
    fun customHeaderPatternIsKept() {
        val json = """{"settings":{"eventRange":7,"dayHeaderDateFormat":"custom-01:EEE d MMM","activeSources":[]}}"""
        val c = TodoAgendaImport.import(json, WidgetConfig(), calendars, taskLists).config
        assertEquals("EEE d MMM", c.headerPattern)
        assertFalse(c.headerUppercase)
        assertEquals(7, c.days)
        assertTrue(c.calendars.isEmpty())
    }

    @Test
    fun opaqueDarkBackgroundAndDarkTextAreConverted() {
        val json = """{"settings":{"eventRange":7,"backgroundColor":-16777216,"eventTextColorFuture":-16777216,""" +
            """"dayHeaderTextColorFuture":-16776961,"activeSources":[]}}"""
        val r = TodoAgendaImport.import(json, WidgetConfig(), calendars, taskLists)
        assertEquals(Look.FOND_OPAQUE, r.config.background)
        assertEquals(Look.TEXTE_SOMBRE, r.config.textTone)
        assertEquals(Look.COULEUR_PERSO, r.config.headerColor)
        assertEquals(0xFF0000FF.toInt(), r.config.headerCustom)
        assertNull(r.refreshMinutes)
    }

    @Test
    fun withoutColorsTheLookIsKept() {
        val base = WidgetConfig(background = Look.FOND_SEMI, headerColor = "prune")
        val c = TodoAgendaImport.import("""{"settings":{"eventRange":7}}""", base, calendars, taskLists).config
        assertEquals(Look.FOND_SEMI, c.background)
        assertEquals("prune", c.headerColor)
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(TodoAgendaImport.NotTodoAgenda::class.java) {
            TodoAgendaImport.import("{}", WidgetConfig(), calendars, taskLists)
        }
        assertThrows(TodoAgendaImport.NotTodoAgenda::class.java) {
            TodoAgendaImport.import("pas du json", WidgetConfig(), calendars, taskLists)
        }
    }
}
