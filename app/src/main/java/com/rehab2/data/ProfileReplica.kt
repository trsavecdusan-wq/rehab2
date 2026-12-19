package com.rehab2.data

import android.content.Context
import com.rehab2.aac.DevelopmentDrafts
import com.rehab2.aac.SharedProposal
import com.rehab2.aac.LiveReporting
import com.rehab2.aac.ScheduledReports
import com.rehab2.calls.CallContactStore
import com.rehab2.data.ProfileFields.Ref
import com.rehab2.settings.SettingsCatalog
import com.rehab2.settings.SettingsStore

/** Project a drained encrypted stream into the ordinary stores. Only
 * explicit local values seed the stream. Never infer a delete from absence. */
internal class ProfileReplica(private val c:Context,private val db:RehabDatabase,
    private val g:ProfileExchange.Grant,private val journal:ProfileJournal){
    val fields=ProfileFields(db,g.local,g.shared,g.epoch,g.version)
    private fun allowed(){
        g.requireCurrent(c)
        check(g.authorized(db))
    }
    private fun directory()=CallContactStore.read(c,g.local).also{check(!it.damaged)}.contacts
        .associateBy{CallContactStore.identity(it.iconId)}
    private val settings by lazy { SettingsStore(c,db) }
    private val returns=LessonReset(db,g.local,g.permission)
    private val locales=ReportLocales(db,g.local)
    private fun approved()=ScheduledReports.approvedLanguages(c,g.local).associateBy{
        ProfileFields.localeRef(g.shared,it)
    }
    private fun planPart(id:String):String?{
        val spec=SettingsCatalog.byId.getValue(id)
        return db.record(g.local,"state",spec.storage)?.value?.opt(spec.key)?.toString()
    }
    private fun snapshot():Map<Ref,String>{
        allowed()
        val result=linkedMapOf<Ref,String>()
        if(ProfileFields.enabled(g.version,"profile")){
            for(id in ProfileFields.preferences){
                val spec=SettingsCatalog.byId.getValue(id)
                val value=db.record(g.local,"state",spec.storage)?.value?.opt(spec.key)?:continue
                result[Ref("profile",id)]=value.toString()
            }
        }
        if(ProfileFields.enabled(g.version,"lessonReset")){
            for((field,data) in returns.entries())result[Ref("lessonReset",field)]=data
        }
        if(ProfileFields.enabled(g.version,"plan"))db.atomic{
            for(field in ProfileFields.planLimits.keys+ProfileFields.LEVELS){
                val raw=ProfileFields.planValue(field,::planPart)
                if(raw.isNotEmpty())result[Ref("plan",field)]=raw
            }
        }
        if(ProfileFields.enabled(g.version,"language")){
            val doc=com.rehab2.patient.ProfileDocument.read(c,g.local)
            for(key in ProfileFields.languages){
                val value=runCatching{ProfileFields.language(doc,key)}.getOrNull()?:continue
                if(value.isNotEmpty())result[Ref("language",key)]=value
            }
        }
        if(ProfileFields.enabled(g.version,"reportLocale")){
            for((field,recipient) in approved()){
                val lang=locales.read(recipient)?:continue
                if(lang=="sl" || lang=="uk")result[Ref("reportLocale",field)]=lang
            }
        }
        if(ProfileFields.enabled(g.version,"reporting")){
            val p=LiveReporting.reportingPrefs(c,g.local)
            for(key in ScheduledReports.defaults.keys){
                val value=p.getString("times.$key",null)?:continue
                result[Ref("reporting",key)]=ProfileFields.schedule(key,value)
            }
        }
        if(ProfileFields.enabled(g.version,"contact")){
            for((id,contact) in directory())result[Ref("contact",id)]=ProfileFields.contact(contact)
        }
        if(ProfileFields.enabled(g.version,"proposal")){
            for(row in DevelopmentDrafts.rows(c,g.local)){
                val raw=SharedProposal.encode(row)?:continue
                result[Ref("proposal",row.getString("id"))]=raw
            }
        }
        allowed()
        return result
    }

    private fun baseline(r:Ref)=when(r.kind){
        "contact"->ProfileFields.guard(directory()[r.field])
        "reportLocale"->approved()[r.field].orEmpty()
        else->""
    }
    private fun project(view:ProfileFields.View,old:String,data:String,review:String?):Boolean{
        val r=view.ref
        allowed()
        when(r.kind){
            "lessonReset"->{
                if(!returns.apply(r.field,old,data,System.currentTimeMillis(),::allowed))return false
            }
            "plan"->{
                if(r.field==ProfileFields.LEVELS && ProfileFields.levelKeys.count{planPart(it)!=null}==1)return false
                settings.projectPlan(g,r.field,old,data)
            }
            "profile"->settings.project(g,r.field,old,data)
            "language"->{
                if(com.rehab2.calls.CallNetwork.active!=null)return false
                val original=com.rehab2.patient.ProfileDocument.read(c,g.local)
                if(runCatching{ProfileFields.language(original,r.field)}.getOrNull()!=old)return false
                com.rehab2.patient.ProfileDocument.update(c,g.local,true){doc->
                    check(com.rehab2.calls.CallNetwork.active==null)
                    allowed()
                    ProfileFields.applyLanguage(doc,r.field,old,data)
                }
            }
            "reportLocale"->{
                val recipient=approved()[r.field]?:return false
                val local=locales.read(recipient)
                if(local.orEmpty()!=old || (review!=null && review!=recipient))return false
                // A pre-profile choice is local only. Do not silently override it.
                if(local==null && review==null && com.rehab2.settings.L10n.legacyLanguage(c,recipient)!=null)return false
                locales.write(recipient,local,data){
                    allowed()
                    check(approved()[r.field]==recipient)
                }
            }
            "reporting"->ScheduledReports.applyTimes(c,g.local,r.field,old,data,::allowed)
            "proposal"->if(!DevelopmentDrafts.acceptWording(c,g.local,r.field,old,data,::allowed))return false
            "contact"->{
                val before=directory()[r.field]
                if((before?.let{ProfileFields.contact(it)}?:"")!=old)return false
                val contact=ProfileFields.mergeContact(r.field,data,before,review)?:return false
                allowed()
                if(!CallContactStore.save(c,g.local,contact,before))return false
            }
            else->error("UNSUPPORTED_FIELD")
        }
        allowed()
        return true
    }
    fun coordinator()=FieldCoordinator(db,fields,journal,::allowed,::snapshot,::baseline,::project)
}
