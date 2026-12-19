package com.rehab2.data

import com.rehab2.data.ProfileFields.Ref

/** Shared transaction logic for the Android adapters and the two-tablet
 * regression harness. The journal and applied markers use the same DB. */
internal class FieldCoordinator(private val db:RehabDatabase,val fields:ProfileFields,
    private val journal:ProfileJournal,private val allowed:()->Unit,
    private val snapshot:()->Map<Ref,String>,private val baseline:(Ref)->String,private val project:(ProfileFields.View,String,String,String?)->Boolean){
    /** Snapshot prior to the first pull, even if the outbox takes several
     * dispatch batches. Concurrent local values cannot be shadowed on join. */
    fun capture(){
        allowed()
        for((r,value) in snapshot()){
            val prior=fields.read(r)
            if(prior.settled && prior.base!=value)db.atomic{
                allowed()
                fields.publish(prior,value,journal,false)
                allowed()
            }
        }
    }

    // A destination outside this device's approved list is never actionable.
    // Keep causal history encrypted so a later revision can still be checked.
    private fun actionable()=fields.unsettled().filter{
        it.ref.kind!="reportLocale" || baseline(it.ref).isNotBlank()
    }
    fun drain():Boolean{
        allowed()
        val live=snapshot()
        for(view in actionable()){
            val current=live[view.ref]?:""
            if(view.retained.isNotEmpty())continue
            val target=view.choices.singleOrNull()?:continue
            if(current!=target){
                if(current!=view.base)continue
                allowed()
                if(!project(view,current,target,null))continue
            }
            allowed()
            fields.applied(view,target)
        }
        return actionable().isEmpty()
    }

    data class Decision(val view:ProfileFields.View,val local:String,val guard:String)
    fun decisions():List<Decision>{
        allowed()
        val current=snapshot()
        return actionable().map{Decision(it,current[it.ref]?:"",baseline(it.ref))}
    }
    /** Compare the protected review with both stores again before acting. */
    fun choose(decision:Decision,selected:String){
        allowed()
        val view=decision.view
        check(view.ref.kind!="reportLocale" || decision.guard.isNotBlank())
        check(selected.isNotEmpty() && (selected==decision.local || selected in view.choices))
        check(fields.read(view.ref)==view && (snapshot()[view.ref]?:"")==decision.local)
        allowed()
        check(baseline(view.ref)==decision.guard)
        if(selected!=decision.local)check(project(view,decision.local,selected,decision.guard))
        check(snapshot()[view.ref]==selected && (decision.guard.isEmpty() || baseline(view.ref)==decision.guard))
        db.atomic{
            allowed()
            fields.publish(view,selected,journal,true)
            allowed()
        }
    }
}
