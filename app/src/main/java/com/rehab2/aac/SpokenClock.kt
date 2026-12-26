package com.rehab2.aac

object SpokenClock {
    private val sl = "nič ena dve tri štiri pet šest sedem osem devet deset enajst dvanajst trinajst štirinajst petnajst šestnajst sedemnajst osemnajst devetnajst".split(' ')
    private val uk = "нуль одна дві три чотири п’ять шість сім вісім дев’ять десять одинадцять дванадцять тринадцять чотирнадцять п’ятнадцять шістнадцять сімнадцять вісімнадцять дев’ятнадцять".split(' ')
    private val hours = "нульова перша друга третя четверта п’ята шоста сьома восьма дев’ята десята одинадцята дванадцята тринадцята чотирнадцята п’ятнадцята шістнадцята сімнадцята вісімнадцята дев’ятнадцята двадцята".split(' ')
    private fun number(n:Int, ukrainian:Boolean):String {
        val words=if(ukrainian) uk else sl
        if(n<20)return words[n]
        val t=n/10-2
        val unit=n%10
        if(ukrainian)return listOf("двадцять","тридцять","сорок","п’ятдесят")[t]+if(unit==0) "" else " "+words[unit]
        return (if(unit==0) "" else (if(unit==2)"dva" else words[unit])+"in")+listOf("dvajset","trideset","štirideset","petdeset")[t]
    }
    fun say(h:Int,m:Int,language:String):String {
        require(h in 0..23 && m in 0..59)
        if(language=="uk"){
            val hour=if(h<=20)hours[h] else "двадцять "+hours[h-20]
            val suffix=when {m in 11..14->"хвилин";m%10==1->"хвилина";m%10 in 2..4->"хвилини";else->"хвилин"}
            return "Зараз $hour година"+(if(m==0) "" else " і "+number(m,true)+" "+suffix)+"."
        }
        val suffix=when(m){1->"minuta";2->"minuti";3,4->"minute";else->"minut"}
        return "Ura je "+(if(h==0)"polnoč" else number(h,false))+(if(m==0) "" else " in "+number(m,false)+" "+suffix)+"."
    }
}
