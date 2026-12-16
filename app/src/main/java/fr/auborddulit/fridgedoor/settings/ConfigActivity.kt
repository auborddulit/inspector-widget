package fr.auborddulit.fridgedoor.settings

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.annotation.StringRes
import fr.auborddulit.fridgedoor.R
import fr.auborddulit.fridgedoor.agenda.Sources
import fr.auborddulit.fridgedoor.core.dpi
import fr.auborddulit.fridgedoor.core.inLanguage
import fr.auborddulit.fridgedoor.core.localeOf
import fr.auborddulit.fridgedoor.core.toast
import fr.auborddulit.fridgedoor.core.withAlpha
import fr.auborddulit.fridgedoor.data.ConfigStore
import fr.auborddulit.fridgedoor.data.WidgetConfig
import fr.auborddulit.fridgedoor.format.CharSymbols
import fr.auborddulit.fridgedoor.format.DatePattern
import fr.auborddulit.fridgedoor.sources.AgendulaSource
import fr.auborddulit.fridgedoor.sources.CalendarSource
import fr.auborddulit.fridgedoor.sources.TasksOrgSource
import fr.auborddulit.fridgedoor.widget.Scheduler
import fr.auborddulit.fridgedoor.widget.Updater
import fr.auborddulit.fridgedoor.widget.relativeWords
import java.io.FileNotFoundException
import java.time.LocalDate
import org.json.JSONObject

/**
 * Réglages d'un widget : à l'ajout, puis à nouveau (crayon du launcher, ou toucher le widget vide).
 * Rien n'est enregistré avant « Save ».
 */
