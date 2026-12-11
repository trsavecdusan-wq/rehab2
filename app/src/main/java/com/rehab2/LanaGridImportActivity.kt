package com.rehab2

import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.*
import com.rehab2.patient.*
import java.io.File

/** Both bounded archives are validated before review. Only the final confirmation publishes state. */
class LanaGridImportActivity:com.rehab2.settings.LocalizedActivity() {
    private fun userError(error:Throwable?)=com.rehab2.settings.L10n.userErrorForUi(this,error)

    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    private fun label(item: AacItem) = AacLocalizedTextResolver.resolveLabel(item, com.rehab2.settings.L10n.ui(this))
    private lateinit var patient:String
    private lateinit var body:LinearLayout
    private lateinit var status:TextView
    private var packs=listOf<PersonalIconZip>()
    private val choices=linkedMapOf<CheckBox,PersonalIconZip.Entry>()
    private var busy=false
    @Volatile private var closed=false
    @Volatile private var cancelled=false
    private val local=registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
        if(uris.size==2&&!busy) prepare { readAll(uris.map { uri-> { contentResolver.openInputStream(uri)!! } }) }
        else if(uris.isNotEmpty())status.text=t("screen.personal.f1128a042dff")
    }
    private var exportIndex=0
    private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        if(uri!=null&&!busy) {
            busy=true
            Thread { val result=runCatching { val file=saved(exportIndex);check(PersonalIconZip.sha256(file)==HASHES[exportIndex]);contentResolver.openOutputStream(uri)!!.use{out->file.inputStream().use{it.copyTo(out)}} }
                runOnUiThread{busy=false;status.text=if(result.isSuccess)t("screen.personal.15a0d05eb4d1") else t("screen.personal.3cd72265ca61", "p0" to userError(result.exceptionOrNull()))}
            }.start()
        }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state);patient=state?.getString("patient")?:AacPatientImages.store(this).currentPatientId()
        body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,24)}
        setContentView(ScrollView(this).apply{addView(body)});header()
        status=text(t("screen.personal.ebfba56a4cd2"))
        button(t("screen.personal.273ef9111de6")){download()}
        button(t("screen.personal.db4befca4a49")){cancelled=true}
        button(t("screen.personal.970f15b6cd61")){if(!busy)prepare { readAll(HASHES.indices.map { i-> { saved(i).inputStream() } }) }}
        button(t("screen.personal.c93ad7b331aa")){if(!busy)local.launch(arrayOf("application/zip","application/octet-stream"))}
        for(i in HASHES.indices)button(t("screen.personal.23ddd9657465", "p0" to (t(if(i==0)"screen.personal.mainPackage" else "screen.personal.subPackage")).toString())){if(!busy){exportIndex=i;export.launch(NAMES[i])}}
        if(state==null&&intent.getBooleanExtra("offerLana",false))body.post{download()}
    }
    private fun owner():String? { val s=AacPatientImages.store(this);return s.confirmedSeedPatient(HASHES[0])?:s.confirmedSeedPatient(VerifiedPackageDownload.LANA_SHA256)?:s.confirmedSeedPatient(VerifiedPackageDownload.PREVIOUS_LANA_SHA256) }
    private fun identity(){check(patient==AacPatientImages.store(this).currentPatientId()){ throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.personal.2d3d0b26c128")) };check(owner()==null||owner()==patient){throw com.rehab2.settings.L10n.Failure(com.rehab2.settings.L10n.message("screen.personal.899ed125a0df"))}}
    private fun saved(i:Int)=File(noBackupFilesDir,"aac-patients/$patient/v4-packages/${HASHES[i]}.zip")
    private fun read(input:java.io.InputStream)=PersonalIconZip.read(input,File(noBackupFilesDir,"aac-patients/$patient/import-staging"))
    private fun download(){
        if(busy)return
        runCatching{identity()}.onFailure{status.text=userError(it);return}
        AlertDialog.Builder(this).setTitle(t("screen.personal.065fb0298ee5"))
            .setMessage(t("screen.personal.23cccad6561d", "p0" to (profileName()).toString(), "p1" to (patient).toString()))
            .setNegativeButton(t("screen.personal.245fb6f29e34"),null).setPositiveButton(t("screen.personal.9c3f43e665e2")){_,_->
                prepare {
                    identity();AacPatientImages.store(this).confirmSeedPatient(HASHES[0],patient)
                    val result=mutableListOf<PersonalIconZip>()
                    try { for(i in HASHES.indices){
                        val target=saved(i);target.parentFile!!.mkdirs()
                        if(!target.isFile||target.length()!=SIZES[i]||PersonalIconZip.sha256(target)!=HASHES[i]) {
                            val received=VerifiedPackageDownload().download(URLS[i],HASHES[i],SIZES[i],target.parentFile!!,{closed||cancelled},{bytes,total->runOnUiThread{if(!closed)status.text=t("screen.personal.b6ee119ee5aa", "p0" to (i+1).toString(), "p1" to (bytes*100/total).toString())}})
                            if(target.exists())check(target.delete())
                            check(received.renameTo(target)){t("screen.personal.a48b495643c2")}
                        }
                        result+=target.inputStream().use{read(it)}
                    };result } catch(e:Exception){result.forEach{it.close()};throw e}
                }
            }.show()
    }
    private fun readAll(sources:List<()->java.io.InputStream>):List<PersonalIconZip> {
        val result=mutableListOf<PersonalIconZip>()
        try { for(source in sources)result+=source().use{read(it)};return result }
        catch(e:Exception){result.forEach{it.close()};throw e}
    }
    private fun prepare(load:()->List<PersonalIconZip>){
        if(busy)return;busy=true;cancelled=false;status.text=t("screen.personal.65f733dbfbe2")
        Thread {
            var prepared=listOf<PersonalIconZip>()
            val result=runCatching {
                identity();prepared=load();check(prepared.map{it.archiveSha256}.toSet()==HASHES.toSet()){t("screen.personal.33da6ecd379c")}
                val expected=AacGridV4.nodes(this).associateBy{it.getString("id")};val entries=prepared.flatMap{it.entries}
                check(entries.size==72&&entries.map{it.candidates.singleOrNull()}.toSet()==expected.keys){t("screen.personal.a657dc536d69")}
                for(e in entries){
                    check(!closed&&!cancelled){"Preklicano."};check(e.sha256==expected.getValue(e.candidates.single()).getString("sha256"))
                    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(e.file.path,bounds)
                    check(bounds.outMimeType=="image/png"&&bounds.outWidth==e.width&&bounds.outHeight==e.height)
                    val b=BitmapFactory.decodeFile(e.file.path,BitmapFactory.Options().apply{inSampleSize=8})?:error(t("screen.personal.63357d8155fa"))
                    try {check(b.hasAlpha());val px=IntArray(b.width*b.height);b.getPixels(px,0,b.width,0,0,b.width,b.height);check(px.any{it ushr 24==0})}finally{b.recycle()}
                };identity()
                AacGridV4.previewCatalog(this,AacHomeLayout.catalog(this,AacEditorStorage.loadItems(this)))
            }
            runOnUiThread{busy=false;if(closed||result.isFailure){prepared.forEach{it.close()};if(!closed)status.text=t("screen.personal.dad90ed117a3", "p0" to userError(result.exceptionOrNull()))}else{packs.forEach{it.close()};packs=prepared;runCatching{review()}.onFailure{status.text=t("screen.personal.bdafbde6d4e9", "p0" to userError(it))}}}
        }.start()
    }
    private fun review(){
        body.removeAllViews();choices.clear();header()
        status=text(t("screen.personal.0ecc01027fef"))
        val catalog=AacGridV4.previewCatalog(this,AacHomeLayout.catalog(this,AacEditorStorage.loadItems(this))).associateBy{it.id}
        text(t("screen.personal.708696a3626f")+AacGridV4.home(this).chunked(5).joinToString("\n"){row->row.joinToString(" | "){label(catalog.getValue(it))}},18f)
        button(t("screen.personal.12ab620535c4")){choices.forEach{(c,e)->c.isChecked=e.candidates.single()!="correct_message"&&c.isEnabled}}
        for(e in packs.flatMap{it.entries}){
            val id=e.candidates.single();val item=catalog.getValue(id)
            text("${label(item)} · $id",20f)
            val images=LinearLayout(this);val old=AacPatientImages.resolve(this,item)
            for(file in listOf(old,e.file))images.addView(ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(0xffeeeeee.toInt());file?.let{setImageBitmap(BitmapFactory.decodeFile(it.path,BitmapFactory.Options().apply{inSampleSize=8}))}},LinearLayout.LayoutParams(160,160))
            images.setOnClickListener{val color=if(images.tag==true)0xffeeeeee.toInt() else 0xff35404b.toInt();images.tag=images.tag!=true;for(i in 0 until images.childCount)images.getChildAt(i).setBackgroundColor(color)}
            body.addView(images);text(t("screen.personal.17840aee5fdb", "p0" to t("screen.personal.originalNote", "note" to e.reviewNote)))
            val mode=AacGridV4.nodes(this).first{it.getString("id")==id}.getString("speech_mode")
            text(if(mode=="navigate_only")t("screen.personal.39891750ab5b") else t("screen.personal.d2fd4c603955", "p0" to (AacLocalizedTextResolver.resolveSpeakText(item,"sl")).toString(), "p1" to (AacLocalizedTextResolver.resolveSpeakText(item,"uk")).toString()))
            val choice=CheckBox(this).apply{text=t("screen.personal.66085c788d04", "p0" to (label(item)).toString(), "p1" to (id).toString());minHeight=64;isEnabled=!item.locked}
            if(id=="correct_message")choice.setOnClickListener{if(choice.isChecked){choice.isChecked=false;AlertDialog.Builder(this).setTitle(t("screen.personal.1522c249f9c2"))
                .setMessage(t("screen.personal.a2dcdcecdf13", "p0" to t("screen.personal.originalNote", "note" to e.reviewNote)))
                .setNegativeButton(t("screen.personal.a1eb6769bb6c"),null).setPositiveButton(t("screen.personal.889841cc4265")){_,_->choice.isChecked=true}.show()}}
            choices[choice]=e;body.addView(choice)
        }
        button(t("screen.personal.0d9ab9e42792")){confirm()}
    }
    private fun confirm(){
        if(busy)return
        val selected=choices.filterKeys{it.isChecked&&it.isEnabled}.values.toList()
        if(selected.isEmpty()){status.text=t("screen.personal.86bb8e5d7b05");return}
        runCatching{identity()}.onFailure{status.text=userError(it);return}
        AlertDialog.Builder(this).setTitle(t("screen.personal.0277bc22f9f2"))
            .setMessage(t("screen.personal.9e56c5c4c72b", "p0" to (profileName()).toString(), "p1" to (patient).toString(), "p2" to (selected.size).toString(), "p3" to (selected.joinToString{it.candidates.single()}).toString()))
            .setNegativeButton(t("screen.personal.245fb6f29e34"),null).setPositiveButton(t("screen.personal.a4f37489e399")){_,_->
                busy=true;status.text=t("screen.personal.7e498d4c364f")
                Thread {val result=runCatching{
                    identity();val store=AacPatientImages.store(this);store.confirmSeedPatient(HASHES[0],patient)
                    val now=AacGridV4.previewCatalog(this,AacHomeLayout.catalog(this,AacEditorStorage.loadItems(this))).associateBy{it.id}
                    check(selected.all{now[it.candidates.single()]?.locked==false}){t("screen.personal.a4a4f8fb16ce")}
                    store.importGridV4(patient,selected.associate{it.candidates.single() to it.file},selected.associate{it.candidates.single() to it.sha256}){file->val b=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=8});val ok=b!=null;b?.recycle();ok}
                };runOnUiThread{busy=false;if(!closed)result.fold({packs.forEach{it.close()};packs=emptyList();body.removeAllViews();header();status=text(t("screen.personal.f5d819df8d2f", "p0" to (selected.size).toString(), "p1" to (it.name).toString()));button(t("screen.personal.1baf330253cc")){startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK));finish()}},{status.text=t("screen.personal.2268ee766950", "p0" to userError(it))})else{packs.forEach{it.close()};packs=emptyList()}}}.start()
            }.show()
    }
    private fun profileName():String {val p=org.json.JSONObject(String(AacPatientImages.profiles(this).profileFor(patient),Charsets.UTF_8));return "${p.optString("firstName")} ${p.optString("lastName")}"}
    private fun header(){text(t("screen.personal.f56aba3f3170"),24f);text("${profileName()}\nUUID: $patient");button(t("screen.personal.85c5f3240aba")){if(!busy)finish()}}
    private fun text(s:String,size:Float=17f)=TextView(this).apply{text=s;textSize=size;setPadding(0,10,0,10);body.addView(this)}
    private fun button(s:String,f:()->Unit){body.addView(Button(this).apply{text=s;minHeight=64;setOnClickListener{f()}})}
    override fun onSaveInstanceState(out:Bundle){out.putString("patient",patient);super.onSaveInstanceState(out)}
    override fun onDestroy(){closed=true;cancelled=true;if(!busy)packs.forEach{it.close()};super.onDestroy()}
    companion object {
        val NAMES=listOf("Lana_v4_glavne_25.zip","Lana_v4_podikone_47.zip")
        val HASHES=listOf("0f2997864748e772489317c814cdecdd2d1b6f1fedc4d80076f9646bfad5a5d3","722a02d39cc7c1a83b08a73900b1329a974a1e2c0b2b17648ec02819eab4661d")
        val SIZES=listOf(31993998L,63291886L)
        val URLS=NAMES.map{"https://github.com/trsavecdusan-wq/rehab2/releases/download/v1.2.838/$it"}
    }
}
