package com.rehab2.patient

import android.app.Activity
import android.app.AlertDialog
import android.widget.*
import com.rehab2.aac.AacPatientImages

/** Extends the existing UUID/profile JSON. Never moves a communication icon. */
object PatientAccessSettings {
    fun show(a: Activity) {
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
            return EditText(a).apply { setSingleLine(); hint = "sl, uk …; prazno ohrani dosedanje delovanje"; setText(value); content.addView(this) }
        }
        val sides = listOf("" to "Nedoločeno", "left" to "Levo", "right" to "Desno", "both" to "Obe", "none" to "Brez paralize")
        val hands = listOf("" to "Nedoločeno", "left" to "Leva", "right" to "Desna", "both" to "Obe")
        val placement = listOf("" to "Obstoječi položaj", "left" to "Levo", "right" to "Desno")
        val genders = listOf("" to "Po spolu v profilu", "FEMALE" to "Ženski", "MALE" to "Moški")
        val grammar = choice("Slovnični spol (glas izberete ločeno)", genders, p.grammarGender)
        val side = choice("Prizadeta stran telesa", sides, p.paralyzedSide)
        val dominant = choice("Prvotna dominantna roka", hands, p.dominantHand)
        val mother = language("Materni jezik", p.primaryLanguage)
        val hand = choice("Roka za upravljanje (ni podatek o dominantni roki)", hands, p.controlHand)
        val controls = choice("Položaj upravljalnih gumbov — mreža ostane enaka", placement, p.controlsSide)
        val display = language("Jezik napisov komunikatorja", p.displayLanguage)
        val speech = language("Jezik komunikacijskega govora", p.speechLanguage)
        val learning = language("Jezik učenja", p.learningLanguage)
        val dialog = AlertDialog.Builder(a).setTitle("UPRAVLJANJE IN JEZIKI PACIENTA")
            .setView(ScrollView(a).apply { addView(content) }).setPositiveButton("SHRANI", null).setNegativeButton("NAZAJ", null).create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val languages = listOf(display, speech, learning, mother).map { it.text.toString().trim().lowercase(java.util.Locale.ROOT) }
            if (languages.any { it.isNotBlank() && !it.matches(Regex("[a-z]{2,3}(-[a-z0-9]{2,8})*")) }) {
                Toast.makeText(a, "Uporabite oznako jezika, na primer sl ali uk.", Toast.LENGTH_LONG).show(); return@setOnClickListener
            }
            if (owner != AacPatientImages.store(a).currentPatientId()) { dialog.dismiss(); return@setOnClickListener }
            if (PatientProfileStore.save(a, p.copy(grammarGender=genders[grammar.selectedItemPosition].first,
                paralyzedSide=sides[side.selectedItemPosition].first, dominantHand=hands[dominant.selectedItemPosition].first, primaryLanguage=languages[3].ifBlank {"sl"}, controlHand=hands[hand.selectedItemPosition].first,
                controlsSide=placement[controls.selectedItemPosition].first, displayLanguage=languages[0], speechLanguage=languages[1], learningLanguage=languages[2]))) dialog.dismiss()
            else Toast.makeText(a, "Shranjevanje ni uspelo; podatki so ohranjeni.", Toast.LENGTH_LONG).show()
        } }
        dialog.show()
    }
}
