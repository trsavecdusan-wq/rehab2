package com.rehab2.security

import android.app.Activity
import android.app.AlertDialog
import android.app.Fragment
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import com.rehab2.settings.L10n
import java.util.concurrent.Executors

/** One entry point for admin/advanced checks and changes. No caller receives the stored PIN.
 * Owner recovery uses Android's credential confirmation, not a universal code or data reset.
 */
object AdminAccess {
    fun require(activity:Activity,advanced:Boolean=false,success:()->Unit) = open(activity,advanced,false,success)
    fun change(activity:Activity,advanced:Boolean=false) = open(activity,advanced,true,{})
    private fun open(activity:Activity,advanced:Boolean,change:Boolean,success:()->Unit) {
        if(activity.isFinishing||activity.isDestroyed)return
        val manager=activity.fragmentManager
        if(manager.findFragmentByTag("rehab-admin-access")!=null)return
        val fragment=AdminAccessFragment().apply {
            arguments=Bundle().apply{putString("role",if(advanced)"advanced" else "admin");putBoolean("change",change)}
            completion=success
        }
        manager.beginTransaction().add(fragment,"rehab-admin-access").commit()
    }
}

@Suppress("DEPRECATION") // Native Fragment also works on the minimal recovery Activity.
class AdminAccessFragment:Fragment() {
    companion object {private val worker=Executors.newSingleThreadExecutor();private const val OWNER_REQUEST=7281}
    internal var completion:(()->Unit)?=null
    private var dialog:AlertDialog?=null
    @Volatile private var usbCancelled=false
    private var started=false
    private var active=true
    private val windowState=AdminWindow()
    private var authorizedAt=0L
    private var ownerReset=false
    private var enrollmentStore:AdminPinStore?=null
    private val role:String get()=arguments!!.getString("role")!!
    private fun t(key:String,vararg args:Pair<String,String>)=L10n.uiText(activity,"security.pin.$key",*args)
    override fun onCreate(state:Bundle?){super.onCreate(state);if(state!=null){active=false}}
    override fun onResume(){
        super.onResume()
        if(!active){close();return}
        windowState.resume()
        if(windowState.awaitingOwner)return
        if(openOwnerForm())return
        if(!windowState.usable){close();return}
        if(!started){started=true;checkState()}
    }
    override fun onPause(){
        windowState.pause()
        if(active && !windowState.awaitingOwner)close()
        super.onPause()
    }
    override fun onDestroy(){usbCancelled=true;windowState.close();active=false;completion=null;dialog?.setOnDismissListener(null);dialog?.dismiss();dialog=null;super.onDestroy()}
    private fun close(success:Boolean=false) {
        if(!active&&fragmentManager==null)return
        usbCancelled=true
        active=false;val done=if(success && windowState.usable && isResumed)completion else null;completion=null
        windowState.close()
        enrollmentStore=null
        dialog?.setOnDismissListener(null);dialog?.dismiss();dialog=null
        fragmentManager?.beginTransaction()?.remove(this)?.commitAllowingStateLoss()
        if(activity?.isFinishing==false&&activity?.isDestroyed==false)done?.invoke()
    }
    private fun toast(key:String,vararg args:Pair<String,String>){if(active&&activity!=null)Toast.makeText(activity,t(key,*args),Toast.LENGTH_LONG).show()}
    private fun attach(value:AlertDialog) {
        dialog?.setOnDismissListener(null);dialog?.dismiss();dialog=value
        value.setOnCancelListener{close()}
        value.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        value.show()
    }
    private fun work(task:()->Any,done:(Any)->Unit) {
        val host=activity?:return
        val ticket=windowState.work()
        worker.execute {
            val result=runCatching{task()}
            host.runOnUiThread {
                if(!active||activity!==host||host.isFinishing||host.isDestroyed)return@runOnUiThread
                if(!isResumed || !windowState.finish(ticket)){close();return@runOnUiThread}
                result.onSuccess{done(it)}.onFailure{showFailure()}
            }
        }
    }
    private fun checkState(){val app=activity.applicationContext;work({AdminPinStore(app).initialized()}){if(it==true)askPin() else setupNotice()}}
    private fun setupNotice(){
        val manager=activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if(android.os.Build.VERSION.SDK_INT>=23&&!manager.isDeviceSecure){
            val app=activity.applicationContext
            work({AdminPinStore(app).firstArchive().orEmpty()}){value->
                val id=value as String
                if(id.isBlank())androidOwnerNotice() else firstOwner(id)
            }
            return
        }
        androidOwnerNotice()
    }
    private fun androidOwnerNotice(){
        attach(AlertDialog.Builder(activity).setTitle(t("setupTitle")).setMessage(t("setupHelp"))
            .setPositiveButton(t("owner")){_,_->confirmOwner()}.setNegativeButton(t("cancel")){_,_->close()}.create())
    }
    private fun firstOwner(id:String){
        val field=input().apply{
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters=arrayOf(android.text.InputFilter.LengthFilter(96))
            isSaveEnabled=false;hint=t("archiveKey")
            if(android.os.Build.VERSION.SDK_INT>=26)imeOptions=imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        val count=android.widget.TextView(activity)
        fun updateCount(){
            val n=field.text.count{it!=' '}
            count.text=t("archiveCount","n" to n.toString())
        }
        field.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){}
            override fun afterTextChanged(s:android.text.Editable?){updateCount()}
        })
        updateCount()
        val body=LinearLayout(activity).apply{
            orientation=LinearLayout.VERTICAL;setPadding(24,8,24,8);addView(field);addView(count)
        }
        val form=AlertDialog.Builder(activity).setTitle(t("setupTitle"))
            .setMessage(t("archiveHelp","id" to id.take(8))).setView(body)
            .apply { if(android.os.Build.VERSION.SDK_INT>=26)setNeutralButton(t("usbStart"),null) }
            .setPositiveButton(t("continue"),null).setNegativeButton(t("cancel")){_,_->close()}.create()
        attach(form)
        if(android.os.Build.VERSION.SDK_INT>=26)form.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            if(!active || !isResumed || !windowState.canSubmit || dialog!==form)return@setOnClickListener
            field.text.clear()
            usbOwner(id)
        }
        form.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(!active || !isResumed || !windowState.canSubmit || dialog!==form)return@setOnClickListener
            val secret=field.readSecret()
            val scratch=CharArray(64)
            val format=try{FirstOwnerArchive.checkInput(secret,scratch)}finally{scratch.fill(0.toChar())}
            if(format!=FirstOwnerArchive.Result.VALID_FORMAT){
                secret.fill(0.toChar())
                field.error=t(if(format==FirstOwnerArchive.Result.LENGTH)"archiveLength" else "archiveFormat")
                return@setOnClickListener
            }
            field.text.clear()
            field.isEnabled=false;form.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            form.setMessage(t("archiveVerifying"))
            val app=activity.applicationContext
            val store=AdminPinStore(app)
            work({store.firstOwnerResult(id,secret)}){result->
                if(result==FirstOwnerArchive.Result.VERIFIED){
                    confirmEnrollment(store)
                }else{
                    val reason=when(result){
                        FirstOwnerArchive.Result.ARCHIVE_CHANGED->"archiveChanged"
                        FirstOwnerArchive.Result.UNREADABLE->"archiveUnreadable"
                        else->"archiveRejected"
                    }
                    form.setMessage(t(reason)+"\n\n"+t("archiveHelp","id" to id.take(8)))
                    field.isEnabled=true
                    form.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true
                }
            }
        }
    }
    private fun confirmEnrollment(store:AdminPinStore){
        val form=AlertDialog.Builder(activity).setTitle(t("setupTitle")).setMessage(t("firstConsent"))
            .setNegativeButton(t("cancel")){_,_->close()}
            .setPositiveButton(t("firstConsentAction"),null).create()
        attach(form)
        form.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(!active || !isResumed || !windowState.canSubmit || dialog!==form)return@setOnClickListener
            enrollmentStore=store
            authorizedAt=android.os.SystemClock.elapsedRealtime()
            newPin()
        }
    }
    private fun usbOwner(id:String){
        val host=activity?:return
        val form=AlertDialog.Builder(host).setTitle(t("setupTitle")).setMessage(t("archiveVerifying"))
            .setNegativeButton(t("cancel")){_,_->close()}.create()
        attach(form)
        val store=AdminPinStore(host.applicationContext)
        work({
            try {
                store.beginUsb(id).use { transfer->
                    val code=transfer.code().chunked(4).joinToString(" ")
                    host.runOnUiThread {
                        if(active && isResumed && dialog===form)form.setMessage(t("usbCompare","code" to code))
                    }
                    var result:FirstOwnerArchive.Result?=null
                    while(!usbCancelled && result==null){
                        val raw=transfer.receive(android.os.SystemClock.elapsedRealtime())
                        if(raw==null){Thread.sleep(350);continue}
                        try {
                            if(!usbCancelled){
                                host.runOnUiThread {
                                    if(active && dialog===form)form.setMessage(t("archiveVerifying"))
                                }
                                result=store.firstOwnerResult(id,raw)
                            }
                        } finally {raw.fill(0.toChar())}
                    }
                    result?:FirstOwnerArchive.Result.REJECTED
                }
            } catch(_:Exception){FirstOwnerArchive.Result.UNREADABLE}
        }) { value->
            if(value==FirstOwnerArchive.Result.VERIFIED){
                confirmEnrollment(store)
            } else {
                val reason=when(value){
                    FirstOwnerArchive.Result.ARCHIVE_CHANGED->"archiveChanged"
                    FirstOwnerArchive.Result.UNREADABLE->"usbUnavailable"
                    else->"archiveRejected"
                }
                attach(AlertDialog.Builder(host).setTitle(t("setupTitle")).setMessage(t(reason))
                    .setNegativeButton(t("cancel")){_,_->close()}.create())
            }
        }
    }
    private fun showFailure(){attach(AlertDialog.Builder(activity).setTitle(t("unavailable")).setMessage(t("recoveryHelp"))
        .setPositiveButton(t("owner")){_,_->confirmOwner()}.setNegativeButton(t("cancel")){_,_->close()}.create())}
    // Keep credentials out of saved view state and immutable String objects.
    private fun EditText.readSecret()=CharArray(length()).also { text.getChars(0,it.size,it,0) }
    private fun input()=EditText(activity).apply {
        isSaveEnabled=false
        inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        setSingleLine();textSize=22f;hint="PIN"
        filters=arrayOf(android.text.InputFilter.LengthFilter(12))
        if(android.os.Build.VERSION.SDK_INT>=26)importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
    }
    private fun askPin() {
        val field=input()
        val form=AlertDialog.Builder(activity).setTitle(t(if(role=="advanced")"advancedTitle" else "title")).setView(field)
            .setPositiveButton(t("continue"),null).setNeutralButton(t("owner")){_,_->confirmOwner()}
            .setNegativeButton(t("cancel")){_,_->close()}.create()
        attach(form)
        form.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(!active || !isResumed || !windowState.canSubmit || dialog!==form)return@setOnClickListener
            form.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled=false
            val pin=field.readSecret();field.text.clear()
            form.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            val app=activity.applicationContext
            work({try{AdminPinStore(app).verify(role,pin)}finally{pin.fill('\u0000')}}) { value->
                form.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled=true
                val result=value as AdminPinStore.Result
                form.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true
                when {
                    result.accepted->{authorizedAt=android.os.SystemClock.elapsedRealtime();ownerReset=false
                        if(arguments!!.getBoolean("change"))newPin() else close(true)}
                    !result.configured->setupNotice()
                    result.waitMs>0->toast("wait","seconds" to ((result.waitMs+999)/1000).toString())
                    else->toast("wrong")
                }
            }
        }
    }
    private fun confirmOwner() {
        if(!active || !isResumed || !windowState.canSubmit){close();return}
        val manager=activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if(android.os.Build.VERSION.SDK_INT<23||!manager.isDeviceSecure){toast("deviceLockRequired");close();return}
        val intent=manager.createConfirmDeviceCredentialIntent(t("ownerTitle"),t("ownerHelp"))
        if(intent==null){toast("deviceLockRequired");close();return}
        if(!windowState.requestOwner(android.os.SystemClock.elapsedRealtime())){close();return}
        runCatching{startActivityForResult(intent,OWNER_REQUEST)}.onFailure{toast("unavailable");close()}
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=OWNER_REQUEST||!windowState.awaitingOwner||!active)return
        if(!windowState.returned(resultCode==Activity.RESULT_OK,android.os.SystemClock.elapsedRealtime())){close();return}
        if(isResumed && !openOwnerForm())close()
    }
    private fun openOwnerForm():Boolean{
        val now=android.os.SystemClock.elapsedRealtime()
        if(!windowState.takeOwner(now))return false
        authorizedAt=now;ownerReset=true;newPin()
        return true
    }
    private fun newPin() {
        val first=input();val repeat=input().apply{hint=t("repeat")}
        val body=LinearLayout(activity).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16);addView(first);addView(repeat)}
        val form=AlertDialog.Builder(activity).setTitle(t("newTitle")).setMessage(t("newHelp"))
            .setView(body).setPositiveButton(t("save"),null).setNegativeButton(t("cancel")){_,_->close()}.create()
        attach(form)
        form.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(!active || !isResumed || !windowState.canSubmit || dialog!==form)return@setOnClickListener
            if(android.os.SystemClock.elapsedRealtime()-authorizedAt>300000){toast("expired");close();return@setOnClickListener}
            val pin=first.readSecret();val confirmation=repeat.readSecret()
            val valid=PinVerifier.valid(pin)&&pin.contentEquals(confirmation);confirmation.fill('\u0000')
            if(!valid){pin.fill('\u0000');toast("format");return@setOnClickListener}
            first.text.clear();repeat.text.clear();form.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            val app=activity.applicationContext;val target=if(ownerReset)null else role
            val enrollment=enrollmentStore
            work({try{
                val store=AdminPinStore(app)
                if(enrollment!=null)enrollment.enrollFirst(pin) else store.setPin(target,pin)
                true}finally{pin.fill('\u0000')}}){toast("saved");close(true)}
        }
    }
}
