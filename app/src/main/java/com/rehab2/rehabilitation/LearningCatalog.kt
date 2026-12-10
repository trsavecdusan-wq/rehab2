package com.rehab2.rehabilitation

/** Small reviewed concept set; extensions are data. Recognition is not copying or free production. */
object LearningCatalog {
    data class Item(val id:String,val sl:String,val uk:String,val glyph:String="",val asset:String="",val file:String="",val reference:String="") {
        fun word(language:String)=if(language=="uk")uk else sl
    }
    val categories=listOf("objects","letters","numbers","colors","shapes","days","date","clock","sequence","personal")
    val modes=listOf("word_image","spoken_image","image_word","same_image","object_photo")
    fun category(id:String,uk:Boolean)= (if(uk)mapOf("objects" to "Предмети","letters" to "Літери","numbers" to "Числа","colors" to "Кольори","shapes" to "Форми","days" to "Дні тижня","date" to "Дата","clock" to "Час","sequence" to "Послідовність","personal" to "Мої фотографії") else mapOf("objects" to "Predmeti","letters" to "Črke","numbers" to "Številke","colors" to "Barve","shapes" to "Oblike","days" to "Dnevi","date" to "Datum","clock" to "Ura","sequence" to "Zaporedje","personal" to "Moje fotografije"))[id]?:id
    fun mode(id:String,uk:Boolean)=(if(uk)mapOf("word_image" to "Слово → зображення","spoken_image" to "Почуте слово → зображення","image_word" to "Зображення → слово","same_image" to "Два однакові зображення","object_photo" to "Предмет → моє фото","sequence_next" to "Що далі?") else mapOf("word_image" to "Beseda → slika","spoken_image" to "Govorjena beseda → slika","image_word" to "Slika → beseda","same_image" to "Dve enaki sliki","object_photo" to "Predmet → moja fotografija","sequence_next" to "Kaj sledi?"))[id]?:id
    val objects=listOf(
        Item("water","voda","вода",asset="drink_water.png"),Item("bread","kruh","хліб",asset="breakfast_bread.png"),
        Item("fish","riba","риба",asset="food_fish.png"),Item("cheese","sir","сир",asset="food_cheese.png"),
        Item("grapes","grozdje","виноград",asset="food_grapes.png"),Item("icecream","sladoled","морозиво",asset="food_icecream.png"))
    fun items(category:String,language:String,personal:List<Item>):List<Item> = when(category) {
        "objects"->objects
        "personal"->personal
        "letters"->(if(language=="uk")listOf("А","Б","В","Г","Д","Е","Є","Ж","З","И","І","Ї") else listOf("A","B","C","Č","D","E","F","G","H","I","J","K")).mapIndexed{i,v->Item("letter_$i",v,v,v)}
        "numbers"->(1..10).map{Item("number_$it","$it","$it","$it")}
        "colors"->listOf(Item("red","rdeča","червоний","🔴"),Item("blue","modra","синій","🔵"),Item("green","zelena","зелений","🟢"),Item("yellow","rumena","жовтий","🟡"),Item("white","bela","білий","⚪"),Item("black","črna","чорний","⚫"))
        "shapes"->listOf(Item("circle","krog","коло","●"),Item("square","kvadrat","квадрат","■"),Item("triangle","trikotnik","трикутник","▲"),Item("diamond","romb","ромб","◆"))
        "days"->listOf("ponedeljek","torek","sreda","četrtek","petek","sobota","nedelja").zip(listOf("понеділок","вівторок","середа","четвер","п’ятниця","субота","неділя")).mapIndexed{i,v->Item("day_$i",v.first,v.second,if(language=="uk")v.second else v.first)}
        "date"->{val today=java.util.Calendar.getInstance();(0..5).map{i->val day=today.clone() as java.util.Calendar;day.add(java.util.Calendar.DAY_OF_MONTH,i);val text=java.text.SimpleDateFormat("dd. MM. yyyy",java.util.Locale.ROOT).format(day.time);Item("date_$i",text,text,text)}}
        "clock"->listOf("🕐","🕑","🕒","🕓","🕔","🕕").mapIndexed{i,v->Item("clock_$i","${i+1}:00","${i+1}:00",v)}
        "sequence"->listOf(Item("morning","jutro","ранок","🌅"),Item("daytime","dan","день","☀"),Item("evening","večer","вечір","🌇"),Item("night","noč","ніч","🌙"))
        else->emptyList()
    }
}
