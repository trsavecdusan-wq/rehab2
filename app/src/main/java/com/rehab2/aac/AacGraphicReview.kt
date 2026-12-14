package com.rehab2.aac

import com.rehab2.content.GraphicStyleStore
import org.json.JSONObject
import org.json.JSONTokener

/** Local review document is a proposal, never an activation command. No URL or file path is accepted. */
object AacGraphicReview {
    data class Proposal(val collection:String,val bindings:List<GraphicStyleStore.Binding>)
    fun parse(bytes:ByteArray,known:Set<String>):Proposal {
        require(bytes.size in 1..262144)
        val text=String(bytes,Charsets.UTF_8);require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes))
        val parser=JSONTokener(text);val root=parser.nextValue();require(root is JSONObject&&parser.nextClean()=='\u0000')
        require(root.getInt("schema")==1&&root.getString("format")=="rehab-graphic-review")
        val collection=root.getString("collection");require(collection.matches(Regex("[a-f0-9]{64}")))
        val rows=root.getJSONArray("bindings");require(rows.length() in 1..413)
        val ids=hashSetOf<String>()
        val bindings=(0 until rows.length()).map { index->
            val row=rows.getJSONObject(index);val id=row.getString("concept")
            require(id in known&&ids.add(id))
            GraphicStyleStore.Binding(id,row.getString("source"),row.getString("image"),
                row.getString("illustratedHash"),row.getString("realisticHash"))
        }
        return Proposal(collection,bindings)
    }
}
