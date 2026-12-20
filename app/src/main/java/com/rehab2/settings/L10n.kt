package com.rehab2.settings

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/** One local pack format for UI, help, reports, CSV labels and recipient languages. */
object L10n {
    /** A runtime message keeps its key and immutable values, so changing UI language does not
     * leave old asynchronous status text in the previous language. It is not a log payload. */
    data class Message(val key:String, val arguments:List<Pair<String,Any>> = emptyList(), val failed:Boolean = false) {
        fun render(c:Context):String=render(ui(c))
        fun render(language:String):String=text(key,language,*arguments.map { (name,value) -> name to when(value) {
            is Message -> value.render(language)
            is Number -> number(value,language)
            is Boolean -> text(if(value) "value.yes" else "value.no",language)
            is String -> value
            else -> error("UNSUPPORTED_TRANSLATION_ARGUMENT")
        } }.toTypedArray())
    }
    fun message(key:String,vararg arguments:Pair<String,Any>)=Message(key,arguments.toList())
    /** Persist message identity, not a rendered language. Original string arguments stay verbatim. */
    fun messageToJson(message:Message):JSONObject=writeMessage(message,0)
    private fun writeMessage(message:Message,depth:Int):JSONObject {
        require(depth<=8&&message.arguments.size<=64){"INVALID_MESSAGE_FORMAT"}
        val args=JSONObject()
        message.arguments.forEach { (name,value) ->
            check(!args.has(name)){"DUPLICATE_TRANSLATION_ARGUMENT"}
            args.put(name,when(value) {
                is Message -> writeMessage(value,depth+1)
                is String -> value.also { require(it.length<=131072) }
                is Number -> value.also { require(it.toDouble().isFinite()) }
                is Boolean -> value
                else -> error("UNSUPPORTED_TRANSLATION_ARGUMENT")
            })
        }
        return JSONObject().put("messageVersion",1).put("key",message.key).put("arguments",args).put("failed",message.failed)
    }
    fun messageFromJson(json:JSONObject):Message=readMessage(json,0)
    private fun readMessage(json:JSONObject,depth:Int):Message {
        require(depth<=8&&json.getInt("messageVersion")==1){"INVALID_MESSAGE_FORMAT"}
        val key=json.getString("key");require(packs.values.all { key in it }&&packs.isNotEmpty()) {"MISSING_TRANSLATION:$key"}
        val args=json.getJSONObject("arguments");require(args.length()<=64)
        return Message(key,args.keys().asSequence().map { name ->
            val value=args.get(name)
            name to when(value) {
                is JSONObject -> readMessage(value,depth+1)
                is String -> value.also { require(it.length<=131072) }
                is Number -> value.also { require(it.toDouble().isFinite()) }
                is Boolean -> value
                else -> error("UNSUPPORTED_TRANSLATION_ARGUMENT")
            }
        }.toList(),json.getBoolean("failed"))
    }
    /** User-facing failures expose a stable code, never arbitrary exception contents. */
    class Failure(val localized:Message):IllegalStateException(localized.key)
    /** Compatibility boundary for exact, known messages from older Java storage/import code.
     * The message hash is a catalog key, never a business decision. Unknown exception text is
     * not displayed: it may contain provider responses, private paths or conversation content. */
    fun userError(error:Throwable?,language:String):String {
        requireLanguage(language)
        if(error is Failure)return error.localized.render(language)
        val original=error?.message.orEmpty()
        val key="error.legacy."+java.security.MessageDigest.getInstance("SHA-256")
            .digest(original.toByteArray(Charsets.UTF_8)).take(8).joinToString(""){"%02x".format(it)}
        return if(packs.getValue(language).containsKey(key))text(key,language)
            else text("ui.actionFailed",language,"code" to (error?.javaClass?.simpleName?:"UNKNOWN"))
    }
    fun userErrorForUi(c:Context,error:Throwable?):String=userError(error,ui(c))
    private var packs:Map<String,Map<String,String>> = emptyMap()
    private val placeholders=Regex("\\{([a-zA-Z][a-zA-Z0-9_]*)\\}")
    @Synchronized fun init(context:Context) {
        if(packs.isNotEmpty())return
        val c=if(context.packageName=="com.rehab2")context else context.createPackageContext("com.rehab2",0)
        val languages=JSONObject(c.assets.open("localization/manifest.json").bufferedReader().use{it.readText()}).getJSONArray("languages")
        val loaded=linkedMapOf<String,Map<String,String>>()
        for(i in 0 until languages.length()) {val code=languages.getString(i);require(code.matches(Regex("[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8})*")));require(Locale.forLanguageTag(code).language.isNotBlank())
            val json=JSONObject(c.assets.open("localization/$code.json").bufferedReader().use{it.readText()})
            val extension=JSONObject(c.assets.open("localization/workspace/$code.json").bufferedReader().use{it.readText()})
            extension.keys().asSequence().forEach { key ->
                require(key.startsWith("workspace.") && !json.has(key))
                json.put(key,extension.getString(key))
            }
            loaded[code]=json.keys().asSequence().associateWith{json.getString(it)}
        }
        val keys=loaded.getValue("sl").keys;check(loaded.values.all{it.keys==keys&&it.values.all(String::isNotBlank)}){"INCOMPLETE_LANGUAGE_PACK"};packs=loaded
    }
    fun supported()=packs.keys.toList()
    fun contains(key:String,language:String):Boolean { requireLanguage(language);return packs.getValue(language).containsKey(key) }
    fun requireLanguage(language:String){require(packs.containsKey(language)){"UNSUPPORTED_LANGUAGE"}}
    fun text(key:String,language:String,vararg arguments:Pair<String,String>):String {
        requireLanguage(language);val text=packs.getValue(language)[key]?:error("MISSING_TRANSLATION:$key")
        val values=arguments.toMap();check(values.size==arguments.size){"DUPLICATE_TRANSLATION_ARGUMENT"}
        return placeholders.replace(text){match->values[match.groupValues[1]]?:error("MISSING_TRANSLATION_ARGUMENT:${match.groupValues[1]}")}
    }
    /** Emergency UI must not need a readable patient/profile store. Same central packs. */
    fun recoveryLanguage(c:Context):String {init(c);return c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).getString("language",null)
        ?.takeIf{it in packs} ?: c.resources.configuration.locale.language.takeIf{it in packs} ?: "sl"}
    fun ui(c:Context):String {init(c);if(com.rehab2.recovery.StartupRecovery.needed(c))return recoveryLanguage(c);return c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).getString("language",null)
        ?.takeIf{it in packs}?:if(com.rehab2.calls.CallNetwork.peer(c))c.getSharedPreferences("call_role",Context.MODE_PRIVATE).getString("language",null)?.takeIf{it in packs}?:"sl"
        else com.rehab2.aac.AacLanguageResolver.displayLanguage(c).takeIf{it in packs}?:"sl"}
    fun setUi(c:Context,language:String){init(c);requireLanguage(language);check(c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).edit().putString("language",language).commit())}
    fun uiText(c:Context,key:String,vararg arguments:Pair<String,String>)=text(key,ui(c),*arguments)
    private fun professionalKey(c:Context):String {val id=c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).getString("currentProfessional","local");return if(id=="local")"professional" else "professional.$id"}
    fun professional(c:Context):String {init(c);return c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).getString(professionalKey(c),null)?.takeIf{it in packs}?:ui(c)}
    fun setProfessional(c:Context,language:String){init(c);requireLanguage(language);check(c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).edit().putString(professionalKey(c),language).commit())}
    fun professionals(c:Context):List<JSONObject>{val a=org.json.JSONArray(c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).getString("professionals","[]"));return (0 until a.length()).map{a.getJSONObject(it)}}
    fun selectProfessional(c:Context,id:String){require(id=="local"||professionals(c).any{it.getString("id")==id});check(c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).edit().putString("currentProfessional",id).commit())}
    fun professionalId(c:Context):String {val id=c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).getString("currentProfessional","local")?:"local";return id.takeIf{it=="local"||professionals(c).any{p->p.getString("id")==it}}?:"local"}
    fun createProfessional(c:Context,name:String,role:String,language:String){init(c);requireLanguage(language);require(name.isNotBlank()&&name.length<=100&&role in setOf("therapist","caregiver"));val users=professionals(c);require(users.size<200)
        val id=java.util.UUID.randomUUID().toString();check(c.getSharedPreferences("rehab_ui_locale",Context.MODE_PRIVATE).edit()
            .putString("professionals",org.json.JSONArray(users+JSONObject().put("id",id).put("name",name.trim()).put("role",role)).toString())
            .putString("currentProfessional",id).putString("professional.$id",language).commit())}
    fun locale(language:String)=Locale.forLanguageTag(language)
    fun languageName(language:String,displayLanguage:String)=locale(language).getDisplayName(locale(displayLanguage))
    fun date(at:Long,language:String)=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,locale(language)).format(java.util.Date(at))
    fun date(at:Long,language:String,zone:java.util.TimeZone)=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,locale(language)).apply{timeZone=zone}.format(java.util.Date(at))
    /** A calendar date has no instant or time zone. Unknown legacy originals remain verbatim. */
    fun calendarDateParts(original:String):IntArray? {
        return com.rehab2.patient.PatientDates.parse(original)?.let{intArrayOf(it.year,it.month,it.day)}
    }
    private fun calendarDateCalendar(year:Int,month:Int,day:Int)=com.rehab2.patient.PatientDates.calendar(year,month,day)
    fun calendarDateValue(year:Int,month:Int,day:Int):String {
        return com.rehab2.patient.PatientDates.canonical(year,month,day)
    }
    fun calendarDate(original:String,language:String):String {
        requireLanguage(language)
        val parts=calendarDateParts(original)?:return original
        val calendar=calendarDateCalendar(parts[0],parts[1],parts[2])
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM,locale(language)).apply {
            this.calendar=calendar
        }.format(calendar.time)
    }
    /** A CLDR skeleton describes required fields without imposing one language's ordering. */
    fun dateSkeleton(at:Long,skeleton:String,language:String,zone:java.util.TimeZone=java.util.TimeZone.getDefault()):String {
        val locale=locale(language)
        return java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale,skeleton),locale)
            .apply{timeZone=zone}.format(java.util.Date(at))
    }
    /** Existing manifests may contain a local wall clock without a zone. Preserve its time fields;
     * UTC manifests are converted to the device zone. Unrecognized original values are not guessed. */
    fun timestamp(original:String,language:String):String {
        val utc=original.endsWith("Z")
        val pattern=when {
            original.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z?")) -> if(utc) "yyyy-MM-dd'T'HH:mm:ss'Z'" else "yyyy-MM-dd'T'HH:mm:ss"
            original.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}")) -> "yyyy-MM-dd HH:mm"
            else -> return original
        }
        val parser=java.text.SimpleDateFormat(pattern,Locale.ROOT).apply {
            isLenient=false;if(utc)timeZone=java.util.TimeZone.getTimeZone("UTC")
        }
        val position=java.text.ParsePosition(0)
        return parser.parse(original,position)?.takeIf{position.index==original.length}?.let{date(it.time,language)}?:original
    }
    fun number(value:Number,language:String)=java.text.NumberFormat.getInstance(locale(language)).format(value)
    /** Integer cardinal rules selected by the language pack, shared by UI, speech and documents. */
    fun quantity(key:String,value:Long,language:String):String {
        require(value>=0)
        return text("$key.${integerPlural(value,language)}",language,"value" to number(value,language))
    }
    private fun integerPlural(value:Long,language:String):String {
        val last=kotlin.math.abs(value%10);val lastTwo=kotlin.math.abs(value%100)
        return when(text("language.integerPluralRule",language)) {
            "oneOther" -> if(value==1L||value == -1L)"one" else "other"
            "oneTwoFewOther" -> when(lastTwo){1L->"one";2L->"two";3L,4L->"few";else->"other"}
            "oneFewMany" -> if(last==1L&&lastTwo!=11L)"one" else if(last in 2L..4L&&lastTwo !in 12L..14L)"few" else "many"
            else -> error("UNSUPPORTED_PLURAL_RULE")
        }
    }
    fun measure(value:Number,unit:String,language:String):String {
        requireLanguage(language)
        val formatted=java.text.NumberFormat.getInstance(locale(language)).apply{maximumFractionDigits=1}.format(value)
        if(value is Long||value is Int||value is Short||value is Byte) {
            val key="unit.$unit.${integerPlural(value.toLong(),language)}"
            if(packs.getValue(language).containsKey(key))return text(key,language,"value" to formatted)
        }
        return text("unit.format",language,"value" to formatted,"unit" to text("unit.$unit",language))
    }
    /** UI input only. Serialized settings/CSV continue using canonical machine values. */
    fun parseNumber(value:String,language:String):Double? {
        requireLanguage(language);val raw=value.trim()
        raw.toDoubleOrNull()?.takeIf{it.isFinite()}?.let{return it}
        val position=java.text.ParsePosition(0)
        val number=java.text.NumberFormat.getInstance(locale(language)).apply{isGroupingUsed=false}.parse(raw,position)
        return number?.toDouble()?.takeIf{position.index==raw.length&&it.isFinite()}
    }
    fun recipientKey(address:String)=java.security.MessageDigest.getInstance("SHA-256").digest(address.trim().lowercase(Locale.ROOT).toByteArray()).joinToString(""){"%02x".format(it)}
    internal fun legacyLanguage(c:Context,key:String)=c.getSharedPreferences("report_recipient_languages",Context.MODE_PRIVATE)
        .getString(key,null)
    private fun recipientOwner(c:Context):String?{
        if(com.rehab2.calls.CallNetwork.peer(c))return null
        return com.rehab2.aac.LiveReporting.owner(c).takeIf{owner->
            runCatching{java.util.UUID.fromString(owner).toString()==owner}.getOrDefault(false)
        }
    }
    fun recipient(c:Context,address:String):String?{
        init(c)
        val owner=recipientOwner(c)
        val key=recipientKey(address)
        return if(owner==null)legacyLanguage(c,key)?.takeIf{it in packs}
            else recipient(c,address,owner)
    }
    internal fun recipient(c:Context,address:String,owner:String):String?{
        init(c)
        val key=recipientKey(address)
        check(owner==recipientOwner(c))
        val selected=if(com.rehab2.data.RehabDatabase.exists(c))
            com.rehab2.data.RehabDatabase(c).use{com.rehab2.data.ReportLocales(it,owner).read(key)} else null
        check(owner==recipientOwner(c))
        return (selected?:legacyLanguage(c,key))?.takeIf{it in packs}
    }
    fun setRecipient(c:Context,address:String,language:String){
        init(c)
        requireLanguage(language)
        require(android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches())
        val key=recipientKey(address)
        val owner=recipientOwner(c)
        if(owner==null){
            check(com.rehab2.calls.CallNetwork.peer(c))
            check(c.getSharedPreferences("report_recipient_languages",Context.MODE_PRIVATE).edit().putString(key,language).commit())
            return
        }
        com.rehab2.data.RehabDatabase(c).use{
            val store=com.rehab2.data.ReportLocales(it,owner)
            store.write(key,store.read(key),language){check(owner==recipientOwner(c))}
        }
    }
}