class ConfigActivity : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var config: WidgetConfig
    private lateinit var col: LinearLayout
    private var scroll: ScrollView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        // Quitter sans enregistrer annule l'ajout du widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        config = savedInstanceState?.getString(STATE_CONFIG)?.let { WidgetConfig.fromJson(JSONObject(it)) }
            ?: ConfigStore.load(this, widgetId)
            ?: WidgetConfig(calendars = visibleCalendars())
        build()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::config.isInitialized) outState.putString(STATE_CONFIG, config.toJson().toString())
    }

    private fun visibleCalendars(): Set<Long> = CalendarSource.calendars(this).filter { it.visible }.map { it.id }.toSet()

    // ------------------------------------------------------------------ écran

    /** Reconstruit tout l'écran (après une autorisation ou un import), en gardant la position. */
    private fun build() {
        val y = scroll?.scrollY ?: 0
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(20f), dpi(16f), dpi(20f), dpi(32f))
        }
        val sv = ScrollView(this).apply {
            fitsSystemWindows = true
            addView(col)
        }
        scroll = sv
        setContentView(sv)
        sv.post { sv.scrollTo(0, y) }

        heading(getString(R.string.app_name))
        note(getString(R.string.config_subtitle))

        sourcesSection()
        periodSection()
        headersSection()
        entriesSection()
        appearanceSection()

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dpi(24f), 0, 0)
        }
        actions.addView(Button(this).apply {
            setText(R.string.action_cancel)
            isAllCaps = false
            setOnClickListener { finish() }
        })
        actions.addView(Button(this).apply {
            setText(R.string.action_save)
            isAllCaps = false
            setOnClickListener { save() }
        })
        col.addView(actions, matchWidth())
    }

    private fun sourcesSection() {
        section(R.string.section_sources)
        if (!CalendarSource.hasPermission(this)) {
            note(getString(R.string.calendar_permission_needed))
            button(getString(R.string.allow_calendar)) { requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQ_CALENDAR) }
        }
        button(getString(R.string.import_todoagenda)) {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),
                REQ_IMPORT,
            )
        }

        val symbols = config.colorMark == WidgetConfig.MARK_SYMBOL
        note(getString(if (symbols) R.string.symbols_help else R.string.symbols_with_bar))
        subheading(R.string.calendars)
        val calendars = CalendarSource.calendars(this)
        if (calendars.isEmpty() && CalendarSource.hasPermission(this)) note(getString(R.string.no_calendars))
        for (cal in calendars) {
            sourceCheck(Sources.calendar(cal.id), symbols, cal.title, cal.account, cal.color, cal.id in config.calendars) { on ->
                config = config.copy(calendars = if (on) config.calendars + cal.id else config.calendars - cal.id)
            }
        }

        subheading(R.string.tasks)
        when {
            !TasksOrgSource.isInstalled(this) -> note(getString(R.string.tasks_not_installed))
            !TasksOrgSource.hasPermission(this) ->
                button(getString(R.string.allow_tasks)) { requestPermissions(arrayOf(TasksOrgSource.PERMISSION), REQ_TASKS) }
            else -> {
                val lists = TasksOrgSource.lists(this)
                if (lists.isEmpty()) note(getString(R.string.no_task_lists))
                for (l in lists) {
                    sourceCheck(Sources.taskList(l.id), symbols, l.title, l.account, l.color, l.id in config.taskLists) { on ->
                        config = config.copy(taskLists = if (on) config.taskLists + l.id else config.taskLists - l.id)
                    }
                }
            }
        }

        subheading(R.string.agendula)
        when {
            !AgendulaSource.isInstalled(this) -> note(getString(R.string.agendula_not_installed))
            !AgendulaSource.hasPermission(this) -> button(getString(R.string.allow_agendula)) {
                AgendulaSource.permissionToRequest(this)?.let { requestPermissions(arrayOf(it), REQ_AGENDULA) }
            }
            else -> {
                val lists = AgendulaSource.lists(this)
                if (lists.isEmpty()) note(getString(R.string.no_agendula_lists))
                for (l in lists) {
                    sourceCheck(Sources.agendulaList(l.id), symbols, l.title, l.account, l.color, l.id in config.agendulaLists) { on ->
                        config = config.copy(agendulaLists = if (on) config.agendulaLists + l.id else config.agendulaLists - l.id)
                    }
                }
            }
        }

        if (TasksOrgSource.hasPermission(this) || AgendulaSource.hasPermission(this)) {
            toggle(R.string.undated_tasks, config.undatedTasks) { config = config.copy(undatedTasks = it) }
        }
    }

    private fun periodSection() {
        section(R.string.section_period)
        slider(R.string.days_shown, 1, 365, config.days, { resources.getQuantityString(R.plurals.days_count, it, it) }) {
            config = config.copy(days = it)
        }
        slider(R.string.refresh_every, 5, 120, config.refreshMinutes, { getString(R.string.minutes_short, it) }) {
            config = config.copy(refreshMinutes = it)
        }
    }

    private fun headersSection() {
        section(R.string.section_headers)
        toggle(R.string.show_headers, config.showHeaders) { config = config.copy(showHeaders = it) }

        subheading(R.string.header_format)
        note(getString(R.string.header_format_help))
        val preview = TextView(this).apply {
            textSize = 14f
            setPadding(0, dpi(4f), 0, dpi(4f))
        }
        val field = EditText(this).apply {
            setText(config.headerPattern)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
            typeface = Typeface.MONOSPACE
        }
        val normalColors = preview.textColors
        fun refresh() = showPreview(preview, normalColors)
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                config = config.copy(headerPattern = s?.toString().orEmpty().ifBlank { DatePattern.DEFAULT })
                refresh()
            }
        })
        col.addView(field, matchWidth())
        col.addView(preview)
        refresh()

        val examples = listOf(getString(R.string.examples)) + DatePattern.EXAMPLES
        col.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@ConfigActivity, android.R.layout.simple_spinner_dropdown_item, examples)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (position > 0) {
                        field.setText(examples[position])
                        setSelection(0)
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        })
        toggle(R.string.uppercase, config.headerUppercase) {
            config = config.copy(headerUppercase = it)
            refresh()
        }
        toggle(R.string.header_line, config.headerLine) { config = config.copy(headerLine = it) }

        val languages = listOf("" to getString(R.string.language_phone), "en" to "English", "fr" to "Français")
        choice(R.string.widget_language, languages, config.language) {
            config = config.copy(language = it)
            refresh()
        }
    }

    /** Aperçu du format : aujourd'hui et dans 3 jours, dans la langue du widget. */
    private fun showPreview(preview: TextView, normalColors: ColorStateList) {
        val locale = localeOf(config.language)
        val words = inLanguage(config.language).relativeWords()
        val error = DatePattern.check(config.headerPattern, locale)
        if (error != null) {
            preview.text = getString(R.string.format_invalid, error)
            preview.setTextColor(0xFFE53935.toInt())
            return
        }
        val today = LocalDate.now()
        preview.text = listOf(today, today.plusDays(3)).joinToString("\n") {
            DatePattern.format(config.headerPattern, it, today, locale, words, config.headerUppercase)
        }
        preview.setTextColor(normalColors)
    }

    private fun entriesSection() {
        section(R.string.section_entries)
        toggle(R.string.show_end_time, config.showEndTime) { config = config.copy(showEndTime = it) }
        toggle(R.string.show_location, config.showLocation) { config = config.copy(showLocation = it) }
        toggle(R.string.show_time_until, config.showTimeUntil) { config = config.copy(showTimeUntil = it) }
        toggle(R.string.multiline_title, config.multilineTitle) { config = config.copy(multilineTitle = it) }
        toggle(R.string.hide_ended, config.hideEnded) { config = config.copy(hideEnded = it) }
        toggle(R.string.end_of_list_message, config.endOfList) { config = config.copy(endOfList = it) }
    }

    private fun appearanceSection() {
        section(R.string.section_appearance)
        val marks = listOf(
            WidgetConfig.MARK_BAR to getString(R.string.mark_bar),
            WidgetConfig.MARK_SYMBOL to getString(R.string.mark_symbol),
        )
        choice(R.string.color_mark, marks, config.colorMark) {
            if (it != config.colorMark) {
                config = config.copy(colorMark = it)
                build() // les symboles ne se choisissent qu'en mode « symbole »
            }
        }
        if (config.colorMark == WidgetConfig.MARK_BAR) {
            slider(R.string.bar_width, 1, 12, config.barWidth, { getString(R.string.dp_value, it) }) {
                config = config.copy(barWidth = it)
            }
        }
        slider(R.string.text_size, 50, 200, config.textScale, { getString(R.string.percent, it) }) {
            config = config.copy(textScale = it)
        }
        colorRow(R.string.color_text, { config.textColor }) { config = config.copy(textColor = withAlpha(it, 0xFF)) }
        colorRow(R.string.color_headers, { config.headerColor }) { config = config.copy(headerColor = withAlpha(it, 0xFF)) }
        colorRow(R.string.color_background, { config.backgroundColor }) {
            config = config.copy(backgroundColor = withAlpha(it, alphaOf(config.backgroundColor)))
        }
        slider(R.string.background_opacity, 0, 100, alphaOf(config.backgroundColor) * 100 / 255, { getString(R.string.percent, it) }) {
            config = config.copy(backgroundColor = withAlpha(config.backgroundColor, it * 255 / 100))
        }
        colorRow(R.string.color_ongoing, { config.ongoingColor }) {
            config = config.copy(ongoingColor = withAlpha(it, alphaOf(config.ongoingColor)))
        }
        slider(R.string.ongoing_opacity, 0, 100, alphaOf(config.ongoingColor) * 100 / 255, { getString(R.string.percent, it) }) {
            config = config.copy(ongoingColor = withAlpha(config.ongoingColor, it * 255 / 100))
        }
    }

    private fun alphaOf(color: Int) = (color ushr 24) and 0xFF

    // ------------------------------------------------------------------ actions

    private fun save() {
        ConfigStore.save(this, widgetId, config)
        Updater.update(this, intArrayOf(widgetId))
        Scheduler.schedule(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        if (requestCode == REQ_CALENDAR && granted && config.calendars.isEmpty()) {
            config = config.copy(calendars = visibleCalendars())
        }
        build()
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || uri == null) return
        // Lecture hors de l'écran : un fichier sur Nextcloud ou dans un cloud peut mettre du temps à arriver.
        Thread {
            val read = try {
                Result.success(readText(uri))
            } catch (e: Exception) {
                Result.failure<String>(e)
            }
            runOnUiThread {
                read.fold(
                    onSuccess = { applyImport(it) },
                    onFailure = { e ->
                        toast(getString(R.string.import_unreadable_reason, e.message ?: e.javaClass.simpleName))
                    },
                )
            }
        }.start()
    }

    /** Contenu du fichier choisi ; un fichier « virtuel » (certains clouds) est demandé en copie. */
    private fun readText(uri: Uri): String {
        val bytes = try {
            contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: FileNotFoundException) {
            null
        } ?: contentResolver.openTypedAssetFileDescriptor(uri, "*/*", null)?.use { afd ->
            afd.createInputStream().use { it.readBytes() }
        } ?: throw FileNotFoundException(uri.toString())
        return bytes.decodeToString().removePrefix("\uFEFF")
    }

    private fun applyImport(text: String) {
        val calendars = CalendarSource.calendars(this).map { SourceRef(it.id, it.title, it.account) }
        val lists = TasksOrgSource.lists(this).map { SourceRef(it.id, it.title, it.account) }
        val result = try {
            TodoAgendaImport.import(text, config, calendars, lists)
        } catch (e: TodoAgendaImport.NotTodoAgenda) {
            toast(getString(R.string.import_not_todoagenda))
            return
        }
        config = result.config
        build()
        toast(
            if (result.missing.isEmpty()) {
                getString(R.string.import_done)
            } else {
                getString(R.string.import_done_missing, result.missing.joinToString(", "))
            },
        )
    }

    // ------------------------------------------------------------------ éléments

    private fun matchWidth() =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun heading(t: String) = col.addView(TextView(this).apply {
        text = t
        textSize = 24f
    })

    private fun section(@StringRes t: Int) = col.addView(TextView(this).apply {
        setText(t)
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        alpha = 0.8f
        setPadding(0, dpi(24f), 0, dpi(8f))
    })

    private fun subheading(@StringRes t: Int) = col.addView(TextView(this).apply {
        setText(t)
        textSize = 15f
        setPadding(0, dpi(12f), 0, dpi(2f))
    })

    private fun note(t: String) = col.addView(TextView(this).apply {
        text = t
        textSize = 13f
        alpha = 0.75f
        setPadding(0, dpi(2f), 0, dpi(4f))
    })

    private fun button(label: String, onClick: () -> Unit) = col.addView(
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        },
        matchWidth(),
    )

    /** Case à cocher d'un agenda ou d'une liste, avec sa pastille de couleur, puis son symbole. */
    private fun sourceCheck(
        source: String,
        withSymbol: Boolean,
        title: String,
        account: String,
        color: Int,
        checked: Boolean,
        onSet: (Boolean) -> Unit,
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val box = CheckBox(this).apply {
            text = if (account.isEmpty() || account == title) title else "$title  ·  $account"
            isChecked = checked
            val dot = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(color, 0xFF))
                setSize(dpi(12f), dpi(12f))
            }
            setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, dot, null)
            compoundDrawablePadding = dpi(8f)
            setOnCheckedChangeListener { _, on -> onSet(on) }
        }
        row.addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (!withSymbol) {
            col.addView(row, matchWidth())
            return
        }

        // Symbole de cette source (un caractère) : touche pour le choisir.
        val symbol = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            isClickable = true
            val attrs = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackgroundBorderless))
            background = attrs.getDrawable(0)
            attrs.recycle()
        }
        fun refresh() {
            val current = config.symbolOf(source)
            // Dans la couleur de la source ; sans symbole choisi : ● par défaut, estompé.
            symbol.text = CharSymbols.display(current ?: WidgetConfig.DEFAULT_SYMBOL)
            symbol.setTextColor(withAlpha(color, 0xFF))
            symbol.alpha = if (current != null) 1f else 0.5f
            symbol.contentDescription = getString(R.string.symbol_of, title)
        }
        refresh()
        symbol.setOnClickListener {
            SymbolPickerDialog.show(this, getString(R.string.symbol_of, title), config.symbolOf(source)) { picked ->
                config = config.copy(symbols = if (picked == null) config.symbols - source else config.symbols + (source to picked))
                refresh()
            }
        }
        row.addView(symbol, LinearLayout.LayoutParams(dpi(44f), dpi(44f)))
        col.addView(row, matchWidth())
    }

    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun toggle(@StringRes label: Int, value: Boolean, onSet: (Boolean) -> Unit) {
        col.addView(Switch(this).apply {
            setText(label)
            textSize = 14f
            isChecked = value
            setPadding(0, dpi(8f), 0, dpi(8f))
            setOnCheckedChangeListener { _, on -> onSet(on) }
        })
    }

    private fun slider(@StringRes label: Int, min: Int, max: Int, value: Int, format: (Int) -> String, onSet: (Int) -> Unit) {
        val name = getString(label)
        val title = TextView(this).apply {
            text = getString(R.string.setting_value, name, format(value))
            textSize = 14f
            setPadding(0, dpi(8f), 0, 0)
        }
        col.addView(title)
        col.addView(SeekBar(this).apply {
            this.min = min
            this.max = max
            progress = value.coerceIn(min, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    title.text = getString(R.string.setting_value, name, format(progress))
                    if (fromUser) onSet(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        })
    }

    private fun choice(@StringRes label: Int, options: List<Pair<String, String>>, current: String, onSet: (String) -> Unit) {
        subheading(label)
        col.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@ConfigActivity, android.R.layout.simple_spinner_dropdown_item, options.map { it.second })
            setSelection(options.indexOfFirst { it.first == current }.coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    onSet(options[position].first)
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        })
    }

    /** Couleur : pastille + code, ouvre le choix de couleur (sans transparence). */
    private fun colorRow(@StringRes label: Int, get: () -> Int, onSet: (Int) -> Unit) {
        val name = getString(label)
        val swatch = View(this)
        val text = TextView(this).apply {
            textSize = 14f
            setPadding(dpi(12f), 0, 0, 0)
        }
        fun refresh() {
            val c = get()
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(c, 0xFF))
                setStroke(dpi(1f), 0x80808080.toInt())
            }
            text.text = getString(R.string.setting_value, name, ColorPickerDialog.hex(c))
        }
        refresh()
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpi(10f), 0, dpi(10f))
            isClickable = true
            val attrs = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            background = attrs.getDrawable(0)
            attrs.recycle()
            addView(swatch, LinearLayout.LayoutParams(dpi(28f), dpi(28f)))
            addView(text)
            setOnClickListener {
                ColorPickerDialog.show(this@ConfigActivity, name, get()) { picked ->
                    onSet(picked)
                    refresh()
                }
            }
        })
    }

    private companion object {
        const val STATE_CONFIG = "config"
        const val REQ_CALENDAR = 1
        const val REQ_TASKS = 2
        const val REQ_IMPORT = 3
        const val REQ_AGENDULA = 4
    }
}
