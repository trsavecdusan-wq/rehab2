package com.rehab2.settings

import android.content.Context
import android.view.View
import android.widget.*

/** Shared document preference; does not change the patient, UI or professional profile. */
class ReportLanguagePicker @JvmOverloads constructor(context: Context, private val displayLanguage:String=L10n.ui(context)) : LinearLayout(context) {
    private val languages = L10n.supported()
    private val first = Spinner(context)
    private val second = Spinner(context)
    private val bilingual = CheckBox(context)
    private val secondLabel = TextView(context)
    private var alternatives = emptyList<String>()
    val primary: String get() = languages[first.selectedItemPosition.coerceAtLeast(0)]
    val secondary: String? get() = if (bilingual.isChecked) alternatives.getOrNull(second.selectedItemPosition) else null

    init {
        orientation = VERTICAL
        first.id = View.generateViewId(); second.id = View.generateViewId()
        addView(TextView(context).apply { text = L10n.text("ui.reportLanguage",displayLanguage); labelFor = first.id; textSize = 18f })
        first.adapter = adapter(languages)
        first.setSelection(languages.indexOf(L10n.professional(context)).coerceAtLeast(0))
        addView(first)
        bilingual.text = L10n.text("ui.bilingual",displayLanguage)
        bilingual.isEnabled = languages.size > 1
        addView(bilingual)
        secondLabel.text = L10n.text("ui.reportSecondaryLanguage",displayLanguage)
        secondLabel.labelFor = second.id; secondLabel.textSize = 18f
        addView(secondLabel); addView(second)
        fun refresh() {
            val previous = alternatives.getOrNull(second.selectedItemPosition)
            alternatives = languages.filter { it != primary }
            second.adapter = adapter(alternatives)
            if (alternatives.isNotEmpty()) second.setSelection(alternatives.indexOf(previous).coerceAtLeast(0))
        }
        fun visibility() {
            val visible = if (bilingual.isChecked && alternatives.isNotEmpty()) View.VISIBLE else View.GONE
            second.visibility = visible; secondLabel.visibility = visible
        }
        refresh(); visibility()
        first.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { refresh(); visibility() }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        bilingual.setOnCheckedChangeListener { _, _ -> visibility() }
    }
    private fun adapter(codes: List<String>) = ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,codes.map { L10n.text("ui.languageName",it) })
}
