package com.rehab2.aac

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import java.io.File
import java.security.MessageDigest

/** Display-only context. IDs, links, private originals and catalogue text are immutable. */
object AacAnatomy848 {
    private const val PREFIX="runtime_anatomy:"
    private val roots=setOf("left_arm","right_arm","left_leg","right_leg")
    // Individually inspected front/palm views, not guessed from filenames. Ambiguous elbow,
    // knee and ankle crops are deliberately absent and remain review items.
    private val picturedSide=mapOf("arm_shoulder" to "left","arm_wrist" to "left","arm_palm" to "right",
        "arm_fingers" to "right","arm_forearm" to "right","arm_upper" to "right",
        "leg_hip" to "right","leg_thigh" to "right","leg_shin" to "left","leg_foot" to "right","leg_toes" to "right")
    private val parts=setOf("arm_shoulder","arm_upper","arm_elbow","arm_forearm","arm_wrist","arm_palm","arm_fingers","leg_hip","leg_thigh","leg_knee","leg_shin","leg_ankle","leg_foot","leg_toes")
    fun contextual(item:AacItem)=item.semanticTags.any { it.startsWith(PREFIX) }
    fun children(parent:AacItem,children:List<AacItem>):List<AacItem>{
        val route=parent.id.takeIf { it in roots } ?: parent.semanticTags.firstOrNull { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return children
        return children.map { item->
            if(item.userEdited||item.locked||item.translationManualOverride)item else {
                val base=item.copy(semanticTags=item.semanticTags.filterNot { it.startsWith(PREFIX) }+(PREFIX+route))
                if(item.id !in parts)base else {
                    val side=if(route.startsWith("left"))"left" else "right"
                    val labels=com.rehab2.settings.L10n.supported().associateWith { language ->
                        com.rehab2.settings.L10n.text("content.anatomy.${item.id}.$side.label",language)
                    }
                    val speech=com.rehab2.settings.L10n.supported().associateWith { language ->
                        com.rehab2.settings.L10n.text("content.anatomy.${item.id}.$side.speech",language)
                    }
                    base.copy(labelSl=labels.getValue("sl"),labelUk=labels["uk"],labelByLanguage=base.labelByLanguage+labels,
                        speakTextSl=speech.getValue("sl"),speechText=speech[base.baseLanguage]?:base.speechText,
                        speakTextUk=speech["uk"],speechTextByLanguage=base.speechTextByLanguage+speech)
                }
            }
        }
    }
    fun image(c:Context,item:AacItem,source:File):File {
        val route=item.semanticTags.firstOrNull { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?:return source
        val shown=picturedSide[item.id]?:return source
        val wanted=if(route.startsWith("left"))"left" else "right"
        if(shown==wanted||item.userEdited||item.locked||item.iconSource!=IconSource.SYSTEM)return source
        val path=AacAuditedIcons.defaultPaths[item.id]?:return source
        // A private binding, male variant or locally replaced file must never be mirrored.
        if(source.name!=File(path).name)return source
        return runCatching {
            val original=c.assets.open("NovaRehab/icons/$path").use{it.readBytes()}
            val bytes=source.readBytes();if(!bytes.contentEquals(original))return source
            val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
            val target=File(c.cacheDir,"anatomy848-$wanted-$hash.png")
            if(!target.isFile){
                val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:return source
                val flipped=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,Matrix().apply{setScale(-1f,1f)},true)
                try { target.outputStream().use{check(flipped.compress(Bitmap.CompressFormat.PNG,100,it))} }finally{if(flipped!==bitmap)flipped.recycle();bitmap.recycle()}
            };target
        }.getOrDefault(source)
    }
}
