package com.rehab2.rehabilitation

import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Small sampled plane only. Coordinates are exclusive at the far edges. */
object SheetReview {
    /** Cap the decoded plane before allocating pixels. Legacy decoders use
     * power-of-two subsampling. Arbitrary rotation remains available in the editor. */
    fun decodeSample(bytes:Int,w:Int,h:Int):Int{
        require(bytes in 1..16*1024*1024 && w in 1..16000 && h in 1..16000 && w.toLong()*h<=48000000L)
        var sample=1
        while(maxOf(w,h)>1536*sample)sample*=2
        return sample
    }
    data class Box(val x:Int,val y:Int,val right:Int,val bottom:Int,val inspect:Boolean)
    fun regions(w:Int,h:Int,pixels:IntArray):List<Box>{
        require(w in 1..768 && h in 1..768 && pixels.size==w*h)
        fun ink(n:Int)=(n ushr 24)>48 && minOf(n ushr 16 and 255,n ushr 8 and 255,n and 255)<215
        val rows=IntArray(h);val cols=IntArray(w)
        pixels.forEachIndexed{i,p->if(ink(p)){rows[i/w]++;cols[i%w]++}}
        // A broad object (e.g. a cup filling the photo) can cover 90% of a
        // scanline. Only suppress a narrow rule, never the object's entire centre.
        fun rules(counts:IntArray,span:Int):BooleanArray{
            val mask=BooleanArray(counts.size){counts[it]*10>=span*9}
            var i=0
            while(i<mask.size){
                if(!mask[i]){i++;continue}
                val start=i
                while(i<mask.size && mask[i])i++
                if(i-start>maxOf(4,mask.size/40))mask.fill(false,start,i)
            }
            return mask
        }
        var linesX=rules(cols,h)
        var linesY=rules(rows,w)
        // A worksheet may have a wide, empty page margin on all four sides.
        // Never trim the bitmap or discard marginal text. Only measure against
        // the ink bounds when a complete, intersecting outer frame and at
        // least one inner separator are present. A standalone border, an
        // unframed photo or a solid object must not turn into a grid.
        val left=cols.indexOfFirst{it>0};val right=cols.indexOfLast{it>0}
        val inkTop=rows.indexOfFirst{it>0};val inkBottom=rows.indexOfLast{it>0}
        if(right-left>=31 && inkBottom-inkTop>=31 && (left>0 || inkTop>0 || right<w-1 || inkBottom<h-1)){
            val vertical=rules(cols,inkBottom-inkTop+1)
            val horizontal=rules(rows,right-left+1)
            fun axes(mask:BooleanArray)=mask.indices.filter{mask[it] && (it==0 || !mask[it-1])}
            if(vertical[left] && vertical[right] && horizontal[inkTop] && horizontal[inkBottom]){
                val xx=axes(vertical);val yy=axes(horizontal)
                if(xx.size>=2 && yy.size>=2 && (xx.size-1)*(yy.size-1) in 2..48 &&
                    xx.all{x->yy.all{y->ink(pixels[y*w+x])}}){
                    linesX=vertical
                    linesY=horizontal
                }
            }
        }
        fun runs(n:Int,filled:(Int)->Boolean):List<IntRange>{
            val spans=mutableListOf<IntRange>()
            var start=-1;var last=-1
            for(i in 0 until n)if(filled(i)){
                if(start<0 || i-last>maxOf(3,n/32)){
                    if(start>=0 && last-start>=3)spans.add(start..last)
                    start=i
                }
                last=i
            }
            if(start>=0 && last-start>=3)spans.add(start..last)
            return spans
        }
        fun hit(x:Int,y:Int)=!linesX[x]&&!linesY[y]&&ink(pixels[y*w+x])
        val out=mutableListOf<Box>()
        // Keep separated parts of a symbol together when the page has unmistakable
        // ruled cells. Never crop through a line or silently ignore unframed content.
        fun cells(lines:BooleanArray):List<IntRange>{
            val parts=mutableListOf<IntRange>()
            var separators=0;var i=0
            while(i<lines.size){
                val start=i
                val line=lines[i]
                while(i<lines.size && lines[i]==line)i++
                if(line){
                    if(i-start>maxOf(4,lines.size/40))return emptyList()
                    separators++
                }else parts.add(start until i)
            }
            return if(separators>=2)parts else emptyList()
        }
        val xc=cells(linesX);val yc=cells(linesY)
        if(xc.isNotEmpty() && yc.isNotEmpty()){
            for(y in yc)for(x in xc){
                var l=w;var r=-1;var top=h;var bottom=-1
                for(j in y)for(i in x)if(hit(i,j)){
                    l=minOf(i,l);r=maxOf(i,r);top=minOf(j,top);bottom=maxOf(j,bottom)
                }
                if(r<0)continue
                if(out.size>=48 || x.count()<8 || y.count()<8)return listOf(Box(0,0,w,h,true))
                val pad=maxOf(2,minOf(r-l,bottom-top)/14)
                val caution=l<=x.first+1 || r>=x.last-1 || top<=y.first+1 || bottom>=y.last-1 ||
                    minOf(r-l,bottom-top)<24
                out.add(Box(maxOf(x.first,l-pad),maxOf(y.first,top-pad),minOf(x.last,r+pad)+1,
                    minOf(y.last,bottom+pad)+1,caution))
            }
            if(out.isNotEmpty())return out
        }
        val bands=runs(h){y->(0 until w).any{x->hit(x,y)}}
        for(ys in bands)for(xs in runs(w){x->ys.any{y->hit(x,y)}}){
            val top=ys.first{y->xs.any{x->hit(x,y)}}
            val end=ys.last{y->xs.any{x->hit(x,y)}}
            val pad=maxOf(2,minOf(xs.last-xs.first,end-top)/14)
            val clipped=xs.first<=pad || top<=pad || xs.last+pad>=w-1 || end+pad>=h-1
            val small=minOf(xs.last-xs.first,end-top)<24
            if(out.size>=48)return listOf(Box(0,0,w,h,true))
            out.add(Box(maxOf(0,xs.first-pad),maxOf(0,top-pad),minOf(w,xs.last+pad+1),minOf(h,end+pad+1),small||clipped))
        }
        return out.ifEmpty{listOf(Box(0,0,w,h,true))}
    }
    /** One geometry contract for the editor and synthetic perspective checks. */
    data class Crop(val source:FloatArray,val width:Int,val height:Int)
    fun cropPlan(w:Int,h:Int,points:FloatArray,turns:Int):Crop = plan(w,h,points,turns,224)
    // A board needs a higher ceiling than a single symbol. Keep the same
    // corner ordering, convexity and source limits as for manual symbol edits.
    fun boardPlan(w:Int,h:Int,points:FloatArray):Crop =
        plan(w,h,points,0,1536).also{require(minOf(it.width,it.height)>=32)}
    private fun plan(w:Int,h:Int,points:FloatArray,turns:Int,limit:Int):Crop {
        require(w in 1..1536 && h in 1..1536 && points.size in 8..9 && turns in 0..3)
        val p=FloatArray(8){i->points[i].also{require(it.isFinite()&&it in 0f..1f)}*(if(i%2==0)w else h)}
        fun distance(i:Int,j:Int)=kotlin.math.hypot(p[i]-p[j],p[i+1]-p[j+1])
        for(i in 0..6 step 2){
            val j=(i+2)%8;val k=(i+4)%8
            require(distance(i,j)>=8f)
            require((p[j]-p[i])*(p[k+1]-p[j+1])-(p[j+1]-p[i+1])*(p[k]-p[j])>1)
        }
        val width=maxOf(distance(0,2),distance(6,4))
        val height=maxOf(distance(0,6),distance(2,4))
        val scale=minOf(1f,limit.toFloat()/maxOf(width,height))
        return Crop(p,(width*scale).toInt().coerceIn(1,limit),(height*scale).toInt().coerceIn(1,limit))
    }

