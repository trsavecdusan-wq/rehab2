package com.rehab2.settings

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONObject
import java.util.UUID

/** One authoritative record per patient on this device. Legacy preferences become read-only. */
object MirrorConfiguration {
    data class Values(val photo:Boolean,val sound:Boolean,val rearSeconds:Int,val idleSeconds:Int)
    private val keys=linkedMapOf("photo" to "mirrorPhoto","sound" to "mirrorSound","rear_seconds" to "mirrorRearSeconds","idle_seconds" to "mirrorIdleSeconds")
    fun values(v:JSONObject)=Values(v.getBoolean("mirrorPhoto"),v.getBoolean("mirrorSound"),v.getString("mirrorRearSeconds").toInt(),v.getString("mirrorIdleSeconds").toInt())
    fun load(c:Context,owner:String):Values=SettingsStore(c,RehabDatabase(c)).use{values(it.read(owner).values)}
    internal fun migrate(c:Context,db:RehabDatabase,owner:String)=db.atomic {
        require(UUID.fromString(owner).toString()==owner)
        if(db.list(owner,"state").any{it.id=="mirror_settings"})return@atomic
        val legacy=c.getSharedPreferences("mirror_$owner",Context.MODE_PRIVATE).all
        if(keys.keys.none{legacy.containsKey(it)})return@atomic
        val specs=SettingsCatalog.all.filter{it.storage=="mirror_settings"}
        val value=JSONObject()
        for(spec in specs){
            val oldKey=keys.entries.first{it.value==spec.key}.key
            val raw=if(legacy.containsKey(oldKey))legacy[oldKey]?:error("INVALID_LEGACY_SETTING") else spec.defaultValue
            value.put(spec.key,spec.parse(raw.toString()))
        }
        // Copy only these four non-secret settings; source preferences remain intact.
        // The atomic record is the migration marker. A rollback of this transaction
        // cannot leave a marker without data or duplicate the migration on reopen.
        db.put(owner,"state","mirror_settings",0,value)
        db.put(owner,"observation","mirror_settings_migration",0,JSONObject().put("module","settings_migration")
            .put("schema",1).put("at",System.currentTimeMillis()).put("clock","device_unverified")
            .put("source","mirror_preferences").put("actor","unknown").put("values",value).put("changes",org.json.JSONArray()))
    }
}
