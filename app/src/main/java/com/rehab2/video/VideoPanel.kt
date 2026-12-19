package com.rehab2.video

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.view.*
import android.webkit.*
import android.widget.*
import androidx.core.app.NotificationCompat
import com.rehab2.rehabilitation.ChoiceOrigin
import com.rehab2.rehabilitation.watchRecommendation
import com.rehab2.MainActivity
import com.rehab2.calls.CallContactStore
import com.rehab2.calls.CallNetwork
import com.rehab2.settings.L10n
import com.rehab2.radio.SavedRadioStation
import com.rehab2.radio.RadioStationStore

/** Patient view stays in MainActivity so CallLobby can still present an offer. */
class VideoPanel(private val a:Activity,private val lang:String,private val radio:((SavedRadioStation)->Unit)?=null) {
    private val catalog=VideoCatalog(a,CallContactStore.patient(a))
    private fun t(key:String)=L10n.text("tv."+key,lang)
    private fun dp(v:Int)=(a.resources.displayMetrics.density*v).toInt()
    private var dialog:Dialog?=null
    private var editor:AlertDialog?=null
    private var web:WebView?=null
    private var attempt:VideoAttempt?=null
    private var previous:Source?=null
    private var external=false
    private var interrupted=false
    private val navy=Color.rgb(16,35,54)
    private val teal=Color.rgb(0,104,99)
    private val blue=Color.rgb(30,75,118)
    private fun ready()=!a.isFinishing&&!a.isDestroyed&&CallNetwork.active==null&&catalog.current()
    private fun fail()=Toast.makeText(a,t("unavailable"),Toast.LENGTH_LONG).show()
    private fun column()=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL}
    private fun row()=LinearLayout(a).apply{orientation=LinearLayout.HORIZONTAL}
    private fun title(value:String,size:Float=21f)=TextView(a).apply{
        text=value;textSize=size;setTextColor(Color.WHITE);gravity=Gravity.CENTER;setPadding(dp(6),dp(10),dp(6),dp(10))
    }
    private fun button(value:String,color:Int=blue,fn:()->Unit)=Button(a).apply{
        text=value;isAllCaps=false;textSize=19f;minimumHeight=dp(66);setTextColor(Color.WHITE)
        background=android.graphics.drawable.GradientDrawable().apply{setColor(color);cornerRadius=dp(13).toFloat()}
        setPadding(dp(8),dp(10),dp(8),dp(10))
        setOnClickListener{if(ready())fn() else close()}
    }
    private fun LinearLayout.tile(v:View,width:Int=-1,weight:Float=0f){
        addView(v,LinearLayout.LayoutParams(width,-2,weight).apply{setMargins(dp(4),dp(4),dp(4),dp(4))})
    }
    private fun disposeWeb(){
        attempt?.close();attempt=null
        val old=web
        web=null
        old?.let{it.onPause();it.stopLoading();(it.parent as? ViewGroup)?.removeView(it);it.destroy()}
    }
    @Volatile private var bookmarkView=0L
    fun close(){bookmarkView++;editor?.dismiss();editor=null;disposeWeb();dialog?.dismiss();dialog=null}
    private fun page(label:String,admin:Boolean=false):LinearLayout{
        close()
        val d=Dialog(a,android.R.style.Theme_Material_NoActionBar)
        dialog=d
        val root=column().apply{setBackgroundColor(navy);setPadding(dp(10),dp(8),dp(10),dp(12))}
        root.tile(title(label,25f))
        val content=column()
        root.addView(ScrollView(a).apply{addView(content)},LinearLayout.LayoutParams(-1,0,1f))
        root.tile(button(t(if(admin)"closed" else "back"),teal){close()})
        d.setContentView(root)
        d.setOnDismissListener{
            if(dialog===d){disposeWeb();dialog=null}
            com.rehab2.aac.LiveCapture.uncoverMedia(a,d)
        }
        d.show()
        com.rehab2.aac.LiveCapture.coverMedia(a,d)
        return content
    }
    private fun sources()=runCatching{catalog.load()}.getOrElse{ fail();emptyList() }
    fun show(){
        if(!ready())return
        val root=page(t("title"))
        val role=ChoiceOrigin.current(catalog.owner)
        val badge=title(L10n.uiText(a,"origin."+role),16f)
        root.tile(badge)
        val ticket=ChoiceOrigin.ticket(catalog.owner)
        fun valid()=ticket!=null && ChoiceOrigin.accepts(catalog.owner,ticket)
        val items=sources()
        val best=runCatching{catalog.preferred(items,lang)}.getOrNull()?.takeIf{valid()}
        if(items.isEmpty())root.tile(title(t("empty")))
        val markButtons=linkedMapOf<Source,Button>()
        items.chunked(2).forEach{pair->
            val line=row()
            for(v in pair){
                val label=(if(v==best)t("fav")+"\n" else "")+v.name
                var suggested=v==best
                val tile=button(label,if(suggested)teal else blue){
                    if(!suggested || valid())choose(v)
                }
                if(suggested)tile.watchRecommendation({valid()}){
                    suggested=false
                    tile.text=v.name
                    (tile.background as? android.graphics.drawable.GradientDrawable)?.setColor(blue)
                    badge.text=L10n.uiText(a,"origin."+ChoiceOrigin.current(catalog.owner))
                }
                tile.minimumHeight=dp(100)
                val entry=column()
                entry.tile(tile)
                val star=button("",navy){}.apply{visibility=View.GONE}
                markButtons[v]=star
                entry.tile(star)
                line.tile(entry,0,1f)
            }
            root.addView(line)
        }
        readBookmarks(markButtons)
        root.tile(button(t("radio")){stations()})
        root.tile(title(t("login"),16f))
    }
    /** Fetch only marks for the visible, locally approved sources. A star is
     * independent from a recommendation and never starts the player. */
    private fun readBookmarks(buttons:Map<Source,Button>){
        val view=bookmarkView
        val owner=catalog.owner
        val app=a.applicationContext
        val ids=buttons.keys.map{it.id}
        if(ids.isEmpty())return
        Thread({
            val snapshot=runCatching{
                com.rehab2.data.ProfileExchange.bookmarks(app,owner,ids)
            }.getOrNull()?:return@Thread
            a.runOnUiThread{
                if(view!=bookmarkView || !ready() || !snapshot.grant.active())return@runOnUiThread
                for((source,button) in buttons){
                    val old=snapshot.rows.getValue(source.id)
                    button.text=t(when{old.conflict->"reviewStar";old.starred->"removeStar";else->"addStar"})
                    button.visibility=View.VISIBLE
                    button.setOnClickListener{
                        if(view!=bookmarkView || !ready() || source !in sources())return@setOnClickListener
                        fun edit(star:Boolean){
                            if(view!=bookmarkView || !ready() || !button.isEnabled || source !in sources())return
                            buttons.values.forEach{it.isEnabled=false}
                            Thread({
                                val ok=runCatching{
                                    com.rehab2.data.ProfileExchange.editBookmark(app,snapshot,source.id,star){
                                        view==bookmarkView
                                    }
                                }.isSuccess
                                a.runOnUiThread refreshed@{
                                    if(view!=bookmarkView || !ready())return@refreshed
                                    if(!ok)Toast.makeText(a,t("starChanged"),Toast.LENGTH_LONG).show()
                                    show()
                                }
                            },"rehab-tv-edit").start()
                        }
                        if(!old.conflict)edit(!old.starred)
                        else{
                            editor?.dismiss()
                            editor=AlertDialog.Builder(a).setTitle(source.name).setMessage(t("starConflict"))
                                .setPositiveButton(t("addStar")){_,_->edit(true)}
                                .setNegativeButton(t("removeStar")){_,_->edit(false)}
                                .setNeutralButton(t("cancel"),null).show()
                        }
                    }
                }
            }
        },"rehab-tv-stars").start()
    }
    private fun stations(){
        val root=page(t("radio"))
        root.tile(button(t("title")){show()})
        val stations=RadioStationStore(a).loadStations().filter{it.visible}.sortedWith(compareBy({it.page},{it.position}))
        if(stations.isEmpty())root.tile(title(t("empty")))
        stations.forEach{v->root.tile(button(v.name){close();radio?.invoke(v)})}
    }
    private fun prompt(builder:AlertDialog.Builder){
        editor?.dismiss()
        editor=builder.setNegativeButton(t("cancel"),null).show()
    }
    private fun choose(v:Source){
        if(!ready()||v !in sources())return
        if(v.web){openWeb(v);return}
        val launch=catalog.launch(v)?:return fail()
        prompt(AlertDialog.Builder(a).setTitle(v.name).setMessage(t("ext")).setPositiveButton(t("go")){_,_->
            if(ready() && v in sources() && catalog.launch(v)?.component==launch.component){
                runCatching{
                    val tap=catalog.tap(v)
                    a.startActivity(launch)
                    previous=v;external=true
                    close()
                    runCatching{catalog.record(v,tap)}
                    runCatching{returnNotice()}
                }.onFailure{fail()}
            }
        })
    }
    private fun returnNotice(){
        val service=a.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26)service.createNotificationChannel(NotificationChannel("video_return","REHAB · "+t("title"),NotificationManager.IMPORTANCE_LOW))
        val intent=Intent(a,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending=PendingIntent.getActivity(a,5188,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        service.notify("tv",5188,NotificationCompat.Builder(a,"video_return").setSmallIcon(android.R.drawable.ic_media_previous)
            .setContentTitle(t("back")).setContentText("REHAB").setContentIntent(pending).setAutoCancel(true).setSilent(true).build())
    }
    private fun clearNotice()=(a.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel("tv",5188)
    fun pause(){web?.onPause()}
    fun resume(){
        if(external)clearNotice()
        if(!ready()){close();return}
        external=false
        web?.onResume()
        if(interrupted){
            interrupted=false
            val v=previous
            if(v!=null&&v in sources())prompt(AlertDialog.Builder(a).setTitle(v.name).setPositiveButton(t("again")){_,_->choose(v)})
            else show()
        }
    }
    fun callStarted(){
        if(dialog?.isShowing==true||external){
            if(web==null&&!external)previous=null
            interrupted=true;external=false;clearNotice();close()
        }
    }
    @Suppress("SetJavaScriptEnabled")
    private fun openWeb(v:Source){
        if(!VideoPolicy.allowed(v.target))return fail()
        val root=page(v.name)
        root.tile(button(t("source")){show()})
        val info=title(t("wait"),16f);root.tile(info)
        val view=runCatching{WebView(a)}.getOrElse{fail();return}
        val tap=catalog.tap(v)
        web=view;previous=v
        val load=VideoAttempt(v.target)
        attempt=load
        val retry=button(t("retry")){
            if(ready() && attempt===load && v in sources())openWeb(v)
        }.apply{visibility=View.GONE}
        root.tile(retry)
        fun errorState(){
            if(attempt!==load)return
            load.fail()
            info.visibility=View.VISIBLE;info.text=t("unavailable")
            retry.visibility=View.VISIBLE
        }
        // No JS bridge, downloads, popups, file access, intents or cross-site top-level navigation.
        fun permitted(url:Uri)=load.permits(url.toString())
        view.settings.apply{
            allowFileAccess=false;allowContentAccess=false;javaScriptEnabled=true;domStorageEnabled=true
            javaScriptCanOpenWindowsAutomatically=false;setSupportMultipleWindows(true)
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW;mediaPlaybackRequiresUserGesture=true
        }
        view.setDownloadListener{_,_,_,_,_->}
        view.webChromeClient=WebChromeClient()
        view.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(w:WebView,r:WebResourceRequest)=if(r.isForMainFrame)!permitted(r.url) else r.url.scheme!="https"
            @Deprecated("Compatibility")
            override fun shouldOverrideUrlLoading(w:WebView,url:String)=!permitted(Uri.parse(url))
            override fun onPageStarted(w:WebView,url:String,icon:android.graphics.Bitmap?){
                if(web===w && !load.permits(url)){errorState();w.stopLoading()}
            }
            override fun onPageCommitVisible(w:WebView,url:String){
                if(web===w && load.loading() && load.permits(url)){info.visibility=View.GONE;retry.visibility=View.GONE}
            }
            override fun onPageFinished(w:WebView,url:String){
                if(web===w && load.finish(url,ready() && v in sources())){
                    info.visibility=View.GONE;retry.visibility=View.GONE
                    runCatching{catalog.record(v,tap)}
                }
            }
            override fun onReceivedError(w:WebView,r:WebResourceRequest,e:WebResourceError){if(web===w && r.isForMainFrame)errorState()}
            @Deprecated("Compatibility")
            override fun onReceivedError(w:WebView,code:Int,message:String?,url:String?){
                if(Build.VERSION.SDK_INT<23 && web===w)errorState()
            }
            override fun onReceivedSslError(w:WebView,h:SslErrorHandler,e:android.net.http.SslError){
                h.cancel()
                if(web===w && load.permits(e.url.orEmpty()))errorState()
            }
            override fun onReceivedHttpError(w:WebView,r:WebResourceRequest,e:WebResourceResponse){if(web===w && r.isForMainFrame)errorState()}
        }
        root.addView(view,LinearLayout.LayoutParams(-1,(a.resources.displayMetrics.heightPixels-dp(330)).coerceAtLeast(dp(280))))
        view.postDelayed({
            if(web===view && load.loading() && info.visibility==View.VISIBLE){
                retry.visibility=View.VISIBLE
                info.text=t("timeout")
            }
        },15000)
        view.loadUrl(v.target)
    }
    fun manage(){
        check(a is com.rehab2.SettingsActivity)
        if(!ready())return
        val root=page(t("edit"),true)
        val items=runCatching{catalog.load()}.getOrElse{fail();return}
        fun commit(list:List<Source>){
            if(!ready())return
            runCatching{catalog.save(list)}.onSuccess{manage()}.onFailure{Toast.makeText(a,t("invalid"),Toast.LENGTH_LONG).show()}
        }
        fun form(item:Source?){
            val box=column().apply{setPadding(dp(18),0,dp(18),0)}
            val name=EditText(a).apply{hint=t("name");setText(item?.name);setSingleLine()}
            val url=EditText(a).apply{hint=t("url");setSingleLine()}
            box.addView(name)
            if(item==null)box.addView(url)
            val tags=listOf("","sl","uk")
            val languages=Spinner(a).apply{
                adapter=ArrayAdapter(a,android.R.layout.simple_spinner_dropdown_item,listOf(t("any"),"Slovenščina","Українська"))
                setSelection(tags.indexOf(item?.lang?:"").coerceAtLeast(0))
            }
            box.addView(languages)
            prompt(AlertDialog.Builder(a).setTitle(t(if(item==null)"add" else "rename")).setView(box)
                .setPositiveButton(t("save")){_,_->
                    val v=(item?:Source("",url.text.toString().trim())).copy(name=name.text.toString().trim(),lang=tags[languages.selectedItemPosition])
                    if(item==null&&!v.web)fail() else commit(if(item==null)items+v else items.map{if(it==item)v else it})
                })
        }
        root.tile(button(t("add"),teal){form(null)})
        root.tile(button(t("apps"),teal){
            val apps=catalog.apps().filter{app->items.none{it.target==app.target}}
            if(apps.isEmpty())root.tile(title(t("empty")))
            else prompt(AlertDialog.Builder(a).setTitle(t("apps")).setItems(apps.map{it.name+"\n"+it.target}.toTypedArray()){_,i->commit(items+apps[i])})
        })
        items.forEachIndexed{i,v->
            root.tile(title(v.name))
            root.tile(title(v.target,14f))
            val line=row()
            fun move(by:Int){val next=items.toMutableList();java.util.Collections.swap(next,i,i+by);commit(next)}
            if(i>0)line.tile(button("↑"){move(-1)}.apply{contentDescription=t("up")},0,1f)
            if(i<items.lastIndex)line.tile(button("↓"){move(1)}.apply{contentDescription=t("down")},0,1f)
            line.tile(button(t("rename")){form(v)},0,2f)
            line.tile(button(t("remove"),Color.rgb(145,42,52)){
                prompt(AlertDialog.Builder(a).setTitle(v.name).setPositiveButton(t("remove")){_,_->commit(items-v)})
            },0,2f)
            root.addView(line)
        }
    }
}