    /** Hints for a human reviewer. A border or dark scene can be intentional. */
    data class Quality(val tiny:Boolean,val edge:Boolean,val faint:Boolean,val empty:Boolean,val separated:Boolean,val pattern:String)
    // Coarse local duplicate hint only. Integrity and identity always use the PNG digest and meaning.
    private val patternFormat=Regex("[0-9a-f]{64}")
    fun pattern(w:Int,h:Int,pixels:IntArray):String{
        require(w in 1..224 && h in 1..224 && pixels.size==w*h)
        if(minOf(w,h)<16)return ""
        val sum=IntArray(64);val count=IntArray(64)
        pixels.forEachIndexed{i,p->
            val bin=((i/w)*8/h)*8+(i%w)*8/w
            val luma=(77*(p ushr 16 and 255)+150*(p ushr 8 and 255)+29*(p and 255))/256
            sum[bin]+=(255-luma)*(p ushr 24)/255
            count[bin]++
        }
        val levels=IntArray(64){sum[it]/count[it]/16}
        if(levels.maxOrNull()!!-levels.minOrNull()!!<4)return ""
        return buildString{for(level in levels)append("0123456789abcdef"[level])}
    }
    fun resembles(a:String,b:String):Boolean{
        if(!patternFormat.matches(a)||!patternFormat.matches(b))return false
        return a.indices.sumOf{kotlin.math.abs(a[it].digitToInt(16)-b[it].digitToInt(16))}<=24
    }
    fun quality(w:Int,h:Int,pixels:IntArray):Quality{
        require(w in 1..224 && h in 1..224 && pixels.size==w*h)
        var min=255;var max=0;var visible=0;var border=0;var opaqueRim=false;var clear=false
        pixels.forEachIndexed{i,p->
            val alpha=p ushr 24
            if(alpha>=32)visible++
            val dark=minOf(p ushr 16 and 255,p ushr 8 and 255,p and 255)
            val tone=255-(255-dark)*alpha/255
            min=minOf(min,tone);max=maxOf(max,tone)
            if(alpha<32)clear=true
            if(i%w==0 || i%w==w-1 || i/w==0 || i/w==h-1){
                if(tone<205)border++
                if(alpha>=128)opaqueRim=true
            }
        }
        val several=regions(w,h,pixels).count{it.right-it.x>=12 && it.bottom-it.y>=12}>1
        return Quality(minOf(w,h)<32,border>0 || (clear && opaqueRim),max-min<24 || visible*100<pixels.size,visible==0,several,pattern(w,h,pixels))
    }

