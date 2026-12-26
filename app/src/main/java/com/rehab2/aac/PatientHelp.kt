package com.rehab2.aac

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.rehab2.settings.L10n
import com.rehab2.ui.RehabDesign

/** Fixed emergency surface, separate from the learned catalogue and its 25 placements.
 * It speaks requests only; there is no message delivery API behind these controls.
 */
object PatientHelp {
    val ids = HelpEntry.ids
    private val dialogs = java.util.WeakHashMap<Activity, AlertDialog>()
    private val modules = setOf("GamesActivity", "LearningActivity", "MusicActivity", "LocalMusicActivity", "DrawingActivity", "AllowedAppsActivity", "CallContactsActivity", "AacCommunicatorActivity")
    private fun language(a:Activity)=if(a is com.rehab2.RecoveryActivity)L10n.recoveryLanguage(a) else AacLanguageResolver.displayLanguage(a)
    private fun label(a: Activity, key: String) = L10n.text("help.urgent.$key", language(a))

    fun button(a: Activity, action: () -> Unit = { show(a) }): Button = Button(a).apply {
        tag = "rehab-urgent-button"
        text = label(a,"title"); contentDescription = text
        RehabDesign.button(this, primary = true)
        setBackgroundColor(0xff9e251f.toInt()); setTextColor(Color.WHITE)
        val size = (36 * resources.displayMetrics.density).toInt()
        runCatching { a.assets.open("NovaRehab/icons/system/help.png").use { Drawable.createFromStream(it,null) } }
            .getOrNull()?.let { it.setBounds(0,0,size,size);setCompoundDrawables(it,null,null,null) }
        setOnClickListener { action() }
    }



    fun show(a: Activity) {
        if (a.isFinishing || a.isDestroyed || dialogs[a]?.isShowing == true) return
        val recovery=a is com.rehab2.RecoveryActivity
        val owner = if(recovery)null else AacPatientImages.store(a).currentPatientId()
        val loader = AacIconLoader()
        val speaker = if (recovery || a is com.rehab2.MainActivity) null else AacAudioPlayer(a)
        val notice=TextView(a).apply {contentDescription=label(a,"notice");text="🔊";RehabDesign.text(this);setTextColor(Color.WHITE);setPadding(8,4,8,4)}
        val fallback=if(recovery)com.rehab2.recovery.RecoverySpeech(a){notice.contentDescription=label(a,"voiceUnavailable");notice.text="🔇"} else null
        val items = AacStarterContentV1.items().associateBy { it.id }
        val localItems by lazy { AacEditorStorage.loadItems(a).associateBy { it.id } }
        fun say(id: String) {
            if (!recovery && owner != AacPatientImages.store(a).currentPatientId()) { dialogs[a]?.dismiss();return }
            val language = if(recovery)language(a) else AacLanguageResolver.readSelectedLanguageCode(a)
            val text = L10n.text("help.urgent.$id.speech",language)
            val item = items[id]
            notice.contentDescription=label(a,"notice");notice.text="🔊"
            val missing:()->Unit={
                if(dialogs[a]?.isShowing==true && notice.isAttachedToWindow &&
                    (recovery || owner==AacPatientImages.store(a).currentPatientId())){
                    notice.contentDescription=label(a,"voiceUnavailable");notice.text="🔇"
                }
            }
            if(recovery)fallback?.speak(text,language)
            else if (a is com.rehab2.MainActivity) a.speakUrgentHelp(text,language,item,missing)
            else speaker?.speakUrgentText(text,language,item,missing)
        }
        val body = LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;setPadding(8,8,8,8);setBackgroundColor(RehabDesign.SURFACE)}
        body.addView(notice)
        val grid = LinearLayout(a).apply {orientation=LinearLayout.VERTICAL}
        val dialog = AlertDialog.Builder(a).setTitle(label(a,"title")).setView(body).create()
        ids.chunked(2).forEach { pair ->
            val row=LinearLayout(a)
            pair.forEach { id ->
                val tile=LinearLayout(a).apply {
                    orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(6,6,6,6)
                    setBackgroundColor(0xff702621.toInt());isClickable=true;isFocusable=true
                    contentDescription=label(a,"$id.label");setOnClickListener {say(id)}
                }
                val image=ImageView(a).apply {scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
                val text=TextView(a).apply {this.text=label(a,"$id.label");setTextColor(Color.WHITE);textSize=18f;gravity=Gravity.CENTER;RehabDesign.label(this,3);androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this,8,12,1,android.util.TypedValue.COMPLEX_UNIT_DIP)}
                tile.addView(image,LinearLayout.LayoutParams(-1,0,1f))
                tile.addView(text,LinearLayout.LayoutParams(-1,(20*a.resources.displayMetrics.density).toInt()))
                row.addView(tile,LinearLayout.LayoutParams(0,-1,1f).apply {setMargins(3,3,3,3)})
                // Shipped symbols remain visible even if a patient catalogue cannot be read.
                items[id]?.imagePath?.let { path ->
                    runCatching {a.assets.open("NovaRehab/icons/$path").use{Drawable.createFromStream(it,null)}}
                        .getOrNull()?.let{image.setImageDrawable(it)}
                }
                if(!recovery)loader.load({
                    // Private bindings and the existing verified recovery path remain authoritative.
                    val item = localItems[id] ?: items[id]
                    item?.let { AacPatientImages.resolve(a,it) }
                }) { bitmap -> if(bitmap!=null && dialog.isShowing && owner==AacPatientImages.store(a).currentPatientId()) image.setImageBitmap(bitmap) }
            }
            grid.addView(row,LinearLayout.LayoutParams(-1,0,1f))
        }
        body.addView(grid,LinearLayout.LayoutParams(-1,0,1f))
        body.addView(Button(a).apply {RehabDesign.button(this);text="⬅ 🏠";contentDescription=label(a,"back");textSize=28f;setOnClickListener {dialog.dismiss()}})
        dialog.setOnDismissListener {loader.close();speaker?.release();fallback?.close();dialogs.remove(a)}
        dialogs[a]=dialog
        dialog.show()
        dialog.window?.setLayout((a.resources.displayMetrics.widthPixels*.94).toInt(),(a.resources.displayMetrics.heightPixels*.88).toInt())
        body.layoutParams=body.layoutParams.apply {height=ViewGroup.LayoutParams.MATCH_PARENT}
        say("urgent_help") // One tap speaks once AND exposes all six choices immediately.
    }

    fun close(a: Activity) {dialogs[a]?.dismiss()}

    fun refresh(a: Activity) {
        a.findViewById<View>(android.R.id.content)?.findViewWithTag<Button>("rehab-urgent-button")?.apply {
            text = label(a,"title");contentDescription = text
        }
    }

    fun title(a: Activity) = label(a,"title")
    fun attachToDialog(a: Activity, dialog: AlertDialog) {
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.apply {
            setOnClickListener { show(a) }
            val size=(28*resources.displayMetrics.density).toInt()
            runCatching {a.assets.open("NovaRehab/icons/system/help.png").use{Drawable.createFromStream(it,null)}}
                .getOrNull()?.let {it.setBounds(0,0,size,size);setCompoundDrawables(it,null,null,null)}
        }
    }
}
