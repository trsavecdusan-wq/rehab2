package com.rehab2.rehabilitation

import com.rehab2.data.RehabDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Small sampled plane only. Coordinates are exclusive at the far edges. */
object SheetReview {
    data class Box(val x:Int,val y:Int,val right:Int,val bottom:Int,val inspect:Boolean)
    fun regions(w:Int,h:Int,pixels:IntArray):List<Box>{
        require(w in 1..768 && h in 1..768 && pixels.size==w*h)
        fun ink(n:Int)=(n ushr 24)>48 && minOf(n ushr 16 and 255,n ushr 8 and 255,n and 255)<215
        val rows=IntArray(h);val cols=IntArray(w)
        pixels.forEachIndexed{i,p->if(ink(p)){rows[i/w]++;cols[i%w]++}}
        val linesX=BooleanArray(w){cols[it]*10>=h*9}
        val linesY=BooleanArray(h){rows[it]*10>=w*9}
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
    /** Hints for a human reviewer. A border or dark scene can be intentional. */
    data class Quality(val tiny:Boolean,val edge:Boolean,val faint:Boolean,val empty:Boolean)
    fun quality(w:Int,h:Int,pixels:IntArray):Quality{
        require(w in 1..224 && h in 1..224 && pixels.size==w*h)
        var min=255;var max=0;var visible=0;var border=0
        pixels.forEachIndexed{i,p->
            val alpha=p ushr 24
            if(alpha>=32)visible++
            val dark=minOf(p ushr 16 and 255,p ushr 8 and 255,p and 255)
            val tone=255-(255-dark)*alpha/255
            min=minOf(min,tone);max=maxOf(max,tone)
            if(tone<205 && (i%w==0 || i%w==w-1 || i/w==0 || i/w==h-1))border++
        }
        return Quality(minOf(w,h)<32,border>0,max-min<24 || visible*100<pixels.size,visible==0)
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
                         val speechSl:String,val speechUk:String,val personal:Boolean,val adjusted:Boolean=false)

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
    @JvmOverloads fun save(db:RehabDatabase,owner:String,expected:Long,allowed:Set<String>,items:List<Candidate>,active:()->Boolean={true}):Long=db.atomic {
        check(active())
        require(items.size in 1..24 && items.distinctBy{it.meaning}.size==items.size)
        val old=db.record(owner,"state",HEAD)
        check((old?.revision?:0)==expected)
        // Keep the entire private review journal bounded, including superseded batches.
        val total=(old?.value?.optLong("storedChars")?:0L)+items.sumOf{it.image.length.toLong()}
        val count=(old?.value?.optLong("storedCount")?:0L)+items.size
        require(total in 1..12582912L && count in 1..240L)
        val list=JSONArray()
        for(c in items){
            require(c.meaning in allowed && c.meaning.matches(Regex("[A-Za-z0-9_-]{1,160}")))
            verifiedPng(c.image,c.hash)
            require(listOf(c.sl,c.uk,c.speechSl,c.speechUk).all{it.isNotBlank() && it.length<=300})
            val id="sheet_"+UUID.randomUUID()
            db.put(owner,"content",id,0,JSONObject().put("module","sheet_review").put("image",c.image)
                .put("hash",c.hash).put("meaning",c.meaning).put("personal",c.personal).put("adjusted",c.adjusted)
                .put("sl",c.sl).put("uk",c.uk).put("speechSl",c.speechSl).put("speechUk",c.speechUk))
            list.put(id)
        }
        // Newest approved proposals first. A second page cannot hide the first
        // batch. A revised meaning keeps its previous image in the undo snapshot.
        val prior=old?.value?.optJSONArray("entries")?:JSONArray()
        val known=items.mapTo(mutableSetOf()){it.meaning}
        check(prior.length()<=240)
        for(i in 0 until prior.length()){
            val id=prior.getString(i)
            val record=checkNotNull(db.record(owner,"content",id)).value
            check(record.getString("module")=="sheet_review")
            if(known.add(record.getString("meaning")))list.put(id)
        }
        // Only a private review batch. No activation in the patient's tree or sync outbox.
        check(active())
        db.put(owner,"state",HEAD,expected,JSONObject().put("entries",list).put("storedChars",total).put("storedCount",count)
            .put("prior",prior).put("undo",true))
    }
    @JvmOverloads fun undo(db:RehabDatabase,owner:String,expected:Long,active:()->Boolean={true})=db.atomic{
        check(active())
        val old=checkNotNull(db.record(owner,"state",HEAD))
        check(old.revision==expected && old.value.getBoolean("undo"))
        check(active())
        db.put(owner,"state",HEAD,expected,JSONObject().put("entries",old.value.getJSONArray("prior")).put("undo",false)
            .put("storedChars",old.value.getLong("storedChars")).put("storedCount",old.value.getLong("storedCount")))
    }
}
