package com.rehab2.aac

import com.rehab2.data.ReviewManifest
import org.json.JSONObject

/** Check a separate review package. Never read or write the live catalogue.
 * Names are manifest IDs, not user paths. Bytes are authenticated by ReviewedCatalog. */
internal object AacTransferReview {
    /** Header/type mismatch is different from a missing network part. Do not
     * decode media in the sync worker or infer that it plays from a signature. */
    fun matches(kind:String,head:ByteArray,length:Int)=ReviewManifest.matches(kind,head,length)
    /** Existing envelopes without a version are still byte-verifiable only. */
    fun verifiedGraph(bytes:ByteArray,resources:Map<String,String>):Boolean{
        require(bytes.size in 1..4194304)
        val text=String(bytes,Charsets.UTF_8)
        require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes) && '\u0000' !in text)
        val parser=org.json.JSONTokener(text)
        val candidate=parser.nextValue()
        require(parser.nextClean()=='\u0000')
        if(candidate !is JSONObject || !candidate.has("reviewVersion"))return false
        verify(bytes,resources)
        return true
    }
    fun verify(bytes:ByteArray,resources:Map<String,String>){
        require(bytes.size in 1..4194304)
        AacDocumentStore.validate(bytes)
        require(AacHomeLayout.ids==ReviewManifest.HOME)
        ReviewManifest.verify(bytes,resources)
    }
}
