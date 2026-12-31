package fr.auborddulit.inspectorwidget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LookTest {
    @Test
    fun oldAccentsBecomeTheirReplacement() {
        val attendus = mapOf(
            "sarcelle" to "torrent",
            "bleu" to "gentiane",
            "prune" to "grenat",
            "cuivre" to "abricot",
            "ocre" to "genet",
            "vert" to "sapin",
        )
        attendus.forEach { (ancien, nouveau) -> assertEquals(nouveau, Look.couleurActuelle(ancien)) }
        assertEquals(Look.ACCENTS.toSet(), attendus.values.toSet())
    }

    @Test
    fun otherValuesAreKept() {
        (Look.ACCENTS + Look.COULEUR_SYSTEME + Look.COULEUR_PERSO).forEach { assertEquals(it, Look.couleurActuelle(it)) }
        assertNull(Look.couleurActuelle(null))
    }
}
