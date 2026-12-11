package com.rehab2.aac

import android.content.Context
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
    private fun t(c:Context,key:String,vararg args:Pair<String,String>)=com.rehab2.settings.L10n.uiText(c,"screen.draft.$key",*args)
    private fun directory(c:Context,owner:String)=File(c.noBackupFilesDir,"live-patients/$owner/drafts").also { check(it.isDirectory||it.mkdirs()) }
    private fun owner(c:Context)=AacPatientImages.store(c).currentPatientId()
    @Synchronized fun rows(c:Context,patient:String=owner(c)):List<JSONObject> {
        val file=File(directory(c,patient),"journal.json")
        if(!file.exists()&&!File(file.path+".bak").exists())return emptyList()
        val text=AtomicFile(file).openRead().bufferedReader().use { it.readText() }
        val array=JSONArray(text);return (0 until array.length()).map { array.getJSONObject(it) }
    }
    private fun write(c:Context,patient:String,rows:List<JSONObject>) {
        check(owner(c)==patient) { t(c,"profileChanged") }
        val atomic=AtomicFile(File(directory(c,patient),"journal.json"));val out=atomic.startWrite()
        try { out.write(JSONArray(rows).toString().toByteArray());atomic.finishWrite(out) } catch(e:Exception) { atomic.failWrite(out);throw e }
    }
    @Synchronized fun propose(c:Context,patient:String,question:String,missing:String,reason:String,nearest:String,session:String,time:Long) {
        if(owner(c)!=patient)return
        val key=MessageDigest.getInstance("SHA-256").digest(listOf(question.trim().lowercase(),missing,reason).joinToString("\n").toByteArray()).joinToString(""){"%02x".format(it)}
        val all=rows(c,patient)
        // Rejection survives sessions; a new timestamp alone is not new evidence.
        if(all.any { it.optString("signature")==key })return
        if(all.size>=200)return // Bounded journal; never evict approved/rejected decisions silently.
        val row=JSONObject().put("id","draft_"+UUID.randomUUID().toString().replace("-",""))
            .put("signature",key).put("state","pending").put("question",question.take(2000))
            .put("missing",missing.take(200)).put("reason",reason.take(1000)).put("nearest",nearest.take(200))
            .put("session",session).put("elapsedMs",time).put("createdAt",System.currentTimeMillis())
            .put("parent","").put("motif","").put("labelSl","").put("labelUk","").put("speechSl","").put("speechUk","")
        write(c,patient,all+row)
    }
    @Synchronized fun proposeCall(c:Context,patient:String,p:JSONObject,session:String) {
        if(owner(c)!=patient)return
        val question=p.optString("question");val label=p.optString("labelSl")
        val all=rows(c,patient)
        if(all.any { it.optString("labelSl").equals(label,true) || it.optString("missing").equals(label,true) })return
        propose(c,patient,question,label,p.optString("reason"),"",session,0)
        val row=rows(c,patient).firstOrNull { it.optString("question")==question && it.optString("missing")==label && it.optString("state")=="pending" }?:return
        for(key in listOf("labelSl","labelUk","speechSl","speechUk","motif","placementSl","meaningSl"))row.put(key,p.optString(key).take(1000))
        save(c,patient,row,false)
        val encoded=p.optString("imageJpeg")
        if(encoded.isNotBlank() && encoded.length<=280000)runCatching {
            val temp=File.createTempFile("draft-", ".jpg",directory(c,patient))
            try {
                temp.writeBytes(android.util.Base64.decode(encoded,android.util.Base64.DEFAULT))
                importImage(c,patient,row.getString("id"),Uri.fromFile(temp))
            } finally { temp.delete() }
        }
    }
    @Synchronized fun save(c:Context,patient:String,row:JSONObject,approve:Boolean=false) {
        val all=rows(c,patient);check(all.any { it.getString("id")==row.getString("id") })
        val old=all.first { it.getString("id")==row.getString("id") }
        if(!approve && old.optString("state")=="approved") { backup(c,patient);row.put("hadApproval",true);if(row.optString("state")=="approved")row.put("state","pending") }
        if(approve) {
            for(key in listOf("missing","reason","motif","labelSl","labelUk","speechSl","speechUk"))check(row.optString(key).isNotBlank()) { t(c,"missingField","field" to key) }
            val catalog=LiveSuggestions.catalog(c).filter { it.id!=row.getString("id") }
            val labels=setOf(row.getString("labelSl").trim().lowercase(),row.getString("labelUk").trim().lowercase())
            val duplicate=catalog.firstOrNull { it.labelSl.trim().lowercase() in labels || it.labelUk?.trim()?.lowercase() in labels }
            check(duplicate==null) { t(c,"duplicate","label" to duplicate?.let{AacLocalizedTextResolver.resolveLabel(it,com.rehab2.settings.L10n.ui(c))}.orEmpty()) }
            check(row.optString("parent").isBlank() || catalog.any { it.id==row.optString("parent") && !it.id.startsWith("draft_") && it.id !in setOf("yes","no","dont_understand") }) { t(c,"invalidParent") }
            check(image(c,patient,row.getString("id"))!=null) { t(c,"chooseImage") }
            if(!row.optBoolean("hadApproval"))backup(c,patient)
            row.put("state","approved").put("approvedAt",System.currentTimeMillis())
            row.remove("hadApproval")
        }
        write(c,patient,all.map { if(it.getString("id")==row.getString("id"))row else it })
    }
    private fun backup(c:Context,patient:String) {
        val dir=directory(c,patient);val target=AtomicFile(File(dir,"before-approval.json"));val out=target.startWrite()
        try { out.write(JSONArray(rows(c,patient)).toString().toByteArray());target.finishWrite(out) }catch(e:Exception){target.failWrite(out);throw e}
    }
    @Synchronized fun restore(c:Context,patient:String) {
        val text=AtomicFile(File(directory(c,patient),"before-approval.json")).openRead().bufferedReader().use { it.readText() }
        val a=JSONArray(text);write(c,patient,(0 until a.length()).map { a.getJSONObject(it) })
    }
    @Synchronized fun importImage(c:Context,patient:String,id:String,uri:Uri) {
        check(owner(c)==patient && rows(c,patient).any { it.getString("id")==id })
        val target=File(directory(c,patient),"$id-${UUID.randomUUID()}.img");val pending=File(target.path+".pending")
        try {
            c.contentResolver.openInputStream(uri)!!.use { input -> pending.outputStream().use { out ->
                val buffer=ByteArray(8192);var count=0
                while(true){val n=input.read(buffer);if(n<0)break;count+=n;check(count<=8*1024*1024){t(c,"imageTooLarge")};out.write(buffer,0,n)}
                out.fd.sync()
            } }
            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true };BitmapFactory.decodeFile(pending.path,bounds)
            check(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192){t(c,"imageUnreadable")}
            android.system.Os.rename(pending.path,target.path)
            val row=rows(c,patient).first { it.getString("id")==id };row.put("image",target.name);save(c,patient,row)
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
        val approved=runCatching { rows(c).filter { row->row.optString("state")=="approved" && row.optString("id").matches(Regex("draft_[a-f0-9]{32}")) && listOf("labelSl","labelUk","speechSl","speechUk").all { row.optString(it).isNotBlank() } } }.getOrDefault(emptyList())
        val additions=approved.map { r-> val parent=r.optString("parent").takeIf { it.isNotBlank() }
            AacItem(id=r.getString("id"),labelSl=r.getString("labelSl"),labelUk=r.getString("labelUk"),imagePath="",actionType="speak",targetPageId="",
                speakTextSl=r.getString("speechSl"),speechText=r.getString("speechSl"),speakTextUk=r.getString("speechUk"),
                labelByLanguage=mapOf("sl" to r.getString("labelSl"),"uk" to r.getString("labelUk")),
                speechTextByLanguage=mapOf("sl" to r.getString("speechSl"),"uk" to r.getString("speechUk")),
                parentId=parent,visibleUnderIds=listOfNotNull(parent),isRootItem=parent==null,isHiddenUntilParent=parent!=null,
                conceptId=r.getString("id"),userEdited=true,addsToSentence=false,speaksImmediately=true)
        }
        return catalog.map { item->val children=additions.filter { it.parentId==item.id }.map { it.id }
            if(children.isEmpty())item else item.copy(children=(item.children+children).distinct(),opensSubicons=true)
        }+additions
    }
}
