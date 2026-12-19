package com.rehab2.settings

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

/** Same database/record as existing editors. Audit and values commit or roll back together. */
class SettingsStore(private val c:Context,val db:RehabDatabase):java.io.Closeable {
    init {L10n.init(c)}
    data class Snapshot(val owner:String,val revision:Long,val values:JSONObject)
    fun read(owner:String):Snapshot = db.atomic {
        require(UUID.fromString(owner).toString()==owner)
        MirrorConfiguration.migrate(c,db,owner)
        ModuleConfiguration.migrate(c,db,owner)
        val records=db.list(owner,"state").associateBy{it.id}
        val defaults=SettingsCatalog.defaults(c,owner)
        // Retain legacy extensions, but never let another record shadow a registered key.
        records["learning_settings"]?.value?.let{v->v.keys().forEach{key->if(SettingsCatalog.all.none{it.key==key})defaults.put(key,v.get(key))}}
        SettingsCatalog.all.forEach{s->records[s.storage]?.value?.opt(s.key)?.let{defaults.put(s.key,it)}}
        // Rows are only updated, never deleted. Their sum is a monotonic revision of
        // the whole catalog; the old single-record catalog retains its revision.
        val revision=SettingsCatalog.all.map{it.storage}.distinct().fold(0L){total,id->
            val revision=records[id]?.revision?:0L;require(revision>=0&&total<=Long.MAX_VALUE-revision){"REVISION_OVERFLOW"};total+revision}
        Snapshot(owner,revision,defaults)
    }
    fun history(owner:String)=db.list(owner,"observation").filter{it.value.optString("module")=="settings_audit"}.sortedBy{it.value.optLong("at")}
    private fun canonical(v:Any)=v.toString()
    fun save(owner:String,expected:Long,values:Map<String,String>,source:String,role:String,reason:String="",transaction:String=UUID.randomUUID().toString()):String =
        commit(owner,expected,values,source,role,reason,transaction,null)
    /** Sync is not a PIN session. This entry point receives only one validated
     * patient setting from the currently installed grant, never a role string. */
    internal fun project(g:com.rehab2.data.ProfileExchange.Grant,id:String,prior:String,raw:String)=db.atomic{
        g.requireCurrent(c)
        require(g.authorized(db) && com.rehab2.data.ProfileFields.enabled(g.version,"profile"))
        com.rehab2.data.ProfileFields.validate("profile",id,raw)
        val spec=SettingsCatalog.byId.getValue(id)
        check(spec.scope=="patient" && spec.importable && !spec.sensitive)
        val before=read(g.local)
        check((db.record(g.local,"state",spec.storage)?.value?.opt(spec.key)?.toString()?:"")==prior)
        commit(g.local,before.revision,mapOf(id to raw),"profile_sync","profile_sync","",UUID.randomUUID().toString(),null,g)
        g.requireCurrent(c)
        check(g.authorized(db))
    }
    internal fun projectPlan(g:com.rehab2.data.ProfileExchange.Grant,field:String,prior:String,raw:String)=db.atomic{
        val policy=com.rehab2.data.ProfileFields
        g.requireCurrent(c)
        require(g.authorized(db) && policy.enabled(g.version,"plan"))
        val changes=policy.planChanges(field,raw)
        val before=read(g.local)
        val stored=changes.keys.associateWith{id->
            val spec=SettingsCatalog.byId.getValue(id)
            check(spec.scope=="patient" && spec.importable && !spec.sensitive)
            db.record(g.local,"state",spec.storage)?.value?.opt(spec.key)?.toString()
        }
        check(stored.values.none{it==null} || stored.values.all{it==null})
        check(policy.planValue(field){stored[it]}==prior)
        commit(g.local,before.revision,changes,"profile_sync","profile_sync","",UUID.randomUUID().toString(),null,g)
        g.requireCurrent(c)
        check(g.authorized(db))
    }
    private fun commit(owner:String,expected:Long,values:Map<String,String>,source:String,role:String,reason:String,transaction:String,extensions:JSONObject?,sync:com.rehab2.data.ProfileExchange.Grant?=null):String = db.atomic {
        if(sync==null){
            require(role=="local_pin"){"ACCESS_DENIED"}
            require(source in setOf("manual","csv","template","rollback","guide","legacy_editor"))
        }else {
            val policy=com.rehab2.data.ProfileFields
            require(sync.local==owner && source=="profile_sync" && role==source && extensions==null)
            val only=values.keys.singleOrNull()
            if(only!=null && only in policy.preferences){
                require(policy.enabled(sync.version,"profile"))
                policy.validate("profile",only,values.getValue(only))
            }else{
                require(policy.enabled(sync.version,"plan"))
                val field=only?:policy.LEVELS
                val raw=policy.planValue(field){values[it]}
                require(policy.planChanges(field,raw)==values)
            }
        }
        require(reason.length<=1000&&UUID.fromString(transaction).toString()==transaction)
        val prior=db.list(owner,"observation").firstOrNull{it.id=="settings_$transaction"}
        val request=JSONObject().apply{values.toSortedMap().forEach{(key,value)->put(key,value)}}.toString()
        if(prior!=null){check(prior.value.getString("request")==request&&prior.value.getString("source")==source){"TRANSACTION_CONFLICT"};return@atomic transaction}
        val before=read(owner);check(before.revision==expected){"REVISION_CONFLICT"}
        val next=JSONObject(before.values.toString());val changes=JSONArray()
        values.forEach{(id,raw)->val spec=SettingsCatalog.byId[id]?:error("UNKNOWN_SETTING:$id")
            check((if(sync==null)role in spec.roles else spec.scope=="patient" && spec.id in values)&&!spec.sensitive&&spec.importable){"ACCESS_DENIED"}
            val parsed=spec.parse(raw);val stored=if(spec.key=="suggestionMinutes")parsed.toString().toInt() else parsed
            if(spec.kind==SettingsCatalog.Kind.DATE&&raw.isNotEmpty())require(raw<=com.rehab2.patient.PatientDates.today()){"FUTURE_SOURCE_DATE"}
            if(canonical(next.get(spec.key))!=canonical(stored) || (sync!=null && db.record(owner,"state",spec.storage)?.value?.has(spec.key)!=true)){
                changes.put(JSONObject().put("id",id).put("before",next.get(spec.key)).put("after",stored));next.put(spec.key,stored)
            }
        }
        var extensionChanged=false
        extensions?.keys()?.forEach{key->check(SettingsCatalog.all.none{it.key==key});if(!next.has(key)||next.get(key).toString()!=extensions.get(key).toString()){extensionChanged=true;next.put(key,extensions.get(key))}}
        if(changes.length()==0&&!extensionChanged)return@atomic ""
        // Encrypted pre-change copy is in the same transaction, before modifying the source of truth.
        db.put(owner,"state","settings_backup_$transaction",0,JSONObject().put("catalog",SettingsCatalog.VERSION).put("revision",before.revision).put("values",before.values))
        val records=db.list(owner,"state").associateBy{it.id}
        val affected=(0 until changes.length()).map{SettingsCatalog.byId.getValue(changes.getJSONObject(it).getString("id")).storage}.toMutableSet()
        if(extensionChanged)affected.add("learning_settings")
        require(before.revision<=Long.MAX_VALUE-affected.size){"REVISION_OVERFLOW"}
        for(storage in affected) {
            val old=records[storage];val value=JSONObject(old?.value?.toString()?:"{}")
            SettingsCatalog.all.filter{it.storage==storage && (sync==null || it.id in values)}.forEach{s->value.put(s.key,next.get(s.key))}
            if(storage=="learning_settings")extensions?.keys()?.forEach{value.put(it,extensions.get(it))}
            db.put(owner,"state",storage,old?.revision?:0L,value)
        }
        val revision=before.revision+affected.size
        val version=runCatching{c.packageManager.getPackageInfo("com.rehab2",0).versionName}.getOrNull().orEmpty()
        db.put(owner,"observation","settings_$transaction",0,JSONObject().put("module","settings_audit").put("schema",1).put("catalog",SettingsCatalog.VERSION)
            .put("transaction",transaction).put("at",System.currentTimeMillis()).put("clock","device_unverified").put("actor","unknown").put("role",role)
            .put("device",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL).put("apk",version).put("source",source).put("reason",reason)
            .put("beforeRevision",before.revision).put("afterRevision",revision).put("changes",changes).put("extensionChanged",extensionChanged).put("request",request).put("mail","NOT_ENABLED"))
        transaction
    }
    /** Existing protected editor routes through the same transaction; an unverified person's name is never fabricated. */
    fun saveLegacy(owner:String,value:JSONObject) = db.atomic {
        val snapshot=read(owner)
        val fields=SettingsCatalog.all.filter{it.storage=="learning_settings"}.associate{it.id to value.opt(it.key).let{v->if(v==null)it.text(snapshot.values.get(it.key)) else it.text(v)}}
        // Preserve extensions in the SAME value revision; never expose their contents in exportable history.
        val extra=JSONObject();value.keys().asSequence().filter{k->SettingsCatalog.all.none{it.key==k}}.forEach{extra.put(it,value.get(it))}
        commit(owner,snapshot.revision,fields,"legacy_editor","local_pin","",UUID.randomUUID().toString(),extra)
    }
    fun rollback(owner:String,transaction:String,expected:Long):String = db.atomic {
        val record=history(owner).first{it.value.getString("transaction")==transaction}.value
        rollbackSelected(owner,transaction,expected,SettingsHistory.ids(record),UUID.randomUUID().toString())
    }
    fun rollbackSelected(owner:String,transaction:String,expected:Long,selected:List<String>,requestId:String):String = db.atomic {
        val record=history(owner).first{it.value.getString("transaction")==transaction}.value
        // Validate the request before checking an idempotent retry; IDs cannot be repurposed.
        val known=SettingsHistory.ids(record);require(selected.isNotEmpty()&&selected.distinct().size==selected.size&&selected.all{it in known})
        val changes=record.getJSONArray("changes");val requested=linkedMapOf<String,String>()
        for(i in 0 until changes.length()){val d=changes.getJSONObject(i);val id=d.getString("id");if(id in selected)requested[id]=SettingsCatalog.byId.getValue(id).text(d.get("before"))}
        val prior=history(owner).firstOrNull{it.value.getString("transaction")==requestId}?.value
        if(prior!=null){check(prior.getString("source")=="rollback"&&prior.getString("reason")==transaction){"TRANSACTION_CONFLICT"}
            return@atomic save(owner,expected,requested,"rollback","local_pin",transaction,requestId)}
        val current=read(owner);check(current.revision==expected){"REVISION_CONFLICT"}
        val restore=SettingsHistory.rollbackPlan(record,current.values,selected)
        save(owner,expected,restore,"rollback","local_pin",transaction,requestId)
    }
    fun guide(owner:String)=db.list(owner,"state").firstOrNull{it.id=="settings_guide_local_pin"}?.value
    fun saveGuide(owner:String,value:JSONObject)=db.atomic {
        val old=db.list(owner,"state").firstOrNull{it.id=="settings_guide_local_pin"};db.put(owner,"state","settings_guide_local_pin",old?.revision?:0,value)
    }
    override fun close(){db.close()}
}