    /** Validate the exact private PNG produced by the editor again at commit and replay. */
    fun verifiedPng(image:String,hash:String):ByteArray {
        require(image.length in 1..300000 && hash.matches(Regex("[0-9a-f]{64}")))
        val bytes=android.util.Base64.decode(image,android.util.Base64.NO_WRAP)
        require(bytes.size in 57..225000 && com.rehab2.security.ProfileKeyEnvelope.digest(bytes)==hash)
        val data=java.nio.ByteBuffer.wrap(bytes)
        require(data.long==0x89504e470d0a1a0aUL.toLong())
        var body=false
        while(data.remaining()>=12){
            val offset=data.position()
            val n=data.int
            require(n in 0..data.remaining()-8)
            val type=data.int
            if(offset==8)require(type==0x49484452)
            when(type){
                0x49484452->require(offset==8 && n==13 && data.int in 1..224 && data.int in 1..224)
                0x49444154->body=body || n>0
                0x49454e44->require(body && n==0 && data.remaining()==4)
                0x6163544c->error("ANIMATED")
            }
            data.position(offset+8+n)
            val crc=java.util.zip.CRC32().apply{update(bytes,offset+4,4+n)}
            require(crc.value.toInt()==data.int)
            if(type==0x49454e44)return bytes
        }
        error("INCOMPLETE")
    }
    const val HEAD="sheet_review"
    data class Candidate @JvmOverloads constructor(val meaning:String,val image:String,val hash:String,val sl:String,val uk:String,
                         val speechSl:String,val speechUk:String,val personal:Boolean,val adjusted:Boolean=false,val pattern:String="",val baseline:String="")

