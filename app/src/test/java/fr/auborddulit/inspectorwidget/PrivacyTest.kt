package fr.auborddulit.inspectorwidget

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Test

/** « À propos » dit que l'appli n'envoie rien sur Internet : elle ne doit pas en demander l'accès. */
class PrivacyTest {
    @Test
    fun noInternetPermission() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse("Le manifeste demande l'accès à Internet", manifest.contains("android.permission.INTERNET"))
        assertFalse("Le manifeste demande l'état du réseau", manifest.contains("android.permission.ACCESS_NETWORK_STATE"))
    }
}
