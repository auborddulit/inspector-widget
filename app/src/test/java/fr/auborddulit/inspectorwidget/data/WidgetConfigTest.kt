package fr.auborddulit.inspectorwidget.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigTest {

    @Test
    fun roundTrip() {
        val c = WidgetConfig(
            calendars = setOf(3, 11), taskLists = setOf(1), agendulaLists = setOf(1, 7), taskNorrisLists = setOf(1_000_000_001L), days = 30, headerPattern = "EEE d MMM",
            headerUppercase = false, language = "", textScale = 120, background = Look.FOND_SEMI,
            textTone = Look.TEXTE_SOMBRE, headerColor = "genet", headerCustom = 0xFF102030.toInt(),
            colorMark = WidgetConfig.MARK_SYMBOL, barWidth = 8, symbols = mapOf("cal:1" to "★", "list:1" to "☐", "agendula:7" to "✓"),
        )
        assertEquals(c, WidgetConfig.fromJson(JSONObject(c.toJson().toString())))
    }

    /** La colonne des symboles se cale sur eux : ceux des sources non affichées ne comptent pas. */
    @Test
    fun shownSymbolsIgnoreHiddenSources() {
        val symbols = mapOf("cal:1" to "★", "cal:9" to "★★★", "agendula:7" to "✓", "tasknorris:5" to "☐")
        val c = WidgetConfig(calendars = setOf(1), agendulaLists = setOf(7), taskNorrisLists = setOf(5), symbols = symbols)
        assertEquals(setOf("★", "✓", "☐"), c.shownSymbols())
        assertEquals(setOf("★", "●"), WidgetConfig(calendars = setOf(1, 2), taskLists = setOf(9), symbols = symbols).shownSymbols())
        assertEquals(emptySet<String>(), WidgetConfig().shownSymbols())
    }

    @Test
    fun oldDotMarkBecomesSymbol() {
        assertEquals(WidgetConfig.MARK_SYMBOL, WidgetConfig.fromJson(JSONObject("""{"colorMark":"dot"}""")).colorMark)
        assertEquals(WidgetConfig.MARK_BAR, WidgetConfig.fromJson(JSONObject("""{"colorMark":"?"}""")).colorMark)
    }

    @Test
    fun missingOrBrokenValuesKeepDefaults() {
        val c = WidgetConfig.fromJson(
            JSONObject("""{"days":-5,"headerPattern":"  ","textScale":"gros","calendars":[1,"x",2],"colorMark":"arc-en-ciel","symbols":{"cal:2":""}}"""),
        )
        assertEquals(1, c.days)
        assertEquals(WidgetConfig().headerPattern, c.headerPattern)
        assertEquals(WidgetConfig().textScale, c.textScale)
        assertEquals(setOf(1L, 2L), c.calendars)
        assertEquals(WidgetConfig().copy(days = 1, calendars = setOf(1L, 2L)), c)
    }

    /** Un widget posé avant le kit ne doit pas changer d'un coup. */
    @Test
    fun legacyColorsAreConverted() {
        fun legacy(bg: Long, text: Long = 0xFFFFFFFF, header: Long = 0xFFCCCCCC) = WidgetConfig.fromJson(
            JSONObject("""{"version":1,"days":30,"refreshMinutes":15,"textColor":${text.toInt()},""" +
                """"headerColor":${header.toInt()},"backgroundColor":${bg.toInt()},"ongoingColor":-268435456}"""),
        )
        // Opacité du fond : ≥ 90 % opaque, 40–89 % semi-transparent, < 40 % transparent.
        assertEquals(Look.FOND_OPAQUE, legacy(0xFF000000).background)
        assertEquals(Look.FOND_OPAQUE, legacy(0xE6202020).background) // 90 %
        assertEquals(Look.FOND_SEMI, legacy(0xE5202020).background) // 89 %
        assertEquals(Look.FOND_SEMI, legacy(0x66000000).background) // 40 %
        assertEquals(Look.FOND_TRANSPARENT, legacy(0x65000000).background) // 39 %
        assertEquals(Look.FOND_TRANSPARENT, legacy(0x00000000).background)
        // Texte clair si l'ancien texte était clair, sombre sinon.
        assertEquals(Look.TEXTE_CLAIR, legacy(0, text = 0xFFFFFFFF).textTone)
        assertEquals(Look.TEXTE_CLAIR, legacy(0, text = 0xFFDDDD99).textTone)
        assertEquals(Look.TEXTE_SOMBRE, legacy(0, text = 0xFF000000).textTone)
        assertEquals(Look.TEXTE_SOMBRE, legacy(0, text = 0xFF3050A0).textTone)
        // Les dates gardent leur couleur, en « Perso », gris d'origine compris.
        val grey = legacy(0)
        assertEquals(Look.COULEUR_PERSO, grey.headerColor)
        assertEquals(0xFFCCCCCC.toInt(), grey.headerCustom)
        assertEquals(0xFF336699.toInt(), legacy(0, header = 0xFF336699).headerCustom)
        // Le reste ne bouge pas.
        assertEquals(30, grey.days)
    }

    @Test
    fun legacyWithoutColorsUsesOldDefaults() {
        val c = WidgetConfig.fromJson(JSONObject("""{"version":1}"""))
        assertEquals(Look.FOND_TRANSPARENT, c.background)
        assertEquals(Look.TEXTE_CLAIR, c.textTone)
        assertEquals(Look.COULEUR_PERSO, c.headerColor)
        assertEquals(0xFFCCCCCC.toInt(), c.headerCustom)
    }

    @Test
    fun newWidgetStartsWithKitLook() {
        val c = WidgetConfig()
        assertEquals(Look.FOND_TRANSPARENT, c.background)
        assertEquals(Look.TEXTE_CLAIR, c.textTone)
        assertEquals(Look.COULEUR_SYSTEME, c.headerColor)
        // Une fois enregistré dans le nouveau format, rien n'est reconverti.
        assertEquals(c, WidgetConfig.fromJson(JSONObject(c.toJson().toString())))
    }
}
