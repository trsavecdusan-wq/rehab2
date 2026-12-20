package com.rehab2.aac

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.rehab2.patient.PatientImageStore
import java.io.File

/** Separate from AacProfile (DOM/TRGOVINA). No global AAC item or patient JSON is rewritten. */
object AacPatientImages {
    fun store(context: Context): PatientImageStore {
        if (File(context.noBackupFilesDir, "aac-patients/profile-switch.pending").exists() || SetupSession.pending(context)) profiles(context).recover()
        return PatientImageStore(File(context.noBackupFilesDir, "aac-patients"))
    }

    fun profiles(context: Context) = com.rehab2.patient.PatientProfileSwitcher(
        File(context.noBackupFilesDir, "aac-patients"),
        AacStoragePaths.getPatientProfileFile(context) ?: error("Shramba pacienta ni dosegljiva."),
        { source, target -> com.rehab2.data.PlatformAtomicFiles.replace(source,target) },
        { bytes -> AacDocumentStore.validate(bytes,false) }
    ).withSetup { SetupSession.recover(context) }

    fun personalFile(context: Context, itemId: String, includeAliases: Boolean = true): File? = try {
        val store = store(context)
        val patientId = store.currentPatientId()
        val file = AacContactImageAliases.candidates(itemId, includeAliases).firstNotNullOfOrNull { candidateId ->
            store.resolve(patientId, candidateId)?.let { preview(it,candidateId) }
        }
        if (store.currentPatientId() == patientId) file else null
    } catch (_: Exception) {
        null // Fail closed on a damaged private index; retain the existing system image.
    }

    @JvmOverloads
    fun resolve(context: Context, item: AacItem, nearestParents: List<String> = emptyList()): File? {
        AacGraphicStyles.resolve(context,item,nearestParents)?.let { return it }
        val original=resolveOriginal(context,item)?:return null
        return AacAnatomy848.image(context,item,original)
    }
    private fun resolveOriginal(context: Context, item: AacItem): File? {
        if (item.id.startsWith("draft_")) runCatching { DevelopmentDrafts.image(context, item.id) }.getOrNull()?.let { return it }
        val inheritContactPhoto = !item.userEdited && !item.locked && item.iconSource == IconSource.SYSTEM &&
            item.imagePath == AacAuditedIcons.defaultPaths[item.id]
        personalFile(context, item.id, includeAliases = inheritContactPhoto)?.let { return it }
        if(item.id=="come_to_me" && !item.userEdited && !item.locked && item.iconSource==IconSource.SYSTEM &&
            item.imagePath==AacAuditedIcons.defaultPaths[item.id]) bundled848(context,"come848_generic.png")?.let { return it }
        if (AacHomeLayout.enabled(context) && item.id in AacHomeLayout.ids && !item.userEdited && !item.locked &&
            item.iconSource == IconSource.SYSTEM && (item.imagePath == AacAuditedIcons.defaultPaths[item.id] ||
                item.imagePath == "system/home824_${item.id}.png" || AacAuditedIcons.variant(item, false) != null)) {
            AacHomeLayout.systemImage(item.id)?.let { path ->
                val selected = if (path.startsWith("system/home824_")) path else
                    AacAuditedIcons.variant(item, AacPatientVoiceSettings.male(context)) ?: path
                AacSystemImageRecovery.systemFile(context, selected)?.let { return it }
            }
        }
        AacAuditedIcons.variant(item, AacPatientVoiceSettings.male(context))?.let { path ->
            AacSystemImageRecovery.systemFile(context, path)?.let { return it }
        }
        AacSystemImageRecovery.reviewed(context, item)?.let { return it }
        val showLegacyImage = try {
            val store = store(context)
            val patientId = store.currentPatientId()
            store.ownsLegacyImages(patientId) && !store.hasBinding(patientId, item.id)
        } catch (_: Exception) { false }
        val generic = item.iconSource in setOf(IconSource.SYSTEM, IconSource.SOCA, IconSource.ARASAAC) &&
            listOf("system/", "soca/", "arasaac/").any { item.imagePath.startsWith(it) }
        if (showLegacyImage || generic) {
            if (item.iconSource == IconSource.SYSTEM) {
                AacSystemImageRecovery.systemFile(context, item.imagePath)?.let { return it }
            }
            AacStoragePaths.resolveIconFile(context, item.imagePath, item.iconSource)
                ?.takeIf { it.isFile }?.let { return it }
        }
        if(item.id=="v4_look") {
            // New V4-only concept has no legacy starter image. Never override a personal binding.
            return bundled848(context,"look848_generic.png")
        }
        val original = AacStarterContentV1.items().firstOrNull { it.id == item.id } ?: return null
        AacAuditedIcons.variant(original, AacPatientVoiceSettings.male(context))?.let { path ->
            AacSystemImageRecovery.systemFile(context, path)?.let { return it }
        }
        if (original.iconSource == IconSource.SYSTEM) {
            AacSystemImageRecovery.systemFile(context, original.imagePath)?.let { return it }
        }
        return AacStoragePaths.resolveIconFile(context, original.imagePath, original.iconSource)
            ?.takeIf { it.isFile }
    }

