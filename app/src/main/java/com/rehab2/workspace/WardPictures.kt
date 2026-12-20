package com.rehab2.workspace

/** Public, text-free symbols. Never resolve a ward message to a local patient photograph. */
internal object WardPictures {
    val options = mapOf("water" to "💧", "food" to "🍽️", "toilet" to "🚻", "bed" to "🛏️")
    fun description(key:String, translate:(String)->String):String {
        val image=options[key] ?: return translate("incoming")
        return image+"   "+translate(key)
    }
}
