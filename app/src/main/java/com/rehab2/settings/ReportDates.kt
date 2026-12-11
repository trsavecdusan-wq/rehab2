package com.rehab2.settings

import java.util.Calendar
import java.util.TimeZone

/** Local calendar days may have 23 or 25 hours; stored timestamps remain epoch millis. */
object ReportDates {
    fun dayStart(at: Long, zone: TimeZone): Long = Calendar.getInstance(zone).apply {
        timeInMillis=at
        set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
    }.timeInMillis
    fun dayEnd(at: Long, zone: TimeZone): Long = Calendar.getInstance(zone).apply {
        timeInMillis=dayStart(at,zone);add(Calendar.DAY_OF_MONTH,1)
    }.timeInMillis-1
}
