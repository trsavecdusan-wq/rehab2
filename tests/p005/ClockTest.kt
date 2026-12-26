import com.rehab2.aac.SpokenClock
fun main(){
    for(lang in listOf("sl","uk")){
        val all=(0..1439).map { SpokenClock.say(it/60,it%60,lang) }
        check(all.distinct().size==1440 && all.none { s->s.any{it.isDigit()} })
    }
    check(SpokenClock.say(18,42,"sl")=="Ura je osemnajst in dvainštirideset minut.")
    check(SpokenClock.say(0,0,"sl")=="Ura je polnoč.")
    check(SpokenClock.say(0,5,"sl")=="Ura je polnoč in pet minut.")
    check(SpokenClock.say(18,0,"sl")=="Ura je osemnajst.")
    check(SpokenClock.say(18,42,"uk")=="Зараз вісімнадцята година і сорок дві хвилини.")
    for(i in 1..59){
        val sl=when(i){1->"minuta";2->"minuti";3,4->"minute";else->"minut"}
        check(SpokenClock.say(0,i,"sl").endsWith(" $sl."))
    }
}