    /** A local comparison witness, never persisted or sent. A missing image is
     * distinct from a failed read. The editor must decode the very same bytes. */
    data class Reference(val meaning:String,val digest:String?)
    fun reference(id:String,bytes:ByteArray?):Reference{
        require(id.matches(Regex("[A-Za-z0-9_-]{1,160}")))
        if(bytes==null)return Reference(id,null)
        require(bytes.size in 1..16777216)
        return Reference(id,com.rehab2.security.ProfileKeyEnvelope.digest(bytes))
    }
    /** Only the currently selected local reference can be compared. A hint
     * is not authority to replace a file, identifier or direction of movement. */
    fun similarReference(ref:Reference,hash:String,proposed:String,shown:String):Boolean {
        val digest=ref.digest?:return false
        return (hash.matches(Regex("[a-f0-9]{64}")) && digest==hash) || resembles(proposed,shown)
    }
    /** Bind a private draft to the exact reviewed label, speech and image.
     * Only this digest goes into the encrypted review, never the active catalogue. */
    fun baseline(ref:Reference,sl:String,uk:String,speechSl:String,speechUk:String):String{
        val value=JSONArray(listOf("source1",ref.meaning,ref.digest?:"absent",sl,uk,speechSl,speechUk))
        return com.rehab2.security.ProfileKeyEnvelope.digest(value.toString().toByteArray(Charsets.UTF_8))
    }
    fun matches(row:JSONObject,ref:Reference,sl:String,uk:String,speechSl:String,speechUk:String)=
        row.optString("meaning")==ref.meaning && row.opt("baseline")==baseline(ref,sl,uk,speechSl,speechUk)

    fun verifyReferences(ids:Set<String>,seen:Map<String,Reference>,load:(String)->ByteArray?){
        require(ids.size in 1..24 && seen.keys==ids)
        for(id in ids)check(seen.getValue(id)==reference(id,load(id)))
    }

    // Hints only: the user still has to choose the ID and confirm both languages.
    fun matchingLabels(text:String,labels:List<List<String>>):List<Int>{
        if(text.isBlank()||text.length>300)return emptyList()
        val whitespace=Regex("\\s+")
        fun key(s:String)=java.text.Normalizer.normalize(s.trim(),java.text.Normalizer.Form.NFC)
            .lowercase(java.util.Locale.ROOT).replace(whitespace," ")
        val query=key(text)
        val exact=mutableListOf<Int>()
        val near=mutableListOf<Int>()
        labels.forEachIndexed{i,pair->
            val options=pair.map{key(it)}
            if(query in options)exact.add(i)
            else if(query.length>=2&&options.any{it.startsWith(query)})near.add(i)
        }
        return (exact+near).take(3)
    }
    fun adjusted(original:FloatArray,edited:FloatArray,turns:Int,manual:Boolean):Boolean{
        require(original.size>=8 && edited.size>=8 && turns in 0..3)
        return manual||turns!=0||(0..7).any{i->original[i]!=edited[i]}
    }
    fun counts(entries:List<Candidate>)=entries.count{!it.adjusted} to entries.count{it.adjusted}

    /** Only the current approved pointers, never superseded versions. A missing
     * marker in an older proposal is not evidence that the crop was accepted. */
    fun reviewIndex(entries:JSONArray,load:(String)->JSONObject):List<JSONObject>{
        require(entries.length()<=240)
        val seen=hashSetOf<String>()
        return (0 until entries.length()).map{i->
            val id=entries.getString(i)
            val item=load(id)
            val key=item.getString("meaning")
            check(item.getString("module")=="sheet_review" && seen.add(key))
            JSONObject().put("id",id).put("hash",item.getString("hash")).put("meaning",key)
                .put("pattern",item.optString("pattern","")).also{summary->
                    (item.opt("adjusted") as? Boolean)?.let{summary.put("adjusted",it)}
                }
        }
    }
    fun reviewedCounts(index:List<JSONObject>):Pair<Int,Int>{
        val known=index.mapNotNull{it.opt("adjusted") as? Boolean}
        return known.count{!it} to known.count{it}
    }
    /** Reject a stale link even when the editor still sees the same ID. A change to a
     * different entry, or to the iteration order of the catalogue, is harmless. */
    fun <T> verifiedLinks(reviewed:List<T>,current:List<T>,selected:Set<String>,key:(T)->String):Set<String>{
        require(selected.size in 1..24 && selected.none{it.isBlank()})
        fun index(rows:List<T>):Map<String,T>{
            val result=linkedMapOf<String,T>()
            for(row in rows){
                val id=key(row)
                if(id in selected){
                    require(!result.containsKey(id))
                    result[id]=row
                }
            }
            require(result.keys==selected)
            return result
        }
        check(index(reviewed)==index(current))
        return selected.toSet()
    }

