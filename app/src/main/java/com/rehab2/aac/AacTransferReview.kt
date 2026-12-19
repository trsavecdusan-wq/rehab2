package com.rehab2.aac

import org.json.JSONArray
import org.json.JSONObject

/** Check a separate review package. Never read or write the live catalogue.
 * Names are manifest IDs, not user paths. Bytes are authenticated by ReviewedCatalog. */
internal object AacTransferReview {
    private val slots=AacHomeLayout.ids
    private fun token(value:Any):String {
        require(value is String && value.length in 1..160 && value.trim()==value &&
            value.none{it.isISOControl() || it in "/\\:"} && value!="." && value!="..")
        return value
    }
    private fun tokens(a:JSONArray):List<String>{
        require(a.length()<=10000)
        return List(a.length()){token(a.get(it))}.also{require(it.distinct().size==it.size)}
    }
    /** Existing envelopes without a version are still byte-verifiable only. */
    fun verifiedGraph(bytes:ByteArray,resources:Map<String,String>):Boolean{
        val candidate=org.json.JSONTokener(String(bytes,Charsets.UTF_8)).nextValue()
        if(candidate !is JSONObject || !candidate.has("reviewVersion"))return false
        verify(bytes,resources)
        return true
    }
    fun verify(bytes:ByteArray,resources:Map<String,String>){
        require(bytes.size in 1..4194304)
        AacDocumentStore.validate(bytes)
        val root=JSONObject(String(bytes,Charsets.UTF_8))
        require(root.get("reviewVersion")==1 && tokens(root.getJSONArray("home"))==slots)
        val items=root.getJSONArray("items")
        require(items.length() in 25..10000)
        val links=linkedMapOf<String,MutableSet<String>>()
        val known=hashSetOf<String>()
        val used=hashSetOf<String>()
        val pages=hashMapOf<String,MutableMap<Int,String>>()
        val jumps=hashMapOf<String,String>()
        var count=0
        fun edge(a:String,b:String){
            require(++count<=100000)
            links.getOrPut(a){linkedSetOf()}.add(b)
        }
        fun reference(id:Any,kind:String){
            val key=token(id)
            require(resources[key]==kind)
            used.add(key)
        }
        for(i in 0 until items.length()){
            val v=items.getJSONObject(i)
            val id=token(v.get("id"))
            require(known.add(id))
            if(v.has("children"))tokens(v.getJSONArray("children")).forEach{edge(id,it)}
            if(v.has("visibleUnderIds"))tokens(v.getJSONArray("visibleUnderIds")).forEach{edge(it,id)}
            if(v.has("fixedTopRowPosition")){
                val slot=v.get("fixedTopRowPosition")
                require(slot is Int && slot in 1..5 && slots[slot-1]==id)
            }
            if(v.has("placements")){
                val a=v.getJSONArray("placements")
                for(j in 0 until a.length()){
                    val pos=a.getJSONObject(j)
                    val page=token(pos.get("pageId"))
                    val slot=pos.get("position5x5")
                    require(slot is Int && slot in 1..25)
                    if(page=="page_1" || slot<=5)require(slots[slot-1]==id)
                    require(pages.getOrPut(page){hashMapOf()}.put(slot,id)==null)
                }
            }
            if(v.optString("actionType")=="open_page")jumps[id]=token(v.get("targetPageId"))
            // Explicit references. A system fallback names the same semantic ID,
            // never a writable path. Personal images may not use this fallback.
            val media=v.getJSONObject("media")
            val personal=media.get("personal")
            require(personal is Boolean)
            if(v.optString("iconSource") in setOf("CUSTOM_PHOTO","PATIENT","PATIENT_PHOTO","PLACE_PHOTO"))require(personal)
            require(media.has("image")!=media.has("builtin"))
            if(media.has("image"))reference(media.get("image"),"imageChunk")
            else require(!personal && media.get("builtin")==id)
            if(media.has("translation"))reference(media.get("translation"),"translation")
            if(media.has("speech")){
                val speech=media.getJSONObject("speech")
                for(lang in speech.keys()){
                    require(lang in setOf("sl","uk"))
                    reference(speech.get(lang),"speechChunk")
                }
            }
        }
        require(known.containsAll(slots) && used==resources.keys)
        for((id,page) in jumps)requireNotNull(pages[page]).values.forEach{edge(id,it)}
        require(known.containsAll(links.keys) && links.values.all{known.containsAll(it)})
        val pending=ArrayDeque(slots)
        val seen=hashSetOf<String>()
        while(pending.isNotEmpty()){
            val id=pending.removeFirst()
            if(seen.add(id))links[id]?.forEach{pending.addLast(it)}
        }
        require(seen==known)
    }
}
