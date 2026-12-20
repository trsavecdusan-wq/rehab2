package com.rehab2.aac

import android.content.Context
import com.rehab2.data.PlatformAtomicFiles
import com.rehab2.data.RecoverableFileStore
import com.rehab2.patient.PatientImageStore
import com.rehab2.patient.ProfileDocument
import com.rehab2.patient.SetupCommit
import java.io.File
import org.json.JSONObject

/** Called under PatientProfileSwitcher.exclusive or its recovery hook.
 * Never re-enter AacPatientImages.store while applying the intent. */
internal class SetupSession(private val app:Context):SetupCommit.Host {
    companion object {
        private fun marker(c:Context)=File(c.noBackupFilesDir,"aac-patients/setup-v1.pending")
        fun pending(c:Context)=marker(c).length()>1
        fun recover(c:Context){
            if(pending(c)){
                SetupSession(c).transaction.recover()
                ProfileDocument.revision.incrementAndGet()
            }
        }
        fun open(c:Context,owner:String):SetupSession {
            val session=SetupSession(c.applicationContext)
            AacPatientImages.profiles(c).exclusive(owner){
                session.expected=SetupCommit.stamp(session.document.readWithLegacyBackup())
                session.initialGrid=session.gridState()
                session.initialPhoto=session.existing()
                session.previous=SetupCommit.stamp(session.initialPhoto?.let{session.photo(it.extension).readWithLegacyBackup()})
            }
            return session
        }
    }
    private val images=PatientImageStore(File(app.noBackupFilesDir,"aac-patients"))
    private val replace=RecoverableFileStore.AtomicReplace { from,to -> PlatformAtomicFiles.replace(from,to) }
    private val document=RecoverableFileStore(requireNotNull(AacStoragePaths.getPatientProfileFile(app)),
        16*1024*1024,{ AacDocumentStore.validate(it,false) },replace)
    private val transaction=SetupCommit(marker(app),replace,document,this)
    private lateinit var expected:ByteArray
    private lateinit var previous:ByteArray
    var initialPhoto:File?=null
        private set
    override fun owner():String=images.currentPatientId()
    private fun dir()=ProfilePaths(requireNotNull(app.getExternalFilesDir(null)),owner(),
        images.ownsLegacyImages(owner())).privatePath(AacStoragePaths.PATIENT_ICONS_DIR)
    private fun existing()=listOf("jpg","png","webp").map { File(dir(),"patient_profile_photo."+it) }
        .firstOrNull{it.isFile && it.length()>0}
    override fun photo(extension:String):RecoverableFileStore {
        require(extension in setOf("jpg","webp","png"))
        val target=File(dir(),"patient_profile_photo."+extension)
        check(target.canonicalFile==File(dir().canonicalFile,target.name))
        return RecoverableFileStore(target,16*1024*1024,{ check(it.isNotEmpty()) },replace)
    }
    private lateinit var initialGrid:List<Int?>
    private fun prefs()=app.getSharedPreferences("rehab2_prefs",0)
    private fun gridState():List<Int?> {
        val id=owner()
        val key=if(images.ownsLegacyImages(id))"" else "$id."
        val values=prefs().all
        return listOf("aac_grid_size","aac_persistent_top_row_count").map {
            if(values.containsKey(key+it))values[key+it] as Int else null
        }
    }
    override fun preferences(grid:Int,document:ByteArray) {
        val id=owner()
        val key=if(images.ownsLegacyImages(id))"" else "$id."
        val gender=PatientProfileSettings.normalizeGender(JSONObject(String(document,Charsets.UTF_8)).getString("gender"))
        check(app.getSharedPreferences("patient_voice_roles",0).edit().putString("$id.gender",gender).commit())
        check(prefs().edit()
            .putInt(key+"aac_grid_size",grid).putInt(key+"aac_persistent_top_row_count",grid).commit())
        if(key.isEmpty())check(app.getSharedPreferences("aac_grid_settings",0).edit().putInt("aac_grid_size",grid).commit())
    }
    fun save(id:String,grid:Int,ext:String,bytes:ByteArray?,apply:(JSONObject)->Unit){
        AacPatientImages.profiles(app).exclusive(id){
            check(initialGrid==gridState())
            val current=document.readWithLegacyBackup()
            val json=if(current==null)JSONObject() else JSONObject(String(current,Charsets.UTF_8))
            apply(json)
            if(bytes!=null){
                check(existing()==initialPhoto && (initialPhoto==null||initialPhoto?.extension==ext))
            }
            transaction.publish(id,expected,json.toString(2).toByteArray(Charsets.UTF_8),grid,ext,bytes,previous)
            ProfileDocument.revision.incrementAndGet()
        }
    }
}
