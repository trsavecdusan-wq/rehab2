package com.rehab2.patient

import com.rehab2.aac.*
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Select only bundled system artwork. No writable directories, file URIs,
 * user-supplied paths or network resolvers take part in this operation. */
internal object IconReference {
    val priorityIds = listOf("thank_you", "understand", "dont_understand", "pain", "cold", "hot",
        "bad", "good", "tired", "sleepy", "angry")
    val personIds = priorityIds.toSet() + setOf("wash","wash_hands","shower","brush_teeth","hair","wc","dress","undress","clothes","shoes","hungry","thirsty","food","eat","drink","water","breakfast","lunch","dinner","sleep","sit","stand","go_outside","tired", "walk", "rest", "sleepy", "need_rest", "sad", "happy", "afraid", "bad", "good",
        "feeling", "love_you", "rada_te_imam", "choose_myself", "show_you", "not_this", "not_here", "i_want",
        "cannot", "cannot_speak", "cannot_eat", "cannot_drink", "cannot_stand", "cannot_move", "cannot_understand",
        "pain", "head", "arm", "leg", "belly", "back", "chest", "throat", "chest_pain", "cannot_breathe",
        "stroke_info", "speech_difficulty", "i_understand", "give_me_time", "be_patient", "cold", "hot", "uncomfortable",
        "smoking", "music", "tv", "go_outside_with_wheelchair", "visit", "person_see", "need_help", "peace")
    private val defaults by lazy {
        AacStarterContentV1.items().filter{it.id in personIds && it.iconSource==IconSource.SYSTEM}
            .groupBy{it.id}.mapNotNull{(id,items)->items.singleOrNull()?.let{id to it}}.toMap()
    }
    fun hasReference(id:String)=defaults.containsKey(id)
    private val allowed=Regex("system/[A-Za-z0-9_-]+[.]png")
    fun candidates(id:String,male:Boolean,reviewed:Boolean):List<String>{
        val item=defaults[id]
            ?:return emptyList()
        val home=AacHomeLayout.systemImage(id).takeIf{reviewed}
        return listOfNotNull(home?.takeIf{it.startsWith("system/home824_")},
            AacAuditedIcons.variant(item,male),home,item.imagePath)
            .filter{allowed.matches(it)}.distinct().map{"NovaRehab/icons/$it"}
    }
    fun read(input:InputStream):ByteArray=input.use{stream->
        val bucket=ByteArrayOutputStream()
        val part=ByteArray(8192)
        while(true){
            val n=stream.read(part)
            if(n<0)break
            require(n>0 && bucket.size()+n<=8*1024*1024)
            bucket.write(part,0,n)
        }
        bucket.toByteArray().also{bytes->
            require(bytes.size>=24 && bytes.copyOfRange(0,8).contentEquals(byteArrayOf(-119,80,78,71,13,10,26,10)))
        }
    }
}
