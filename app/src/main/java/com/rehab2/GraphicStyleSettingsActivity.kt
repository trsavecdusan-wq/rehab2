package com.rehab2

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import com.rehab2.aac.*
import com.rehab2.content.GraphicStylePolicy.*
import com.rehab2.content.GraphicStyleStore
import com.rehab2.settings.L10n
import com.rehab2.ui.RehabDesign

/** Non-exported caregiver screen, reached through the existing protected personal settings. */
class GraphicStyleSettingsActivity : com.rehab2.settings.LocalizedActivity() {
    private lateinit var owner:String
    private lateinit var body:LinearLayout
    private lateinit var status:TextView
    private var snapshot:GraphicStyleStore.Snapshot?=null
    private var catalog=listOf<AacItem>()
    private var busy=false
    private var closed=false
    private var pickerOwner:String?=null
    private fun t(key:String,vararg args:Pair<String,String>)=L10n.uiText(this,"graphics.$key",*args)
    private val collectionPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val patient=pickerOwner;pickerOwner=null
        if(uri!=null&&patient==owner)work({AacSocaCollection.importUri(applicationContext,uri)}) {
            status.text=t("imported","count" to it.symbols.toString())
        }
    }
    private val reviewPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val patient=pickerOwner;pickerOwner=null
        if(uri!=null&&patient==owner)work({AacGraphicReview.parse(readReview(uri),catalog.map{it.id}.toSet())}){review(it,0)}
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        owner=AacPatientImages.store(this).currentPatientId()
        body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(16))}
        setContentView(ScrollView(this).apply{addView(body)})
        label(t("title"),24f);label(t("help"))
        status=label(t("loading"))
        button(t("import")){pickerOwner=owner;collectionPicker.launch(arrayOf("application/zip","application/octet-stream"))}
        button(t("review")){pickerOwner=owner;reviewPicker.launch(arrayOf("application/json","application/octet-stream"))}
        button(t("profile")){chooseStyle(null,false)}
        button(t("category")){chooseTarget(true)}
        button(t("icon")){chooseTarget(false)}
        button(t("restore")){
            val expected=snapshot?:return@button
            work({AacGraphicStyles.restorePrevious(applicationContext,owner,expected)}){snapshot=it;showState()}
        }
        button(t("communicator")){startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));finish()}
        button(t("back")){finish()}
        work({
            val items=AacHomeLayout.catalog(applicationContext,AacEditorStorage.loadItems(applicationContext))
            Pair(SocaBeta.catalog(applicationContext,items),AacGraphicStyles.snapshot(applicationContext,owner))
        }){catalog=it.first;snapshot=it.second;showState()}
    }
    private fun showState() {
        val value=snapshot?.state?:return
        val count=if(value.collection==SocaBeta.INDEX)SocaBeta.count(this,owner) else value.bindings.size
        status.text=t("state","count" to count.toString(),"style" to styleLabel(value.preferences.profile))
    }
    private fun styleLabel(style:Style)=t(when(style){Style.EXISTING->"existing";Style.SOCA_DRAWN_A->"drawn";Style.SOCA_PHOTO_B->"photo"})
    private fun chooseTarget(category:Boolean) {
        val parents=catalog.flatMap{listOfNotNull(it.parentId)+it.visibleUnderIds}.toSet()
        val items=catalog.filter{!category||it.id in parents||it.children.isNotEmpty()}.sortedBy{AacLocalizedTextResolver.resolveLabel(it,L10n.ui(this))}
        AlertDialog.Builder(this).setTitle(t(if(category)"category" else "icon"))
            .setItems(items.map{AacLocalizedTextResolver.resolveLabel(it,L10n.ui(this))}.toTypedArray()){_,index->chooseStyle(items[index].id,category)}
            .setNegativeButton(t("back"),null).show()
    }
    private fun chooseStyle(id:String?,category:Boolean) {
        val expected=snapshot?:return
        val styles=listOf(Style.SOCA_PHOTO_B,Style.SOCA_DRAWN_A,Style.EXISTING)
        val choices=styles.map{styleLabel(it)}+if(id!=null)listOf(t("inherit"))else emptyList()
        AlertDialog.Builder(this).setTitle(t("style")).setItems(choices.toTypedArray()){_,index->
            val old=expected.state;val cats=old.preferences.categories.toMutableMap();val icons=old.preferences.icons.toMutableMap()
            var profile=old.preferences.profile
            if(id==null)profile=styles[index]
            else {val target=if(category)cats else icons;if(index==styles.size)target.remove(id)else target[id]=styles[index]}
            if(old.bindings.isEmpty()&&(old.collection!=SocaBeta.INDEX||SocaBeta.count(this,owner)==0)){status.text=t("needReview");return@setItems}
            val proposed=GraphicStyleStore.State(owner,old.collection,true,Preferences(profile,cats,icons),old.bindings.values)
            save(expected,proposed)
        }.setNegativeButton(t("back"),null).show()
    }
    private fun review(proposal:AacGraphicReview.Proposal,index:Int) {
        if(index==proposal.bindings.size) {
            val expected=snapshot?:return
            AlertDialog.Builder(this).setTitle(t("applyTitle"))
                .setMessage(t("applyHelp","count" to proposal.bindings.size.toString()))
                .setPositiveButton(t("photo")){_,_->save(expected,GraphicStyleStore.State(owner,proposal.collection,true,
                    Preferences(Style.SOCA_PHOTO_B,emptyMap(),emptyMap()),proposal.bindings))}
                .setNegativeButton(t("back"),null).show()
            return
        }
        val binding=proposal.bindings[index]
        work({
            listOf(false,true).map { photo->
                AacGraphicStyles.previewReviewed(applicationContext,proposal.collection,binding,photo)?.let { file->
                    BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=2})
                }
            }
        }){images->
            val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(8))}
            val item=catalog.single{it.id==binding.concept}
            panel.addView(TextView(this).apply{text=AacLocalizedTextResolver.resolveLabel(item,L10n.ui(this@GraphicStyleSettingsActivity));textSize=22f})
            val row=ViewFlipper(this)
            images.forEachIndexed{i,bitmap->
                val cell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
                cell.addView(TextView(this).apply{text=t(if(i==0)"drawn" else "photo")})
                if(bitmap!=null)cell.addView(ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(RehabDesign.SURFACE);setImageBitmap(bitmap)},LinearLayout.LayoutParams(-1,dp(210)))
                else cell.addView(TextView(this).apply{text=t("fallback")})
                row.addView(cell)
            }
            row.displayedChild=1
            panel.addView(row)
            panel.addView(Button(this).apply {
                text=t("drawn")
                setOnClickListener { row.showNext();text=t(if(row.displayedChild==0)"photo" else "drawn") }
            })
            panel.addView(TextView(this).apply{text=t("protected")})
            val dialog=AlertDialog.Builder(this).setTitle(t("reviewPosition","index" to (index+1).toString(),"count" to proposal.bindings.size.toString()))
                .setView(ScrollView(this).apply{addView(panel)})
                .setPositiveButton(t("next")){_,_->review(proposal,index+1)}.setNegativeButton(t("back"),null).create()
            dialog.setOnDismissListener{images.forEach{it?.recycle()}};dialog.show()
        }
    }
    private fun readReview(uri:Uri):ByteArray {
        return requireNotNull(contentResolver.openInputStream(uri)).use{input->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(true){val n=input.read(buffer);if(n<0)break;check(out.size()+n<=262144);out.write(buffer,0,n)};out.toByteArray()
        }
    }
    private fun save(expected:GraphicStyleStore.Snapshot,proposed:GraphicStyleStore.State) {
        work({AacGraphicStyles.saveReviewed(applicationContext,owner,expected,proposed)}){snapshot=it;showState()}
    }
    private fun <T> work(action:()->T,done:(T)->Unit) {
        if(busy||closed)return;busy=true;status.text=t("loading")
        Thread {
            val result=runCatching{check(AacPatientImages.store(applicationContext).currentPatientId()==owner);action()}
            runOnUiThread {
                busy=false
                if(!closed&&!isDestroyed&&!isFinishing)result.fold({done(it)},{status.text=L10n.userErrorForUi(this,it)})
                else result.getOrNull()?.let{if(it is List<*>)it.filterIsInstance<Bitmap>().forEach(Bitmap::recycle)}
            }
        }.start()
    }
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun label(value:String,size:Float=17f)=TextView(this).apply{text=value;textSize=size;RehabDesign.text(this);setPadding(0,dp(8),0,dp(8));body.addView(this)}
    private fun button(value:String,action:()->Unit){body.addView(Button(this).apply{text=value;RehabDesign.button(this);setOnClickListener{if(!busy)action()}})}
    override fun onDestroy(){closed=true;super.onDestroy()}
}