    /** Patient captured before opening picker; never attach a pending result to a different patient. */
    private fun bundled848(context:Context,name:String):File?=runCatching {
        val target=File(context.cacheDir,name)
        if(!target.isFile || target.length()==0L)context.assets.open("NovaRehab/icons/system/$name").use { input->target.outputStream().use { input.copyTo(it) } }
        target
    }.getOrNull()

    fun importPhoto(context: Context, patientId: String, itemId: String, uri: Uri): Boolean = try {
        val store = store(context)
        require(store.currentPatientId() == patientId)
        val item = AacHomeLayout.catalog(context,AacEditorStorage.loadItems(context)).firstOrNull { it.id == itemId }
            ?: AacHomeLayout.additions().firstOrNull { it.id == itemId }
        require(item != null && !item.locked)
        val extension = when (context.contentResolver.getType(uri)) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> error("Unsupported image format")
        }
        store.backupLegacy(patientId, AacStoragePaths.getPatientProfileFile(context),
            AacStoragePaths.getAacItemsFile(context))
        context.contentResolver.openInputStream(uri)?.use { input ->
            store.importImage(patientId, itemId, extension, input, ::readableImage)
        } ?: error("Cannot open photo")
        true
    } catch (_: Exception) {
        false
    }

    fun clear(context: Context, patientId: String, itemId: String): Boolean = try {
        val store = store(context)
        require(store.currentPatientId() == patientId)
        val item = AacHomeLayout.catalog(context,AacEditorStorage.loadItems(context)).firstOrNull { it.id == itemId }
            ?: AacHomeLayout.additions().firstOrNull { it.id == itemId }
        require(item != null && !item.locked)
        store.clearBinding(patientId, itemId)
        true
    } catch (_: Exception) { false }

    private fun readableImage(file: File): Boolean {
        val bitmap = decodePreview(file) ?: return false
        bitmap.recycle()
        return true
    }

    // Display copies keep full-resolution originals immutable and bound bitmap memory on older tablets.
    private fun decodePreview(file: File, cleanFood: Boolean = false): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
        val decoded=BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })?:return null
        if(!cleanFood)return decoded
        val result=decoded.copy(Bitmap.Config.ARGB_8888,true)?:return decoded
        val width=result.width;val height=result.height;val pixels=IntArray(width*height)
        result.getPixels(pixels,0,width,0,0,width,height)
        val original=pixels.copyOf()
        for(y in 0 until height)for(x in 0 until width){
            val i=y*width+x;val alpha=original[i] ushr 24
            if(alpha>=240)continue // Opaque white plate/rice/metal are explicitly protected.
            var supported=false
            if(alpha>=8)for(dy in -1..1)for(dx in -1..1){
                val px=x+dx;val py=y+dy
                if(px in 0 until width&&py in 0 until height&&(original[py*width+px] ushr 24)>=240)supported=true
            }
            if(!supported)pixels[i]=original[i] and 0x00ffffff
        }
        result.setPixels(pixels,0,width,0,0,width,height);decoded.recycle();return result
    }

    private fun preview(original: File, itemId: String): File? {
        val dir = File(original.parentFile!!.parentFile, "previews")
        if (!dir.isDirectory && !dir.mkdirs()) return null
        // Explicitly authorized alpha-only repair of this one reviewed V4 source.
        // Other/private photographs and all original bytes remain untouched.
        val cleanFood=itemId=="hungry" && java.security.MessageDigest.getInstance("SHA-256").digest(original.readBytes()).joinToString(""){"%02x".format(it)}==
            "6660fc344a07f672814a356ef9163ea2c21a2a2eaf69b939dcd864601b568c2a"
        val target = File(dir, (if(cleanFood)"848-food-" else "")+original.nameWithoutExtension + ".png")
        if (target.isFile && target.length() > 0) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            if (bounds.outWidth > 0 && bounds.outHeight > 0) return target
        }
        val bitmap = decodePreview(original,cleanFood) ?: return null
        var oriented = bitmap
        val pending = File.createTempFile("preview-", ".tmp", dir)
        try {
            val orientation = try {
                ExifInterface(original.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
            } catch (_: Exception) { 1 }
            val matrix = Matrix().apply {
                when (orientation) {
                    2 -> setScale(-1f, 1f)
                    3 -> setRotate(180f)
                    4 -> setScale(1f, -1f)
                    5 -> { setRotate(90f); postScale(-1f, 1f) }
                    6 -> setRotate(90f)
                    7 -> { setRotate(-90f); postScale(-1f, 1f) }
                    8 -> setRotate(-90f)
                }
            }
            if (!matrix.isIdentity) oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            pending.outputStream().use { output ->
                check(oriented.compress(Bitmap.CompressFormat.PNG, 100, output))
                output.fd.sync()
            }
            if (target.exists() && !target.delete()) return null // Derived preview only.
            return if (pending.renameTo(target)) target else null
        } finally {
            if (oriented !== bitmap) oriented.recycle()
            bitmap.recycle()
            pending.delete()
        }
    }
}
