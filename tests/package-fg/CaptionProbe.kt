package com.rehab2

import android.app.Instrumentation
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.Bundle
import android.view.*
import android.widget.*
import com.rehab2.aac.*
import com.rehab2.patient.*
import java.io.File
import kotlin.math.abs

/** CI-only. No fixture or instrumentation entry is packaged in the uploaded APK. */
class CaptionProbe : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result = Bundle()
        val failure = runCatching {
            check(BuildConfig.DEBUG && android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
            val c = targetContext
            val dir = checkNotNull(AacStoragePaths.getIconsSystemDir(c))
            dir.mkdirs()
            val image = File(dir,"test_caption.png")
            val bitmap = Bitmap.createBitmap(120,80,Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(0xff32a976.toInt())
            image.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            val metrics = c.resources.displayMetrics
            val w = metrics.widthPixels/5
            val h = metrics.heightPixels/6
            val clazz = Class.forName("com.rehab2.AacCommunicatorActivity\$AacAdapter\$AacViewHolder")
            val ctor = clazz.declaredConstructors.single { it.parameterCount == 7 }.apply { isAccessible = true }
            val bind = clazz.getDeclaredMethod("bind", AacItem::class.java).apply { isAccessible = true }
            val noop: (AacItem) -> Unit = {}
            for (lang in listOf("sl","uk")) {
                val voice = if (lang == "sl") "uk" else "sl"
                check(PatientProfileStore.save(c,PatientProfile(displayLanguage=lang,speechLanguage=voice)))
                check(AacLanguageResolver.displayLanguage(c)==lang)
                val frames = mutableMapOf<Int,RectF>()
                for (mode in AacLabelMode.values()) {
                    val pass = java.util.concurrent.FutureTask<Unit> {
                        val parent = FrameLayout(c)
                        val tile = LayoutInflater.from(c).inflate(R.layout.item_aac_tile,parent,false)
                        val holder = ctor.newInstance(tile,5,mode,lang,emptySet<String>(),noop,noop)
                        for (slot in 0 until 25) {
                            val item = AacItem("fixture_$slot","Lonček $slot","system/test_caption.png",
                                actionType="speak",targetPageId="",labelUk="Чашка $slot",
                                speakTextSl="Želim lonček.",speakTextUk="Хочу чашку.",
                                activeLanguages=listOf("sl","uk"),fixedTopRowPosition=if (slot<5) slot+1 else null)
                            bind.invoke(holder,item)
                            tile.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
                            tile.layout(0,0,w,h)
                            val label = tile.findViewById<TextView>(R.id.txtAacTileLabel)
                            val icon = tile.findViewById<ImageView>(R.id.imgAacTile)
                            check((label.visibility == View.GONE) == (mode == AacLabelMode.HIDDEN))
                            check(tile.contentDescription.toString() == if(lang=="uk") item.labelUk else item.labelSl)
                            check(AacLocalizedTextResolver.resolveSpeakText(item,voice) ==
                                if (voice=="sl") item.speakTextSl else item.speakTextUk)
                            val drawable = checkNotNull(icon.drawable)
                            val bounds = RectF(drawable.bounds)
                            icon.imageMatrix.mapRect(bounds)
                            bounds.offset((icon.left+icon.paddingLeft).toFloat(),(icon.top+icon.paddingTop).toFloat())
                            check(bounds.height()>0 && abs(bounds.width()/bounds.height()-1.5f)<0.001f)
                            check(bounds.left>=-1 && bounds.top>=-1 && bounds.right<=w+1 && bounds.bottom<=h+1)
                            check(frames.getOrPut(slot){bounds} == bounds)
                            if (mode != AacLabelMode.HIDDEN) check(label.bottom==h-tile.paddingBottom)
                        }
                        check(frames.values.distinct().size==1)
                    }
                    runOnMainSync(pass)
                    pass.get()
                }
            }
            result.putString("proof","PASS_AAC_200_${w}x$h")
        }.exceptionOrNull()
        if (failure != null) {
            val cause = generateSequence(failure) { it.cause }.last()
            result.putString("failure",cause.javaClass.name+" "+cause.stackTrace.take(4).joinToString())
        }
        finish(if (failure==null) -1 else 0,result)
    }
}
