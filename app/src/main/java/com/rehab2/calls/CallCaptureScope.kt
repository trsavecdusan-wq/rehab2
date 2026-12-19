package com.rehab2.calls

/** A view is tied to one call. A consent generation can be retired but never reused. */
class CallCaptureScope(private val session:String) {
    private var latest=-1L
    private var retired=-1L
    private var closed=false

    @Synchronized fun observe(id:String,epoch:Long,both:Boolean,local:Boolean):Boolean {
        if(closed)return false
        if(id!=session||epoch<0L||epoch<latest){
            retired=latest
            return false
        }
        latest=epoch
        if(!both||!local)retired=epoch
        return epoch>retired
    }

    @Synchronized fun permits(id:String,epoch:Long,local:Boolean):Boolean {
        if(!local||id!=session)retired=latest
        return !closed&&local&&id==session&&epoch==latest&&epoch>retired
    }

    @Synchronized fun close(){closed=true}
}

/** A transcript can cross an asynchronous boundary only under its original
 * consent. Rows without evidence can still deliver a metadata-only report. */
object ReviewPermission {
    fun permits(original:String,current:String,stopped:Boolean):Boolean =
        !stopped && original.isNotBlank() && original==current
    fun maySend(id:String,stamp:String?,current:String):Boolean {
        if(id.startsWith("missed-") || id.startsWith("call-test-"))return true
        if(!id.startsWith("call-"))return false
        if(stamp=="metadata")return true
        return stamp!=null && permits(stamp,current,false)
    }
}
