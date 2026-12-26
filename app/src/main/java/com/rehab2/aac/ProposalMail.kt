package com.rehab2.aac

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rehab2.rehabilitation.LearningRepository
import com.rehab2.settings.L10n
import org.json.JSONArray
import org.json.JSONObject

/** Sends the caregiver what waits for approval. The mail approves nothing. Off until switched on. */
internal object ProposalMail {
    private const val EVERY_MS=600000L
    private data class Item(val key:String,val text:Map<String,String>,val image:java.io.File?)
    fun enabled(c:Context)=LiveReporting.prefs(c).getBoolean("proposalMail",false)

    fun tick(c:Context,owner:String,put:(String,Map<String,String>,JSONArray)->Boolean) {
        if(owner!=LiveReporting.owner(c) || !enabled(c))return
        val p=LiveReporting.prefs(c)
        val now=System.currentTimeMillis()
        if(now-p.getLong("proposalMailAt",0) in 0 until EVERY_MS)return
        val sent=p.getStringSet("proposalMailSent",emptySet()).orEmpty()
        val all=drafts(c,owner)+rules(c,owner)
        val fresh=all.filter{it.key !in sent}.take(3)
        if(fresh.isEmpty())return
        L10n.init(c)
        val images=JSONArray()
        val names=fresh.map{item->item.image?.let(::jpeg)?.let{content->
            val name="draft-${images.length()+1}.jpg"
            images.put(JSONObject().put("filename",name).put("content",content));name
        }}
        val texts=L10n.supported().associateWith{language->
            L10n.text("proposalMail.title",language)+"\n\n"+fresh.indices.joinToString("\n\n"){i->
                "${i+1}. "+fresh[i].text.getValue(language)+names[i]?.let{"\n"+L10n.text("mail.attachment",language)+": "+it}.orEmpty()
            }+"\n\n"+L10n.text("proposalMail.open",language)
        }
        if(put("proposal-"+java.util.UUID.randomUUID(),texts,images)) {
            // Keep only keys that still wait: a remark gives a draft a new key and a new mail.
            val keep=(sent.intersect(all.map{it.key}.toSet())+fresh.map{it.key}).toSet()
            p.edit().putStringSet("proposalMailSent",keep).putLong("proposalMailAt",now).commit()
        }
    }
    private fun drafts(c:Context,owner:String)=DevelopmentDrafts.rows(c,owner)
        .filter{it.optString("state")=="pending" && DraftAssistant.stage(c,owner,it)==DraftAssistant.Stage.READY}
        .sortedBy{it.optLong("createdAt")}.map{row->
            val key=java.security.MessageDigest.getInstance("SHA-256").digest(row.toString().toByteArray()).joinToString(""){"%02x".format(it)}
            Item("d:"+key,L10n.supported().associateWith{language->
                fun value(field:String)=DraftContent.value(row,language,field)
                L10n.text("proposalMail.icon",language,"label" to value("label"))+"\n"+
                    listOf("speech","meaning","placement").joinToString("\n"){L10n.text("mail."+it,language)+": "+value(it)}+
                    row.optString("question").take(500).let{if(it.isBlank())"" else "\n"+L10n.text("mail.quote",language)+": "+it}
            },DevelopmentDrafts.image(c,owner,row.getString("id")))
        }
    private fun rules(c:Context,owner:String):List<Item> {
        val state=LearningRepository(c).use{ReactionStore(it.db,owner).state()}?:return emptyList()
        return ReactionRules.suggestions(state).map{rule->
            val before=state.optJSONObject("decisions")?.optJSONObject(rule.movement)?.optInt("total")?:0
            Item("r:${rule.movement}:${rule.answer}:$before",L10n.supported().associateWith{language->
                L10n.text("proposalMail.movement",language,"movement" to L10n.text("screen.review.movement."+rule.movement,language),
                    "answer" to L10n.text("proposalMail."+rule.answer,language),"hits" to rule.hits.toString(),"total" to rule.total.toString())
            },null)
        }
    }
    private fun jpeg(file:java.io.File):String? = runCatching {
        val o=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.path,o)
        var sample=1;while(maxOf(o.outWidth,o.outHeight)/sample>1024)sample*=2
        val source=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample})?:return null
        val scale=minOf(1f,512f/maxOf(source.width,source.height))
        val small=Bitmap.createBitmap(maxOf(1,(source.width*scale).toInt()),maxOf(1,(source.height*scale).toInt()),Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(small).apply{
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(source,null,android.graphics.Rect(0,0,small.width,small.height),android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        val out=java.io.ByteArrayOutputStream()
        for(quality in listOf(80,60,40)){out.reset();small.compress(Bitmap.CompressFormat.JPEG,quality,out);if(out.size()<=150000)break}
        if(source!==small)source.recycle();small.recycle()
        if(out.size()>150000)null else android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP)
    }.getOrNull()
}
