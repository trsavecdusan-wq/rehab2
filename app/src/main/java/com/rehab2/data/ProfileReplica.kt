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

    /** Snapshot prior to the first pull, even if the outbox takes several
     * dispatch batches. Concurrent local values cannot be shadowed on join. */
    fun capture(){
        for((r,value) in snapshot()){
            val prior=fields.read(r)
            if(prior.settled && prior.base!=value)db.atomic{
                allowed()
                fields.publish(prior,value,journal,false)
                allowed()
            }
        }
    }

    private fun project(view:ProfileFields.View,old:String,data:String):Boolean{
        val r=view.ref
        allowed()
        when(r.kind){
            "profile"->SettingsStore(c,db).project(g,r.field,old,data)
            "reporting"->ScheduledReports.applyTimes(c,g.local,r.field,old,data,::allowed)
            "proposal"->if(!DevelopmentDrafts.acceptWording(c,g.local,r.field,old,data,::allowed))return false
            "contact"->{
                val before=directory()[r.field]
                if(before!=null && (before.incoming || before.outgoing))return false
                if((before?.let{ProfileFields.contact(it)}?:"")!=old)return false
                val next=ProfileFields.decode(r.field,data)
                val contact=next.copy(iconId=before?.iconId?:next.iconId,showSymbols=before?.showSymbols?:true)
                allowed()
                if(!CallContactStore.save(c,g.local,contact,before))return false
            }
            else->error("UNSUPPORTED_FIELD")
        }
        allowed()
        return true
    }
    fun drain():Boolean{
        val live=snapshot()
        for(view in fields.unsettled()){
            val current=live[view.ref]?:""
            val target=view.choices.singleOrNull()?:continue
            if(current!=target && (current!=view.base || !project(view,current,target)))continue
            allowed()
            fields.applied(view,target)
        }
        return fields.unsettled().isEmpty()
    }

    data class Decision(val view:ProfileFields.View,val local:String)
    fun decisions():List<Decision>{
        val current=snapshot()
        return fields.unsettled().map{Decision(it,current[it.ref]?:"")}
    }
    /** Compare the protected review with both stores again before acting. */
    fun choose(decision:Decision,selected:String){
        val view=decision.view
        check(selected.isNotEmpty() && (selected==decision.local || selected in view.choices))
        check(fields.read(view.ref)==view && (snapshot()[view.ref]?:"")==decision.local)
        if(selected!=decision.local)check(project(view,decision.local,selected))
        check(snapshot()[view.ref]==selected)
        db.atomic{
            allowed()
            fields.publish(view,selected,journal,true)
            allowed()
        }
    }
}
