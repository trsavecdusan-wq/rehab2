package com.rehab2

import com.rehab2.rehabilitation.ChoiceOrigin
import com.rehab2.rehabilitation.watchRecommendation
import com.rehab2.rehabilitation.bindOrigin
import com.rehab2.ui.RehabDesign

import android.graphics.*
import android.media.MediaMetadataRetriever
import android.os.*
import android.view.View
import android.widget.*
import com.rehab2.aac.AacPatientImages
import com.rehab2.calls.CallLobby
import com.rehab2.calls.CallNetwork
import com.rehab2.data.RehabDatabase
import com.rehab2.data.ProfileExchange
import com.rehab2.music.*
import com.rehab2.patient.PatientUsage
import com.rehab2.patient.UsageStore
import com.rehab2.radio.RadioPlayerController
import com.rehab2.settings.L10n
import java.util.UUID

/** Local, voluntary listening. No speech generation, microphone, playlist autoplay or new audio gain. */
class MusicActivity:com.rehab2.settings.LocalizedActivity() {
    private lateinit var owner:String
    private lateinit var db:RehabDatabase
    private lateinit var store:LocalMusicStore
    private var player:RadioPlayerController?=null
    private var lobby:CallLobby?=null
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val handler=Handler(Looper.getMainLooper())
    @Volatile private var foreground=false
    @Volatile private var bookmarkView=0L
    private val scans=java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile private var closed=false
    private var revision=0L
    private var tracks=emptyList<LocalMusicTrack>()
    private var favorites=emptySet<String>()
    private var selected:LocalMusicTrack?=null
    private var playTap:com.rehab2.rehabilitation.ChoiceOrigin.MediaTap?=null
    private var choiceRecorded=false
    private var favoritePending=false
    private var playing=false
    private var ended=false
    private var failed=false
    private var desiredPlay=false
    @Volatile private var generation=0L
    private var suggestionTicket:Long?=null
    private fun validPicks()=suggestionTicket?.let{ChoiceOrigin.accepts(owner,it)}==true
    private var recommended=emptyList<String>()
    private var favoritesOnly=false
    private var shown=20
    private var rhythmEnabled=false
    private val rhythm=MusicPreferences.Rhythm()
    private lateinit var root:LinearLayout
    private lateinit var status:TextView
    private var playButton:Button?=null
    private var rhythmButton:Button?=null
    private var cover:Cover?=null
    private var picture:Bitmap?=null
    private var permission=UsageStore.Permission(false,0)
    private var usage:PatientUsage.Collector?=null
    private var usageFailed=false
    private var usageNotice:TextView?=null
    private val usageRun=UUID.randomUUID().toString()
    private val heartbeat=object:Runnable {override fun run(){
        if(playing&&current()&&foreground){saveUsage(true);handler.postDelayed(this,30000)}else saveUsage(false)
    }}
    private fun t(key:String,vararg args:Pair<String,String>)=L10n.text("music.$key",L10n.ui(this),*args)
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun current()=::owner.isInitialized&&!closed&&AacPatientImages.store(this).currentPatientId()==owner
    private fun actionable()=current()&&foreground&&CallNetwork.active==null
    private fun clock()=PatientUsage.Clock(System.currentTimeMillis(),SystemClock.elapsedRealtime(),usageRun)
    private fun beginUsage(){if(!permission.enabled||usageFailed||!actionable())return
        if(usage==null)usage=PatientUsage.Collector(owner,"music",UUID.randomUUID().toString(),permission.revision)
        if(usage?.begin(clock())==true){handler.removeCallbacks(heartbeat);handler.postDelayed(heartbeat,30000)}
    }
    private fun saveUsage(keep:Boolean){if(!keep)handler.removeCallbacks(heartbeat)
        val collector=usage?:return
        val segment=if(keep)collector.checkpoint(clock())else collector.pause(clock())
        if(segment!=null)worker.execute{
            val ok=runCatching{AacPatientImages.store(this).currentPatientId()==owner&&UsageStore(db).append(owner,"music",collector.session,segment)}.getOrDefault(false)
            if(!ok)runOnUiThread{if(current()){usageFailed=true;usage=null;handler.removeCallbacks(heartbeat);usageNotice?.text=L10n.uiText(this,"usage.unavailable")}}
        }
    }
    override fun onCreate(saved:Bundle?){super.onCreate(saved)
        if(android.os.Build.VERSION.SDK_INT<26||CallNetwork.peer(this)||CallNetwork.active!=null){finish();return}
        owner=AacPatientImages.store(this).currentPatientId();db=RehabDatabase(this);store=LocalMusicStore(this)
        page();status.text=t("loading")
        val initialTicket=ChoiceOrigin.ticket(owner)
        worker.execute{val result=runCatching{
            val record=db.list(owner,"state").firstOrNull{it.id=="music_preferences"}
            val list=store.getAllTracks()
            require(list.size<=5000&&list.map{it.id}.distinct().size==list.size)
            list.forEach{require(UUID.fromString(it.id).toString()==it.id)}
            val guide=com.rehab2.rehabilitation.PersonalGuide(db,owner)
            val allowed=guide.permission()
            val picks=if(allowed.enabled)guide.recommendations(list.map{it.id},MusicPreferences.favorites(owner,record?.value)) else emptyList()
            Triple(list,record,allowed to picks)
        };runOnUiThread{if(current())result.fold({(list,record,allowed)->
            runCatching{favorites=MusicPreferences.favorites(owner,record?.value)}.onFailure{status.text=t("storageError");return@fold}
            revision=record?.revision?:0;tracks=list;permission=allowed.first
            suggestionTicket=initialTicket
            recommended=if(validPicks())allowed.second else emptyList()
            library()
        },{status.text=t("storageError")})}}
    }
    private fun page(){bookmarkView++;playButton=null;rhythmButton=null;cover=null
        val shell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(8),dp(10),dp(8));setBackgroundColor(RehabDesign.background)}
        shell.addView(com.rehab2.ui.CommunicatorReturn.button(this){exit()},LinearLayout.LayoutParams(-1,-2))
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        shell.addView(ScrollView(this).apply{addView(root)},LinearLayout.LayoutParams(-1,0,1f));setContentView(shell)

        status=TextView(this).apply{RehabDesign.text(this);textSize=12f;setPadding(0,dp(8),0,dp(8))};root.addView(status)
        usageNotice=if(permission.enabled)TextView(this).apply{RehabDesign.text(this);text=L10n.uiText(this@MusicActivity,if(usageFailed)"usage.unavailable" else "usage.visibleNotice");textSize=16f;root.addView(this)}else null
    }
    private fun button(label:String,action:()->Unit)=Button(this).apply{
        com.rehab2.ui.RehabDesign.patientButton(this)
        val symbol=when(label){
            t("favorites"),t("addFavorite")->"⭐"
            t("removeFavorite")->"☆"
            t("more")->"⬇"
            t("chooseOther")->"↩"
            t("play")->"▶️"
            t("all")->"🎶"
            else->if(label.startsWith("★"))"⭐" else if(label.startsWith("♫ ")){
                val symbols=listOf("🎹","🎺","🎸","🎻","🥁","🎷","🎤","🪗")
                "🎵"+symbols[tracks.indexOfFirst{it.displayName==label.drop(2)}.coerceAtLeast(0)%symbols.size]
            } else "🎵"
        }
        com.rehab2.ui.pictureCaption(this,symbol,label)
        setOnClickListener{if(actionable())action()};root.addView(this,LinearLayout.LayoutParams(-1,-2))
    }
    private fun library(){page();status.contentDescription=t(if(tracks.isEmpty())"empty" else "choose");status.text=""
        if(tracks.isEmpty()){com.rehab2.ui.pictureCaption(status,"🎧 ∅",t("empty"),52);return}
        if(!validPicks())recommended=emptyList()
        val panel=root
        if(!favoritesOnly&&recommended.isNotEmpty()){
            status.text=L10n.uiText(this,"web.play.musicPicks")
            panel.watchRecommendation({root===panel && !closed && validPicks()}){
                if(current() && root===panel){recommended=emptyList();library()}
            }
        }
        if(!favoritesOnly)recommended.forEach{id->tracks.firstOrNull{it.id==id}?.let{track->
            button("✦ "+track.displayName){
                if(root===panel && validPicks())select(track)
                else if(root===panel){recommended=emptyList();library()}
            }
        }}
        button(t(if(favoritesOnly)"all" else "favorites")){favoritesOnly=!favoritesOnly;shown=20;library()}
        sharedButton(null)
        val list=tracks.filter{!favoritesOnly||it.id in favorites}.sortedByDescending{it.id in favorites}
        if(list.isEmpty())status.text=t("noFavorites")
        list.take(shown).forEach{track->button((if(track.id in favorites)"★ " else "♫ ")+track.displayName){select(track)}}
        if(list.size>shown)button(t("more")){shown+=20;library()}
    }
    private fun releasePlayer(){generation++;playTap=null;choiceRecorded=false;desiredPlay=false;playing=false;saveUsage(false);player?.release();player=null;ended=false}
    private fun select(track:LocalMusicTrack){
        releasePlayer();selected=track;failed=false;rhythm.reset();usage=null;picture=null;playable=null;prepared=false;detail()
        val token=generation
        var heard=false
        var completed=false
        val selectedAt=System.currentTimeMillis()
        worker.execute{val result=runCatching{store.resolveTrack(track)}
            runOnUiThread{if(current()&&token==generation)result.fold({file->
                val control=RadioPlayerController(this,{state->if(current()&&token==generation){
                    when(state){RadioPlayerController.Status.LOADING->status.text=t("loading");RadioPlayerController.Status.PLAYING->Unit;RadioPlayerController.Status.ERROR->{failed=true;pause();status.text=t("playError")}}
                }},onPlaybackChanged={isPlaying,isEnded->if(current()&&token==generation){
                    if(isPlaying && desiredPlay && !choiceRecorded)playTap?.let{tap->
                        playTap=null;choiceRecorded=true
                        worker.execute{runCatching{
                            if(current())com.rehab2.rehabilitation.PersonalGuide(db,owner).selectedMusic(track.id,tap)
                        }}
                    }
                    if(permission.enabled&&((isPlaying&&!heard)||(heard&&isEnded&&!completed))){
                        heard=true;completed=isEnded
                        val p=permission
                        worker.execute{runCatching{if(current())com.rehab2.rehabilitation.PersonalGuide(db,owner).music(track.id,isEnded,p,selectedAt)}}
                    }
                    playing=isPlaying;ended=isEnded
                    if(isEnded)desiredPlay=false
                    if(isPlaying)beginUsage()else saveUsage(false)
                    updatePlayback()
                }})
                player=control
                // Selection is not playback: prepare only after an explicit Play press.
                buttonReady(file,token)
            },{failed=true;status.text=t("missing");playButton?.isEnabled=false})}
            val bitmap=result.getOrNull()?.let{file->runCatching{
                val reader=MediaMetadataRetriever()
                try {reader.setDataSource(file.path);val bytes=reader.embeddedPicture?:return@runCatching null
                    if(bytes.size>2*1024*1024)return@runCatching null
                    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                    if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>20000||bounds.outHeight>20000)return@runCatching null
                    var sample=1;while(maxOf(bounds.outWidth,bounds.outHeight)/sample>512)sample*=2
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample})
                }finally{reader.release()}
            }.getOrNull()}
            runOnUiThread{if(current()&&token==generation){picture=bitmap;cover?.invalidate()}else bitmap?.recycle()}
        }
    }
    private var playable:java.io.File?=null
    private var prepared=false
    private fun buttonReady(file:java.io.File,token:Long){if(token!=generation)return;playable=file;prepared=false;playButton?.isEnabled=true;updatePlayback()}
    private fun detail(){page();val track=selected?:return
        root.addView(TextView(this).apply{RehabDesign.text(this);text=track.displayName;textSize=12f})
        cover=Cover();root.addView(cover,LinearLayout.LayoutParams(-1,dp(180)))
        playButton=button(t("play")){
            if(desiredPlay){pause()}else if(!failed){
                val file=playable?:return@button
                if(!choiceRecorded)playTap=com.rehab2.rehabilitation.ChoiceOrigin.mediaTap(owner,permission,track.id)
                desiredPlay=true
                runCatching{if(!prepared){prepared=true;player?.playLocal(file)}else player?.resume()}.onFailure{failed=true;pause();status.text=t("playError")}
            };updatePlayback()
        }.apply{isEnabled=player!=null&&!failed}
        button(t(if(track.id in favorites)"removeFavorite" else "addFavorite")){toggleFavorite(track)}
        sharedButton(track)
        val toggle=CheckBox(this).apply{RehabDesign.text(this);text="🥁";contentDescription=t("rhythm");textSize=30f;minHeight=dp(60);isChecked=rhythmEnabled
            setOnCheckedChangeListener{_,value->rhythmEnabled=value;rhythmButton?.visibility=if(value)View.VISIBLE else View.GONE}}
        root.addView(toggle)
        rhythmButton=button(t("tap","count" to L10n.number(rhythm.taps,L10n.ui(this)))){
            if(playing&&rhythmEnabled&&rhythm.tap(SystemClock.elapsedRealtime()))rhythmButton?.let{com.rehab2.ui.pictureCaption(it,"👏",t("tap","count" to L10n.number(rhythm.taps,L10n.ui(this))))}
        }.apply{visibility=if(rhythmEnabled)View.VISIBLE else View.GONE}
        root.addView(TextView(this).apply{RehabDesign.text(this);text=t("rhythmHelp");textSize=11f})
        button(t("chooseOther")){releasePlayer();selected=null;picture=null;library()}
        updatePlayback()
    }
    // Existing local stars are never sent or replaced. Resolve only files
    // selected in this view. Do not block playback, calls or tracking writes.
    private fun contentKey(track:LocalMusicTrack,valid:()->Boolean):String{
        val file=store.resolveTrack(track)
        val length=file.length()
        val modified=file.lastModified()
        check(length>0 && (track.sizeBytes<=0 || length==track.sizeBytes))
        val digest=file.inputStream().use{MusicPreferences.fingerprint(it,length,valid)}
        check(valid() && file.length()==length && file.lastModified()==modified && store.resolveTrack(track)==file)
        return digest
    }
    private fun sharedButton(track:LocalMusicTrack?){
        val view=bookmarkView
        val app=applicationContext
        val shared=button(""){}.apply{visibility=View.GONE}
        fun valid()=view==bookmarkView && !closed
        scans.execute{
            if(!valid())return@execute
            val access=runCatching{ProfileExchange.bookmarks(app,owner,emptyList(),true)}.getOrNull()?:return@execute
            val key=if(track==null)null else runCatching{contentKey(track,::valid)}.getOrNull()
            val marks=if(key==null)access else runCatching{
                ProfileExchange.bookmarks(app,owner,listOf(key),true)
            }.getOrNull()?:return@execute
            runOnUiThread{
                if(!valid() || !current() || !access.grant.active() || access.grant!=marks.grant)return@runOnUiThread
                shared.visibility=View.VISIBLE
                if(track==null){
                    com.rehab2.ui.pictureCaption(shared,"👥 🎵",t("sharedList"))
                    shared.setOnClickListener{if(valid() && actionable())sharedPage(marks,0)}
                    return@runOnUiThread
                }
                if(key==null){com.rehab2.ui.pictureCaption(shared,"🔒",t("sharedUnavailable"));shared.isEnabled=false;return@runOnUiThread}
                val before=marks.rows.getValue(key)
                com.rehab2.ui.pictureCaption(shared,if(before.starred)"👥 ⭐" else "👥 ☆",t(when{before.conflict->"reviewShared";before.starred->"dropShared";else->"addShared"}))
                fun edit(star:Boolean){
                    if(!valid() || !actionable() || !shared.isEnabled)return
                    shared.isEnabled=false
                    scans.execute{
                        val ok=runCatching{
                            check(valid() && foreground && contentKey(track){valid() && foreground}==key)
                            ProfileExchange.editBookmark(app,marks,key,star){valid() && foreground}
                        }.isSuccess
                        runOnUiThread done@{
                            if(!valid() || !current())return@done
                            if(!ok)Toast.makeText(this,t("sharedChanged"),Toast.LENGTH_LONG).show()
                            detail()
                        }
                    }
                }
                shared.setOnClickListener{
                    if(!valid() || !actionable())return@setOnClickListener
                    if(!before.conflict)edit(!before.starred)
                    else androidx.appcompat.app.AlertDialog.Builder(this).setTitle(track.displayName)
                        .setMessage(t("reviewShared"))
                        .setPositiveButton(t("addShared")){_,_->edit(true)}
                        .setNegativeButton(t("dropShared")){_,_->edit(false)}
                        .setNeutralButton(t("cancelShared"),null).show()
                }
            }
        }
    }

    private fun sharedPage(viewState:ProfileExchange.Marks,offset:Int){
        page()
        val view=bookmarkView
        fun valid()=bookmarkView==view && foreground && !closed && viewState.grant.active()
        button(t("all")){favoritesOnly=false;library()}
        status.text=t("loading")
        val part=tracks.drop(offset).take(20)
        val app=applicationContext
        scans.execute{
            val rows=runCatching{
                val keys=part.map{track->
                    check(valid())
                    track to runCatching{contentKey(track,::valid)}.getOrNull()
                }
                val results=checkNotNull(ProfileExchange.bookmarks(app,owner,keys.mapNotNull{it.second}.distinct(),true))
                check(viewState.grant==results.grant)
                keys.map{(track,key)->track to key?.let{results.rows.getValue(it)}}
            }.getOrNull()
            runOnUiThread done@{
                if(bookmarkView!=view || !current())return@done
                if(!valid() || rows==null){status.text=t("sharedChanged");return@done}
                val found=rows.filter{it.second?.starred==true || it.second?.conflict==true}
                status.text=t(if(found.isEmpty())"sharedNone" else "sharedList")
                if(rows.any{it.second==null})status.append("\n"+t("sharedUnavailable"))
                for((track,mark) in found){
                    button((if(mark?.conflict==true)"? " else "★ ")+track.displayName){
                        if(valid())select(track) else library()
                    }
                }
                if(offset>0)button(t("previousShared")){sharedPage(viewState,maxOf(0,offset-20))}
                if(offset+part.size<tracks.size)button(t("more")){sharedPage(viewState,offset+part.size)}
            }
        }
    }
    private fun toggleFavorite(track:LocalMusicTrack){
        if(favoritePending)return
        val next=if(track.id in favorites)favorites-track.id else favorites+track.id
        if(next.size>500){status.text=t("favoriteLimit");return}
        val expected=revision
        val add=track.id in next
        val tap=if(add)ChoiceOrigin.mediaTap(owner,permission,track.id) else null
        // Disable the action while its optimistic, patient-owned transaction is pending.
        favoritePending=true;val token=generation
        worker.execute{val result=runCatching{
            MusicPreferences.edit(db,owner,track.id,add,expected,tap){current() && generation==token}
        }
            runOnUiThread{favoritePending=false;if(current())result.fold({
                revision=it;favorites=next;recommended=emptyList()
                if(token==generation)detail()
            },{status.text=t("storageError")})}}
    }
    private fun updatePlayback(){if(!::status.isInitialized)return
        playButton?.let{com.rehab2.ui.pictureCaption(it,if(desiredPlay)"⏸" else if(ended)"🔁" else "▶️",t(if(desiredPlay)"pause" else if(ended)"again" else "play"))}
        if(!failed&&selected!=null)status.text=t(if(playing)"playing" else if(ended)"ended" else if(desiredPlay)"loading" else "paused")
        rhythmButton?.isEnabled=playing
    }
    private fun pause(){playTap=null;desiredPlay=false;player?.pause();playing=false;saveUsage(false);updatePlayback()}
    private fun exit(){pause();finish()}
    override fun onBackPressed(){exit()}
    override fun onResume(){super.onResume();foreground=true
        if(::owner.isInitialized&&!current()){finish();return}
        if(::db.isInitialized&&CallNetwork.enabled(this))lobby=CallLobby(this){pause()}
    }
    override fun onPause(){foreground=false;pause();lobby?.close();lobby=null;super.onPause()}
    override fun onDestroy(){releasePlayer();closed=true;scans.shutdownNow();handler.removeCallbacksAndMessages(null)
        if(::db.isInitialized)worker.execute{db.close()};worker.shutdown();super.onDestroy()}
    private inner class Cover:View(this@MusicActivity){private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        init{contentDescription=t("cover")}
        override fun onDraw(canvas:Canvas){super.onDraw(canvas)
            val side=minOf(width,height)*.9f;val x=(width-side)/2;val y=(height-side)/2
            paint.color=0xff31536b.toInt();canvas.drawRoundRect(x,y,x+side,y+side,dp(16).toFloat(),dp(16).toFloat(),paint)
            val bitmap=picture
            if(bitmap!=null){val scale=side/maxOf(bitmap.width,bitmap.height);val w=bitmap.width*scale;val h=bitmap.height*scale
                canvas.drawBitmap(bitmap,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),paint)
            }else{paint.color=Color.WHITE;paint.textSize=side*.65f;paint.textAlign=Paint.Align.CENTER;canvas.drawText("♫",width/2f,height/2f-(paint.ascent()+paint.descent())/2,paint)}
        }
    }
}
