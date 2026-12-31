package fr.auborddulit.inspectorwidget.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.core.Accent
import fr.auborddulit.inspectorwidget.core.Palette
import fr.auborddulit.inspectorwidget.core.dpi
import fr.auborddulit.inspectorwidget.data.AppPrefs
import fr.auborddulit.inspectorwidget.data.Look
import fr.auborddulit.inspectorwidget.widget.WidgetColors
import io.github.auborddulit.kit.base.R as KitR

/**
 * Base des écrans de l'appli : pose la couleur d'accent choisie dans les réglages
 * et redessine l'écran si elle a changé entre-temps.
 */
abstract class KitActivity : Activity() {
    protected lateinit var kit: Kit
    private var accentKey = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        accentKey = AppPrefs.accent(this)
        accentStyle(accentKey)?.let { theme.applyStyle(it, true) }
        super.onCreate(savedInstanceState)
        kit = Kit(this)
    }

    override fun onResume() {
        super.onResume()
        if (AppPrefs.accent(this) != accentKey) recreate()
    }

    private fun accentStyle(key: String): Int? = when (key) {
        "grenat" -> R.style.Accent_Grenat
        "abricot" -> R.style.Accent_Abricot
        "genet" -> R.style.Accent_Genet
        "sapin" -> R.style.Accent_Sapin
        "torrent" -> R.style.Accent_Torrent
        "gentiane" -> R.style.Accent_Gentiane
        else -> null
    }
}

/**
 * Les éléments du kit graphisme, dessinés avec les vues d'Android (sans Material ni AppCompat) :
 * en-têtes, titres de section, cartes, lignes, interrupteurs, sélecteur à cases, pastilles de couleur,
 * curseurs, bouton principal, encadré, bandeau du bas.
 */
class Kit(val context: Context) {
    /** L'accent de l'appli (réglages ⚙). */
    val accent: Accent = Palette.of(AppPrefs.accent(context))

    fun color(@ColorRes res: Int): Int = context.getColor(res)
    fun dp(v: Float): Int = context.dpi(v)

    val texte get() = color(KitR.color.kit_texte)
    val secondaire get() = color(KitR.color.kit_texte_secondaire)
    val attenue get() = color(KitR.color.kit_texte_attenue)
    val carte get() = color(KitR.color.kit_carte)
    val fond get() = color(KitR.color.kit_fond)
    val separateur get() = color(KitR.color.kit_separateur)
    val accentColor get() = color(accent.color)
    val surAccent get() = color(accent.surAccent)

    val medium: Typeface = Typeface.create(Typeface.DEFAULT, 500, false)

    // ------------------------------------------------------------------ écran

    /** Un écran : l'en-tête, le contenu qui défile, et le bandeau du bas (caché). */
    class Screen(val root: FrameLayout, val body: LinearLayout, val banner: Banner)

