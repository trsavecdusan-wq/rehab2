package com.rehab2.settings

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import com.rehab2.patient.PatientDates

/** Local calendar days may have 23 or 25 hours; stored timestamps remain epoch millis. */
object ReportDates {
    /** A chosen civil date is interpreted in the captured report zone, not as UTC midnight.
     * A midnight DST gap may start at 01:00; a wholly skipped date is rejected. */
    fun calendarDay(date:String,zone:TimeZone):Long {
        val day=requireNotNull(PatientDates.parse(date)){"INVALID_DATE"}
        require(zone.id in TimeZone.getAvailableIDs())
        val at=boundary(PatientDates.calendar(day.year,day.month,day.day).timeInMillis,zone)
        require(PatientDates.today(at,zone)==date){"SKIPPED_CIVIL_DATE"}
        return at
    }
    fun dayStart(at:Long,zone:TimeZone):Long = calendarDay(PatientDates.today(at,zone),zone)
    fun dayEnd(at:Long,zone:TimeZone):Long {
        val day=requireNotNull(PatientDates.parse(PatientDates.today(at,zone)))
        // Advance the civil date in UTC, then resolve its boundary in the report zone.
        // Adding a day to a gap-normalized 01:00 would incorrectly include an hour
        // from the following day. A skipped following date has an empty interval.
        val next=PatientDates.calendar(day.year,day.month,day.day).apply {add(Calendar.DAY_OF_MONTH,1)}
        return boundary(next.timeInMillis,zone)-1
    }
    private fun boundary(wallMidnight:Long,zone:TimeZone):Long {
        val utc=GregorianCalendar(TimeZone.getTimeZone("UTC"),Locale.ROOT).apply {
            gregorianChange=java.util.Date(Long.MIN_VALUE);timeInMillis=wallMidnight
        }
        val normalized=GregorianCalendar(zone,Locale.ROOT).apply {
            gregorianChange=java.util.Date(Long.MIN_VALUE);clear()
            set(utc.get(Calendar.YEAR),utc.get(Calendar.MONTH),utc.get(Calendar.DAY_OF_MONTH),0,0,0)
        }.timeInMillis
        // Calendar chooses the later occurrence of an ambiguous midnight. Check
        // the adjacent offsets as well so both occurrences are included in reports.
        val offsets=listOf(-172800000L,-86400000L,0L,86400000L,172800000L)
            .map {zone.getOffset(normalized+it)}.distinct()
        val midnights=offsets.map {wallMidnight-it}.filter {it+zone.getOffset(it)==wallMidnight}
        if(midnights.isNotEmpty())return midnights.min()
        // Midnight lies in a gap (possibly an entirely skipped civil date).
        // Find the transition itself, rather than Calendar's normalized clock time.
        var low=normalized-172800000L;var high=normalized
        while(high-low>1) {
            val middle=low+(high-low)/2
            if(middle+zone.getOffset(middle)>=wallMidnight)high=middle else low=middle
        }
        return high
    }
}
