package fr.auborddulit.fridgedoor.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigTest {

    @Test
    fun roundTrip() {
        val c = WidgetConfig(
            calendars = setOf(3, 11), taskLists = setOf(1), agendulaLists = setOf(1, 7), days = 30, headerPattern = "EEE d MMM",
            headerUppercase = false, language = "", textScale = 120, backgroundColor = 0x80102030.toInt(),
            colorMark = WidgetConfig.MARK_SYMBOL, barWidth = 8, symbols = mapOf("cal:1" to "★", "list:1" to "☐", "agendula:7" to "✓"),
        )
        assertEquals(c, WidgetConfig.fromJson(JSONObject(c.toJson().toString())))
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
}
