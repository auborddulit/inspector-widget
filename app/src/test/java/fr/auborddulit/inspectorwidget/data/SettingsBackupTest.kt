package fr.auborddulit.inspectorwidget.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {
    private val app = SettingsBackup.App(refreshMinutes = 30, theme = AppPrefs.THEME_SOMBRE, accent = "genet", language = "fr")

    private val phone = mapOf(
        SourceType.CALENDAR to listOf(
            SourceRef(3, "Maison", "moi@exemple.org"),
            SourceRef(4, "Travail", "moi@exemple.org"),
            SourceRef(5, "Fériés", ""),
        ),
        SourceType.TASKS_ORG to listOf(SourceRef(1, "Courses", "")),
        SourceType.AGENDULA to listOf(SourceRef(1, "Bricolage", "")),
        SourceType.TASK_NORRIS to listOf(SourceRef(1_000_000_001, "Épicerie", "moi@exemple.org")),
    )

    /** Rien n'y est à sa valeur par défaut : un réglage oublié dans le fichier se voit. */
    private val full = WidgetConfig(
        calendars = setOf(3, 4), taskLists = setOf(1), agendulaLists = setOf(1), taskNorrisLists = setOf(1_000_000_001),
        days = 30, showHeaders = false, headerPattern = "EEE d MMM", headerUppercase = false, headerLine = false, language = "fr",
        showEndTime = false, showLocation = false, showTimeUntil = false, multilineTitle = true, endOfList = false,
        hideEnded = false, undatedTasks = false, textScale = 120, background = Look.FOND_SEMI, textTone = Look.TEXTE_SOMBRE,
        headerColor = Look.COULEUR_PERSO, headerCustom = 0xFF102030.toInt(), colorMark = WidgetConfig.MARK_SYMBOL, barWidth = 8,
        // « cal:5 » : un symbole choisi pour un agenda qui n'est pas affiché.
        symbols = mapOf("cal:3" to "★", "list:1" to "☐", "agendula:1" to "✓", "tasknorris:1000000001" to "♥", "cal:5" to "✈"),
    )

    private fun export(vararg widgets: WidgetConfig, available: Map<SourceType, List<SourceRef>> = phone) =
        SettingsBackup.export(app, widgets.toList(), available)

    @Test
    fun roundTripOnTheSamePhone() {
        val other = WidgetConfig(calendars = setOf(5))
        val exported = export(full, other)
        assertTrue(exported.unreadable.isEmpty())
        val backup = SettingsBackup.parse(exported.json)
        assertEquals(app, backup.app)
        val resolved = backup.widgets.map { SettingsBackup.resolve(it, phone) }
        assertEquals(listOf(full, other), resolved.map { it.config })
        assertTrue(resolved.all { it.missing.isEmpty() })
    }

    @Test
    fun sourcesAreFoundByNameAndAccountOnAnotherPhone() {
        val otherPhone = mapOf(
            SourceType.CALENDAR to listOf(
                // Le numéro 3 est ici un autre agenda : il ne doit pas être pris pour « Maison ».
                SourceRef(3, "Maison", "autre@exemple.org"),
                SourceRef(21, "Maison", "moi@exemple.org"),
                // Même nom, autre compte, mais seul de ce nom.
                SourceRef(22, "Travail", "travail@exemple.org"),
            ),
            SourceType.TASKS_ORG to listOf(SourceRef(9, "Courses", "")),
            SourceType.TASK_NORRIS to listOf(SourceRef(1_000_000_007, "Épicerie", "moi@exemple.org")),
        )
        val r = SettingsBackup.resolve(SettingsBackup.parse(export(full).json).widgets.single(), otherPhone)
        assertEquals(setOf(21L, 22L), r.config.calendars)
        assertEquals(setOf(9L), r.config.taskLists)
        assertEquals(emptySet<Long>(), r.config.agendulaLists)
        assertEquals(setOf(1_000_000_007L), r.config.taskNorrisLists)
        assertEquals(mapOf("cal:21" to "★", "list:9" to "☐", "tasknorris:1000000007" to "♥"), r.config.symbols)
        // « Fériés » n'était pas affiché : il n'est pas signalé.
        assertEquals(listOf("Bricolage"), r.missing)
    }

    @Test
    fun ambiguousNamesAreReportedNotGuessed() {
        val twice = mapOf(SourceType.CALENDAR to listOf(SourceRef(7, "Maison", "a@exemple.org"), SourceRef(8, "Maison", "b@exemple.org")))
        val json = export(WidgetConfig(calendars = setOf(3))).json
        val r = SettingsBackup.resolve(SettingsBackup.parse(json).widgets.single(), twice)
        assertTrue(r.config.calendars.isEmpty())
        assertEquals(listOf("Maison (moi@exemple.org)"), r.missing)
    }

    @Test
    fun sameNameAndAccountTwiceAreKeptApart() {
        val twins = mapOf(SourceType.CALENDAR to listOf(SourceRef(7, "Maison", "a@exemple.org"), SourceRef(8, "Maison", "a@exemple.org")))
        val json = export(WidgetConfig(calendars = setOf(8)), available = twins).json
        assertEquals(setOf(8L), SettingsBackup.resolve(SettingsBackup.parse(json).widgets.single(), twins).config.calendars)
    }

    @Test
    fun unreadableAppsAreReportedOnExport() {
        val exported = export(full, available = phone - SourceType.TASKS_ORG)
        assertEquals(setOf(SourceType.TASKS_ORG), exported.unreadable)
        // Un agenda supprimé du téléphone, lui, est simplement oublié.
        val gone = export(WidgetConfig(calendars = setOf(3, 99)))
        assertTrue(gone.unreadable.isEmpty())
        val r = SettingsBackup.resolve(SettingsBackup.parse(gone.json).widgets.single(), phone)
        assertEquals(setOf(3L), r.config.calendars)
        assertTrue(r.missing.isEmpty())
    }

    /** L'appli va changer de nom et d'identifiant : le fichier ne doit dépendre d'aucun des deux. */
    @Test
    fun fileDoesNotNameTheApp() {
        val json = export(full).json.lowercase()
        for (word in listOf("fridge", "auborddulit", "inspector")) assertFalse(word, json.contains(word))
    }

    /** Un fichier écrit par la version 1 doit rester lisible : ne pas modifier ce texte. */
    @Test
    fun readsVersion1File() {
        val b = SettingsBackup.parse(
            """{"format":"reglages-widget-agenda","formatVersion":1,
               "app":{"refreshMinutes":15,"theme":"light","accent":"bleu","language":""},
               "widgets":[{"display":{"version":2,"days":7,"background":"opaque"},
                 "sources":[{"type":"calendar","id":3,"title":"Maison","account":"moi@exemple.org","shown":true,"symbol":"★"},
                            {"type":"tasks.org","id":1,"title":"Courses","account":"","shown":true},
                            {"type":"agendula","id":1,"title":"Bricolage","account":"","shown":true},
                            {"type":"task-norris","id":1000000001,"title":"Épicerie","account":"moi@exemple.org","shown":false}]}]}""",
        )
        assertEquals(SettingsBackup.App(15, AppPrefs.THEME_CLAIR, "gentiane", ""), b.app)
        assertEquals(setOf(SourceType.CALENDAR, SourceType.TASKS_ORG, SourceType.AGENDULA), SettingsBackup.typesShown(b.widgets))
        val c = SettingsBackup.resolve(b.widgets.single(), phone).config
        assertEquals(
            WidgetConfig(
                calendars = setOf(3), taskLists = setOf(1), agendulaLists = setOf(1), days = 7,
                background = Look.FOND_OPAQUE, symbols = mapOf("cal:3" to "★"),
            ),
            c,
        )
    }

    @Test
    fun unknownValuesAreIgnoredAndUnknownSourcesReported() {
        val b = SettingsBackup.parse(
            """{"format":"reglages-widget-agenda","formatVersion":1,"app":{"refreshMinutes":-1,"theme":"fluo","accent":"rose","language":"tlh"},
               "widgets":["?",{"sources":[{"type":"autre","title":"Liste","account":""}]}]}""",
        )
        assertEquals(SettingsBackup.App(), b.app)
        assertTrue(SettingsBackup.typesShown(b.widgets).isEmpty())
        val r = SettingsBackup.resolve(b.widgets.single(), phone)
        assertEquals(WidgetConfig(), r.config)
        assertEquals(listOf("Liste"), r.missing)
    }

    @Test
    fun withoutLanguageChoiceNothingIsWritten() {
        val json = SettingsBackup.export(app.copy(language = null), emptyList(), phone).json
        assertFalse(JSONObject(json).getJSONObject("app").has("language"))
        val b = SettingsBackup.parse(json)
        assertNull(b.app.language)
        assertTrue(b.widgets.isEmpty())
    }

    @Test
    fun rejectsOtherFiles() {
        for (text in listOf("", "pas du json", "[]", "{}", """{"settings":{"eventRange":7}}""", """{"format":"reglages-widget-agenda"}""")) {
            assertThrows(text, SettingsBackup.NotABackup::class.java) { SettingsBackup.parse(text) }
        }
        assertThrows(SettingsBackup.TooRecent::class.java) {
            SettingsBackup.parse("""{"format":"reglages-widget-agenda","formatVersion":2}""")
        }
    }
}
