package fr.auborddulit.inspectorwidget.i18n

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Typographie française des textes (values-fr) : guillemets « », espace insécable avant : ; ! ? »
 * et après «, et avant les unités (« 10 min », « 80 % »).
 */
class FrenchTypographyTest {
    private val file = File("src/main/res/values-fr/strings.xml")

    private fun texts(): List<Pair<String, String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val out = ArrayList<Pair<String, String>>()
        val root = doc.documentElement.childNodes
        for (i in 0 until root.length) {
            val e = root.item(i) as? Element ?: continue
            val name = e.getAttribute("name")
            when (e.tagName) {
                "string" -> out += name to e.textContent
                "plurals", "string-array" -> {
                    val items = e.getElementsByTagName("item")
                    for (j in 0 until items.length) out += name to items.item(j).textContent
                }
            }
        }
        return out
    }

    @Test
    fun nonBreakingSpaces() {
        for ((name, text) in texts()) {
            assertTrue("« $name » : espace ordinaire avant : ; ! ? ou »", !Regex(" [:;!?»]").containsMatchIn(text))
            assertTrue("« $name » : espace ordinaire après «", !text.contains("« "))
            assertTrue("« $name » : espace ordinaire avant une unité", !Regex("""%(\d\$)?d (min|h|jours?|%|dp)\b""").containsMatchIn(text))
        }
    }

    @Test
    fun frenchQuotes() {
        for ((name, text) in texts()) {
            assertTrue("« $name » : guillemets droits ou anglais au lieu de « »", !Regex("[\"“”]").containsMatchIn(text.replace("\\\"", "")))
        }
    }
}