    fun screen(activity: Activity, header: View): Screen {
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), 0, dp(16f), dp(32f))
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(header, matchWidth())
            addView(
                ScrollView(context).apply {
                    id = R.id.kit_scroll
                    isFillViewport = true
                    addView(body)
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f),
            )
        }
        val root = FrameLayout(context).apply {
            fitsSystemWindows = true
            setBackgroundColor(fond)
            addView(column)
        }
        val banner = Banner(this, root)
        activity.setContentView(root)
        return Screen(root, body, banner)
    }

    /** En-tête de l'écran d'accueil : icône au trait, nom de l'appli en Outfit, roue ⚙ des réglages. */
    fun homeHeader(onSettings: () -> Unit): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(72f)
        setPadding(dp(20f), 0, dp(14f), 0)
        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_ressort)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(40f), dp(40f)))
        addView(TextView(context).apply {
            text = wordmark(25)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10f) })
        addView(roundButton(R.drawable.ic_reglages, context.getString(KitR.string.kit_reglages), onSettings))
    }

    /** « Inspector **Widget** » : la première partie fine et grise, le mot fort en gras et couleur d'accent. */
    fun wordmark(sizeSp: Int): CharSequence {
        val name = context.getString(R.string.app_name)
        val strong = context.getString(R.string.app_name_strong)
        val cut = name.lastIndexOf(strong).takeIf { it >= 0 } ?: name.length
        val light = context.resources.getFont(KitR.font.kit_outfit_light)
        val bold = context.resources.getFont(KitR.font.kit_outfit_bold)
        return SpannableStringBuilder(name).apply {
            val all = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            setSpan(AbsoluteSizeSpan(sizeSp, true), 0, length, all)
            setSpan(TypefaceSpan(light), 0, cut, all)
            setSpan(ForegroundColorSpan(secondaire), 0, cut, all)
            if (cut < length) {
                setSpan(TypefaceSpan(bold), cut, length, all)
                setSpan(ForegroundColorSpan(accentColor), cut, length, all)
            }
        }
    }

    /** En-tête d'un écran secondaire : flèche de retour et titre. */
    fun subHeader(title: String, onBack: () -> Unit): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64f)
        setPadding(dp(8f), 0, dp(16f), 0)
        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_retour)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(KitR.string.kit_retour)
            background = borderlessRipple()
            setOnClickListener { onBack() }
        }, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        addView(TextView(context).apply {
            text = title
            textSize = 21f
            typeface = medium
            setTextColor(texte)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            accessibilityHeading()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8f) })
    }

    private fun roundButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) = ImageView(context).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.CENTER
        contentDescription = description
        background = InsetDrawable(
            RippleDrawable(ColorStateList.valueOf(withAlphaOf(texte, 0x33)), oval(carte), null),
            dp(2f),
        )
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
    }

    // ------------------------------------------------------------------ sections et cartes

    /** Titre de section : petit, gris, au-dessus d'une carte. */
    fun section(parent: LinearLayout, text: String, top: Float = 18f) {
        parent.addView(TextView(context).apply {
            this.text = text
            textSize = 13f
            typeface = medium
            setTextColor(secondaire)
            accessibilityHeading()
        }, matchWidth().apply { setMargins(dp(10f), dp(top), dp(10f), dp(8f)) })
    }

    /** Carte du kit : coins de 16 dp, sans bordure, sur la couleur des cartes. [padded] : marge intérieure tout autour. */
    fun card(parent: LinearLayout, padded: Boolean = false, bottom: Float = 0f): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(carte, 16f)
            if (padded) setPadding(dp(16f), dp(14f), dp(16f), dp(14f)) else setPadding(dp(16f), dp(4f), dp(16f), dp(4f))
        }
        parent.addView(card, matchWidth().apply { bottomMargin = dp(bottom) })
        return card
    }

    /** Ajoute une ligne à une carte, avec un trait fin entre deux lignes. */
    fun addRow(card: LinearLayout, row: View) {
        val last = if (card.childCount > 0) card.getChildAt(card.childCount - 1) else null
        if (last?.tag == ROW) {
            card.addView(View(context).apply { setBackgroundColor(separateur) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)))
        }
        row.tag = ROW
        card.addView(row, matchWidth())
    }

    /** Ligne : titre, sous-titre gris, valeur à droite, chevron si elle ouvre quelque chose. */
    fun row(
        card: LinearLayout,
        title: CharSequence,
        subtitle: CharSequence? = null,
        value: CharSequence? = null,
        @DrawableRes end: Int? = null,
        titleColor: Int? = null,
        onClick: (() -> Unit)? = null,
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(54f)
            setPadding(0, dp(8f), 0, dp(8f))
        }
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(context).apply {
            text = title
            textSize = 16f
            setTextColor(titleColor ?: texte)
        })
        if (subtitle != null) texts.addView(helpText(subtitle, top = 2f))
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (value != null) {
            row.addView(TextView(context).apply {
                text = value
                textSize = 14f
                setTextColor(secondaire)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(12f)
            })
        }
        val icon = end ?: if (onClick != null) R.drawable.ic_chevron else null
        if (icon != null) {
            row.addView(ImageView(context).apply {
                setImageResource(icon)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8f)
            })
        }
        if (onClick != null) {
            row.background = ripple()
            row.setOnClickListener { onClick() }
        }
        addRow(card, row)
        return row
    }

    /** Interrupteur pour un oui ou non, avec son titre (et une phrase grise dessous). */
    @Suppress("UseSwitchCompatOrMaterialCode")
    fun switchRow(card: LinearLayout, title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit): Switch {
        val s = Switch(context).apply {
            text = twoLines(title, subtitle)
            textSize = 16f
            setTextColor(texte)
            minimumHeight = dp(54f)
            setPadding(0, dp(8f), 0, dp(8f))
            switchPadding = dp(12f)
            trackDrawable = switchTrack()
            thumbDrawable = switchThumb()
            // Nos dessins ont déjà leurs couleurs : pas de teinte du thème du téléphone par-dessus.
            trackTintList = null
            thumbTintList = null
            switchMinWidth = dp(52f)
            isChecked = checked
            setOnCheckedChangeListener { _, on -> onChange(on) }
        }
        addRow(card, s)
        return s
    }

    /**
     * Case à cocher (agenda ou liste de tâches) : titre, pastille de couleur [dot],
     * compte en gris dessous. [extra] : une vue à droite (le symbole de l'agenda).
     */
    fun checkRow(
        card: LinearLayout,
        title: String,
        subtitle: String?,
        dot: Int?,
        checked: Boolean,
        extra: View? = null,
        onChange: (Boolean) -> Unit,
    ) {
        val box = CheckBox(context).apply {
            text = twoLines(title, subtitle)
            textSize = 15f
            setTextColor(texte)
            buttonDrawable = checkBox()
            buttonTintList = null
            setPaddingRelative(dp(12f), dp(6f), 0, dp(6f))
            minimumHeight = dp(50f)
            if (dot != null) {
                setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, oval(dot).apply { setSize(dp(12f), dp(12f)) }, null)
                compoundDrawablePadding = dp(8f)
            }
            isChecked = checked
            setOnCheckedChangeListener { _, on -> onChange(on) }
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (extra != null) addView(extra, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        }
        card.addView(row, matchWidth())
    }

    /** Petit titre gris dans une carte (« Tâches · Tasks.org »). */
    fun subheading(card: LinearLayout, text: String) {
        card.addView(TextView(context).apply {
            this.text = text
            textSize = 13f
            setTextColor(secondaire)
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(40f)
            setPadding(0, dp(8f), 0, 0)
            accessibilityHeading()
        }, matchWidth())
    }

    /** Titre d'un réglage dans une carte (« Thème », « Fond »). */
    fun label(parent: LinearLayout, text: String, top: Float = 6f) {
        parent.addView(TextView(context).apply {
            this.text = text
            textSize = 16f
            typeface = medium
            setTextColor(texte)
        }, matchWidth().apply { setMargins(0, dp(top), 0, dp(8f)) })
    }

    /** Phrase d'explication en gris sous un réglage. */
    fun help(parent: LinearLayout, text: CharSequence, top: Float = 8f): TextView {
        val t = helpText(text, top)
        parent.addView(t, matchWidth().apply { setMargins(dp(2f), 0, dp(2f), dp(4f)) })
        return t
    }

    private fun helpText(text: CharSequence, top: Float) = TextView(context).apply {
        this.text = text
        textSize = 13f
        setTextColor(secondaire)
        setLineSpacing(0f, 1.15f)
        setPadding(0, dp(top), 0, 0)
    }

    /** Pied de page, centré, en petit (« Inspector Widget 0.3.14 · GPL-3.0 »). */
    fun foot(parent: LinearLayout, text: CharSequence, top: Float = 22f) {
        parent.addView(TextView(context).apply {
            this.text = text
            textSize = 13f
            setTextColor(secondaire)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
        }, matchWidth().apply { topMargin = dp(top) })
    }

    // ------------------------------------------------------------------ commandes

    /** Sélecteur à cases, pour 2 ou 3 choix. [options] : (valeur, libellé). */
    fun segmented(
        parent: LinearLayout,
        options: List<Pair<String, String>>,
        selected: String,
        small: Boolean = false,
        description: String? = null,
        onSelect: (String) -> Unit,
    ): RadioGroup {
        val group = RadioGroup(context).apply {
            orientation = RadioGroup.HORIZONTAL
            background = rounded(fond, 12f).apply { setStroke(dp(1f), separateur) }
            setPadding(dp(3f), dp(3f), dp(3f), dp(3f))
            contentDescription = description
        }
        val textColors = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(surAccent, secondaire),
        )
        var current = selected
        options.forEachIndexed { i, (value, label) ->
            val b = RadioButton(context).apply {
                id = View.generateViewId()
                text = label
                buttonDrawable = null
                backgroundTintList = null
                gravity = Gravity.CENTER
                textSize = if (small) 13f else 14f
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(textColors)
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_checked), rounded(accentColor, 9f))
                    addState(intArrayOf(), rounded(0, 9f))
                }
                setPadding(dp(4f), 0, dp(4f), 0)
                isChecked = value == selected
                setOnCheckedChangeListener { v, on ->
                    (v as TextView).typeface = if (on) medium else Typeface.DEFAULT
                    if (on && value != current) {
                        current = value
                        onSelect(value)
                    }
                }
                typeface = if (value == selected) medium else Typeface.DEFAULT
            }
            group.addView(b, RadioGroup.LayoutParams(0, dp(42f), 1f).apply { if (i > 0) marginStart = 0 })
        }
        parent.addView(group, matchWidth())
        return group
    }

    /**
     * Pastilles de couleur : « Système » (icône palette), les 6 accents du kit, puis « Perso »
     * (crayon, ouvre le choix libre) si [onPerso] n'est pas nul.
     */
    fun swatches(
        parent: LinearLayout,
        selected: String,
        custom: Int?,
        onSelect: (String) -> Unit,
        onPerso: (() -> Unit)? = null,
    ) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun add(key: String, name: String, fill: Int?, @DrawableRes icon: Int?, onClick: () -> Unit) {
            row.addView(Swatch(this, fill, icon, dashed = key == Look.COULEUR_PERSO, selected = key == selected).apply {
                contentDescription = name
                setOnClickListener { onClick() }
            }, LinearLayout.LayoutParams(0, dp(48f), 1f))
        }
        add(Look.COULEUR_SYSTEME, context.getString(KitR.string.kit_accent_systeme), null, R.drawable.ic_palette) {
            onSelect(Look.COULEUR_SYSTEME)
        }
        for (a in Palette.ACCENTS) add(a.key, context.getString(a.name), color(a.color), null) { onSelect(a.key) }
        if (onPerso != null) {
            add(Look.COULEUR_PERSO, context.getString(KitR.string.kit_accent_perso), custom.takeIf { selected == Look.COULEUR_PERSO }, R.drawable.ic_crayon) {
                onPerso()
            }
        }
        parent.addView(row, matchWidth())
    }

    /** Curseur : titre et valeur au-dessus, couleur d'accent. */
    fun slider(
        parent: LinearLayout,
        title: String,
        min: Int,
        max: Int,
        value: Int,
        format: (Int) -> String,
        onChange: (Int) -> Unit,
    ) {
        val valueText = TextView(context).apply {
            text = format(value)
            textSize = 15f
            setTextColor(secondaire)
        }
        parent.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12f), 0, 0)
            addView(TextView(context).apply {
                text = title
                textSize = 15f
                setTextColor(texte)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(valueText)
        }, matchWidth())
        parent.addView(SeekBar(context).apply {
            this.min = min
            this.max = max
            progress = value.coerceIn(min, max)
            contentDescription = title
            val a = ColorStateList.valueOf(accentColor)
            progressTintList = a
            thumbTintList = a
            progressBackgroundTintList = ColorStateList.valueOf(separateur)
            setPadding(dp(10f), dp(14f), dp(10f), dp(14f))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    valueText.text = format(progress)
                    if (fromUser) onChange(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }, matchWidth().apply { setMargins(-dp(10f), 0, -dp(10f), 0) })
    }

    /** Bouton principal : pleine largeur, 56 dp, couleur d'accent. Un seul par écran. */
    fun primaryButton(parent: LinearLayout, text: String, onClick: () -> Unit): TextView {
        val b = TextView(context).apply {
            this.text = text
            textSize = 16f
            typeface = medium
            gravity = Gravity.CENTER
            setTextColor(surAccent)
            background = RippleDrawable(ColorStateList.valueOf(withAlphaOf(surAccent, 0x40)), rounded(accentColor, 16f), null)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.Button::class.java.name
                }
            }
        }
        parent.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56f)).apply { topMargin = dp(16f) })
        return b
    }

    /** Encadré en teinte douce, avec une icône « i » (état vide). */
    fun notice(parent: LinearLayout, title: String, body: String) {
        val softText = color(accent.texteDoux)
        parent.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(color(accent.doux), 16f)
            setPadding(dp(16f), dp(16f), dp(16f), dp(16f))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_info)
                imageTintList = ColorStateList.valueOf(softText)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dp(22f), dp(22f)))
            addView(TextView(context).apply {
                text = SpannableStringBuilder(title).apply {
                    setSpan(TypefaceSpan(medium), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    append("\n").append(body)
                }
                textSize = 15f
                setTextColor(softText)
                setLineSpacing(0f, 1.2f)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12f) })
        }, matchWidth())
    }

    // ------------------------------------------------------------------ dessins

    fun rounded(color: Int, radiusDp: Float) = GradientDrawable().apply {
        cornerRadius = dp(radiusDp).toFloat()
        setColor(color)
    }

    fun oval(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    fun ripple(): Drawable? {
        val a = context.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
        return a.getDrawable(0).also { a.recycle() }
    }

    fun borderlessRipple(): Drawable? {
        val a = context.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackgroundBorderless))
        return a.getDrawable(0).also { a.recycle() }
    }

    /** Titre, et dessous une phrase grise plus petite (texte d'un interrupteur ou d'une case). */
    fun twoLines(title: String, subtitle: String?): CharSequence {
        if (subtitle.isNullOrEmpty()) return title
        return SpannableStringBuilder(title).apply {
            append("\n")
            val start = length
            append(subtitle)
            setSpan(AbsoluteSizeSpan(13, true), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(secondaire), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /*
     * L'interrupteur d'Android calcule sa largeur à partir du bouton, pas du rail :
     * largeur = 2 × largeur du bouton + marges intérieures du rail. Avec un bouton de 20 dp
     * et des marges de 6 dp, le rail fait bien 52 dp, et le centre du bouton tombe à 16 dp
     * de chaque bout (comme le rond de 32 dp de haut du rail).
     */

    /** Rail de l'interrupteur : 52 × 32 dp, plein d'accent quand il est activé, contour gris sinon. */
    private fun switchTrack() = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_checked), pill(accentColor, null))
        addState(intArrayOf(), pill(0, attenue))
    }

    private fun pill(fill: Int, stroke: Int?) = GradientDrawable().apply {
        cornerRadius = dp(16f).toFloat()
        setColor(fill)
        if (stroke != null) setStroke(dp(2f), stroke)
        setSize(dp(52f), dp(32f))
        setPadding(dp(6f), 0, dp(6f), 0)
    }

    /** Bouton de l'interrupteur : rond de 24 dp (activé, couleur du texte sur l'accent) ou de 16 dp (gris). */
    private fun switchThumb(): Drawable = ThumbDot(
        onColor = surAccent,
        offColor = attenue,
        onRadius = dp(12f).toFloat(),
        offRadius = dp(8f).toFloat(),
        width = dp(20f),
        height = dp(32f),
    )

    /**
     * Case à cocher du kit : carré arrondi de 20 dp plein d'accent avec une coche (couleur du texte
     * sur l'accent), ou contour gris. Dessinée à la main : Android ne peut pas en changer les couleurs.
     */
    private fun checkBox(): Drawable = KitCheck(
        fill = accentColor,
        tick = surAccent,
        outline = attenue,
        size = dp(20f),
        radius = dp(5f).toFloat(),
        stroke = dp(2f).toFloat(),
    )

    private fun View.accessibilityHeading() {
        isAccessibilityHeading = true
    }

    companion object {
        private const val ROW = "kit_row"

        fun matchWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        fun withAlphaOf(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
    }
}

