package com.rehab2.aac

import org.json.JSONArray
import org.json.JSONObject

/** Share the proposed wording only. The original conversation, source
 * session, file references, prompt and authority to publish remain local. */
internal object SharedProposal {
    private val languages=listOf("sl","uk")
    private val idPattern=Regex("draft_[a-f0-9]{32}")
    private fun text(v:Any,max:Int):String{
        val s=v as String
        require(s.isNotBlank() && s.length<=max && s.none{it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069'})
        return s
    }
    fun parse(id:String,data:String):List<String>{
        require(id.matches(idPattern) && data.length in 1..16000)
        val a=JSONArray(data)
        require(a.length()==6 && a.toString()==data)
        return List(6){text(a.get(it),if(it%2==1 && it>=3)2000 else 200)}.also{
            require(it[0] in setOf("pending","rejected") && it[1] in languages)
        }
    }
    fun encode(row:JSONObject):String?{
        val state=row.optString("state")
        if(state !in setOf("pending","approved","rejected"))return null
        val base=DraftContent.base(row)
        if(base !in languages)return null
        val a=JSONArray().put(if(state=="rejected")"rejected" else "pending").put(base)
        for(lang in languages)for(field in listOf("label","speech")){
            val v=DraftContent.value(row,lang,field)
            if(v.isBlank() || v.length>(if(field=="label")200 else 2000))return null
            a.put(v)
        }
        val raw=a.toString()
        return try{parse(row.getString("id"),raw);raw}catch(_:IllegalArgumentException){null}
    }
    /** A remote proposal cannot publish an icon, bind an image or undo a
     * protected local decision. A local rejection is never silently reopened. */
    fun project(rows:List<JSONObject>,id:String,expected:String,data:String):List<JSONObject>?{
        val a=parse(id,data)
        val old=rows.firstOrNull{it.getString("id")==id}
        if(old==null){
            if(expected!="" || rows.size>=200)return null
        }else if(old.optString("state")!="pending" || old.optBoolean("hadApproval") ||
            old.has("image") || encode(old)!=expected)return null
        if(rows.any{r->r.getString("id")!=id && languages.indices.any{i->
            DraftContent.value(r,languages[i],"label").trim().equals(a[2+i*2].trim(),true)
        }})return null
        val row=if(old==null)JSONObject().put("id",id).put("question","").put("session","")
            .put("elapsedMs",0).put("createdAt",System.currentTimeMillis()).put("parent","")
            .put("missing",if(a[1]=="sl")a[2] else a[4]).put("reason","").put("motif","")
        else JSONObject(old.toString())
        row.put("state",a[0]).put("baseLanguage",a[1])
        val content=row.optJSONObject("content")?:JSONObject()
        for((i,lang) in languages.withIndex()){
            val fields=content.optJSONObject(lang)?:JSONObject()
            fields.put("label",a[2+i*2]).put("speech",a[3+i*2])
            content.put(lang,fields)
        }
        row.put("content",content).put("labelSl",a[2]).put("speechSl",a[3])
            .put("labelUk",a[4]).put("speechUk",a[5])
        check(encode(row)==data)
        return if(old==null)rows+row else rows.map{if(it===old)row else it}
    }
}