    /** Verify the actual undo target inside the transaction. An unreadable prior
     * foreign key or image leaves the current batch and undo action intact. */
    private fun verifiedIndex(db:RehabDatabase,owner:String,entries:JSONArray,active:()->Boolean):Map<String,String>{
        require(entries.length()<=240)
        val index=linkedMapOf<String,String>()
        for(i in 0 until entries.length()){
            check(active())
            val id=entries.getString(i)
            require(id.startsWith("sheet_") && "sheet_"+UUID.fromString(id.removePrefix("sheet_")).toString()==id)
            val item=checkNotNull(db.record(owner,"content",id)).value
            val key=item.getString("meaning")
            check(item.getString("module")=="sheet_review" && key.matches(Regex("[A-Za-z0-9_-]{1,160}")) &&
                index.put(key,id)==null)
            verifiedPng(item.getString("image"),item.getString("hash"))
            require(listOf("sl","uk","speechSl","speechUk").all{item.getString(it).let{v->v.isNotBlank() && v.length<=300}})
        }
        return index
    }
    @JvmOverloads fun save(db:RehabDatabase,owner:String,expected:Long,allowed:Set<String>,items:List<Candidate>,active:()->Boolean={true}):Long=db.atomic {
        check(active())
        require(items.size in 1..24 && items.distinctBy{it.meaning}.size==items.size)
        val old=db.record(owner,"state",HEAD)
        check((old?.revision?:0)==expected)
        // Keep the entire private review journal bounded, including superseded batches.
        val prior=old?.value?.getJSONArray("entries")?:JSONArray()
        val previousCount=old?.value?.getLong("storedCount")?:0L
        val previousChars=old?.value?.getLong("storedChars")?:0L
        require(previousCount in prior.length().toLong()..240L && previousChars in 0L..12582912L)
        val total=previousChars+items.sumOf{it.image.length.toLong()}
        val count=previousCount+items.size
        require(total in 1..12582912L && count in 1..240L)
        // Do not advance to an undo pointer that is already known to be broken.
        // In particular, a new version of the same meaning must not hide damage.
        val previous=verifiedIndex(db,owner,prior,active)
        val list=JSONArray()
        for(c in items){
            require(c.meaning in allowed && c.meaning.matches(Regex("[A-Za-z0-9_-]{1,160}")))
            verifiedPng(c.image,c.hash)
            require(c.pattern.isEmpty()||patternFormat.matches(c.pattern))
            require(c.baseline.isEmpty() || c.baseline.matches(Regex("[a-f0-9]{64}")))
            require(listOf(c.sl,c.uk,c.speechSl,c.speechUk).all{it.isNotBlank() && it.length<=300})
            val id="sheet_"+UUID.randomUUID()
            db.put(owner,"content",id,0,JSONObject().put("module","sheet_review").put("image",c.image)
                .put("hash",c.hash).put("meaning",c.meaning).put("personal",c.personal).put("baseline",c.baseline).put("adjusted",c.adjusted).put("pattern",c.pattern)
                .put("sl",c.sl).put("uk",c.uk).put("speechSl",c.speechSl).put("speechUk",c.speechUk))
            list.put(id)
        }
        // Newest approved proposals first. A second page cannot hide the first
        // batch. A revised meaning keeps its previous image in the undo snapshot.
        val known=items.mapTo(mutableSetOf()){it.meaning}
        for((key,id) in previous)if(key !in known)list.put(id)
        // Only a private review batch. No activation in the patient's tree or sync outbox.
        check(active())
        db.put(owner,"state",HEAD,expected,JSONObject().put("entries",list).put("storedChars",total).put("storedCount",count)
            .put("prior",prior).put("undo",true)).also{check(active())}
    }
    @JvmOverloads fun undo(db:RehabDatabase,owner:String,expected:Long,active:()->Boolean={true})=db.atomic{
        check(active())
        val old=checkNotNull(db.record(owner,"state",HEAD))
        check(old.revision==expected && old.value.getBoolean("undo"))
        verifiedIndex(db,owner,old.value.getJSONArray("prior"),active)
        check(active())
        db.put(owner,"state",HEAD,expected,JSONObject().put("entries",old.value.getJSONArray("prior")).put("undo",false)
            .put("storedChars",old.value.getLong("storedChars")).put("storedCount",old.value.getLong("storedCount"))).also{check(active())}
    }
}
