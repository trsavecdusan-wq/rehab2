package com.rehab2.patient

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** Calendar dates are not instants. All calculations take an explicit reference date.
 * No database writes, guessed birth dates, wall-clock timers or clinical conclusions. */
object PatientDates {
    private val iso = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    private val legacy = Regex("([0-9]{1,2})\\. *([0-9]{1,2})\\. *([0-9]{4})")
    data class Day internal constructor(val year:Int,val month:Int,val day:Int) {
        fun canonical() = "%04d-%02d-%02d".format(Locale.ROOT,year,month,day)
    }
    fun calendar(year:Int,month:Int,day:Int):GregorianCalendar {
        require(year in 1..9999)
        return GregorianCalendar(TimeZone.getTimeZone("UTC"),Locale.ROOT).apply {
            gregorianChange=java.util.Date(Long.MIN_VALUE);isLenient=false;clear();set(year,month-1,day)
            timeInMillis // Validate; never normalize an invalid input.
        }
    }
    fun canonical(year:Int,month:Int,day:Int):String {
        calendar(year,month,day)
        return Day(year,month,day).canonical()
    }
    fun parse(value:String):Day? {
        if(!iso.matches(value))return null
        val p=value.split('-').map(String::toInt)
        return runCatching { calendar(p[0],p[1],p[2]);Day(p[0],p[1],p[2]) }.getOrNull()
    }
    /** Read-only compatibility with the former SL/UK day.month.year field.
     * Slash dates, partial years and free text remain unknown; originals are not rewritten. */
    fun birthDate(value:String):Day? {
        parse(value)?.let{return it}
        val p=legacy.matchEntire(value)?.groupValues?:return null
        return runCatching { val y=p[3].toInt();val m=p[2].toInt();val d=p[1].toInt();calendar(y,m,d);Day(y,m,d) }.getOrNull()
    }
    @JvmOverloads fun today(at:Long=System.currentTimeMillis(),zone:TimeZone=TimeZone.getDefault()):String =
        GregorianCalendar(zone,Locale.ROOT).apply {gregorianChange=java.util.Date(Long.MIN_VALUE);timeInMillis=at}.let {
            canonical(it.get(Calendar.YEAR),it.get(Calendar.MONTH)+1,it.get(Calendar.DAY_OF_MONTH))
        }
    private fun ordinal(day:Day)=calendar(day.year,day.month,day.day).timeInMillis/86400000L
    /** Completed years. A 29-Feb birthday advances on 1-Mar in non-leap years. */
    @JvmOverloads fun age(birth:String,reference:String=today()):Int? {
        val b=birthDate(birth)?:return null;val r=parse(reference)?:return null
        if(ordinal(b)>ordinal(r))return null
        return r.year-b.year-if(r.month<b.month||(r.month==b.month&&r.day<b.day))1 else 0
    }
    @JvmOverloads fun validBirthDate(value:String,reference:String=today())=age(value,reference)!=null
    fun daysBetween(start:String,end:String):Long? {
        val a=parse(start)?:return null;val b=parse(end)?:return null
        return (ordinal(b)-ordinal(a)).takeIf{it>=0}
    }
    /** Half-open calendar periods [start,end); an open end is capped at reference.
     * Overlaps/duplicates count once. Invalid/reversed periods fail rather than disappearing. */
    data class Period(val start:String,val end:String?)
    fun activeDays(periods:List<Period>,reference:String):Long = union(calendarIntervals(periods,reference))
    private fun calendarIntervals(periods:List<Period>,reference:String):List<Interval> {
        val limit=ordinal(requireNotNull(parse(reference)))
        require(periods.size<=100000)
        return periods.map { p->
            val start=ordinal(requireNotNull(parse(p.start)))
            val end=p.end?.let{ordinal(requireNotNull(parse(it)))}?:maxOf(start,limit)
            require(end>=start)
            Interval(minOf(start,limit),minOf(end,limit))
        }
    }
    /** Subtract pauses from each course before combining courses. Closed periods never
     * grow; historical views stop at reference. Concurrent active days count only once. */
    fun activeIntervals(period:Period,pauses:List<Period>,reference:String):List<Interval> {
        var result=calendarIntervals(listOf(period),reference).filter{it.end>it.start}
        for(pause in calendarIntervals(pauses,reference)) {
            result=result.flatMap { span->
                if(pause.end<=span.start||pause.start>=span.end)listOf(span)
                else buildList {
                    if(pause.start>span.start)add(Interval(span.start,pause.start))
                    if(pause.end<span.end)add(Interval(pause.end,span.end))
                }
            }
        }
        return result
    }
    /** Union of explicitly observed elapsed intervals only. This never treats device uptime as use. */
    data class Interval(val start:Long,val end:Long)
    fun union(intervals:List<Interval>):Long {
        require(intervals.size<=100000)
        intervals.forEach{require(it.end>=it.start)}
        var total=0L;var current:Interval?=null
        intervals.sortedBy{it.start}.forEach { next->
            val old=current
            if(old==null)current=next
            else if(next.start<=old.end)current=Interval(old.start,maxOf(old.end,next.end))
            else {total=checkedAdd(total,old);current=next}
        }
        return current?.let{checkedAdd(total,it)}?:0L
    }
    private fun checkedAdd(total:Long,interval:Interval):Long {
        val length=interval.end-interval.start
        require(length>=0&&total<=Long.MAX_VALUE-length){"INTERVAL_OVERFLOW"}
        return total+length
    }
}
