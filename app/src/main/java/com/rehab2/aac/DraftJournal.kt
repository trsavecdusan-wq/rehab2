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

    private fun replace(undo:Boolean,values:List<JSONObject>){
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
        db.put(owner,"archive",key,rev,JSONObject().put("pages",pages).put("count",values.size))
    }

    fun commit(values:List<JSONObject>,prior:List<JSONObject>?,valid:()->Boolean)=db.atomic {
        check(valid())
        if(prior!=null)replace(true,prior)
        check(valid())
        replace(false,values)
        check(valid())
    }
}
