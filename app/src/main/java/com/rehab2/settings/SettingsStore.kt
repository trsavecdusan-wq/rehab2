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
    fun read(owner:String):Snapshot {
        require(UUID.fromString(owner).toString()==owner)
        val row=db.list(owner,"state").firstOrNull{it.id=="learning_settings"}
        val defaults=SettingsCatalog.defaults(c,owner)
        row?.value?.keys()?.forEach{defaults.put(it,row.value.get(it))}
        return Snapshot(owner,row?.revision?:0,defaults)
    }
    fun history(owner:String)=db.list(owner,"observation").filter{it.value.optString("module")=="settings_audit"}.sortedBy{it.value.optLong("at")}
    private fun canonical(v:Any)=v.toString()
    fun save(owner:String,expected:Long,values:Map<String,String>,source:String,role:String,reason:String="",transaction:String=UUID.randomUUID().toString()):String =
        commit(owner,expected,values,source,role,reason,transaction,null)
    private fun commit(owner:String,expected:Long,values:Map<String,String>,source:String,role:String,reason:String,transaction:String,extensions:JSONObject?):String = db.atomic {
        require(role=="local_pin"){"ACCESS_DENIED"}
        require(source in setOf("manual","csv","template","rollback","guide","legacy_editor"))
        require(reason.length<=1000&&UUID.fromString(transaction).toString()==transaction)
        val prior=db.list(owner,"observation").firstOrNull{it.id=="settings_$transaction"}
        val request=JSONObject().apply{values.toSortedMap().forEach{(key,value)->put(key,value)}}.toString()
        if(prior!=null){check(prior.value.getString("request")==request&&prior.value.getString("source")==source){"TRANSACTION_CONFLICT"};return@atomic transaction}
        val before=read(owner);check(before.revision==expected){"REVISION_CONFLICT"}
        val next=JSONObject(before.values.toString());val changes=JSONArray()
        values.forEach{(id,raw)->val spec=SettingsCatalog.byId[id]?:error("UNKNOWN_SETTING:$id")
            check(role in spec.roles&&!spec.sensitive&&spec.importable){"ACCESS_DENIED"}
            val parsed=spec.parse(raw);val stored=if(spec.key=="suggestionMinutes")parsed.toString().toInt() else parsed
            if(canonical(next.get(spec.key))!=canonical(stored)){
                changes.put(JSONObject().put("id",id).put("before",next.get(spec.key)).put("after",stored));next.put(spec.key,stored)
            }
        }
        var extensionChanged=false
        extensions?.keys()?.forEach{key->check(SettingsCatalog.all.none{it.key==key});if(!next.has(key)||next.get(key).toString()!=extensions.get(key).toString()){extensionChanged=true;next.put(key,extensions.get(key))}}
        if(changes.length()==0&&!extensionChanged)return@atomic ""
        // Encrypted pre-change copy is in the same transaction, before modifying the source of truth.
        db.put(owner,"state","settings_backup_$transaction",0,JSONObject().put("catalog",SettingsCatalog.VERSION).put("revision",before.revision).put("values",before.values))
        val revision=db.put(owner,"state","learning_settings",before.revision,next)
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
        val fields=SettingsCatalog.all.associate{it.id to value.opt(it.key).let{v->if(v==null)it.text(snapshot.values.get(it.key)) else it.text(v)}}
        // Preserve extensions in the SAME value revision; never expose their contents in exportable history.
        val extra=JSONObject();value.keys().asSequence().filter{k->SettingsCatalog.all.none{it.key==k}}.forEach{extra.put(it,value.get(it))}
        commit(owner,snapshot.revision,fields,"legacy_editor","local_pin","",UUID.randomUUID().toString(),extra)
    }
    fun rollback(owner:String,transaction:String,expected:Long):String = db.atomic {
        val record=history(owner).first{it.value.getString("transaction")==transaction}.value
        val current=read(owner);check(current.revision==expected){"REVISION_CONFLICT"};val changes=record.getJSONArray("changes");val restore=linkedMapOf<String,String>()
        for(i in 0 until changes.length()){val d=changes.getJSONObject(i);val s=SettingsCatalog.byId[d.getString("id")]?:error("SCHEMA_CHANGED")
            check(current.values.get(s.key).toString()==d.get("after").toString()){ "ROLLBACK_CONFLICT" };restore[s.id]=d.get("before").toString()
        };save(owner,expected,restore,"rollback","local_pin",transaction)
    }
    fun guide(owner:String)=db.list(owner,"state").firstOrNull{it.id=="settings_guide_local_pin"}?.value
    fun saveGuide(owner:String,value:JSONObject)=db.atomic {
        val old=db.list(owner,"state").firstOrNull{it.id=="settings_guide_local_pin"};db.put(owner,"state","settings_guide_local_pin",old?.revision?:0,value)
    }
    override fun close(){db.close()}
}
