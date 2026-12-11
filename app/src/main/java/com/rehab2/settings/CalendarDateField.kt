package com.rehab2.settings

import android.app.DatePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.widget.EditText
import java.util.Calendar

/** Localized calendar editor over the existing ISO storage field. Display text is never serialized.
 * A legacy non-ISO original is retained until the user explicitly chooses or clears a date. */
class CalendarDateField(private val context:Context, private val edit:EditText, private val language:()->String) {
    var value:String=""
        private set
    init {
        edit.inputType=android.text.InputType.TYPE_NULL
        edit.isFocusable=false
        edit.isClickable=true
        edit.setOnClickListener { choose() }
    }
    fun setOriginal(original:String) { value=original;render() }
    private fun render() { edit.setText(L10n.calendarDate(value,language())) }
    private fun choose() {
        val code=language()
        val parts=L10n.calendarDateParts(value)?:Calendar.getInstance().let {
            intArrayOf(it.get(Calendar.YEAR),it.get(Calendar.MONTH)+1,it.get(Calendar.DAY_OF_MONTH))
        }
        val configuration=Configuration(context.resources.configuration).apply {setLocale(L10n.locale(code))}
        val localized=ContextThemeWrapper(context.createConfigurationContext(configuration),android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
        val dialog=DatePickerDialog(localized,{_,y,m,d->value=L10n.calendarDateValue(y,m+1,d);render()},parts[0],parts[1]-1,parts[2])
        dialog.setTitle(L10n.text("ui.chooseDate",code))
        dialog.setButton(DatePickerDialog.BUTTON_NEUTRAL,L10n.text("ui.clearDate",code)){_,_->setOriginal("")}
        dialog.show()
    }
}
