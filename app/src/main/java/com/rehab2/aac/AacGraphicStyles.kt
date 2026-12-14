package com.rehab2.aac

import android.content.Context
import android.graphics.BitmapFactory
import com.rehab2.content.GraphicStyleStore
import com.rehab2.content.GraphicStylePolicy
import com.rehab2.content.SocaCollectionStore
import com.rehab2.data.PlatformAtomicFiles
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Shared image-only adapter. Merely importing PREVIEW_ONLY content does not enable
 * it. Only a separate, explicitly reviewed patient overlay can select new pixels.
 * No names, speech, navigation or position data is written by this adapter.
 */
object AacGraphicStyles {
    private fun library(c:Context)=File(requireNotNull(c.getExternalFilesDir(null)).canonicalFile,
        "NovaRehab/ContentPacks/URI_SOCA_06")
    private fun document(c:Context,patient:String):File {
        require(UUID.fromString(patient).toString()==patient)
        val root=File(c.noBackupFilesDir.canonicalFile,"aac-patients")
        val directory=File(root,patient)
        check(root.canonicalFile==root&&directory.canonicalFile==directory&&directory.isDirectory){"GRAPHIC_PATIENT_PATH"}
        return File(directory,"graphic-styles-v1.bin")
    }
    private fun bytes(file:File,limit:Int):ByteArray {
        check(file.isFile&&file.length() in 1..limit.toLong()){"GRAPHIC_FILE_LIMIT"}
        return file.inputStream().use { input->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(true){val n=input.read(buffer);if(n<0)break;check(out.size()+n<=limit);out.write(buffer,0,n)}
            out.toByteArray()
        }
    }
    private fun hash(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    private fun json(bytes:ByteArray):JSONObject {
        val text=String(bytes,Charsets.UTF_8);check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes))
        val parser=JSONTokener(text);val value=parser.nextValue();check(value is JSONObject&&parser.nextClean()=='\u0000');return value
    }
    private fun readable(file:File):Boolean {
        val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.path,bounds)
        if(bounds.outMimeType!="image/png"||bounds.outWidth !in 1..2048||bounds.outHeight !in 1..2048)return false
        val bitmap=BitmapFactory.decodeFile(file.path)?:return false;bitmap.recycle();return true
    }
    private fun checked(c:Context,patient:String)=GraphicStyleStore(document(c,patient),patient,
        {a,b->PlatformAtomicFiles.replace(a,b)}, {collection,binding->verify(c,collection,binding)})
    private fun verify(c:Context,collection:String,binding:GraphicStyleStore.Binding) {
            val root=library(c);check(root.canonicalFile==root){"GRAPHIC_COLLECTION_PATH"}
            val pack=File(root,collection);check(pack.canonicalFile==pack){"GRAPHIC_COLLECTION_PATH"}
            val manifestFile=File(pack,"manifest.json");check(manifestFile.canonicalFile==manifestFile)
            val manifestBytes=bytes(manifestFile,2*1024*1024);val manifest=json(manifestBytes)
            check(manifest.getInt("schema")==2)
            val entries=manifest.getJSONObject("files")
            val expected=entries.keys().asSequence().associateWith{entries.getString(it)}.toMutableMap()
            check(!expected.containsKey("manifest.json"));expected["manifest.json"]=hash(manifestBytes)
            check(SocaCollectionStore.collectionId(expected)==collection){"GRAPHIC_COLLECTION_ID"}
            val catalogFile=File(pack,"catalog.json");check(catalogFile.canonicalFile==catalogFile)
            val catalogBytes=bytes(catalogFile,2*1024*1024);check(hash(catalogBytes)==expected["catalog.json"])
            val catalog=json(catalogBytes);check(catalog.getInt("schema")==2&&catalog.getString("activation")=="PREVIEW_ONLY")
            val symbols=catalog.getJSONArray("symbols");check(symbols.length() in 1..413)
            val rows=(0 until symbols.length()).map{symbols.getJSONObject(it)}
            check(rows.map{it.getString("id")}.distinct().size==rows.size)
            val row=rows.single{it.getString("id")==binding.source}
            check(row.getString("shared_image_id")==binding.image){"GRAPHIC_MEANING_MISMATCH"}
            for((field,folder,reviewedHash)in listOf(Triple("illustrated","ILLUSTRATED",binding.illustratedHash),
                Triple("realistic","REALISTIC",binding.realisticHash))) {
                if(reviewedHash.isEmpty())continue
                val path="$folder/${binding.image}.png";val file=File(pack,path)
                check(File(pack,folder).canonicalFile==File(pack,folder)&&file.canonicalFile==file)
                check(row.getString(field+"_path")==path&&row.getString(field+"_sha256")==reviewedHash&&expected[path]==reviewedHash){"GRAPHIC_REVIEW_MISMATCH"}
                check(hash(bytes(file,16*1024*1024))==reviewedHash&&readable(file)){"GRAPHIC_IMAGE_INVALID"}
            }
    }

    /** Read-only preview uses the same checksum and meaning checks as the final commit. */
    fun previewReviewed(c:Context,collection:String,binding:GraphicStyleStore.Binding,photo:Boolean):File? {
        verify(c,collection,binding)
        if((if(photo)binding.realisticHash else binding.illustratedHash).isEmpty())return null
        return File(File(library(c),collection),(if(photo)"REALISTIC/" else "ILLUSTRATED/")+binding.image+".png")
    }

    /** Worker-thread review/settings entry. The caller must retain this snapshot until
     * confirmation. A changed patient or stale document cannot receive the old choice. */
    fun snapshot(c:Context,patient:String):GraphicStyleStore.Snapshot {
        check(AacPatientImages.store(c).currentPatientId()==patient){"GRAPHIC_PATIENT_CHANGED"}
        val initial=if(SocaBeta.count(c,patient)>0)
            GraphicStyleStore.State(patient,SocaBeta.INDEX,true,
                GraphicStylePolicy.Preferences(GraphicStylePolicy.Style.SOCA_PHOTO_B,emptyMap(),emptyMap()),emptyList())
            else GraphicStyleStore.State.unchanged(patient)
        return checked(c,patient).read(initial)
    }
    fun saveReviewed(c:Context,patient:String,expected:GraphicStyleStore.Snapshot,proposed:GraphicStyleStore.State)=AacPatientImages.store(c).forCurrentPatient(patient) {
        checked(c,patient).save(expected,proposed)
    }
    fun restorePrevious(c:Context,patient:String,expected:GraphicStyleStore.Snapshot)=AacPatientImages.store(c).forCurrentPatient(patient) {
        checked(c,patient).restorePrevious(expected)
    }
    /** Corruption/missing content keeps the existing image. It never writes defaults.
     * Patient images and manual choices are protected even when their file is missing.
     * Invoked on the image loader's worker; no text or synthesized speech is changed.
     */
    fun resolve(c:Context,item:AacItem,nearestParents:List<String>):File?=runCatching {
        if(item.userEdited||item.locked||item.iconSource !in setOf(IconSource.SYSTEM,IconSource.SOCA,IconSource.ARASAAC))return null
        // Older catalogues may retain SYSTEM even for a manually selected personal
        // path. Absence of the newer userEdited flag is not approval to replace it.
        if(item.imagePath.isNotEmpty()&&!listOf("system/","soca/","arasaac/").any{item.imagePath.startsWith(it)})return null
        // A generic limb image is not approval for both left/right anatomical contexts.
        if(AacAnatomy848.contextual(item))return null
        val store=AacPatientImages.store(c);val patient=store.currentPatientId()
        val active=SocaBeta.count(c,patient)>0
        val hasDocument=document(c,patient).exists()
        if(!hasDocument&&!active)return null
        if(AacContactImageAliases.candidates(item.id,true).any{store.hasBinding(patient,it)})return null
        val state=if(hasDocument)checked(c,patient).read().state else null
        val file=if(active && (state==null || state.collection==SocaBeta.INDEX || item.id.startsWith("soca_"))) {
            val style=when {
                state==null -> GraphicStylePolicy.Style.SOCA_PHOTO_B
                !state.enabled -> GraphicStylePolicy.Style.EXISTING
                else -> GraphicStylePolicy.selected(state.preferences,item.id,nearestParents)
            }
            SocaBeta.image(c,patient,item,style)
        } else state?.let { GraphicStyleStore.resolve(it,item.id,nearestParents,false,false,library(c)) }
        if(file==null)return null
        check(readable(file));if(store.currentPatientId()==patient)file else null
    }.getOrNull()
}
