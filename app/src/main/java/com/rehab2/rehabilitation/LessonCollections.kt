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
    /** A photo with a missing reference remains available in other modes. */
    fun matchingPhotos(items:List<LearningCatalog.Item>):List<LearningCatalog.Item>{
        val known=LearningCatalog.objects.map{it.id}.toSet()
        return items.filter{it.reference in known}.distinctBy{it.reference}
    }
    fun modes(category:String,photoCount:Int):List<String>{
        require(category in LearningCatalog.categories)
        if(category=="sequence")return listOf("sequence_next")
        return LearningCatalog.modes.filter{it!="object_photo" || (category=="personal" && photoCount>=2)}
            .sortedBy{if(it=="spoken_image")0 else 1}
    }
    /** Resume exactly the same question. Do not select the correct answer or shuffle. */
    fun resumedIds(ids:List<String>,target:String):List<String>{
        require(ids.size in 2..6 && ids.distinct().size==ids.size && ids.none{it.isBlank()} && target in ids)
        if(ids.size<=3)return ids.toList()
        val distractors=ids.filterNot{it==target}.take(2)
        return ids.filter{it==target || it in distractors}
    }
    fun nextPage(total:Int,index:Int):Int{
        require(total>0 && index in 0..(total-1)/3)
        return if(index<(total-1)/3)index+1 else 0
    }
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
