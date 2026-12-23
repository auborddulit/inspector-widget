package fr.auborddulit.inspectorwidget.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.ui.Kit
import fr.auborddulit.inspectorwidget.ui.KitActivity
import io.github.auborddulit.kit.base.R as KitR

/**
 * « À propos », dans l'ordre du guide de style : icône, nom et signature ; version et nouveautés ;
 * ce que l'appli envoie sur Internet (rien) ; licence, code source, auteur ; bibliothèques ; crédits.
 */
class AboutActivity : KitActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = kit.screen(this, kit.subHeader(getString(KitR.string.kit_a_propos)) { finish() })
        val body = screen.body
        fun open(url: String) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e: ActivityNotFoundException) {
                screen.banner.show(getString(R.string.no_app_to_open))
            }
        }

        // 1. Icône, nom et signature
        body.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, kit.dp(4f), 0, kit.dp(18f))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_ressort)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(kit.dp(60f), kit.dp(60f)))
            addView(TextView(context).apply {
                text = kit.wordmark(30)
                gravity = Gravity.CENTER
                setPadding(0, kit.dp(8f), 0, kit.dp(2f))
            })
            addView(TextView(context).apply {
                setText(R.string.signature)
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.ITALIC)
                setTextColor(kit.secondaire)
                gravity = Gravity.CENTER
            })
        }, Kit.matchWidth())

        // 2. Version et nouveautés
        val versionCard = kit.card(body)
        kit.row(versionCard, getString(KitR.string.kit_version), value = version(this))
        kit.row(versionCard, getString(KitR.string.kit_quoi_de_neuf), getString(R.string.about_whats_new_help)) { open(RELEASES) }

        // 3. Ce que l'appli envoie sur Internet
        kit.section(body, getString(KitR.string.kit_envoi_internet))
        val internet = kit.card(body)
        kit.row(internet, getString(KitR.string.kit_rien_envoye), getString(R.string.about_nothing_sent_detail))

        // 4. Licence, code source, auteur
        val legal = kit.card(body).also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = kit.dp(16f) }
        kit.row(legal, getString(KitR.string.kit_licence), value = getString(R.string.about_license_name)) { open(LICENSE) }
        kit.row(legal, getString(KitR.string.kit_code_source), value = getString(R.string.about_source_host)) { open(SOURCE) }
        kit.row(legal, getString(KitR.string.kit_auteur), value = getString(R.string.about_author_name))

        // 5. Bibliothèques, chacune avec sa licence (à déplier)
        val libraries = resources.getStringArray(R.array.about_libraries)
        val list = TextView(this).apply {
            text = libraries.joinToString("\n")
            textSize = 14f
            setTextColor(kit.secondaire)
            setLineSpacing(0f, 1.4f)
            setPadding(0, 0, 0, kit.dp(12f))
            visibility = View.GONE
        }
        val row = kit.row(legal, getString(KitR.string.kit_bibliotheques), value = libraries.size.toString(), end = R.drawable.ic_deplier)
        val chevron = row.getChildAt(row.childCount - 1)
        row.background = kit.ripple()
        row.contentDescription = getString(R.string.about_libraries_description, libraries.size)
        row.setOnClickListener {
            val open = list.visibility != View.VISIBLE
            list.visibility = if (open) View.VISIBLE else View.GONE
            chevron.rotation = if (open) 180f else 0f
        }
        legal.addView(list, Kit.matchWidth())

        // 6. Crédits
        kit.foot(body, getString(R.string.about_credit), top = 16f)
    }

    companion object {
        private const val SOURCE = "https://github.com/auborddulit/inspector-widget"
        private const val RELEASES = "$SOURCE/releases"
        private const val LICENSE = "$SOURCE/blob/main/LICENSE"

        /** Le numéro de version de l'appli (« 0.3.14 »). */
        fun version(context: Context): String =
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
}
