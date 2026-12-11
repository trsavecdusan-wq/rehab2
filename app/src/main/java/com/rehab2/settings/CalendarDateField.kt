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
    var changed:()->Unit = {}
    var pastOnly:Boolean=false
    var value:String=""
        private set
    init {
        edit.inputType=android.text.InputType.TYPE_NULL
        edit.isFocusable=false
        edit.isClickable=true
        edit.setOnClickListener { choose() }
    }
    fun setOriginal(original:String) { value=original;render();changed() }
    private fun render() { edit.setText(L10n.calendarDate(value,language())) }
    private fun choose() {
        val code=language()
        val parts=com.rehab2.patient.PatientDates.birthDate(value)?.let{intArrayOf(it.year,it.month,it.day)}?:Calendar.getInstance().let {
            intArrayOf(it.get(Calendar.YEAR),it.get(Calendar.MONTH)+1,it.get(Calendar.DAY_OF_MONTH))
        }
        val configuration=Configuration(context.resources.configuration).apply {setLocale(L10n.locale(code))}
        // Keep the Activity's WindowManager/token; a configuration context alone has no window.
        val localized=ContextThemeWrapper(context,android.R.style.Theme_DeviceDefault_Light_Dialog_Alert).apply {
            applyOverrideConfiguration(configuration)
        }
        val dialog=DatePickerDialog(localized,{_,y,m,d->
            val date=L10n.calendarDateValue(y,m+1,d)
            if(!pastOnly||com.rehab2.patient.PatientDates.validBirthDate(date))setOriginal(date)
        },parts[0],parts[1]-1,parts[2])
        // DatePicker's delegate initially reads the process default locale, independently
        // of its localized Context. Refresh its date formatters via the public View API;
        // changing Locale.setDefault would also affect unrelated users/reports.
        dialog.datePicker.dispatchConfigurationChanged(configuration)
        dialog.datePicker.firstDayOfWeek=Calendar.getInstance(L10n.locale(code)).firstDayOfWeek
        if(pastOnly)dialog.datePicker.maxDate=System.currentTimeMillis()
        dialog.setTitle(L10n.text("ui.chooseDate",code))
        dialog.setButton(DatePickerDialog.BUTTON_NEUTRAL,L10n.text("ui.clearDate",code)){_,_->setOriginal("")}
        dialog.show()
    }
}
