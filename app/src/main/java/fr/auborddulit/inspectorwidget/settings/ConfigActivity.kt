package fr.auborddulit.inspectorwidget.settings

import android.Manifest
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.agenda.Sources
import fr.auborddulit.inspectorwidget.core.inLanguage
import fr.auborddulit.inspectorwidget.core.localeOf
import fr.auborddulit.inspectorwidget.core.withAlpha
import fr.auborddulit.inspectorwidget.data.ConfigStore
import fr.auborddulit.inspectorwidget.data.Look
import fr.auborddulit.inspectorwidget.data.SettingsBackup
import fr.auborddulit.inspectorwidget.data.WidgetConfig
import fr.auborddulit.inspectorwidget.format.CharSymbols
import fr.auborddulit.inspectorwidget.format.DatePattern
import fr.auborddulit.inspectorwidget.sources.AgendulaSource
import fr.auborddulit.inspectorwidget.sources.TaskNorrisSource
import fr.auborddulit.inspectorwidget.sources.CalendarSource
import fr.auborddulit.inspectorwidget.sources.TasksOrgSource
import fr.auborddulit.inspectorwidget.ui.Kit
import fr.auborddulit.inspectorwidget.ui.KitActivity
import fr.auborddulit.inspectorwidget.widget.Renderer
import fr.auborddulit.inspectorwidget.widget.Scheduler
import fr.auborddulit.inspectorwidget.widget.Updater
import fr.auborddulit.inspectorwidget.widget.WidgetColors
import fr.auborddulit.inspectorwidget.widget.relativeWords
import io.github.auborddulit.kit.base.R as KitR
import java.time.LocalDate
import java.util.concurrent.Executors
import org.json.JSONObject

/**
 * Réglages d'un widget : à l'ajout, puis à nouveau (depuis l'accueil, le crayon du launcher,
 * ou en touchant le widget vide). En haut, un aperçu qui change en direct ; chaque réglage est
 * enregistré et appliqué tout de suite. En bas, un seul bouton : « Ajouter le widget » pour un
 * nouveau widget (revenir en arrière annule l'ajout), « Enregistrer » pour un widget déjà posé
 * (il ferme l'écran).
 */
