package com.rehab2

import android.graphics.*
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.rehab2.aac.*
import com.rehab2.rehabilitation.*
import com.rehab2.settings.L10n
import java.util.concurrent.Executor

/** Created only by the protected learning workspace. All proposals stay in RAM until batch approval. */
internal class SheetEditor(private val a:LearningSettingsActivity,private val executor:Executor,
                          private val repository:()->LearningRepository,private val owner:()->String){
    private fun t(k:String)=L10n.text("sheet.$k",L10n.professional(a))
    private fun live()=!a.isFinishing&&!a.isDestroyed&&owner()==AacPatientImages.store(a).currentPatientId()
    private fun error(){if(live())Toast.makeText(a,t("error"),Toast.LENGTH_LONG).show()}
    private var dialog:android.app.Dialog?=null
    @Volatile private var generation=0L
    private var approval:Pair<Long,Boolean>?=null
    private fun authorized(camera:Boolean):Boolean{
        val pending=approval;approval=null
        return pending==(generation to camera) && live()
    }
    private var personal=false
    private var revision=0L
    private val batch=mutableListOf<SheetReview.Candidate>()
    private val references=mutableMapOf<String,SheetReview.Reference>()
    private fun clearBatch(){batch.clear();references.clear()}
    private fun original(item:AacItem):ByteArray? {
        val file=AacPatientImages.resolve(a,item)?:return null
        val size=file.length()
        require(file.isFile && size in 1..16777216L)
        val bytes=ByteArray(size.toInt())
        java.io.DataInputStream(file.inputStream()).use{it.readFully(bytes);check(it.read()==-1)}
        return bytes
    }
    private fun smallPreview(bytes:ByteArray?)=bytes?.let{
        val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(it,0,it.size,opt)
        require(opt.outWidth in 1..16000 && opt.outHeight in 1..16000)
        opt.inJustDecodeBounds=false
        opt.inSampleSize=1
        while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize>320)opt.inSampleSize*=2
        checkNotNull(BitmapFactory.decodeByteArray(it,0,it.size,opt))
    }
    private fun previewPattern(bitmap:Bitmap?):String {
        if(bitmap==null)return ""
        val scale=minOf(1f,224f/maxOf(bitmap.width,bitmap.height))
        val small=Bitmap.createScaledBitmap(bitmap,(bitmap.width*scale).toInt().coerceIn(1,224),
            (bitmap.height*scale).toInt().coerceIn(1,224),true)
        try{
            val pixels=IntArray(small.width*small.height)
            small.getPixels(pixels,0,small.width,0,0,small.width,small.height)
            return SheetReview.pattern(small.width,small.height,pixels)
        }finally{if(small!==bitmap)small.recycle()}
    }
    private var source:Bitmap?=null
    private var originalBoard:Bitmap?=null
    private var regions=listOf<FloatArray>()
    private var detected=0
    private var choices=listOf<AacItem>()
    private var committed=listOf<org.json.JSONObject>()
    private var working=false
    // Resolve only actual SL/UK entries. An absent translation stays editable and
    // empty instead of being persisted under a different language.
    private fun reviewedItems():List<AacItem> = LiveSuggestions.answerCatalogue(a).values.map{item->
        val resolver=AacLocalizedTextResolver
        fun label(language:String)=if(resolver.hasStoredLabelForLanguage(item,language))
            resolver.resolveLabel(item,language) else ""
        fun speech(language:String)=if(resolver.hasStoredSpeakTextForLanguage(item,language))
            resolver.resolveSpeakText(item,language) else label(language)
        item.copy(labelSl=label("sl"),labelUk=label("uk"),speakTextSl=speech("sl"),speakTextUk=speech("uk"))
    }
    private val pick=a.registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(authorized(false) && uri!=null)load(uri,0)
    }
    private var capture:com.rehab2.camera.MirrorPanel?=null
    private val cameraPermission=a.registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(authorized(true)){
            if(granted)runCatching{showCamera()}.onFailure{close();error()} else error()
        }
    }
    private fun stopCamera(){
        val panel=capture?:return
        capture=null
        panel.destroy()
    }
    fun pause(){
        if(capture!=null)close()
    }
    private fun showCamera(){
        if(!live() || capture!=null)return
        val step=++generation
        dialog?.dismiss()
        val panel=com.rehab2.camera.MirrorPanel(a,{bytes->
            if(!live() || generation!=step || capture==null || dialog?.isShowing!=true || working){
                bytes.fill(0)
            }else{
                stopCamera()
                dialog?.dismiss()
                dialog=null
                task({try { SheetImage.decode(bytes) } finally { bytes.fill(0) }}){image->analyze(image)}
            }
        },{if(generation==step)close()})
        capture=panel
        val d=android.app.Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen)
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        d.setContentView(panel)
        d.setOnCancelListener{if(dialog===d)close()}
        dialog=d
        d.show()
        panel.resume()
    }
    private fun <T> task(block:()->T,done:(T)->Unit){
        if(!live()||working)return
        working=true
        val step=generation
        executor.execute{
            val result=runCatching{check(live());block()}
            a.runOnUiThread{
                working=false
                if(live()&&generation==step)result.fold(done){error()}
            }
        }
    }
    private fun screen(title:String,content:LinearLayout.()->Unit){
        generation++
        dialog?.dismiss()
        val col=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16)}
        col.content()
        val d=AlertDialog.Builder(a).setTitle(title).setView(ScrollView(a).apply{addView(col)}).create()
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog=d
        d.setOnCancelListener{if(dialog===d)close()}
        d.show()
    }
    fun close(){generation++;stopCamera();approval=null;personal=false;dialog?.dismiss();dialog=null;clearBatch();source=null;originalBoard=null;choices=emptyList();committed=emptyList()}
    private fun LinearLayout.note(s:String){addView(TextView(a).apply{text=s;textSize=17f})}
    private fun LinearLayout.action(s:String,run:()->Unit){
        val screen=generation
        addView(Button(a).apply{text=s;setOnClickListener{if(live()&&!working&&generation==screen&&isShown)run()}})
    }
    private fun LinearLayout.picture(b:Bitmap?,height:Int=180){
        if(b==null)return
        // Draw only behind the bitmap, never into the candidate or its PNG.
        val preview=object:ImageView(a){
            private val squares=Paint()
            private val tileSize=(10*resources.displayMetrics.density).toInt().coerceAtLeast(4)
            override fun onDraw(canvas:Canvas){
                val rect=drawable?.bounds?.let{RectF(it)}
                if(rect!=null && b.hasAlpha()){
                    imageMatrix.mapRect(rect)
                    val state=canvas.save()
                    canvas.clipRect(rect)
                    for(y in 0 until this.height step tileSize)for(x in 0 until width step tileSize){
                        squares.color=if((x/tileSize+y/tileSize)%2==0)Color.WHITE else Color.LTGRAY
                        canvas.drawRect(x.toFloat(),y.toFloat(),(x+tileSize).toFloat(),(y+tileSize).toFloat(),squares)
                    }
                    canvas.restoreToCount(state)
                }
                super.onDraw(canvas)
            }
        }
        preview.scaleType=ImageView.ScaleType.FIT_CENTER
        preview.setImageBitmap(b)
        addView(preview,-1,(height*a.resources.displayMetrics.density).toInt())
    }
    fun open(){readIndex(null)}
    private fun readIndex(resume:Int?){
        if(!live()||working)return
        task({
            val db=repository().db
            val row=db.record(owner(),"state",SheetReview.HEAD)
            val ids=row?.value?.getJSONArray("entries")?:org.json.JSONArray()
            val prior=SheetReview.reviewIndex(ids){id->
                check(live())
                checkNotNull(db.record(owner(),"content",id)).value
            }
            Triple(row,prior,reviewedItems())
        }){(row,prior,items)->
            revision=row?.revision?:0;choices=items;committed=prior
            if(resume!=null && resume in regions.indices && source!=null){
                edit(resume)
                return@task
            }
            screen(t("title")){
                note(t("notice"))
                val (plain,edits)=SheetReview.reviewedCounts(prior)
                val known=plain+edits
                if(known>0){
                    val pct=java.text.NumberFormat.getPercentInstance(java.util.Locale.forLanguageTag(L10n.professional(a)))
                    pct.maximumFractionDigits=1
                    note(t("review")+" · "+known+"/"+prior.size)
                    note(t("unchanged")+" · "+plain+" ("+pct.format(plain.toDouble()/known)+")")
                    note(t("adjusted")+" · "+edits+" ("+pct.format(edits.toDouble()/known)+")")
                }
                val rights=CheckBox(a).apply{text=t("rights")};addView(rights)
                val contains=CheckBox(a).apply{text=t("contains")};addView(contains)
                val photos=CheckBox(a).apply{text=t("personal")};addView(photos)
                fun start(isCamera:Boolean,block:()->Unit){
                    if(!rights.isChecked || (contains.isChecked && !photos.isChecked)){error();return}
                    personal=contains.isChecked
                    approval=generation to isCamera
                    runCatching{block()}.onFailure{approval=null;error()}
                }
                action(t("file")){start(false){pick.launch(arrayOf("application/pdf","image/png","image/jpeg","image/webp"))}}
                action(t("camera")){start(true){cameraPermission.launch(android.Manifest.permission.CAMERA)}}
                if(prior.isNotEmpty())action(t("review")){saved(0)}
                if(row?.value?.optBoolean("undo")==true)action(t("undo")){
                    val expected=generation
                    val base=revision
                    task({SheetReview.undo(repository().db,owner(),base){live() && generation==expected}}){open()}
                }
                action(t("exit")){close()}
            }
        }
    }
    private fun saved(index:Int){
        val entry=committed[index]
        task({
            val row=checkNotNull(repository().db.record(owner(),"content",entry.getString("id"))).value
            check(row.getString("module")=="sheet_review" && row.getString("meaning")==entry.getString("meaning"))
            val bytes=SheetReview.verifiedPng(row.getString("image"),entry.getString("hash"))
            val info=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,info)
            require(info.outWidth in 1..224 && info.outHeight in 1..224 && info.outMimeType=="image/png")
            val proposed=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            val current=reviewedItems().singleOrNull{it.id==entry.getString("meaning")}
            val details=current?.let{item->
                val active=original(item)
                val same=SheetReview.matches(row,SheetReview.reference(item.id,active),
                    item.labelSl,item.labelUk.orEmpty(),item.speakTextSl.orEmpty(),item.speakTextUk.orEmpty())
                Triple(item,smallPreview(active),same)
            }
            Triple(row,proposed,details)
        }){(row,bitmap,details)->
            screen(t("review")+" "+(index+1)+"/"+committed.size){
                if(details?.third!=true)note(t("stale"))
                if(details!=null){
                    val (active,image,_)=details
                    note(t("current"))
                    if(image!=null)picture(image)
                    note(active.labelSl+" / "+active.labelUk.orEmpty())
                    note(active.speakTextSl.orEmpty()+" / "+active.speakTextUk.orEmpty())
                }
                note(t("proposal"))
                picture(bitmap)
                for(key in listOf("meaning","sl","speechSl","uk","speechUk"))note(row.getString(key))
                (row.opt("adjusted") as? Boolean)?.let{note(t(if(it)"adjusted" else "unchanged"))}
                if(committed.size>1)action(t("next")){saved((index+1)%committed.size)}
                action(t("exit")){close()}
            }
        }
    }
    private fun load(uri:android.net.Uri,page:Int){
        task({SheetImage.read(a,uri,page)}){(image,count)->
            if(count==1)analyze(image)
            else screen(t("file")+" "+(page+1)+"/"+count){
                picture(image,250)
                action(t("use")){analyze(image)}
                action(t("next")){load(uri,(page+1)%count)}
                action(t("exit")){close()}
            }
        }
    }
    private fun analyze(image:Bitmap){
        task({SheetImage.proposals(image)}){list->
            originalBoard=null
            source=image;regions=list;detected=list.size;clearBatch();edit(0)
        }
    }
    private fun edit(i:Int,prior:FloatArray?=null,board:Boolean=false){
        if(i>=regions.size || batch.size>=24){approve(i);return}
        val original=source?:return
        val points=(prior?:regions[i]).clone()
        screen(t("title")+" "+(i+1)+"/"+regions.size){
            note(t(if(points[8]>0)"inspect" else "corners"))
            if(board)note(t("boardHint"))
            var corner=0
            var touches=0
            val view=object:ImageView(a){
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.MAGENTA;strokeWidth=4f}
                override fun onDraw(canvas:Canvas){
                    super.onDraw(canvas)
                    val b=drawable?.bounds?:return
                    val xy=FloatArray(8){index->points[index]*(if(index%2==0)b.width() else b.height())}
                    imageMatrix.mapPoints(xy)
                    for(j in 0..6 step 2){
                        canvas.drawLine(xy[j],xy[j+1],xy[(j+2)%8],xy[(j+3)%8],paint)
                        canvas.drawCircle(xy[j],xy[j+1],8f,paint)
                    }
                }
            }
            view.scaleType=ImageView.ScaleType.FIT_CENTER;view.setImageBitmap(original)
            view.setOnTouchListener{v,e->
                if(e.action==MotionEvent.ACTION_UP){
                    val inverse=Matrix()
                    if(view.imageMatrix.invert(inverse)){
                        val xy=floatArrayOf(e.x,e.y);inverse.mapPoints(xy)
                        points[corner]=(xy[0]/view.drawable.bounds.width()).coerceIn(0f,1f)
                        points[corner+1]=(xy[1]/view.drawable.bounds.height()).coerceIn(0f,1f)
                        corner=(corner+2)%8;touches++;v.invalidate()
                    }
                }
                true
            }
            addView(view,-1,(290*a.resources.displayMetrics.density).toInt())
            note(t("corners"))
            if(board){
                action(t("boardApply")){
                    if(touches<4 || corner!=0){error();return@action}
                    val corners=points.clone()
                    task({
                        val flat=SheetImage.board(original,corners)
                        flat to SheetImage.proposals(flat)
                    }){(flat,list)->
                        originalBoard=original
                        source=flat;regions=list;detected=list.size;edit(0)
                    }
                }
                action(t("boardBack")){edit(0)}
                return@screen
            }
            if(i==0 && batch.isEmpty()){
                val raw=originalBoard
                if(raw==null)action(t("board")){
                    edit(0,floatArrayOf(0f,0f,1f,0f,1f,1f,0f,1f,0f),true)
                } else action(t("boardBack")){analyze(raw)}
            }
            action(t("use")){preview(i,points,0)}
            action(t("whole")){edit(i,floatArrayOf(0f,0f,1f,0f,1f,1f,0f,1f,1f))}
            action(t("skip")){edit(i+1)}
            if(batch.isNotEmpty())action(t("approve")){approve(i)}
            action(t("exit")){close()}
        }
    }

    private fun preview(i:Int,points:FloatArray,rotation:Int){
        task({
            val cropped=SheetImage.crop(checkNotNull(source),points,rotation)
            val pixels=IntArray(cropped.width*cropped.height)
            cropped.getPixels(pixels,0,cropped.width,0,0,cropped.width,cropped.height)
            Triple(cropped,SheetImage.encode(cropped),SheetReview.quality(cropped.width,cropped.height,pixels))
        }){(image,result,quality)->
            screen(t("review")){
                picture(image)
                if(quality.tiny)note(t("small"))
                if(quality.edge)note(t("edge"))
                if(quality.separated)note(t("separated"))
                if(quality.faint)note(t("faint"))
                val matches=committed.filter{it.optString("hash")==result.second ||
                    SheetReview.resembles(quality.pattern,it.optString("pattern",""))}
                val matchingBatch=batch.filter{it.hash==result.second || SheetReview.resembles(quality.pattern,it.pattern)}
                val duplicate=matches.isNotEmpty()||matchingBatch.isNotEmpty()
                note(t(if(duplicate)"duplicate" else "inspect"))
                action(t("rotate")){preview(i,points,(rotation+1)%4)}
                action(t("adjust")){edit(i,points)}
                if(choices.isNotEmpty()&&!quality.empty){
                    val selector=Spinner(a)
                    selector.adapter=ArrayAdapter(a,android.R.layout.simple_spinner_dropdown_item,
                        listOf(t("meaning"))+choices.map{it.labelSl+" / "+it.labelUk.orEmpty()+" · "+it.id})
                    val query=EditText(a).apply{
                        hint=t("matchHint")
                        filters=arrayOf(android.text.InputFilter.LengthFilter(300))
                        setSingleLine()
                    }
                    addView(query)
                    val hints=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL}
                    val matched=(matches.map{it.getString("meaning")}+matchingBatch.map{it.meaning}).toSet()
                    fun suggest(indices:List<Int>){
                        hints.removeAllViews()
                        if(indices.isEmpty())hints.note(t("none"))
                        for(index in indices.take(3)){
                            val item=choices[index]
                            hints.action(item.labelSl+" / "+item.labelUk.orEmpty()+" · "+item.id){
                                selector.setSelection(index+1)
                            }
                        }
                    }
                    if(matched.isNotEmpty())suggest(choices.indices.filter{choices[it].id in matched})
                    action(t("match")){
                        val labels=choices.map{listOf(it.labelSl,it.labelUk.orEmpty())}
                        val typed=query.text.toString()
                        if(typed.isNotBlank())suggest(SheetReview.matchingLabels(typed,labels))
                        else{
                            val screen=generation
                            task({SheetImage.captions(image,labels){generation==screen}}){indices->
                                if(query.text.isBlank())suggest(indices)
                            }
                        }
                    }
                    addView(hints)
                    addView(selector)
                    val before=ImageView(a).apply{scaleType=ImageView.ScaleType.FIT_CENTER}
                    addView(before,-1,(100*a.resources.displayMetrics.density).toInt())
                    fun field(key:String):EditText{
                        note(t(key))
                        return EditText(a).apply{filters=arrayOf(android.text.InputFilter.LengthFilter(300));this@screen.addView(this)}
                    }
                    val sl=field("sl");val saySl=field("saySl");val uk=field("uk");val sayUk=field("sayUk")
                    val notice=TextView(a);addView(notice)
                    val candidateDigest=result.second
                    var witness:SheetReview.Reference?=null
                    var selection=0L
                    val screen=generation
                    fun reset(){
                        selection++
                        witness=null
                        before.setImageDrawable(null)
                        for(field in listOf(sl,uk,saySl,sayUk))field.setText("")
                        notice.text=""
                    }
                    selector.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                        override fun onNothingSelected(parent:AdapterView<*>?){reset()}
                        override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){
                            if(screen!=generation || !live() || position!=selector.selectedItemPosition)return
                            reset()
                            val chosen=choices.getOrNull(position-1)?:return
                            val ticket=selection
                            sl.setText(chosen.labelSl);saySl.setText(chosen.speakTextSl?:chosen.labelSl)
                            uk.setText(chosen.labelUk.orEmpty());sayUk.setText(chosen.speakTextUk?:chosen.labelUk.orEmpty())
                            notice.text=if(committed.any{it.optString("meaning")==chosen.id}||batch.any{it.meaning==chosen.id})t("duplicate") else ""
                            executor.execute{
                                val inspected=runCatching {
                                    check(live() && generation==screen)
                                    val bytes=original(chosen)
                                    val seen=SheetReview.reference(chosen.id,bytes)
                                    val bitmap=smallPreview(bytes)
                                    val same=SheetReview.similarReference(seen,candidateDigest,quality.pattern,previewPattern(bitmap))
                                    Triple(seen,bitmap,same)
                                }
                                a.runOnUiThread{
                                    if(live()&&generation==screen&&ticket==selection&&selector.selectedItemPosition==position)
                                        inspected.fold({(seen,bitmap,same)->
                                            before.setImageBitmap(bitmap)
                                            if(same)notice.text=t("duplicate")
                                            witness=seen
                                        },{error()})
                                }
                            }
                        }
                    }
                    action(t("add")){
                        val chosen=choices.getOrNull(selector.selectedItemPosition-1)
                        val seen=witness
                        if(chosen==null || seen==null || seen.meaning!=chosen.id ||
                            listOf(sl,uk,saySl,sayUk).any{it.text.isBlank()} ||
                            batch.any{it.meaning==chosen.id})error()
                        else{
                            references[chosen.id]=seen
                            batch.add(SheetReview.Candidate(chosen.id,result.first,result.second,sl.text.toString(),
                                uk.text.toString(),saySl.text.toString(),sayUk.text.toString(),personal,
                                SheetReview.adjusted(regions[i],points,rotation,originalBoard!=null || i>=detected),quality.pattern,
                                SheetReview.baseline(seen,chosen.labelSl,chosen.labelUk.orEmpty(),
                                    chosen.speakTextSl.orEmpty(),chosen.speakTextUk.orEmpty())))
                            edit(i+1)
                        }
                    }
                }
                action(t("skip")){edit(i+1)}
                action(t("exit")){close()}
            }
        }
    }
    private fun approve(next:Int){
        if(batch.isEmpty()){
            if(next in regions.indices)edit(next) else close()
            return
        }
        screen(t("approve")){
            note(t("notice"))
            val (untouched,adjusted)=SheetReview.counts(batch)
            note(t("unchanged")+" "+untouched+" · "+t("adjusted")+" "+adjusted)
            for(item in batch.toList()){
                val data=android.util.Base64.decode(item.image,android.util.Base64.NO_WRAP)
                picture(BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply{inSampleSize=2}),96)
                note(item.meaning+" · "+item.sl+" / "+item.uk)
                note(item.speechSl+" / "+item.speechUk)
                if(committed.any{it.getString("meaning")==item.meaning})note(t("replaceDraft"))
                action(t("skip")){references.remove(item.meaning);batch.remove(item);approve(next)}
            }
            if(next>=regions.size && batch.size<24 && regions.size<48)action(t("manual")){
                regions=regions+listOf(floatArrayOf(0f,0f,1f,0f,1f,1f,0f,1f,1f))
                edit(regions.lastIndex)
            }
            if(next in regions.indices)note(t("continueAfter"))
            action(t("save")){
                val copy=batch.toList()
                val reviewed=choices.toList()
                val seen=references.toMap()
                val base=revision
                val expected=generation
                task({
                    val current=reviewedItems()
                    val ids=SheetReview.verifiedLinks(reviewed,current,copy.map{it.meaning}.toSet()){it.id}
                    SheetReview.verifyReferences(ids,seen){id->
                        check(live() && generation==expected)
                        original(current.single{it.id==id})
                    }
                    check(live() && generation==expected)
                    SheetReview.save(repository().db,owner(),base,ids,copy){generation==expected && live()}
                }){
                    clearBatch()
                    if(next in regions.indices)readIndex(next) else {close();open()}
                }
            }
            action(t("exit")){close()}
        }
    }
}
