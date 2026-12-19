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
    /** Zero-based prompt and answer stay adjacent even after an adaptive start,
     * a wrap to morning, or resuming an exercise. Never read the solution aloud
     * as the question. */
    fun sequencePrompt(size:Int,target:Int):Int{
        require(size>=2 && target in 0 until size)
        return (target+size-1)%size
    }

    /** All targets and the reference must be visible before an attempt counts.
     * Each render owns its barrier. Repeated, cancelled or stale loads cannot
     * make another page ready. Skip, pause, help and exit stay independent. */
    class Presentation(private val page:Long, count:Int) {
        private val waiting=BooleanArray(count.also{require(it in 2..4)}){true}
        private var failed=false
        fun loaded(current:Long,slot:Int,ok:Boolean):Boolean {
            if(page!=current || slot !in waiting.indices || !waiting[slot])return false
            waiting[slot]=false
            failed=failed || !ok
            return ready(current)
        }
        fun ready(current:Long)=current==page && !failed && waiting.none{it}
    }

    /** A listen-and-pick card needs both the choices and an actual cue.
     * An explicit visual alternative is allowed, but never silently credits speech. */
    class Cue(private val page:Long, spoken:Boolean) {
        private var given=!spoken
        private var visible=false
        private var opened=false
        fun pictures(current:Long):Boolean{
            if(current!=page)return false
            visible=true
            return open()
        }
        fun delivered(current:Long):Boolean{
            if(current!=page)return false
            given=true
            return open()
        }
        private fun open():Boolean{
            if(!visible || !given || opened)return false
            opened=true
            return true
        }
        fun ready(current:Long)=page==current && opened
    }

    /** A TTS engine can reject a voice while retaining its previous language. */
    fun verifiedVoice(language:String,expected:String,actualLanguage:String?,actualName:String?,network:Boolean)=
        language.isNotBlank() && expected.isNotBlank() && !network &&
            language==actualLanguage && expected==actualName

    /** Bound each personal target independently without changing the source. */
    fun photoSample(width:Int,height:Int):Int? {
        if(width !in 1..16000 || height !in 1..16000 || width.toLong()*height>48000000L)return null
        var sample=1
        while(maxOf(width,height)>768*sample)sample*=2
        return sample
    }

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
    /** Older snapshots and CSV exports may specify 4..6 options. Preserve the
     * stored value on unrelated edits, but never offer it as a new choice. */
    fun settingsOptions(saved:Int):List<Int>{
        require(saved in 2..6)
        return if(saved<=3)listOf(2,3) else listOf(2,3,saved)
    }
    fun visibleCount(requested:Int,maximum:Int)=requested.coerceIn(2,maximum.coerceIn(2,3))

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
