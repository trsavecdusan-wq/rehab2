package com.rehab2.calls

import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.rehab2.aac.LiveBackend
import com.rehab2.camera.PatientGallery
import com.rehab2.settings.L10n
import org.json.JSONObject

/** A visible, cancellable exchange, independent from a call. No automatic
 * gallery enumeration, no permanent key, no background fetch or auto-save. */
internal class GalleryExchange private constructor(
    private val a:AppCompatActivity,private val binding:String,
    private val owner:String,private val contact:CallContactStore.Contact?
){
    companion object{
        private const val FLAGS=Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE
        fun bindingId(a:AppCompatActivity)=runCatching{
            val origin=LiveBackend.url(a)
            val token=LiveBackend.deviceToken(a)
            check(origin.isNotBlank() && token.isNotBlank() && origin==LiveBackend.url(a))
            Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256")
                .digest((origin+"\u0000"+token).toByteArray(Charsets.UTF_8)),FLAGS)
        }.getOrDefault("")
        private fun visible(a:AppCompatActivity)=!a.isFinishing && !a.isDestroyed &&
            a.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && CallNetwork.active==null
        fun available(a:AppCompatActivity,owner:String)=!CallNetwork.peer(a) && CallNetwork.enabled(a) &&
            CallContactStore.patient(a)==owner && CallContactStore.contacts(a,owner).any{it.incoming}
        fun choose(a:AppCompatActivity,owner:String){
            if(!visible(a)||!available(a,owner))return
            val contacts=CallContactStore.contacts(a,owner).filter{it.incoming}
            val binding=bindingId(a)
            if(binding.isBlank())return
            val popup=AlertDialog.Builder(a).setTitle(L10n.uiText(a,"gallery.exchange.choose"))
                .setItems(contacts.map{it.name}.toTypedArray()){_,index->
                    val transfer=GalleryExchange(a,binding,owner,contacts[index])
                    if(visible(a) && transfer.allowed())transfer.start(null)
                }.setNegativeButton(L10n.uiText(a,"call.cancel"),null).create()
            popup.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            val guard=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_PAUSE)popup.dismiss()}
            a.lifecycle.addObserver(guard)
            popup.setOnDismissListener{
                a.lifecycle.removeObserver(guard)
                com.rehab2.aac.LiveCapture.uncoverMedia(a,popup)
            }
            popup.show()
            com.rehab2.aac.LiveCapture.coverMedia(a,popup)
            com.rehab2.aac.PatientHelp.attachToDialog(a,popup)
        }
        fun send(a:AppCompatActivity,binding:String,uri:Uri){
            val transfer=GalleryExchange(a,binding,CallContactStore.patient(a),null)
            if(visible(a) && transfer.allowed())transfer.start(uri)
        }
    }
    private fun text(id:String)=L10n.uiText(a,"gallery.exchange.$id")
    @Volatile private var closed=false
    @Volatile private var network:okhttp3.Call?=null
    private var window:AlertDialog?=null
    private var selected:ByteArray?=null
    private val lifecycle=LifecycleEventObserver{_,event->
        if(event==Lifecycle.Event.ON_PAUSE||event==Lifecycle.Event.ON_DESTROY)cancel()
    }
    private fun bound()=binding.isNotBlank() && binding==bindingId(a) && CallNetwork.peer(a)==(contact==null) &&
        CallContactStore.patient(a)==owner && CallNetwork.enabled(a) &&
        (contact==null || (contact.incoming && CallContactStore.still(a,owner,contact)))
    private fun allowed()=!closed && CallNetwork.active==null && bound()
    private fun cancel(){
        if(closed)return
        closed=true
        network?.cancel()
        a.lifecycle.removeObserver(lifecycle)
        window?.dismiss()
        selected?.fill(0)
        selected=null
    }
    private fun finish(result:String){
        a.runOnUiThread{
            if(!closed && visible(a) && bound()) Toast.makeText(a,text(result),Toast.LENGTH_LONG).show()
            cancel()
        }
    }
    private fun request(op:String,session:String="",field:String="",value:String=""):JSONObject{
        val body=JSONObject().put("op",op)
        if(contact!=null)body.put("contact",owner+"_"+CallContactStore.identity(contact.iconId)).put("profile",owner)
        if(session.isNotEmpty())body.put("session",session)
        if(field.isNotEmpty())body.put(field,value)
        fun authorized()=if(op=="close")bound() else allowed()
        check(authorized())
        return CallNetwork.request(a,"photo",body){call->
            network=call
            if(!authorized() || call.request().url.toString()!=LiveBackend.url(a).trimEnd('/')+"/v1/calls/photo"){call.cancel();error("EXCHANGE_CANCELLED")}
        }.also{network=null;check(authorized())}
    }
    private fun start(uri:Uri?){
        a.lifecycle.addObserver(lifecycle)
        progress(if(uri==null)"waiting" else "preparing")
        Thread{
            runCatching{
                val bytes=if(uri!=null){
                    check(uri.scheme=="content" && allowed())
                    checkNotNull(a.contentResolver.openInputStream(uri)).use{stream->
                        CallImageTransport.selected(stream){!closed && CallNetwork.active==null}
                    }
                }else receive()
                try{check(allowed());show(bytes)}catch(failure:Exception){bytes.fill(0);throw failure}
            }.onFailure{finish("failed")}
        }.start()
    }
    private fun replace(next:AlertDialog){
        window?.setOnDismissListener(null)
        window?.dismiss()
        window=next
        next.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        next.setOnDismissListener{
            if(contact!=null)com.rehab2.aac.LiveCapture.uncoverMedia(a,next)
            if(window===next)cancel()
        }
        next.show()
        if(a is com.rehab2.CallPhoneActivity)a.rememberPrompt(next)
        else {
            com.rehab2.aac.LiveCapture.coverMedia(a,next)
            com.rehab2.aac.PatientHelp.attachToDialog(a,next)
        }
    }
    private fun dialog()=AlertDialog.Builder(a)
        .setNegativeButton(L10n.uiText(a,"call.cancel")){_,_->cancel()}
    private fun progress(key:String)=replace(dialog().setMessage(text(key)).create())
    private fun receive():ByteArray{
        val pair=PhotoEnvelope.receiver()
        val open=request("open",field="publicKey",value=Base64.encodeToString(pair.public.encoded,FLAGS))
        val session=open.getString("session")
        val end=SystemClock.elapsedRealtime()+119000
        try{
            while(allowed() && SystemClock.elapsedRealtime()<end){
                val data=request("read",session).getString("payload")
                if(data.isNotEmpty()){
                    require(data.length<=330000 && allowed())
                    return PhotoEnvelope.open(session,pair.private,Base64.decode(data,FLAGS))
                }
                Thread.sleep(2500)
            }
            error("EXCHANGE_EXPIRED")
        }finally{runCatching{request("close",session)}}
    }
    private fun show(bytes:ByteArray){
        val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
        require(options.outWidth in 1..512 && options.outHeight in 1..512 && options.outMimeType in setOf("image/jpeg","image/png"))
        val bitmap=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
        a.runOnUiThread{
            if(!visible(a)||!allowed()){bitmap.recycle();bytes.fill(0);cancel();return@runOnUiThread}
            selected=bytes
            val sending=contact==null
            val image=ImageView(a).apply{setImageBitmap(bitmap);adjustViewBounds=true;maxHeight=a.resources.displayMetrics.heightPixels/2}
            val target=contact?.name?:CallIdentity.remote(a)
            val confirm=dialog().setTitle(target).setMessage(text(if(sending)"confirm" else "savePrompt"))
                .setView(image).setPositiveButton(text(if(sending)"send" else "save"),null).create()
            replace(confirm)
            if(closed)return@runOnUiThread
            confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if(window!==confirm || !visible(a) || !allowed()){cancel();return@setOnClickListener}
                selected=null
                progress("preparing")
                Thread{
                    try{
                        if(sending){
                            val offer=request("request")
                            val session=offer.getString("session")
                            val key=offer.getString("publicKey")
                            require(key.length in 360..600)
                            val encrypted=PhotoEnvelope.seal(session,Base64.decode(key,FLAGS),bytes)
                            check(request("send",session,"payload",Base64.encodeToString(encrypted,FLAGS)).getBoolean("sent"))
                            finish("sent")
                        }else{
                            PatientGallery.received(a,owner,bytes,::allowed)
                            finish("saved")
                        }
                    }catch(_:Exception){finish("failed")}finally{bytes.fill(0)}
                }.start()
            }
        }
    }
}