/**
 * Une pastille de couleur (32 dp, zone à toucher de 48 dp) : pleine ([fill]), ou avec une
 * icône sur un contour (Système, Perso) ; entourée quand elle est choisie.
 */
private class Swatch(
    private val kit: Kit,
    private val fill: Int?,
    @DrawableRes icon: Int?,
    private val dashed: Boolean,
    selected: Boolean,
) : View(kit.context) {
    private val iconDrawable = icon?.let { kit.context.getDrawable(it)?.mutate() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isSelected = selected
        isClickable = true
        isFocusable = true
        background = kit.borderlessRipple()
        // Sur une couleur perso : crayon noir ou blanc, selon ce qui se voit le mieux.
        if (fill != null && iconDrawable != null) iconDrawable.setTint(if (Look.isLight(fill)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = android.widget.RadioButton::class.java.name
        info.isCheckable = true
        info.isChecked = isSelected
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        // 32 dp de diamètre, moins sur un écran étroit, pour que l'anneau du choix tienne dans la case.
        val r = minOf(kit.dp(16f).toFloat(), minOf(width, height) / 2f - kit.dp(6f))
        if (fill != null) {
            paint.style = Paint.Style.FILL
            paint.color = fill
            paint.pathEffect = null
            canvas.drawCircle(cx, cy, r, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = kit.dp(1.5f).toFloat()
            paint.color = kit.attenue
            // Perso (crayon) : contour en pointillés ; Système (palette) : contour plein.
            paint.pathEffect = if (dashed) {
                DashPathEffect(floatArrayOf(kit.dp(3f).toFloat(), kit.dp(2.5f).toFloat()), 0f)
            } else {
                null
            }
            canvas.drawCircle(cx, cy, r - paint.strokeWidth / 2, paint)
        }
        iconDrawable?.let {
            val w = it.intrinsicWidth
            val h = it.intrinsicHeight
            it.setBounds((cx - w / 2f).toInt(), (cy - h / 2f).toInt(), (cx + w / 2f).toInt(), (cy + h / 2f).toInt())
            it.draw(canvas)
        }
        if (isSelected) {
            paint.style = Paint.Style.STROKE
            paint.pathEffect = null
            paint.strokeWidth = kit.dp(2f).toFloat()
            paint.color = kit.texte
            canvas.drawCircle(cx, cy, r + kit.dp(5f) - paint.strokeWidth / 2, paint)
        }
    }
}

/**
 * Bandeau en bas de l'écran : dit ce qui s'est passé, avec au besoin une action (« Annuler »).
 * Il reste jusqu'à ce qu'on le touche, ou jusqu'au message suivant.
 */
class Banner(private val kit: Kit, root: FrameLayout) {
    private val text = TextView(kit.context).apply {
        textSize = 14f
        setTextColor(kit.fond)
        setLineSpacing(0f, 1.15f)
    }
    private val action = TextView(kit.context).apply {
        textSize = 14f
        typeface = kit.medium
        setPadding(kit.dp(12f), kit.dp(10f), kit.dp(4f), kit.dp(10f))
        visibility = View.GONE
    }
    private val view = LinearLayout(kit.context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = kit.rounded(kit.texte, 12f)
        setPadding(kit.dp(16f), kit.dp(10f), kit.dp(12f), kit.dp(10f))
        elevation = kit.dp(4f).toFloat()
        visibility = View.GONE
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(action)
        setOnClickListener {
            hide()
            onDismiss?.invoke()
        }
    }
    private var onDismiss: (() -> Unit)? = null

    init {
        root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins(kit.dp(12f), 0, kit.dp(12f), kit.dp(12f))
        })
    }

    /** [onDismiss] : le bandeau a été touché pour le fermer, sans choisir l'action. */
    fun show(message: String, actionLabel: String? = null, onDismiss: (() -> Unit)? = null, onAction: (() -> Unit)? = null) {
        text.text = message
        this.onDismiss = onDismiss
        if (actionLabel != null && onAction != null) {
            action.text = actionLabel
            // L'accent en version inversée, lisible sur le bandeau (couleur du texte du kit).
            val night = kit.context.resources.configuration.isNightModeActive
            action.setTextColor(WidgetColors.forcedMode(kit.context, !night).getColor(kit.accent.color))
            action.visibility = View.VISIBLE
            action.setOnClickListener {
                hide()
                onAction()
            }
        } else {
            action.visibility = View.GONE
        }
        view.visibility = View.VISIBLE
    }

    fun hide() {
        view.visibility = View.GONE
    }
}

/**
 * Le bouton rond de l'interrupteur, centré dans sa case : plus grand quand l'interrupteur est
 * activé. Sans marges intérieures, pour que l'interrupteur garde la bonne largeur.
 */
private class ThumbDot(
    private val onColor: Int,
    private val offColor: Int,
    private val onRadius: Float,
    private val offRadius: Float,
    private val width: Int,
    private val height: Int,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var checked = false

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.color = if (checked) onColor else offColor
        canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), if (checked) onRadius else offRadius, paint)
    }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        val now = state.contains(android.R.attr.state_checked)
        if (now == checked) return false
        checked = now
        invalidateSelf()
        return true
    }

    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

