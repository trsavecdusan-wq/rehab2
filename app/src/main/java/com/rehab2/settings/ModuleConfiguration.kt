package com.rehab2.settings

import android.content.Context
import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Bottom-menu choices only. Never reads or writes the patient's communication grid. */
object ModuleConfiguration {
    val ids=listOf("video","gallery","mirror","apps","music","learning","games","drawing")
    val toggles=linkedMapOf("video" to "moduleVideo","gallery" to "moduleGallery","mirror" to "moduleMirror","apps" to "moduleApps","music" to "moduleMusic","learning" to "moduleLearning")
    data class Values(val order:List<String>,val height:Int,val visible:Set<String>)
    /** Preserve the old renderer's normalization, including IDs introduced after an old save. */
    fun legacyOrder(raw:String)=(raw.split(',').filter{it in ids}+ids).distinct()
    fun values(v:JSONObject,games:Boolean,drawing:Boolean):Values {
        val specs=SettingsCatalog.all.filter{it.storage=="module_settings"}
        val checked=JSONObject();specs.forEach{s->checked.put(s.key,s.parse(s.text(v.opt(s.key)?:s.defaultValue)))}
        val array=checked.getJSONArray("moduleOrder")
        val visible=toggles.filter{checked.getBoolean(it.value)}.keys.toMutableSet()
        if(games)visible.add("games");if(drawing)visible.add("drawing")
        return Values((0 until array.length()).map{array.getString(it)},checked.getInt("moduleHeight"),visible)
    }
    fun load(c:Context,owner:String):Values=RehabDatabase(c).use{db->db.atomic {
        migrate(c,db,owner)
        val rows=db.list(owner,"state").associateBy{it.id}
        values(rows["module_settings"]?.value?:JSONObject(),rows["games_settings"]?.value?.optBoolean("gamesEnabled")==true,rows["drawing_settings"]?.value?.optBoolean("drawingEnabled")==true)
    }}
    internal fun migrate(c:Context,db:RehabDatabase,owner:String)=db.atomic {
        require(UUID.fromString(owner).toString()==owner)
        if(db.list(owner,"state").any{it.id=="module_settings"})return@atomic
        val legacy=c.getSharedPreferences("modules_$owner",Context.MODE_PRIVATE).all
        if((toggles.keys+setOf("height","order")).none{legacy.containsKey(it)})return@atomic
        val value=JSONObject()
        for((old,key) in toggles){val raw=legacy[old]?:SettingsCatalog.byId.getValue("modules.$key").defaultValue;require(raw is Boolean){"INVALID_LEGACY_SETTING"};value.put(key,raw)}
        val height=legacy["height"]?:58;require(height is Int){"INVALID_LEGACY_SETTING"}
        val order=legacy["order"]?:ids.joinToString(",");require(order is String){"INVALID_LEGACY_SETTING"}
        value.put("moduleHeight",height.coerceIn(58,96)).put("moduleOrder",JSONArray(legacyOrder(order)))
        values(value,false,false)
        db.put(owner,"state","module_settings",0,value)
        db.put(owner,"observation","module_settings_migration",0,JSONObject().put("module","settings_migration").put("schema",1)
            .put("at",System.currentTimeMillis()).put("clock","device_unverified").put("actor","unknown").put("source","module_preferences").put("values",value))
    }
}
