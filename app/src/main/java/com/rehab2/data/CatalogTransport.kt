package com.rehab2.data

import android.content.Context
import android.util.Base64
import org.json.JSONObject

/** The normal background worker has read access only. Upload requires the
 * separately confirmed document and the server's designated publisher. */
internal class CatalogTransport(private val writable:Boolean,
    private val request:(JSONObject.()->Unit)->JSONObject):ReviewedCatalog.Transport {

    override fun fetch(part:ProfileDelta):ByteArray? {
        val response=request {
            put("operation","read");put("kind",part.kind);put("id",part.id)
        }
        check(response.has("value"))
        if(response.isNull("value"))return null
        val value=response.getJSONObject("value")
        check(value.getInt("v")==1)
        fun bytes(field:String):ByteArray{
            val text=value.getString(field)
            val flags=Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE
            require(text.length<=262144)
            return Base64.decode(text,flags).also{require(Base64.encodeToString(it,flags)==text)}
        }
        return bytes("nonce").also{require(it.size==12)}+bytes("ciphertext")
    }
    override fun publish(part:ProfileDelta,encrypted:ByteArray){
        check(writable && part.expected==0L && part.id==part.eventId && !part.deleted)
        fun encode(from:Int,to:Int)=Base64.encodeToString(encrypted,from,to-from,
            Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)
        val box=JSONObject().put("v",1).put("nonce",encode(0,12))
            .put("ciphertext",encode(12,encrypted.size))
        val event=JSONObject().put("id",part.id).put("kind",part.kind)
            .put("eventId",part.eventId).put("expected",0).put("deleted",false).put("value",box)
        val reply=request { put("operation","publish");put("event",event) }
        check(reply.getLong("revision")==1L)
    }

    companion object {
        fun forward(c:Context,grant:ProfileExchange.Grant,source:CatalogParcel.Document,active:()->Boolean){
            check(grant.pin.isNotBlank())
            // Read only the live consent revision before each part. Do not retain
            // this permission, the selected URI or any decrypted catalogue data.
            RehabDatabase(c).use{ db->
                fun allowed(){
                    check(active())
                    grant.requireCurrent(c)
                    check(grant.authorized(db))
                }
                val server=ProfileExchange.boundRequest(c,grant,"binding",::allowed)
                check(server.getString("shared")==grant.shared && server.getLong("epoch")==grant.epoch &&
                    server.getInt("exchangeVersion")==grant.version && server.getBoolean("ready") &&
                    server.getBoolean("stageCatalog") && server.getBoolean("canPublish"))
                val dest=CatalogTransport(true){ extra->
                    ProfileExchange.boundRequest(c,grant,"catalog",::allowed,extra)
                }
                CatalogParcel(grant.shared,grant.epoch,grant.catalog).forward(source,{
                    allowed();grant.key(c)
                },dest)
            }
        }
    }
}