/** La case à cocher du kit (voir [Kit.checkBox]). Elle ne prend aucune teinte du thème du téléphone. */
private class KitCheck(
    private val fill: Int,
    private val tick: Int,
    private val outline: Int,
    private val size: Int,
    private val radius: Float,
    private val stroke: Float,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = android.graphics.Path()
    private val box = android.graphics.RectF()
    private var checked = false

    override fun draw(canvas: Canvas) {
        val b = bounds
        // La case est centrée verticalement, contre le bord de début.
        val top = b.top + (b.height() - size) / 2f
        box.set(b.left.toFloat(), top, b.left + size.toFloat(), top + size)
        if (checked) {
            paint.style = Paint.Style.FILL
            paint.color = fill
            canvas.drawRoundRect(box, radius, radius, paint)
            // Coche dessinée sur une grille de 24, comme l'icône du kit (M5 12.5 l4.5 4.5 L19 7.5).
            val u = size / 24f
            val x = box.left
            val y = box.top
            path.reset()
            path.moveTo(x + 6f * u, y + 12.3f * u)
            path.lineTo(x + 10f * u, y + 16.3f * u)
            path.lineTo(x + 18f * u, y + 8f * u)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.4f * u
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = tick
            canvas.drawPath(path, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.color = outline
            box.inset(stroke / 2, stroke / 2)
            canvas.drawRoundRect(box, radius, radius, paint)
        }
    }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        val now = state.contains(android.R.attr.state_checked)
        if (now == checked) return false
        checked = now
        invalidateSelf()
        return true
    }

    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
