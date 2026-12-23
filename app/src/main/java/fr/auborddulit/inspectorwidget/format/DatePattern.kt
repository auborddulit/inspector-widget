package fr.auborddulit.inspectorwidget.format

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Mots relatifs, dans la langue du widget. */
class RelativeWords(val today: String, val tomorrow: String, val yesterday: String)

/**
 * Format des dates en en-tête, écrit librement dans les réglages (dans l'esprit de Todo Agenda).
 *
 * Lettres de java.time (`EEEE` jour, `MMMM` mois, `d`, `yyyy`, `'texte'`…), plus deux lettres à nous :
 * - `BBB` : « Today », « Tomorrow », « Yesterday », sinon rien ;
 * - `b` : nombre de jours depuis aujourd'hui (0, 1, 2…).
 *
 * Exemple : `EEEE, MMMM d, yyyy` → « Saturday, February 6, 2027 ».
 */
object DatePattern {
    const val DEFAULT = "EEEE, MMMM d, yyyy"

    /** Modèles proposés dans les réglages. */
    val EXAMPLES = listOf(
        DEFAULT,
        "BBB, EEEE d MMMM",
        "EEEE d MMMM yyyy",
        "EEE d MMM",
        "b 'd' · EEEE d MMMM",
    )

    private const val SEPARATORS = " ,;·-–—"

    fun format(
        pattern: String,
        date: LocalDate,
        today: LocalDate,
        locale: Locale,
        words: RelativeWords,
        uppercase: Boolean = false,
    ): String {
        var emptied = false
        val out = StringBuilder()
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                // Texte entre apostrophes : recopié tel quel (avec '' pour une apostrophe).
                c == '\'' -> {
                    val end = closingQuote(pattern, i)
                    out.append(pattern, i, end + 1)
                    i = end + 1
                }
                pattern.startsWith("BBB", i) -> {
                    var j = i
                    while (j < pattern.length && pattern[j] == 'B') j++
                    val days = ChronoUnit.DAYS.between(today, date)
                    val word = when (days) {
                        0L -> words.today
                        1L -> words.tomorrow
                        -1L -> words.yesterday
                        else -> ""
                    }
                    if (word.isEmpty()) emptied = true else out.append(quote(word))
                    i = j
                }
                c == 'b' -> {
                    var j = i
                    while (j < pattern.length && pattern[j] == 'b') j++
                    out.append(quote(ChronoUnit.DAYS.between(today, date).toString()))
                    i = j
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        var text = DateTimeFormatter.ofPattern(out.toString(), locale).format(date)
        if (emptied) text = tidy(text)
        return if (uppercase) text.uppercase(locale) else text
    }

    /** Message d'erreur si le modèle est invalide, sinon null. */
    fun check(pattern: String, locale: Locale): String? = try {
        val words = RelativeWords("Today", "Tomorrow", "Yesterday")
        val d = LocalDate.of(2027, 2, 6)
        format(pattern, d, d, locale, words)
        null
    } catch (e: IllegalArgumentException) {
        e.message ?: "invalid"
    } catch (e: java.time.DateTimeException) {
        e.message ?: "invalid"
    }

    private fun closingQuote(p: String, start: Int): Int {
        var k = start + 1
        while (k < p.length) {
            if (p[k] == '\'') {
                if (k + 1 < p.length && p[k + 1] == '\'') k += 2 else return k
            } else {
                k++
            }
        }
        throw IllegalArgumentException("Apostrophe non fermée")
    }

    private fun quote(text: String) = "'" + text.replace("'", "''") + "'"

    /** Après un « BBB » vide : pas de séparateur orphelin (« , Saturday » → « Saturday »). */
    private fun tidy(text: String): String = text
        .replace(Regex("([,;·])\\s*([,;·])"), "$1")
        .replace(Regex("\\s{2,}"), " ")
        .trim { it in SEPARATORS }
}
