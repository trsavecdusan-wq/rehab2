package com.rehab2.aac

import android.content.Context
import com.rehab2.settings.L10n
import java.util.Locale
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Review journal is private to one UUID. Approval never edits the bundled or legacy catalogue. */
object DevelopmentDrafts {
    private fun fail(key:String,vararg args:Pair<String,Any>):Nothing=throw L10n.Failure(L10n.message("screen.draft.$key",*args))
    private fun directory(c:Context,owner:String)=File(c.noBackupFilesDir,"live-patients/$owner/drafts").also { check(it.isDirectory||it.mkdirs()) }
    private fun owner(c:Context)=AacPatientImages.store(c).currentPatientId()
    private fun journal(c:Context,patient:String,undo:Boolean):List<JSONObject>{
        require(UUID.fromString(patient).toString()==patient)
        if(com.rehab2.data.RehabDatabase.exists(c)){
            com.rehab2.data.RehabDatabase(c).use{db->
                DraftJournal(db,patient).read(undo)?.let{return it}
            }
        }
        // Old releases used two private AtomicFiles. Never rewrite, remove or
        // fall back on a damaged encrypted record. Read legacy only before upgrade.
        val file=File(directory(c,patient),if(undo)"before-approval.json" else "journal.json")
        if(!undo&&!file.exists()&&!File(file.path+".bak").exists())return emptyList()
        val text=AtomicFile(file).openRead().use{input->
            require(input.channel.size() in 2..16L*1024*1024)
            input.bufferedReader().readText()
        }
        val array=JSONArray(text)
        require(array.length()<=200)
        return (0 until array.length()).map { array.getJSONObject(it) }
    }
    @Synchronized fun rows(c:Context,patient:String=owner(c))=journal(c,patient,false)
    private fun write(c:Context,patient:String,rows:List<JSONObject>,prior:List<JSONObject>?=null,permitted:()->Boolean={true}) {
        check(owner(c)==patient) { fail("profileChanged") }
        com.rehab2.data.RehabDatabase(c).use{db->
            DraftJournal(db,patient).commit(rows,prior){owner(c)==patient && permitted()}
        }
    }
    @Synchronized internal fun acceptWording(c:Context,patient:String,id:String,prior:String,wording:String,allowed:()->Unit):Boolean{
        allowed()
        val updated=SharedProposal.project(rows(c,patient),id,prior,wording)?:return false
        write(c,patient,updated,permitted={allowed();true})
        return true
    }
    @Synchronized fun propose(c:Context,patient:String,question:String,missing:String,reason:String,nearest:String,session:String,time:Long,permitted:()->Boolean) {
        if(owner(c)!=patient || !permitted())return
        val key=MessageDigest.getInstance("SHA-256").digest(listOf(question.trim().lowercase(),missing,reason).joinToString("\n").toByteArray()).joinToString(""){"%02x".format(it)}
        val all=rows(c,patient)
        // Rejection survives sessions; a new timestamp alone is not new evidence.
        if(all.any { it.optString("signature")==key || DraftJournal.reviewed(it,question,missing,reason) })return
        // Bounded journal; never evict approved/rejected decisions silently. Only a
        // draft in which nothing useful was found may make room for a new one.
        val spare=if(all.size>=200)all.firstOrNull{it.optString("state")=="pending" && it.optBoolean("aiNothing")}?:return else null
        val row=JSONObject().put("id","draft_"+UUID.randomUUID().toString().replace("-",""))
            .put("signature",key).put("state","pending").put("question",question.take(2000))
            .put("missing",missing.take(200)).put("reason",reason.take(1000)).put("nearest",nearest.take(200))
            .put("session",session).put("elapsedMs",time).put("createdAt",System.currentTimeMillis())
            .put("baseLanguage",L10n.ui(c)).put("parent","").put("motif","").put("labelSl","").put("labelUk","").put("speechSl","").put("speechUk","")
        write(c,patient,all.filter{it!==spare}+row,permitted=permitted)
    }
    @Synchronized fun proposeCall(c:Context,patient:String,p:JSONObject,session:String,permitted:()->Boolean) {
        if(owner(c)!=patient || !permitted())return
        val question=p.optString("question");val incomingLabels=DraftContent.values(p,"label")
        val base=DraftContent.base(p);val label=incomingLabels[base]?:incomingLabels.values.firstOrNull().orEmpty()
        if(label.isBlank())return
        val all=rows(c,patient)
        if(all.any { old->DraftContent.values(old,"label").values.any { previous->incomingLabels.values.any{it.equals(previous,true)} } || old.optString("missing").equals(label,true) })return
        propose(c,patient,question,label,p.optString("reason"),"",session,0,permitted)
        val row=rows(c,patient).firstOrNull { it.optString("question")==question && it.optString("missing")==label && it.optString("state")=="pending" }?:return
        row.put("baseLanguage",base)
        DraftContent.copyIncoming(row,p)
        save(c,patient,row,false,permitted)
        val encoded=p.optString("imageJpeg")
        if(encoded.isNotBlank() && encoded.length<=280000 && permitted())runCatching {
            val temp=File.createTempFile("draft-", ".jpg",directory(c,patient))
            try {
                temp.writeBytes(android.util.Base64.decode(encoded,android.util.Base64.DEFAULT))
                importImage(c,patient,row.getString("id"),Uri.fromFile(temp),permitted)
            } finally { temp.delete() }
        }
    }
    /** The caregiver's remark is kept until the changed draft has arrived. */
    @Synchronized fun remark(c:Context,patient:String,expected:JSONObject,text:String) {
        require(text.isNotBlank() && text.length<=1000)
        val row=JSONObject(expected.toString()).put("remark",text.trim())
        row.remove("aiNothing")
        saveReviewed(c,patient,expected,row,false)
    }
    /** Applied only to the exact draft that was sent. An edit made meanwhile wins. */
    @Synchronized internal fun applyAssistant(c:Context,patient:String,sent:JSONObject,result:JSONObject,permitted:()->Boolean) {
        val id=sent.getString("id")
        val row=rows(c,patient).firstOrNull{it.getString("id")==id}?:return
        if(!permitted() || row.optString("state")!="pending" || !DraftJournal.sameReview(row,sent))return
        if(!result.optBoolean("found")){save(c,patient,row.put("aiNothing",true),false,permitted);return}
        DraftContent.copyIncoming(row,JSONObject().put("content",result.getJSONObject("content")))
        if(row.optString("missing").isBlank() || row.has("remark"))row.put("missing",DraftContent.value(row,DraftContent.base(row),"label").take(200))
        val parent=result.optString("parent")
        if(parent.isNotBlank() && LiveSuggestions.catalog(c).any{it.id==parent})row.put("parent",parent)
        row.remove("remark");row.remove("aiNothing")
        val encoded=result.optString("imageJpeg")
        save(c,patient,row,false,permitted)
        if(encoded.isBlank() || encoded.length>280000 || !permitted())return
        val temp=File.createTempFile("draft-", ".jpg",directory(c,patient))
        try {
            temp.writeBytes(android.util.Base64.decode(encoded,android.util.Base64.DEFAULT))
            importImage(c,patient,id,Uri.fromFile(temp),permitted)
        } finally { temp.delete() }
    }
    @Synchronized fun save(c:Context,patient:String,row:JSONObject,approve:Boolean=false,permitted:()->Boolean={true}) {
        val all=rows(c,patient);check(all.any { it.getString("id")==row.getString("id") })
        val old=all.first { it.getString("id")==row.getString("id") }
        var preserve=false
        if(!approve && old.optString("state")=="approved") { preserve=true;row.put("hadApproval",true);if(row.optString("state")=="approved")row.put("state","pending") }
        if(approve) {
            for(key in listOf("missing","reason","motif"))check(row.optString(key).isNotBlank()) { fail("missingField","field" to L10n.message("draft.field.$key")) }
            val required=L10n.supported()
            for(language in required)for(field in listOf("label","speech"))check(DraftContent.value(row,language,field).isNotBlank()) {
                fail("missingLanguageField","language" to L10n.languageName(language,L10n.ui(c)),"field" to L10n.message("draft.field.$field"))
            }
            val catalog=LiveSuggestions.catalog(c).filter { it.id!=row.getString("id") }
            val labels=DraftContent.values(row,"label").values.map{it.trim().lowercase(Locale.ROOT)}.toSet()
            val duplicate=catalog.firstOrNull { item->(item.labelByLanguage.values+item.labelSl+item.labelUk.orEmpty()).any{it.trim().lowercase(Locale.ROOT) in labels} }
            check(duplicate==null) { fail("duplicate","label" to duplicate?.let{AacLocalizedTextResolver.resolveLabel(it,L10n.ui(c))}.orEmpty()) }
            check(row.optString("parent").isBlank() || catalog.any { it.id==row.optString("parent") && !it.id.startsWith("draft_") && it.id !in setOf("yes","no","dont_understand") }) { fail("invalidParent") }
            check(image(c,patient,row.getString("id"))!=null) { fail("chooseImage") }
            if(!old.optBoolean("hadApproval"))preserve=true
            DraftContent.markApprovedLanguages(row,required)
            row.put("state","approved").put("approvedAt",System.currentTimeMillis())
            row.remove("hadApproval")
        }
        write(c,patient,all.map { if(it.getString("id")==row.getString("id"))row else it },if(preserve)all else null,permitted)
    }
    @Synchronized fun restore(c:Context,patient:String) {
        check(owner(c)==patient) { fail("profileChanged") }
        val current=rows(c,patient)
        val prior=journal(c,patient,true)
        val result=com.rehab2.data.RehabDatabase(c).use{db->
            DraftJournal(db,patient).restored(current,prior)
        }
        for((i,row) in result.withIndex())if(row!==current[i] && row.optString("state")=="approved"){
            val id=row.getString("id")
            val file=row.getString("image")
            check(file.startsWith("$id-") && file.matches(Regex("draft_[a-f0-9]{32}-[a-f0-9-]{36}\\.img")))
            val image=File(directory(c,patient),file)
            check(image.isFile && image.length() in 1..8388608L)
        }
        write(c,patient,result)
    }
    /** Compare only the edited draft, so a new unrelated suggestion can arrive
     * while the administrator is checking the image and speech fields. */
    @Synchronized fun saveReviewed(c:Context,patient:String,expected:JSONObject,row:JSONObject,approve:Boolean):JSONObject{
        val id=expected.getString("id")
        require(row.getString("id")==id)
        val old=rows(c,patient).single{it.getString("id")==id}
        if(!DraftJournal.sameReview(old,expected) || old.optString("image")!=row.optString("image"))
            throw L10n.Failure(L10n.message("ui.conflict"))
        save(c,patient,row,approve)
        return JSONObject(row.toString())
    }
    @Synchronized fun importReviewed(c:Context,patient:String,expected:JSONObject,uri:Uri){
        val id=expected.getString("id")
        check(owner(c)==patient) { fail("profileChanged") }
        if(!DraftJournal.sameReview(rows(c,patient).single{it.getString("id")==id},expected))
            throw L10n.Failure(L10n.message("ui.conflict"))
        importImage(c,patient,id,uri)
    }
    @Synchronized fun importImage(c:Context,patient:String,id:String,uri:Uri,permitted:()->Boolean={true}) {
        check(permitted() && owner(c)==patient && rows(c,patient).any { it.getString("id")==id })
        val target=File(directory(c,patient),"$id-${UUID.randomUUID()}.img");val pending=File(target.path+".pending")
        try {
            c.contentResolver.openInputStream(uri)!!.use { input -> pending.outputStream().use { out ->
                val buffer=ByteArray(8192);var count=0
                while(true){val n=input.read(buffer);if(n<0)break;count+=n;check(count<=8*1024*1024){fail("imageTooLarge")};out.write(buffer,0,n)}
                out.fd.sync()
            } }
            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true };BitmapFactory.decodeFile(pending.path,bounds)
            check(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192){fail("imageUnreadable")}
            check(permitted() && owner(c)==patient)
            android.system.Os.rename(pending.path,target.path)
            val row=rows(c,patient).first { it.getString("id")==id }
            row.put("image",target.name)
            save(c,patient,row,false,permitted)
        } finally { pending.delete() }
    }
    fun image(c:Context,patient:String,id:String):File? {
        if(!id.matches(Regex("draft_[a-f0-9]{32}")))return null
        val name=rows(c,patient).firstOrNull{it.getString("id")==id}?.optString("image").orEmpty()
        if(!name.matches(Regex("draft_[a-f0-9]{32}-[a-f0-9-]{36}\\.img")))return null
        return File(directory(c,patient),name).takeIf { it.isFile&&it.length()>0 }
    }
    fun image(c:Context,id:String)=image(c,owner(c),id)
    @Synchronized fun merge(c:Context,catalog:List<AacItem>):List<AacItem> {
        val approved=runCatching { rows(c).filter { row->row.optString("state")=="approved" && row.optString("id").matches(Regex("draft_[a-f0-9]{32}")) && DraftContent.complete(row,DraftContent.approvedLanguages(row)) } }.getOrDefault(emptyList())
        val additions=approved.map(DraftContent::toItem)
        return catalog.map { item->val children=additions.filter { it.parentId==item.id }.map { it.id }
            if(children.isEmpty())item else item.copy(children=(item.children+children).distinct(),opensSubicons=true)
        }+additions
    }
}
