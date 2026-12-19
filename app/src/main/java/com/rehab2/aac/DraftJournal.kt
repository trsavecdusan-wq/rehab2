package com.rehab2.aac

import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Encrypted in RehabDatabase, included in portable backup, never a sync payload.
 * A missing journal is distinguishable from an approved empty restore. A damaged
 * committed page must never cause a fallback to an older unencrypted journal. */
internal class DraftJournal(private val db:RehabDatabase,private val owner:String) {
    init { require(UUID.fromString(owner).toString()==owner) }

    private fun slot(undo:Boolean)=if(undo)"aac_draft_undo_v1" else "aac_draft_current_v1"
    private fun checkRows(values:List<JSONObject>){
        require(values.size<=200)
        val seen=HashSet<String>()
        for(row in values){
            val id=row.getString("id")
            require(id.matches(Regex("draft_[a-f0-9]{32}")) && seen.add(id))
        }
    }

    fun read(undo:Boolean):List<JSONObject>?=db.atomic {
        val key=slot(undo)
        val head=db.record(owner,"archive",key)
        if(head==null){
            check(db.record(owner,"archive","${key}_0")==null)
            return@atomic null
        }
        val pages=head.value.getInt("pages")
        val count=head.value.getInt("count")
        check(pages in 0..200 && count in pages..200)
        val result=ArrayList<JSONObject>(count)
        var size=0
        for(i in 0 until pages){
            val row=checkNotNull(db.record(owner,"archive","${key}_$i")).value
            check(row.getLong("batch")==head.revision)
            val group=row.getJSONArray("entries")
            check(group.length() in 1..count-result.size)
            for(j in 0 until group.length()){
                val item=group.getJSONObject(j)
                val bytes=item.toString().toByteArray().size
                require(bytes<=192*1024)
                size+=bytes
                require(size<=8*1024*1024)
                result.add(item)
            }
        }
        check(result.size==count)
        checkRows(result)
        result
    }

    /** A restore affects only the last approval. Appends, later rejections and
     * unrelated edits must survive it. Older snapshots have no explicit ID.
     * Refuse to guess when multiple old rows could have changed. */
    fun restored(current:List<JSONObject>,prior:List<JSONObject>):List<JSONObject> {
        checkRows(current);checkRows(prior)
        val byId=current.associateBy{it.getString("id")}
        check(prior.all{it.getString("id") in byId})
        val target=db.record(owner,"archive",slot(true))?.value?.optString("target").orEmpty()
        val before=prior.singleOrNull { row->
            val id=row.getString("id")
            if(target.isNotEmpty())id==target else !sameReview(row,byId.getValue(id))
        }?:error("AMBIGUOUS_DRAFT_RESTORE")
        val id=before.getString("id")
        val now=byId.getValue(id)
        check(now.optString("state")=="approved" || now.optBoolean("hadApproval"))
        return current.map{if(it.getString("id")==id)before else it}
    }

    companion object {
        private fun normalized(s:String)=java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFC)
            .trim().lowercase(java.util.Locale.ROOT).replace(Regex("""[\s\p{Z}]+""")," ")
        @JvmStatic fun reviewed(row:JSONObject,question:String,missing:String,reason:String):Boolean{
            if(row.optString("state") !in setOf("approved","rejected","pending"))return false
            if(question.length>2000 || missing.length>200 || reason.length>1000)return false
            return normalized(row.optString("question"))==normalized(question) &&
                normalized(row.optString("missing"))==normalized(missing) &&
                normalized(row.optString("reason"))==normalized(reason)
        }
        @JvmStatic fun sameReview(row:JSONObject,expected:JSONObject)=
            row.getString("id")==expected.getString("id") && row.toString()==expected.toString()
    }

    private fun replace(undo:Boolean,values:List<JSONObject>,target:String?=null){
        checkRows(values)
        val key=slot(undo)
        val old=db.record(owner,"archive",key)
        val rev=old?.revision?:0L
        val previous=old?.value?.getInt("pages")?:0
        check(previous in 0..200)
        if(old==null)check(db.record(owner,"archive","${key}_0")==null)
        var group=JSONArray()
        var pages=0
        var total=0
        var used=0
        fun publish(index:Int,entries:JSONArray){
            val id="${key}_$index"
            val record=db.record(owner,"archive",id)
            if(index<previous)check(record!=null && record.value.getLong("batch")==rev)
            db.put(owner,"archive",id,record?.revision?:0,
                JSONObject().put("batch",rev+1).put("entries",entries))
        }
        for(item in values){
            val bytes=item.toString().toByteArray().size
            total+=bytes
            require(bytes<=192*1024 && total<=8*1024*1024)
            if(used+bytes>192*1024){
                publish(pages++,group)
                group=JSONArray()
                used=0
            }
            group.put(item)
            used+=bytes
        }
        if(group.length()>0)publish(pages++,group)
        for(i in pages until previous)publish(i,JSONArray())
        val header=JSONObject().put("pages",pages).put("count",values.size)
        if(target!=null)header.put("target",target)
        db.put(owner,"archive",key,rev,header)
    }

    fun commit(values:List<JSONObject>,prior:List<JSONObject>?,valid:()->Boolean)=db.atomic {
        check(valid())
        if(prior!=null){
            val current=values.associateBy{it.getString("id")}
            val changed=prior.singleOrNull{old->current[old.getString("id")]?.let{!sameReview(it,old)}==true}
            replace(true,prior,changed?.getString("id"))
        }
        check(valid())
        replace(false,values)
        check(valid())
    }
}
