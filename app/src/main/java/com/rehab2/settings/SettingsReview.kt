package com.rehab2.settings

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Local reviewer labels partition progress; they are not authenticated professional identities. */
data class SettingsReview(val owner:String,val reviewer:String,val catalog:String,val revision:Long,val sequence:Long,
    val index:Int,val reviewed:Set<String>,val skipped:Set<String>,val transactions:List<String>,val stopped:Boolean) {
    fun json()=JSONObject().put("schema",1).put("owner",owner).put("reviewer",reviewer).put("catalog",catalog)
        .put("revision",revision).put("sequence",sequence).put("index",index).put("reviewed",JSONArray(reviewed.toList()))
        .put("skipped",JSONArray(skipped.toList())).put("transactions",JSONArray(transactions)).put("stopped",stopped)
    fun mark(ids:List<String>,skip:Boolean,newRevision:Long,transaction:String):SettingsReview {
        require(index in ids.indices&&newRevision>=revision)
        if(transaction.isNotEmpty())require(UUID.fromString(transaction).toString()==transaction)
        val key=ids[index]
        return copy(revision=newRevision,index=minOf(index+1,ids.lastIndex),
            reviewed=if(skip)reviewed-key else reviewed+key,skipped=if(skip)skipped+key else skipped-key,
            transactions=if(transaction.isEmpty())transactions else (transactions+transaction).distinct(),stopped=index==ids.lastIndex)
    }
    fun remaining(ids:List<String>)=ids.filter{it !in reviewed&&it !in skipped}
    companion object {
        fun validReviewer(id:String)=id=="local"||runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false)
        fun fresh(owner:String,reviewer:String,catalog:String,revision:Long,sequence:Long=0):SettingsReview {
            require(UUID.fromString(owner).toString()==owner&&validReviewer(reviewer)&&revision>=0&&sequence>=0)
            return SettingsReview(owner,reviewer,catalog,revision,sequence,0,emptySet(),emptySet(),emptyList(),false)
        }
        fun read(value:JSONObject,owner:String,reviewer:String,ids:List<String>):SettingsReview {
            require(value.getInt("schema")==1&&value.getString("owner")==owner&&value.getString("reviewer")==reviewer)
            val base=fresh(owner,reviewer,value.getString("catalog"),value.getLong("revision"),value.getLong("sequence"))
            fun list(key:String,max:Int):List<String>{val a=value.getJSONArray(key);require(a.length()<=max);return (0 until a.length()).map{a.getString(it)}.also{require(it.distinct().size==it.size)}}
            val reviewed=list("reviewed",ids.size).toSet();val skipped=list("skipped",ids.size).toSet()
            require((reviewed+skipped).all{it in ids}&&reviewed.intersect(skipped).isEmpty())
            val transactions=list("transactions",1000);transactions.forEach{require(UUID.fromString(it).toString()==it)}
            val index=value.getInt("index");require(index in ids.indices)
            return base.copy(index=index,reviewed=reviewed,skipped=skipped,transactions=transactions,stopped=value.getBoolean("stopped"))
        }
    }
}
