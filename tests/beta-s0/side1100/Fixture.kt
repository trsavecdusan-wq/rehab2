package com.rehab2.aac

// Test-only projections for the two unmodified 1100 controllers.
// No real profile, starter catalog, file path, network or speech backend.
data class AacItem(
    val id: String, val sl: String, val uk: String, val symbol: String,
    val fixedTopRowPosition: Int? = null, val protectedPlacement: Boolean = false,
    val isRootItem: Boolean = true, val isHiddenUntilParent: Boolean = false
)
object AacStarterContentV1 {
    fun items(): List<AacItem> = error("The synthetic catalog must be complete")
}

object Trial {
    val fixed = listOf(
        AacItem("yes","DA","ТАК","✓"), AacItem("no","NE","НІ","↶"),
        AacItem("thank_you","HVALA","ДЯКУЮ","🙏"), AacItem("understand","RAZUMEM","РОЗУМІЮ","👍"),
        AacItem("dont_understand","NE RAZUMEM","НЕ РОЗУМІЮ","?")
    )
    val pages = mapOf(
        "home" to listOf(
            AacItem("wc","WC","ТУАЛЕТ","🚻"), AacItem("drink","PIJAČA","НАПОЇ","🥤"),
            AacItem("food","HRANA","ЇЖА","🍲"), AacItem("rest","POČITEK","ВІДПОЧИНОК","🛏"),
            AacItem("help","POMOČ","ДОПОМОГА","✋"),
            AacItem("sun","SONCE","СОНЦЕ","☀"), AacItem("rain","DEŽ","ДОЩ","🌧"),
            AacItem("snow","SNEG","СНІГ","❄"), AacItem("wind","VETER","ВІТЕР","🌬"),
            AacItem("moon","LUNA","МІСЯЦЬ","🌙"),
            AacItem("book","KNJIGA","КНИГА","📖"), AacItem("ball","ŽOGA","М’ЯЧ","⚽"),
            AacItem("pen","SVINČNIK","ОЛІВЕЦЬ","✏"), AacItem("flower","ROŽA","КВІТКА","🌷"),
            AacItem("tree","DREVO","ДЕРЕВО","🌳"),
            AacItem("dog","PES","СОБАКА","🐶"), AacItem("cat","MAČKA","КІТ","🐱"),
            AacItem("fish","RIBA","РИБА","🐟"), AacItem("bird","PTICA","ПТАХ","🐦"),
            AacItem("horse","KONJ","КІНЬ","🐴")
        ),
        "drink" to listOf(AacItem("water","VODA","ВОДА","💧"), AacItem("tea","ČAJ","ЧАЙ","🍵")),
        "water" to listOf(AacItem("cold","MRZLA","ХОЛОДНА","❄"), AacItem("warm","TOPLA","ТЕПЛА","🌡")),
        "food" to listOf(AacItem("apple","JABOLKO","ЯБЛУКО","🍎"), AacItem("bread","KRUH","ХЛІБ","🍞"))
    )
}
