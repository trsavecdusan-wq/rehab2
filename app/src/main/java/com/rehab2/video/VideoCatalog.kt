package com.rehab2.video

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.rehab2.calls.CallContactStore
import com.rehab2.data.RehabDatabase
import com.rehab2.rehabilitation.PersonalGuide
import org.json.JSONArray
import org.json.JSONObject

internal data class Source(val name:String,val target:String,val lang:String="",val signature:String=""){
    val web get()=target.startsWith("https://")
    val id get()=digest(target.toByteArray())
    fun json()=JSONObject().put("name",name).put("target",target).put("lang",lang).put("signer",signature)
}
private fun digest(bytes:ByteArray)=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
private val defaults=listOf(
    Source("Netflix","com.netflix.mediaclient"),
    Source("YouTube","com.google.android.youtube"),
    Source("TV Slovenija 1","https://365.rtvslo.si/vzivo/tvs1","sl"),
    Source("TV Slovenija 2","https://365.rtvslo.si/vzivo/tvs2","sl"),
    Source("TV Slovenija 3","https://365.rtvslo.si/vzivo/tvs3","sl"),
    Source("Суспільне · Перший","https://suspilne.media/news/schedule/tv/","uk"),
    Source("Суспільне Культура","https://suspilne.media/culture/schedule/tv/","uk")
)
internal class VideoCatalog(private val a:Activity,val owner:String) {
    private val key="video_catalog_v1"
    private val pm=a.packageManager
    fun current()=owner==CallContactStore.patient(a)
    @Suppress("DEPRECATION")
    private fun signer(pkg:String):String {
        val certs=if(Build.VERSION.SDK_INT>=28)pm.getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners
            else pm.getPackageInfo(pkg,PackageManager.GET_SIGNATURES).signatures!!
        return certs.map{digest(it.toByteArray())}.sorted().joinToString(":").also{require(it.isNotBlank())}
    }
    private fun trusted(v:Source)=defaults.any{!it.web && v.target==it.target}
    fun launch(v:Source):Intent?=runCatching {
        require(current() && !v.web && (trusted(v)||v.signature.isNotBlank() && signer(v.target)==v.signature))
        val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(v.target)
        val info=pm.queryIntentActivities(intent,0).first{it.activityInfo.exported && it.activityInfo.packageName==v.target}.activityInfo
        intent.setClassName(info.packageName,info.name)
    }.getOrNull()
    fun apps():List<Source> {
        val query=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(query,0).mapNotNull{ r->
            val info=r.activityInfo.applicationInfo
            val pkg=info.packageName
            if(!r.activityInfo.exported||pkg==a.packageName) return@mapNotNull null
            val known=defaults.find{!it.web && it.target==pkg}
            if(known!=null)return@mapNotNull known
            if(Build.VERSION.SDK_INT<26 || info.category!=android.content.pm.ApplicationInfo.CATEGORY_VIDEO)return@mapNotNull null
            runCatching {Source(r.loadLabel(pm).toString().take(55),pkg,signature=signer(pkg))}.getOrNull()
        }.distinctBy{it.target}.sortedBy{it.name}
    }
    private fun validate(list:List<Source>){
        require(list.size<=48 && list.distinctBy{it.target}.size==list.size)
        list.forEach{v->
            require(v.name.length in 1..60 && v.name.none{it.isISOControl()} && v.lang in listOf("sl","uk",""))
            require(if(v.web)VideoPolicy.allowed(v.target) else trusted(v) || (v.signature.isNotBlank()&&v.target.matches(Regex("[A-Za-z0-9_.]+"))))
        }
    }
    private var revision=0L
    fun load():List<Source> = RehabDatabase(a).use{db->
        check(current())
        val row=db.list(owner,"state").find{it.id==key}
        revision=row?.revision?:0
        if(row==null)return@use defaults
        val array=row.value.getJSONArray("sources")
        List(array.length()){i->array.getJSONObject(i).let{Source(it.getString("name"),it.getString("target"),it.getString("lang"),it.getString("signer"))}}.also(::validate)
    }
    fun save(items:List<Source>){
        check(current()); validate(items)
        val value=JSONObject().put("sources",JSONArray().apply{items.forEach{put(it.json())}})
        RehabDatabase(a).use{revision=it.put(owner,"state",key,revision,value)}
    }
    fun preferred(list:List<Source>,lang:String):Source?=RehabDatabase(a).use{
        if(com.rehab2.rehabilitation.ChoiceOrigin.current(owner)!="patient")return@use null
        val recent=PersonalGuide(it,owner).preferenceHistory().filter{e->e.optString("module")=="video" && com.rehab2.rehabilitation.ChoiceOrigin.confirmed(e)}.map{e->e.optString("source")}
        list.filter{v->v.id in recent}.maxByOrNull{v->VideoPolicy.score(v.id,v.lang,lang,recent)}
    }
    fun tap(v:Source)=runCatching{
        if(!current())return@runCatching null
        RehabDatabase(a).use{db->
            com.rehab2.rehabilitation.ChoiceOrigin.mediaTap(owner,PersonalGuide(db,owner).permission(),v.id)
        }
    }.getOrNull()
    fun record(v:Source,tap:com.rehab2.rehabilitation.ChoiceOrigin.MediaTap?){
        if(tap!=null && current())RehabDatabase(a).use{db->PersonalGuide(db,owner).video(v.id,v.lang,tap)}
    }
}
