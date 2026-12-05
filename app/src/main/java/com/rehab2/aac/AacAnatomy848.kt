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
    private val parts=mapOf(
        "arm_shoulder" to listOf("leva rama","desna rama","ліве плече","праве плече"),
        "arm_upper" to listOf("leva nadlaket","desna nadlaket","ліва верхня частина руки","права верхня частина руки"),
        "arm_elbow" to listOf("levi komolec","desni komolec","лівий лікоть","правий лікоть"),
        "arm_forearm" to listOf("leva podlaket","desna podlaket","ліве передпліччя","праве передпліччя"),
        "arm_wrist" to listOf("levo zapestje","desno zapestje","ліве зап'ястя","праве зап'ястя"),
        "arm_palm" to listOf("leva dlan","desna dlan","ліва долоня","права долоня"),
        "arm_fingers" to listOf("prsti leve roke","prsti desne roke","пальці лівої руки","пальці правої руки"),
        "leg_hip" to listOf("levi kolk","desni kolk","лівий кульшовий суглоб","правий кульшовий суглоб"),
        "leg_thigh" to listOf("levo stegno","desno stegno","ліве стегно","праве стегно"),
        "leg_knee" to listOf("levo koleno","desno koleno","ліве коліно","праве коліно"),
        "leg_shin" to listOf("leva golen","desna golen","ліва гомілка","права гомілка"),
        "leg_ankle" to listOf("levi gleženj","desni gleženj","ліва щиколотка","права щиколотка"),
        "leg_foot" to listOf("levo stopalo","desno stopalo","ліва стопа","права стопа"),
        "leg_toes" to listOf("prsti leve noge","prsti desne noge","пальці лівої ноги","пальці правої ноги"))
    fun contextual(item:AacItem)=item.semanticTags.any { it.startsWith(PREFIX) }
    fun children(parent:AacItem,children:List<AacItem>):List<AacItem>{
        val route=parent.id.takeIf { it in roots } ?: parent.semanticTags.firstOrNull { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return children
        return children.map { item->
            if(item.userEdited||item.locked||item.translationManualOverride)item else {
                val base=item.copy(semanticTags=item.semanticTags.filterNot { it.startsWith(PREFIX) }+(PREFIX+route))
                val words=parts[item.id]
                if(words==null)base else {
                    val side=if(route.startsWith("left"))0 else 1;val sl=words[side];val uk=words[side+2]
                    val plural=item.id in setOf("arm_fingers","leg_toes")
                    val speechSl="${if(plural)"Bolijo" else "Boli"} me $sl."
                    val speechUk="У мене ${if(plural)"болять" else "болить"} $uk."
                    base.copy(labelSl=sl.uppercase(),labelUk=uk.uppercase(),labelByLanguage=base.labelByLanguage+mapOf("sl" to sl.uppercase(),"uk" to uk.uppercase()),
                        speakTextSl=speechSl,speechText=speechSl,speakTextUk=speechUk,speechTextByLanguage=base.speechTextByLanguage+mapOf("sl" to speechSl,"uk" to speechUk))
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
