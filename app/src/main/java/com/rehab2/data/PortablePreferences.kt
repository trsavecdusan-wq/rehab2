package com.rehab2.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Versioned, typed preference transfer. No raw Android XML or device credentials.
 * An unknown preference file stops a complete backup instead of being silently omitted.
 * Current callers supply a quiescent context; import is only into an empty staging context.
 */
object PortablePreferences {
    private val fixed=setOf("aac_ai_v1","aac_core_v2_home_repair","aac_dom_profile_debug",
        "aac_email_recipients","aac_fixed_answer_display","aac_grid_settings","aac_home_layout",
        "aac_language_settings","aac_patient_pages","aac_pretranslation_status","aac_source_activation",
        "aac_therapist_profile_selection","audio_diagnostics","call_role","call_transcription",
        "kiosk_852","local_music_prefs","patient_icon_presentation","patient_voice_roles",
        "personal_package_offers","power_recovery_852","rehab2_prefs","rehab_ui_locale","report_recipient_languages")
    private val scoped=listOf("aac_calls_v1_","aac_usage_","audio_diagnostics_v2_","call_history_",
        "call_mail_","event_clips_848_","live_capture_828_","live_reporting_848_","mirror_","modules_")
    private val transient=setOf("aac_editor_image_workflow_test","aac_pack_import_diagnostics",
        "call_install_handoff","call_push","call_updates","startup_recovery_946",
        // Samsung IdsController's UI training counter (IDSCount), not patient settings.
        // Exact framework name only; preserve its source and reject unknown lookalikes.
        "android.app.ActivityThread.IDS",
        // Chromium WebView runtime version and visit metrics, not REHAB preferences.
        "WebViewChromiumPrefs","AwOriginVisitLoggerPrefs")
    private val removedPins=setOf("admin_pin","advanced_settings_pin","developer_pin","programmer_pin")
    private val roleFields=setOf("language","patient_name","show_received_symbols")
    // Firebase's persistence key is two URL-safe base64 components separated by '+'.
    // Heartbeats belong to this installation, not to the portable patient profile.
    // Do not widen the patient filename grammar or omit arbitrary FirebaseHeartBeat* names.
    private fun firebaseHeartbeat(name:String)=name.length<=240&&
        name.matches(Regex("FirebaseHeartBeat[A-Za-z0-9_-]+\\+[A-Za-z0-9_-]+"))
    private fun validName(name:String)=name.length in 1..240&&name.matches(Regex("[A-Za-z0-9_.-]+"))
    fun portable(name:String):Boolean {
        if(firebaseHeartbeat(name))return false
        require(validName(name)){"PREFERENCES_NAME"}
        if(name in transient||name.startsWith("com.google.android.gms.")||name.startsWith("com.google.firebase.")||
            name=="FirebaseAppHeartBeat"||name=="com.google.firebase.messaging")return false
        check(name in fixed||scoped.any{name.startsWith(it)&&name.length>it.length}){"PREFERENCES_UNREVIEWED"}
        return true
    }
    private fun include(name:String,key:String):Boolean {
        if(name=="rehab2_prefs"&&key in removedPins)return false
        if(name=="call_role"&&key !in roleFields)return false
        require(key.length in 1..512 && key.none{it.isISOControl()}){"PREFERENCES_KEY"}
        // Unknown secret-bearing extensions need an explicit migration policy, never a guess.
        val words=key.lowercase().replace(Regex("[^a-z]"),"")
        check(words !in setOf("apikey","password","pin","token","secret","accesstoken","refreshtoken","authorization","devicetoken")){"PREFERENCES_SECRET_POLICY"}
        return true
    }
    fun names(c:Context):List<String> {
        val directory=File(c.filesDir.parentFile,"shared_prefs")
        if(!directory.exists())return emptyList()
        check(directory.isDirectory){"PREFERENCES_DIRECTORY"}
        val files=requireNotNull(directory.listFiles()){"PREFERENCES_UNREADABLE"}
        check(files.size<=2000){"PREFERENCES_COUNT"}
        val names=files.map{file->
            check(file.canonicalFile==File(directory.canonicalFile,file.name)&&file.isFile){"PREFERENCES_LINK"}
            val name=when{file.name.endsWith(".xml.bak")->error("PREFERENCES_RECOVERY_PENDING")
                file.name.endsWith(".xml")->file.name.removeSuffix(".xml")
                else->error("PREFERENCES_UNREVIEWED_FILE")}
            require(validName(name)||firebaseHeartbeat(name)){"PREFERENCES_NAME"};name
        }.distinct().sorted()
        return names.filter{portable(it)}
    }
    /** Android returns an empty map for some corrupt XML files. Validate the persisted
     * document independently and compare it with memory; do not silently back up defaults. */
    fun validatePersisted(c:Context,names:List<String>) {
        val directory=File(c.filesDir.parentFile,"shared_prefs")
        for(name in names) {
            require(portable(name));val file=File(directory,"$name.xml")
            check(readPersisted(file)==c.getSharedPreferences(name,0).all){"PREFERENCES_NOT_QUIESCENT"}
        }
    }
    private fun readPersisted(file:File):Map<String,Any> {
            check(file.isFile&&file.length() in 1..16L*1024*1024){"PREFERENCES_XML_SIZE"}
            val bytes=file.inputStream().use{input->
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=input.read(buffer);if(n<0)break;check(out.size()+n<=16*1024*1024);out.write(buffer,0,n)};out.toByteArray()
            }
            val text=String(bytes,Charsets.UTF_8);check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)&&!text.contains("<!DOCTYPE")&&!text.contains("<!ENTITY")){"PREFERENCES_XML_FORMAT"}
            val parser=android.util.Xml.newPullParser();parser.setInput(java.io.StringReader(text))
            check(parser.nextTag()==org.xmlpull.v1.XmlPullParser.START_TAG&&parser.name=="map")
            val values=linkedMapOf<String,Any>()
            while(parser.nextTag()==org.xmlpull.v1.XmlPullParser.START_TAG) {
                check(values.size<20000);val key=requireNotNull(parser.getAttributeValue(null,"name"));check(!values.containsKey(key))
                val type=parser.name
                val value:Any=when(type) {
                    "string"->parser.nextText()
                    "set"->{val set=linkedSetOf<String>();while(parser.nextTag()==org.xmlpull.v1.XmlPullParser.START_TAG){check(parser.name=="string"&&set.size<10000);check(set.add(parser.nextText()))};check(parser.name=="set");set}
                    "int"->requireNotNull(parser.getAttributeValue(null,"value")).toInt()
                    "long"->requireNotNull(parser.getAttributeValue(null,"value")).toLong()
                    "float"->requireNotNull(parser.getAttributeValue(null,"value")).toFloat().also{check(it.isFinite())}
                    "boolean"->when(parser.getAttributeValue(null,"value")){"true"->true;"false"->false;else->error("PREFERENCES_BOOLEAN")}
                    else->error("PREFERENCES_XML_TYPE")
                }
                if(type !in setOf("string","set"))check(parser.nextTag()==org.xmlpull.v1.XmlPullParser.END_TAG&&parser.name==type)
                values[key]=value
            }
            check(parser.eventType==org.xmlpull.v1.XmlPullParser.END_TAG&&parser.name=="map")
            while(parser.next()!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT)check(parser.eventType==org.xmlpull.v1.XmlPullParser.TEXT&&parser.isWhitespace)
            return values
    }
    fun capture(c:Context,names:List<String>):JSONObject {
        require(names.size<=2000&&names.distinct().size==names.size)
        val documents=JSONArray()
        for(name in names.sorted()) {
            require(portable(name)){"PREFERENCES_DEVICE_LOCAL"}
            val values=c.getSharedPreferences(name,Context.MODE_PRIVATE).all;check(values.size<=20000)
            val entries=JSONArray()
            for(key in values.keys.sorted())if(include(name,key)) {
                val value=values[key];val row=JSONObject().put("key",key)
                when(value) {
                    is String->{require(value.length<=1048576);row.put("type","string").put("value",value)}
                    is Int->row.put("type","int").put("value",value)
                    is Long->row.put("type","long").put("value",value.toString())
                    is Float->{require(value.isFinite());row.put("type","float").put("value",value.toString())}
                    is Boolean->row.put("type","boolean").put("value",value)
                    is Set<*>->{require(value.size<=10000&&value.all{it is String&&it.length<=1048576});row.put("type","strings").put("value",JSONArray(value.filterIsInstance<String>().sorted()))}
                    else->error("PREFERENCES_TYPE")
                }
                entries.put(row)
            }
            documents.put(JSONObject().put("name",name).put("entries",entries))
        }
        return JSONObject().put("schema",1).put("documents",documents).also{require(it.toString().toByteArray(Charsets.UTF_8).size<=16*1024*1024)}
    }
    private fun decoded(root:JSONObject):Map<String,Map<String,Any>> {
        require(root.getInt("schema")==1);val documents=root.getJSONArray("documents");require(documents.length()<=2000)
        val result=linkedMapOf<String,Map<String,Any>>()
        for(i in 0 until documents.length()) {
            val document=documents.getJSONObject(i);val name=document.getString("name")
            require(portable(name)&&!result.containsKey(name));val entries=document.getJSONArray("entries");require(entries.length()<=20000)
            val values=linkedMapOf<String,Any>()
            for(j in 0 until entries.length()) {
                val row=entries.getJSONObject(j);val key=row.getString("key");require(include(name,key)&&!values.containsKey(key))
                values[key]=when(row.getString("type")) {
                    "string"->row.getString("value").also{require(it.length<=1048576)}
                    "int"->row.get("value").also{require(it is Int)}
                    "long"->row.getString("value").toLong()
                    "float"->row.getString("value").toFloat().also{require(it.isFinite())}
                    "boolean"->row.get("value").also{require(it is Boolean)}
                    "strings"->{val a=row.getJSONArray("value");require(a.length()<=10000)
                        (0 until a.length()).map{a.getString(it).also{v->require(v.length<=1048576)}}.toSet().also{require(it.size==a.length())}}
                    else->error("PREFERENCES_TYPE")
                }
            }
            result[name]=values
        }
        return result
    }
    fun validate(root:JSONObject){decoded(root)}
    /** Legacy patient_pages uses record/field separators (U+001E/U+001F).
     * SharedPreferences writes numeric references for these characters, but the
     * public KXml serializer rejects them as text. Preserve just these reviewed
     * separators using references; do not strip/replace data or accept other
     * invalid XML characters. readPersisted below checks the exact round trip.
     */
    private fun preferenceText(xml:org.xmlpull.v1.XmlSerializer,value:String) {
        var start=0
        for(index in value.indices)if(value[index]=='\u001e'||value[index]=='\u001f') {
            if(index>start)xml.text(value.substring(start,index))
            xml.entityRef("#"+value[index].code)
            start=index+1
        }
        if(start<value.length)xml.text(value.substring(start))
    }
    /** Prepare Android's typed XML in a new private restore stage. No live preference
     * instance is cleared or edited; publication requires a cold-start transaction. */
    fun writeStaged(directory:File,root:JSONObject) {
        val documents=decoded(root)
        check(!directory.exists()&&directory.mkdir()){"PREFERENCES_STAGE_EXISTS"}
        for((name,values)in documents) {
            val file=File(directory,"$name.xml");check(file.createNewFile())
            java.io.FileOutputStream(file).use{output->
                val xml=android.util.Xml.newSerializer();xml.setOutput(output,"UTF-8");xml.startDocument("UTF-8",true);xml.startTag(null,"map")
                for((key,value)in values) {
                    when(value) {
                        is String->{xml.startTag(null,"string");xml.attribute(null,"name",key);preferenceText(xml,value);xml.endTag(null,"string")}
                        is Set<*>->{xml.startTag(null,"set");xml.attribute(null,"name",key)
                            for(item in value){xml.startTag(null,"string");preferenceText(xml,item as String);xml.endTag(null,"string")};xml.endTag(null,"set")}
                        else->{val type=when(value){is Int->"int";is Long->"long";is Float->"float";is Boolean->"boolean";else->error("PREFERENCES_TYPE")}
                            xml.startTag(null,type);xml.attribute(null,"name",key);xml.attribute(null,"value",value.toString());xml.endTag(null,type)}
                    }
                }
                xml.endTag(null,"map");xml.endDocument();xml.flush();output.fd.sync()
            }
            check(readPersisted(file)==values){"PREFERENCES_STAGE_VERIFY"}
        }
        PlatformAtomicFiles.syncDirectory(directory)
    }
    /** Caller owns a NEW stage. All documents validated and all destinations empty before any write. */
    fun restoreIntoEmpty(c:Context,root:JSONObject) {
        val values=decoded(root)
        for(name in values.keys)check(c.getSharedPreferences(name,0).all.isEmpty()){"PREFERENCES_NOT_EMPTY"}
        val written=mutableListOf<String>()
        try {
            for((name,entries)in values) {
                val editor=c.getSharedPreferences(name,0).edit();written.add(name)
                for((key,value)in entries)when(value) {
                    is String->editor.putString(key,value);is Int->editor.putInt(key,value);is Long->editor.putLong(key,value)
                    is Float->editor.putFloat(key,value);is Boolean->editor.putBoolean(key,value)
                    is Set<*>->{@Suppress("UNCHECKED_CAST") editor.putStringSet(key,value as Set<String>)}
                }
                check(editor.commit()){"PREFERENCES_COMMIT"}
            }
            check(decoded(capture(c,values.keys.toList()))==values){"PREFERENCES_VERIFY"}
        } catch(e:Exception) {
            // Only stage-owned preference files touched in this invocation, never an old profile.
            for(name in written)check(c.getSharedPreferences(name,0).edit().clear().commit()){"PREFERENCES_STAGE_CLEANUP"}
            throw e
        }
    }
}
