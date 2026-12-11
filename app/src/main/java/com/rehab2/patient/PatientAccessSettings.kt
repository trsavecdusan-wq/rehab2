package com.rehab2.patient

import android.app.Activity
import android.app.AlertDialog
import android.widget.*
import com.rehab2.aac.AacPatientImages

/** Extends the existing UUID/profile JSON. Never moves a communication icon. */
object PatientAccessSettings {
    fun show(a: Activity) {
        fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(a, key, *arguments)
        val owner = AacPatientImages.store(a).currentPatientId()
        val p = PatientProfileStore.load(a)
        val content = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(24,16,24,16) }
        fun choice(title: String, values: List<Pair<String,String>>, current: String): Spinner {
            content.addView(TextView(a).apply { text = title; textSize = 18f })
            return Spinner(a).apply {
                adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, values.map { it.second })
                setSelection(values.indexOfFirst { it.first == current }.coerceAtLeast(0)); content.addView(this)
            }
        }
        fun language(title: String, value: String): EditText {
            content.addView(TextView(a).apply { text = title })
            return EditText(a).apply { setSingleLine(); hint = t("screen.patient.2adf8d49a3d0"); setText(value); content.addView(this) }
        }
        val sides = listOf("" to t("screen.patient.172c39c6eb81"), "left" to t("screen.patient.83e20f2a6fa5"), "right" to t("screen.patient.553a093ca350"), "both" to t("screen.patient.39b6197f3a28"), "none" to t("screen.patient.b1323ee1dd8d"))
        val hands = listOf("" to t("screen.patient.172c39c6eb81"), "left" to t("screen.patient.731df4257612"), "right" to t("screen.patient.e470acfe06fd"), "both" to t("screen.patient.39b6197f3a28"))
        val placement = listOf("" to t("screen.patient.dae13a291ce9"), "left" to t("screen.patient.83e20f2a6fa5"), "right" to t("screen.patient.553a093ca350"))
        val genders = listOf("" to t("screen.patient.0e7830757bef"), "FEMALE" to t("screen.patient.ee9930437cff"), "MALE" to t("screen.patient.83ed367eaf38"))
        val grammar = choice(t("screen.patient.378bdea3c093"), genders, p.grammarGender)
        val side = choice(t("screen.patient.1ae0ce7f2d62"), sides, p.paralyzedSide)
        val dominant = choice(t("screen.patient.8059337fb658"), hands, p.dominantHand)
        val mother = language(t("screen.patient.5b5266c520e0"), p.primaryLanguage)
        val hand = choice(t("screen.patient.f98667dc197d"), hands, p.controlHand)
        val controls = choice(t("screen.patient.c384b3ca8969"), placement, p.controlsSide)
        val display = language(t("screen.patient.c67ff32e27a4"), p.displayLanguage)
        val speech = language(t("screen.patient.8dfde6b5fb4d"), p.speechLanguage)
        val learning = language(t("screen.patient.63af54315626"), p.learningLanguage)
        val dialog = AlertDialog.Builder(a).setTitle(t("screen.patient.321fe8689eb5"))
            .setView(ScrollView(a).apply { addView(content) }).setPositiveButton(t("screen.patient.4c8cd7d9b5c7"), null).setNegativeButton(t("screen.patient.0d434e303c42"), null).create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val languages = listOf(display, speech, learning, mother).map { it.text.toString().trim().lowercase(java.util.Locale.ROOT) }
            if (languages.any { it.isNotBlank() && !it.matches(Regex("[a-z]{2,3}(-[a-z0-9]{2,8})*")) }) {
                Toast.makeText(a, t("screen.patient.de8a72ac3ca1"), Toast.LENGTH_LONG).show(); return@setOnClickListener
            }
            if (owner != AacPatientImages.store(a).currentPatientId()) { dialog.dismiss(); return@setOnClickListener }
            if (PatientProfileStore.save(a, p.copy(grammarGender=genders[grammar.selectedItemPosition].first,
                paralyzedSide=sides[side.selectedItemPosition].first, dominantHand=hands[dominant.selectedItemPosition].first, primaryLanguage=languages[3].ifBlank {"sl"}, controlHand=hands[hand.selectedItemPosition].first,
                controlsSide=placement[controls.selectedItemPosition].first, displayLanguage=languages[0], speechLanguage=languages[1], learningLanguage=languages[2]))) dialog.dismiss()
            else Toast.makeText(a, t("screen.patient.a4803a5a593d"), Toast.LENGTH_LONG).show()
        } }
        dialog.show()
    }
}
