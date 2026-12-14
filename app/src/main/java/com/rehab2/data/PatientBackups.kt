package com.rehab2.data

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Complete encrypted backup orchestration using the shared snapshot/archive validators.
 * Caller must run off the UI thread, with patient/background activity quiescent.
 * No source credential migration or patient mutation. Unknown storage fails closed.
 */
object PatientBackups {
    data class Result(val archive:File,val files:Int,val bytes:Long,val sha256:String)
    fun create(c:Context,password:CharArray):Result {
        require(password.size in 12..256){"BACKUP_PASSWORD_LENGTH"}
        check(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()){"BACKUP_WORKER_REQUIRED"}
        val secret=password.clone()
        try {
            return RecoverableFileStore.atomic {
                val base=File(c.noBackupFilesDir,"backup-v1")
                check(base.canonicalFile==File(c.noBackupFilesDir.canonicalFile,"backup-v1")){"BACKUP_BOUNDARY"}
                check(base.isDirectory||base.mkdirs())
                val id=UUID.randomUUID().toString()
                val stage=File(base,"snapshot-$id")
                val verified=File(base,"verify-$id")
                val ready=File(base,"restore-check-$id")
                val archiveDirectory=File(base,"archives")
                check(archiveDirectory.canonicalFile==File(base.canonicalFile,"archives")){"BACKUP_BOUNDARY"}
                check(archiveDirectory.isDirectory||archiveDirectory.mkdir())
                val archive=File(archiveDirectory,"$id.rhb")
                try {
                    val snapshot=PatientSnapshot.prepare(c,stage)
                    PatientArchive.create(stage,archive,secret)
                    // This verifies framing, password, all entry checksums and extraction rules.
                    // It does not merely trust success returned by the writer.
                    PatientArchive.restore(archive,verified,secret)
                    check(PatientArchive.fingerprint(stage)==PatientArchive.fingerprint(File(verified,"tree"))){"BACKUP_RESTORE_MISMATCH"}
                    // Also exercise typed preferences, credential exclusion and portable DB
                    // reconstruction. This is a new private stage, never the active patient.
                    PatientRestoreStage.prepare(c,File(verified,"tree"),ready)
                    val sha=MessageDigest.getInstance("SHA-256")
                    archive.inputStream().use{input->val bytes=ByteArray(65536);while(true){val n=input.read(bytes);if(n<0)break;sha.update(bytes,0,n)}}
                    Result(archive,snapshot.files,snapshot.bytes,sha.digest().joinToString(""){"%02x".format(it)})
                }finally{
                    if(stage.exists())PatientSnapshot.discard(stage,base)
                    if(verified.exists())PatientSnapshot.discard(verified,base)
                    if(ready.exists())PatientSnapshot.discard(ready,base)
                    // An encrypted archive is never deleted on ambiguous final verification.
                    // Only a returned Result denotes a verified backup; no index/UI marks failure successful.
                }
            }
        }finally{secret.fill('\u0000')}
    }
}