class ConfigActivity : KitActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var isNew = false
    private lateinit var config: WidgetConfig
    private lateinit var screen: Kit.Screen
    private lateinit var previewBox: LinearLayout
    private lateinit var previewFrame: FrameLayout

    private val handler = Handler(Looper.getMainLooper())
    private val reader = Executors.newSingleThreadExecutor()
    private var generation = 0

    /** Import en attente d'une autorisation : le fichier, et le rang du widget à y reprendre. */
    private var waitingImport: Pair<String, Int>? = null

    /** Le widget et l'aperçu sont redessinés un instant après le dernier changement (curseurs). */
    private val redraw = Runnable {
        Updater.update(this, intArrayOf(widgetId))
        refreshPreview()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        waitingImport = savedInstanceState?.getString(STATE_IMPORT_TEXT)?.let { it to savedInstanceState.getInt(STATE_IMPORT_INDEX) }
        val stored = ConfigStore.load(this, widgetId)
        isNew = savedInstanceState?.getBoolean(STATE_NEW) ?: (stored == null)
        config = savedInstanceState?.getString(STATE_CONFIG)?.let { WidgetConfig.fromJson(JSONObject(it)) }
            ?: stored
            ?: WidgetConfig(calendars = visibleCalendars())
        // Nouveau widget : revenir en arrière annule l'ajout. Widget déjà posé : tout est déjà enregistré.
        setResult(if (isNew) RESULT_CANCELED else RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        ConfigStore.save(this, widgetId, config)
        build()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::config.isInitialized) outState.putString(STATE_CONFIG, config.toJson().toString())
        outState.putBoolean(STATE_NEW, isNew)
        waitingImport?.let { (text, index) ->
            outState.putString(STATE_IMPORT_TEXT, text)
            outState.putInt(STATE_IMPORT_INDEX, index)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(redraw)
        reader.shutdownNow()
        super.onDestroy()
    }

    private fun visibleCalendars(): Set<Long> = CalendarSource.calendars(this).filter { it.visible }.map { it.id }.toSet()

    /** Un réglage a changé : il est enregistré tout de suite, le widget et l'aperçu suivent. */
    private fun set(new: WidgetConfig, rebuild: Boolean = false) {
        config = new
        ConfigStore.save(this, widgetId, config)
        if (rebuild) {
            build()
        } else {
            handler.removeCallbacks(redraw)
            handler.postDelayed(redraw, 250)
        }
    }

    // ------------------------------------------------------------------ écran

    /** Dessine tout l'écran (après une autorisation, un import, un choix qui montre d'autres réglages), en gardant la position. */
    private fun build() {
        val y = if (::screen.isInitialized) screen.root.findViewById<ScrollView>(R.id.kit_scroll)?.scrollY ?: 0 else 0
        screen = kit.screen(this, kit.subHeader(getString(R.string.widget_n, widgetNumber())) { finish() })
        val body = screen.body
        previewSection(body)
        importSection(body)
        sourcesSection(body)
        periodSection(body)
        headersSection(body)
        entriesSection(body)
        appearanceSection(body)

        kit.primaryButton(body, getString(if (isNew) KitR.string.kit_ajouter_widget else R.string.action_save)) { done() }
        kit.foot(body, getString(R.string.config_applied_now), top = 8f)

        screen.root.findViewById<ScrollView>(R.id.kit_scroll)?.let { sv -> sv.post { sv.scrollTo(0, y) } }
        Updater.update(this, intArrayOf(widgetId))
        refreshPreview()
    }

    private fun widgetNumber(): Int {
        val ids = Updater.allIds(this)
        val i = ids.indexOf(widgetId)
        return if (i >= 0) i + 1 else ids.size + 1
    }

    // ------------------------------------------------------------------ aperçu

    private fun previewSection(body: LinearLayout) {
        previewBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(kit.dp(14f), kit.dp(10f), kit.dp(14f), kit.dp(12f))
            minimumHeight = kit.dp(120f)
        }
        previewFrame = FrameLayout(this).apply {
            setPadding(kit.dp(18f), kit.dp(18f), kit.dp(18f), kit.dp(18f))
            addView(previewBox)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        body.addView(previewFrame, Kit.matchWidth())
        body.addView(TextView(this).apply {
            text = getString(R.string.preview_caption, getString(KitR.string.kit_apercu))
            textSize = 13f
            setTextColor(kit.secondaire)
            gravity = Gravity.CENTER
            setPadding(0, kit.dp(8f), 0, 0)
        }, Kit.matchWidth())
    }

    /**
     * L'aperçu montre les premières lignes du widget, avec les vrais agendas, sur un faux fond d'écran :
     * sombre pour un texte clair, clair pour un texte sombre ; sous un fond opaque ou semi-transparent,
     * celui qui va avec le mode de l'écran.
     */
    private fun refreshPreview() {
        if (!::previewBox.isInitialized) return
        val c = config
        val darkWallpaper = if (c.background == Look.FOND_TRANSPARENT) {
            c.textTone == Look.TEXTE_CLAIR
        } else {
            resources.configuration.isNightModeActive
        }
        previewFrame.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (darkWallpaper) {
                intArrayOf(getColor(R.color.apercu_sombre_1), getColor(R.color.apercu_sombre_2), getColor(R.color.apercu_sombre_3))
            } else {
                intArrayOf(getColor(R.color.apercu_clair_1), getColor(R.color.apercu_clair_2), getColor(R.color.apercu_clair_3))
            },
        ).apply { cornerRadius = kit.dp(24f).toFloat() }
        val colors = WidgetColors(this, c)
        if (colors.background != 0) previewBox.setBackgroundResource(colors.background) else previewBox.background = null

        val asked = ++generation
        val app = this
        reader.execute {
            val content = try {
                Renderer.content(app, c, colors, limit = PREVIEW_ROWS)
            } catch (e: Exception) {
                Renderer.Content.Message(getString(R.string.empty_nothing))
            }
            runOnUiThread {
                if (asked != generation || isDestroyed) return@runOnUiThread
                previewBox.removeAllViews()
                when (content) {
                    is Renderer.Content.Message -> previewBox.addView(TextView(app).apply {
                        text = content.text
                        textSize = 14f
                        gravity = Gravity.CENTER
                        val t = colors.text
                        setTextColor(if (t is fr.auborddulit.inspectorwidget.widget.Tint.Fixed) t.day else kit.texte)
                        setPadding(0, kit.dp(32f), 0, kit.dp(32f))
                    }, Kit.matchWidth())
                    is Renderer.Content.Rows -> for (rv in content.rows) {
                        try {
                            previewBox.addView(rv.apply(app, previewBox), Kit.matchWidth())
                        } catch (e: Exception) {
                            // Une ligne qui ne s'affiche pas dans l'aperçu ne doit pas fermer l'écran.
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ import

    /** Tout en haut : c'est la première chose à faire quand on repose un widget. */
    @Suppress("DEPRECATION")
    private fun importSection(body: LinearLayout) {
        val card = kit.card(body)
        (card.layoutParams as LinearLayout.LayoutParams).topMargin = kit.dp(14f)
        kit.row(card, getString(R.string.import_settings), getString(R.string.import_widget_help)) {
            startActivityForResult(SettingsTransfer.openIntent(), REQ_IMPORT)
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || uri == null) return
        // Lecture hors de l'écran : un fichier sur Nextcloud ou dans un cloud peut mettre du temps à arriver.
        val app = applicationContext
        Thread {
            val opened = SettingsTransfer.open(app, uri)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (opened.text == null) screen.banner.show(getString(opened.error)) else chooseImport(opened.text)
            }
        }.start()
    }

    /** Un fichier avec plusieurs widgets : lequel reprendre ici ? */
    private fun chooseImport(text: String) {
        val widgets = SettingsBackup.parse(text).widgets
        when (widgets.size) {
            0 -> screen.banner.show(getString(R.string.import_file_no_widget))
            1 -> startImport(widgets.single(), text, 0)
            else -> AlertDialog.Builder(this)
                .setTitle(R.string.import_which)
                .setItems(
                    widgets.mapIndexed { i, w -> kit.twoLines(getString(R.string.configuration_n, i + 1), widgetSummary(w)) }.toTypedArray(),
                ) { _, i -> startImport(widgets[i], text, i) }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        }
    }

    /** Demande d'abord les accès qui manquent, sinon les agendas ne seraient pas retrouvés. */
    private fun startImport(widget: SettingsBackup.SavedWidget, text: String, index: Int) {
        val permissions = SettingsTransfer.permissionsNeeded(this, listOf(widget))
        if (permissions.isEmpty()) {
            applyImport(widget)
        } else {
            waitingImport = text to index
            requestPermissions(permissions, REQ_IMPORT_ACCESS)
        }
    }

    private fun applyImport(widget: SettingsBackup.SavedWidget) {
        val before = config
        val resolved = SettingsTransfer.resolve(this, widget)
        set(resolved.config, rebuild = true)
        val message = if (resolved.missing.isEmpty()) {
            getString(R.string.import_done)
        } else {
            getString(R.string.import_done_missing, resolved.missing.joinToString(", "))
        }
        // L'import se défait : « Annuler » remet les réglages d'avant.
        screen.banner.show(message, getString(KitR.string.kit_annuler)) { set(before, rebuild = true) }
    }

    // ------------------------------------------------------------------ sources

    private fun sourcesSection(body: LinearLayout) {
        kit.section(body, getString(R.string.section_sources))
        val card = kit.card(body)
        val symbols = config.colorMark == WidgetConfig.MARK_SYMBOL

        if (!CalendarSource.hasPermission(this)) {
            kit.help(card, getString(R.string.calendar_permission_needed))
            kit.row(card, getString(R.string.allow_calendar), titleColor = kit.accentColor) {
                requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQ_CALENDAR)
            }
        } else {
            val calendars = CalendarSource.calendars(this)
            if (calendars.isEmpty()) kit.help(card, getString(R.string.no_calendars))
            for (cal in calendars) {
                source(card, Sources.calendar(cal.id), symbols, cal.title, cal.account, cal.color, cal.id in config.calendars) { on ->
                    set(config.copy(calendars = if (on) config.calendars + cal.id else config.calendars - cal.id))
                }
            }
        }

        kit.subheading(card, getString(R.string.tasks))
        when {
            !TasksOrgSource.isInstalled(this) -> kit.help(card, getString(R.string.tasks_not_installed), top = 0f)
            !TasksOrgSource.hasPermission(this) -> kit.row(card, getString(R.string.allow_tasks), titleColor = kit.accentColor) {
                requestPermissions(arrayOf(TasksOrgSource.PERMISSION), REQ_TASKS)
            }
            else -> {
                val lists = TasksOrgSource.lists(this)
                if (lists.isEmpty()) kit.help(card, getString(R.string.no_task_lists), top = 0f)
                for (l in lists) {
                    source(card, Sources.taskList(l.id), symbols, l.title, l.account, l.color, l.id in config.taskLists) { on ->
                        set(config.copy(taskLists = if (on) config.taskLists + l.id else config.taskLists - l.id))
                    }
                }
            }
        }

        kit.subheading(card, getString(R.string.agendula))
        when {
            !AgendulaSource.isInstalled(this) -> kit.help(card, getString(R.string.agendula_not_installed), top = 0f)
            !AgendulaSource.hasPermission(this) -> kit.row(card, getString(R.string.allow_agendula), titleColor = kit.accentColor) {
                AgendulaSource.permissionToRequest(this)?.let { requestPermissions(arrayOf(it), REQ_AGENDULA) }
            }
            else -> {
                val lists = AgendulaSource.lists(this)
                if (lists.isEmpty()) kit.help(card, getString(R.string.no_agendula_lists), top = 0f)
                for (l in lists) {
                    source(card, Sources.agendulaList(l.id), symbols, l.title, l.account, l.color, l.id in config.agendulaLists) { on ->
                        set(config.copy(agendulaLists = if (on) config.agendulaLists + l.id else config.agendulaLists - l.id))
                    }
                }
            }
        }

        kit.subheading(card, getString(R.string.task_norris))
        when {
            !TaskNorrisSource.isInstalled(this) -> kit.help(card, getString(R.string.task_norris_not_installed), top = 0f)
            !TaskNorrisSource.sharesLists(this) -> kit.help(card, getString(R.string.task_norris_too_old), top = 0f)
            !TaskNorrisSource.hasPermission(this) -> kit.row(card, getString(R.string.allow_task_norris), titleColor = kit.accentColor) {
                TaskNorrisSource.permissionToRequest(this)?.let { requestPermissions(arrayOf(it), REQ_TASK_NORRIS) }
            }
            else -> {
                val lists = TaskNorrisSource.lists(this)
                if (lists.isEmpty()) kit.help(card, getString(R.string.no_task_norris_lists), top = 0f)
                for (l in lists) {
                    source(card, Sources.taskNorrisList(l.id), symbols, l.title, l.account, l.color, l.id in config.taskNorrisLists) { on ->
                        set(config.copy(taskNorrisLists = if (on) config.taskNorrisLists + l.id else config.taskNorrisLists - l.id))
                    }
                }
            }
        }

        if (TasksOrgSource.hasPermission(this) || AgendulaSource.hasPermission(this) || TaskNorrisSource.hasPermission(this)) {
            kit.switchRow(card, getString(R.string.undated_tasks), getString(R.string.undated_tasks_help), config.undatedTasks) {
                set(config.copy(undatedTasks = it))
            }
        }
        if (symbols) kit.help(body, getString(R.string.symbols_help))
    }

    /** Case d'un agenda ou d'une liste, avec sa pastille de couleur ; en mode « symbole », son symbole à droite. */
    private fun source(
        card: LinearLayout,
        source: String,
        withSymbol: Boolean,
        title: String,
        account: String,
        color: Int,
        checked: Boolean,
        onSet: (Boolean) -> Unit,
    ) {
        val subtitle = account.takeIf { it.isNotEmpty() && it != title }
        val symbol = if (withSymbol) symbolButton(source, title, color) else null
        kit.checkRow(card, title, subtitle, withAlpha(color, 0xFF), checked, symbol, onSet)
    }

    /** Symbole d'une source (un caractère), dans sa couleur : le toucher pour le choisir. */
    private fun symbolButton(source: String, title: String, color: Int) = TextView(this).apply {
        textSize = 20f
        gravity = Gravity.CENTER
        isClickable = true
        background = kit.borderlessRipple()
        fun refresh() {
            val current = config.symbolOf(source)
            // Sans symbole choisi : ● par défaut, estompé.
            text = CharSymbols.display(current ?: WidgetConfig.DEFAULT_SYMBOL)
            setTextColor(withAlpha(color, 0xFF))
            alpha = if (current != null) 1f else 0.5f
            contentDescription = getString(R.string.symbol_of, title)
        }
        refresh()
        setOnClickListener {
            SymbolPickerDialog.show(this@ConfigActivity, getString(R.string.symbol_of, title), config.symbolOf(source)) { picked ->
                set(config.copy(symbols = if (picked == null) config.symbols - source else config.symbols + (source to picked)))
                refresh()
            }
        }
    }

    // ------------------------------------------------------------------ période, dates, éléments

    private fun periodSection(body: LinearLayout) {
        kit.section(body, getString(R.string.section_period))
        val card = kit.card(body, padded = true)
        kit.slider(card, getString(R.string.days_shown), 1, 365, config.days, { resources.getQuantityString(R.plurals.days_count, it, it) }) {
            set(config.copy(days = it))
        }
    }

    private fun headersSection(body: LinearLayout) {
        kit.section(body, getString(R.string.section_headers))
        val card = kit.card(body, padded = true)
        kit.switchRow(card, getString(R.string.show_headers), null, config.showHeaders) { set(config.copy(showHeaders = it)) }

        kit.label(card, getString(R.string.header_format), top = 8f)
        val field = EditText(this).apply {
            setText(config.headerPattern)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
            typeface = Typeface.MONOSPACE
            textSize = 14f
            setTextColor(kit.texte)
            background = kit.rounded(kit.fond, 12f).apply { setStroke(kit.dp(1f), kit.separateur) }
            setPadding(kit.dp(14f), 0, kit.dp(14f), 0)
            minimumHeight = kit.dp(48f)
            contentDescription = getString(R.string.header_format)
        }
        card.addView(field, Kit.matchWidth())
        val preview = kit.help(card, "")
        fun refresh() = showFormatPreview(preview)
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                set(config.copy(headerPattern = s?.toString().orEmpty().ifBlank { DatePattern.DEFAULT }))
                refresh()
            }
        })
        refresh()
        kit.help(card, getString(R.string.header_format_help), top = 4f)
        kit.row(card, getString(R.string.examples), titleColor = kit.accentColor) {
            AlertDialog.Builder(this)
                .setTitle(R.string.examples)
                .setItems(DatePattern.EXAMPLES.toTypedArray()) { _, i -> field.setText(DatePattern.EXAMPLES[i]) }
                .setNegativeButton(R.string.action_close, null)
                .show()
        }
        kit.switchRow(card, getString(R.string.uppercase), null, config.headerUppercase) {
            set(config.copy(headerUppercase = it))
            refresh()
        }
        kit.switchRow(card, getString(R.string.header_line), null, config.headerLine) { set(config.copy(headerLine = it)) }

        kit.label(card, getString(R.string.widget_language), top = 12f)
        val languages = listOf(
            "" to getString(R.string.language_phone),
            "fr" to getString(R.string.language_fr),
            "en" to getString(R.string.language_en),
        )
        kit.segmented(card, languages, config.language, description = getString(R.string.widget_language)) {
            set(config.copy(language = it))
            refresh()
        }
        kit.help(card, getString(R.string.widget_language_help))
    }

    /** Aperçu du format : aujourd'hui et dans 3 jours, dans la langue du widget. */
    private fun showFormatPreview(preview: TextView) {
        val locale = localeOf(config.language)
        val words = inLanguage(config.language).relativeWords()
        val error = DatePattern.check(config.headerPattern, locale)
        if (error != null) {
            preview.text = getString(R.string.format_invalid, error)
            preview.setTextColor(kit.color(KitR.color.kit_erreur))
            return
        }
        val today = LocalDate.now()
        preview.text = getString(
            R.string.format_preview,
            listOf(today, today.plusDays(3)).joinToString(" · ") {
                DatePattern.format(config.headerPattern, it, today, locale, words, config.headerUppercase)
            },
        )
        preview.setTextColor(kit.secondaire)
    }

    private fun entriesSection(body: LinearLayout) {
        kit.section(body, getString(R.string.section_entries))
        val card = kit.card(body)
        kit.switchRow(card, getString(R.string.show_end_time), null, config.showEndTime) { set(config.copy(showEndTime = it)) }
        kit.switchRow(card, getString(R.string.show_location), null, config.showLocation) { set(config.copy(showLocation = it)) }
        kit.switchRow(card, getString(R.string.show_time_until), null, config.showTimeUntil) { set(config.copy(showTimeUntil = it)) }
        kit.switchRow(card, getString(R.string.multiline_title), null, config.multilineTitle) { set(config.copy(multilineTitle = it)) }
        kit.switchRow(card, getString(R.string.hide_ended), null, config.hideEnded) { set(config.copy(hideEnded = it)) }
        kit.switchRow(card, getString(R.string.end_of_list_message), null, config.endOfList) { set(config.copy(endOfList = it)) }
    }

    // ------------------------------------------------------------------ apparence

    private fun appearanceSection(body: LinearLayout) {
        kit.section(body, getString(KitR.string.kit_section_apparence))
        val card = kit.card(body, padded = true)

        kit.label(card, getString(KitR.string.kit_fond))
        val backgrounds = listOf(
            Look.FOND_OPAQUE to getString(KitR.string.kit_fond_opaque),
            Look.FOND_SEMI to getString(KitR.string.kit_fond_semi),
            Look.FOND_TRANSPARENT to getString(KitR.string.kit_fond_transparent),
        )
        kit.segmented(card, backgrounds, config.background, small = true, description = getString(KitR.string.kit_fond)) {
            // Le choix « Texte » n'existe que sur fond transparent.
            set(config.copy(background = it), rebuild = true)
        }
        if (config.background == Look.FOND_TRANSPARENT) {
            kit.label(card, getString(R.string.text_tone), top = 14f)
            val tones = listOf(Look.TEXTE_CLAIR to getString(R.string.text_light), Look.TEXTE_SOMBRE to getString(R.string.text_dark))
            kit.segmented(card, tones, config.textTone, description = getString(R.string.text_tone)) { set(config.copy(textTone = it)) }
            kit.help(card, getString(R.string.text_tone_help))
        } else {
            kit.help(card, getString(R.string.background_help))
        }

        kit.label(card, getString(R.string.color_headers), top = 12f)
        kit.swatches(card, config.headerColor, config.headerCustom, onSelect = { key ->
            set(config.copy(headerColor = key), rebuild = true)
        }, onPerso = {
            ColorPickerDialog.show(this, getString(R.string.color_headers), config.headerCustom) { picked ->
                set(config.copy(headerColor = Look.COULEUR_PERSO, headerCustom = withAlpha(picked, 0xFF)), rebuild = true)
            }
        })
        val colorHelp = getString(R.string.color_headers_help)
        kit.help(
            card,
            when (config.headerColor) {
                Look.COULEUR_SYSTEME -> getString(R.string.two_parts, colorHelp, getString(KitR.string.kit_accent_aide_systeme))
                Look.COULEUR_PERSO -> getString(
                    R.string.two_parts, colorHelp,
                    getString(R.string.dot_join, getString(KitR.string.kit_accent_perso), ColorPickerDialog.hex(config.headerCustom)),
                )
                else -> colorHelp
            },
        )

        kit.label(card, getString(R.string.color_mark), top = 12f)
        val marks = listOf(
            WidgetConfig.MARK_BAR to getString(R.string.mark_bar),
            WidgetConfig.MARK_SYMBOL to getString(R.string.mark_symbol),
        )
        kit.segmented(card, marks, config.colorMark, description = getString(R.string.color_mark)) {
            // Les symboles ne se choisissent qu'en mode « symbole », la largeur qu'en mode « barre ».
            set(config.copy(colorMark = it), rebuild = true)
        }
        if (config.colorMark == WidgetConfig.MARK_BAR) {
            kit.slider(card, getString(R.string.bar_width), 1, 12, config.barWidth, { getString(R.string.dp_value, it) }) {
                set(config.copy(barWidth = it))
            }
        }
        kit.slider(card, getString(R.string.text_size), 50, 200, config.textScale, { getString(R.string.percent, it) }) {
            set(config.copy(textScale = it))
        }
    }

    // ------------------------------------------------------------------ actions

    /** « Ajouter le widget » ou « Enregistrer » : tout est déjà enregistré, l'écran se ferme. */
    private fun done() {
        handler.removeCallbacks(redraw)
        ConfigStore.save(this, widgetId, config)
        Updater.update(this, intArrayOf(widgetId))
        Scheduler.schedule(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_IMPORT_ACCESS) {
            // Demande interrompue : rien n'est importé. Accès refusé : ce qui manque est signalé.
            val (text, index) = waitingImport ?: return
            waitingImport = null
            if (grantResults.isNotEmpty()) applyImport(SettingsBackup.parse(text).widgets[index])
            return
        }
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        if (requestCode == REQ_CALENDAR && granted && config.calendars.isEmpty()) {
            set(config.copy(calendars = visibleCalendars()))
        }
        build()
    }

    private companion object {
        const val STATE_CONFIG = "config"
        const val STATE_NEW = "new"
        const val STATE_IMPORT_TEXT = "import_text"
        const val STATE_IMPORT_INDEX = "import_index"
        const val REQ_CALENDAR = 1
        const val REQ_TASKS = 2
        const val REQ_IMPORT = 3
        const val REQ_AGENDULA = 4
        const val REQ_TASK_NORRIS = 5
        const val REQ_IMPORT_ACCESS = 6
        const val PREVIEW_ROWS = 6
    }
}
