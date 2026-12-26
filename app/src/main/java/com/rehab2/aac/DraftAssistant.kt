package com.rehab2.aac

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

/** Fills pictures, words and place of pending drafts. Approval stays with the caregiver. */
object DraftAssistant {
    private val io=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private val queued=java.util.concurrent.atomic.AtomicBoolean()
    enum class Stage { READY, WORKING, WAITING, NOTHING }

    private fun complete(c:Context,owner:String,row:JSONObject)=row.optString("motif").isNotBlank() &&
        DraftContent.complete(row,com.rehab2.settings.L10n.supported()) &&
        DevelopmentDrafts.image(c,owner,row.getString("id"))!=null
    fun stage(c:Context,owner:String,row:JSONObject):Stage=when{
        row.optBoolean("aiNothing") && row.optString("remark").isBlank()->Stage.NOTHING
        row.optString("remark").isBlank() && complete(c,owner,row)->Stage.READY
        queued.get()->Stage.WORKING
        else->Stage.WAITING
    }
    /** Bounded: at most five drafts in one pass, oldest remark first. A failed pass can be repeated. */
    fun run(c:Context,owner:String,permitted:()->Boolean,changed:()->Unit={}) {
        val app=c.applicationContext
        if(!queued.compareAndSet(false,true))return
        io.execute {
            try {
                fun allowed()=runCatching{permitted() && AacPatientImages.store(app).currentPatientId()==owner &&
                    com.rehab2.calls.CallNetwork.peer(app).not()}.getOrDefault(false)
                val open=DevelopmentDrafts.rows(app,owner).filter{it.optString("state")=="pending" && stage(app,owner,it) in setOf(Stage.WORKING,Stage.WAITING)}
                for(row in open.sortedBy{it.optString("remark").isBlank()}.take(5)) {
                    if(!allowed())break
                    val result=LiveBackend.request(app,"/v1/drafts",body(app,owner,row),track=false,onCall={if(!allowed())it.cancel()})
                    if(!allowed())break
                    DevelopmentDrafts.applyAssistant(app,owner,row,result,::allowed)
                    main.post(changed)
                }
            } catch(_:Exception) { /* Offline or an older server: the draft waits unchanged. */ }
            finally { queued.set(false);main.post(changed) }
        }
    }
    private fun body(c:Context,owner:String,row:JSONObject):JSONObject {
        val language=com.rehab2.settings.L10n.ui(c)
        val catalog=LiveSuggestions.catalog(c)
        val own=DraftContent.values(row,"label").values.toSet()
        val labels=(DevelopmentDrafts.rows(c,owner).filter{it.getString("id")!=row.getString("id")}.flatMap{DraftContent.values(it,"label").values}+
            catalog.flatMap{listOfNotNull(it.labelSl,it.labelUk)}).filter{it.isNotBlank() && it !in own}.distinct().take(400).map{it.take(160)}
        // Only existing caregiver-visible menus. yes/no and other drafts are never a parent.
        val menus=catalog.filter{it.activeForPatient && it.children.isNotEmpty() && !it.id.startsWith("draft_") && it.id !in ReactionRules.answers}
            .distinctBy{it.id}.take(60).map{JSONObject().put("id",it.id.take(80)).put("label",AacLocalizedTextResolver.resolveLabel(it,language).take(160))}
        val result=JSONObject().put("question",row.optString("question")).put("missing",row.optString("missing"))
            .put("remark",row.optString("remark")).put("catalog",JSONArray(labels)).put("menus",JSONArray(menus))
            .put("hasImage",DevelopmentDrafts.image(c,owner,row.getString("id"))!=null)
        if(own.isNotEmpty())result.put("current",DraftContent.canonical(row))
        return result
    }
}
