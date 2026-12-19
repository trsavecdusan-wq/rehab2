package com.rehab2.rehabilitation

/** Temporary navigation over existing IDs. No move, copy or new progress key. */
object LessonCollections {
    private var profile=""
    private var temporary=emptyList<String>()
    private val groups=linkedMapOf(
        "objects" to listOf("personal","objects","shapes","colors"),
        "routine" to listOf("days","clock","date","sequence"),
        "symbols" to listOf("letters","numbers")
    )
    @Synchronized fun clear(){profile="";temporary=emptyList()}
    @Synchronized fun set(owner:String,items:List<String>){
        require(owner.isNotBlank() && items.all{it in LearningCatalog.categories})
        temporary=items.distinct()
        profile=owner
    }
    @Synchronized fun groups(owner:String,allowed:List<String>):Map<String,List<String>> {
        val safe=allowed.distinct().filter{it in LearningCatalog.categories}
        val result=linkedMapOf<String,List<String>>()
        if(profile==owner)result["custom"]=temporary.filter{it in safe}
        groups.forEach{(id,items)->result[id]=items.filter{it in safe}}
        result["all"]=safe
        return result.filterValues{it.isNotEmpty()}
    }
    fun <T> window(values:List<T>,page:Int):List<T>{
        require(page>=0 && page<=(values.size-1).coerceAtLeast(0)/3)
        return values.drop(page*3).take(3)
    }
}
