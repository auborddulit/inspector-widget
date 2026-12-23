package fr.auborddulit.inspectorwidget.settings

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fr.auborddulit.inspectorwidget.R
import fr.auborddulit.inspectorwidget.core.dpi
import fr.auborddulit.inspectorwidget.format.CharSymbols

/**
 * Choix d'un symbole : un caractère de la palette, ou n'importe quel caractère tapé ou collé.
 * [onPicked] reçoit null pour « pas de symbole ».
 */
object SymbolPickerDialog {

    fun show(context: Context, title: String, current: String?, onPicked: (String?) -> Unit) {
        var dialog: AlertDialog? = null
        val cell = context.dpi(44f)
        val grid = GridLayout(context).apply { columnCount = 6 }
        for (symbol in CharSymbols.PALETTE) {
            grid.addView(
                TextView(context).apply {
                    text = CharSymbols.display(symbol)
                    textSize = 22f
                    gravity = Gravity.CENTER
                    contentDescription = symbol
                    isClickable = true
                    val attrs = context.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackgroundBorderless))
                    background = attrs.getDrawable(0)
                    attrs.recycle()
                    setOnClickListener {
                        onPicked(symbol)
                        dialog?.dismiss()
                    }
                },
                GridLayout.LayoutParams().apply {
                    width = cell
                    height = cell
                },
            )
        }

        val field = EditText(context).apply {
            hint = context.getString(R.string.symbol_other_hint)
            setText(current?.takeIf { it !in CharSymbols.PALETTE }.orEmpty())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
            textSize = 20f
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = context.dpi(16f)
            setPadding(pad, context.dpi(8f), pad, 0)
            addView(grid)
            addView(TextView(context).apply {
                setText(R.string.symbol_other)
                setPadding(0, context.dpi(12f), 0, 0)
            })
            addView(field, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        dialog = AlertDialog.Builder(context)
            .setTitle(title)
            .setView(ScrollView(context).apply { addView(content) })
            // « OK » prend le caractère tapé ; vide = pas de symbole.
            .setPositiveButton(R.string.action_ok) { _, _ -> onPicked(CharSymbols.clean(field.text.toString())) }
            .setNeutralButton(R.string.symbol_none) { _, _ -> onPicked(null) }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
}
