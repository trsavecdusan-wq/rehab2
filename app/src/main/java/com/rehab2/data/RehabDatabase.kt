package com.rehab2.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** New clinical records live in private SQLite. Sensitive payloads are AES-GCM encrypted with a Keystore key.
 * Existing photos/profile documents are retained; this class does not claim their migration is complete. */
class RehabDatabase(c:Context):SQLiteOpenHelper(c,java.io.File(c.noBackupFilesDir,"rehab-private-v1.db").absolutePath,null,1) {
    private val key:SecretKey by lazy {
        check(android.os.Build.VERSION.SDK_INT>=23){"ANDROID_KEYSTORE_REQUIRED"}
        synchronized(KEY_LOCK) {
            val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
            (store.getKey(ALIAS,null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            }.generateKey()
        }
    }
    companion object {private const val ALIAS="rehab-private-records-v1";private val KEY_LOCK=Any()}
    override fun onConfigure(db:SQLiteDatabase){db.setForeignKeyConstraintsEnabled(true)}
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE patients(number INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL UNIQUE)")
        db.execSQL("CREATE TABLE records(patient TEXT NOT NULL REFERENCES patients(uuid), kind TEXT NOT NULL, id TEXT NOT NULL, revision INTEGER NOT NULL, payload BLOB NOT NULL, PRIMARY KEY(patient,kind,id))")
        db.execSQL("CREATE TABLE migrations(name TEXT PRIMARY KEY, completed INTEGER NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){error("UNSUPPORTED_SCHEMA")}
    private fun patient(id:String){require(UUID.fromString(id).toString()==id)}
    private fun type(kind:String){require(kind in setOf("state","period","session","result","observation","report","content","sync","archive"))}
    private fun aad(patient:String,kind:String,id:String,revision:Long)="$patient:$kind:$id:$revision:v1".toByteArray(Charsets.UTF_8)
    @Synchronized fun <T> atomic(block:()->T):T {
        val db=writableDatabase;db.beginTransaction()
        try {val result=block();db.setTransactionSuccessful();return result}finally{db.endTransaction()}
    }
    @Synchronized fun number(patient:String):Long {
        patient(patient)
        return atomic {
            val db=writableDatabase
            val old=db.rawQuery("SELECT number FROM patients WHERE uuid=?",arrayOf(patient)).use{if(it.moveToFirst())it.getLong(0) else null}
            old ?: run {
                db.execSQL("INSERT INTO patients(uuid) VALUES (?)",arrayOf(patient))
                db.rawQuery("SELECT number FROM patients WHERE uuid=?",arrayOf(patient)).use{check(it.moveToFirst());it.getLong(0)}
            }
        }
    }
    data class Record(val id:String,val revision:Long,val value:JSONObject)
    @Synchronized fun list(patient:String,kind:String):List<Record> {
        patient(patient);type(kind)
        return readableDatabase.rawQuery("SELECT id,revision,payload FROM records WHERE patient=? AND kind=? ORDER BY rowid",arrayOf(patient,kind)).use{q->buildList {
            while(q.moveToNext()) {val id=q.getString(0);val rev=q.getLong(1);add(Record(id,rev,JSONObject(String(ProtectedEnvelope.open(key,aad(patient,kind,id,rev),q.getBlob(2)),Charsets.UTF_8))))}
        }}
    }
    /** Optimistic revision + transaction: never silently overwrites another edit or imported older event. */
    @Synchronized fun put(patient:String,kind:String,id:String,expected:Long,value:JSONObject):Long {
        patient(patient);type(kind);require(id.length in 1..96 && id.matches(Regex("[a-zA-Z0-9_-]+")))
        val db=writableDatabase;db.beginTransaction()
        try {
            number(patient)
            val actual=db.rawQuery("SELECT revision FROM records WHERE patient=? AND kind=? AND id=?",arrayOf(patient,kind,id)).use{if(it.moveToFirst())it.getLong(0) else 0L}
            check(actual==expected){"REVISION_CONFLICT"}
            val rev=actual+1;val encrypted=ProtectedEnvelope.seal(key,aad(patient,kind,id,rev),value.toString().toByteArray(Charsets.UTF_8))
            db.execSQL("INSERT OR REPLACE INTO records(patient,kind,id,revision,payload) VALUES(?,?,?,?,?)",arrayOf(patient,kind,id,rev,encrypted))
            db.setTransactionSuccessful();return rev
        }finally{db.endTransaction()}
    }
    @Synchronized fun snapshot(patient:String):JSONObject = atomic {
        val root=JSONObject().put("schema",1).put("patient",patient).put("number",number(patient))
        for(kind in listOf("state","period","session","result","observation","report","archive")) {
            val array=org.json.JSONArray();list(patient,kind).forEach{array.put(JSONObject().put("id",it.id).put("revision",it.revision).put("value",it.value))};root.put(kind,array)
        }
        root
    }
    /** All-or-nothing merge, accepts only identical repeats or new records. Conflicts require review. */
    @Synchronized fun restore(root:JSONObject) {
        require(root.getInt("schema")==1)
        val patient=root.getString("patient");patient(patient)
        val db=writableDatabase;db.beginTransaction()
        try {
            number(patient)
            for(kind in listOf("state","period","session","result","observation","report","archive")) {
                val items=root.getJSONArray(kind);require(items.length()<=10000)
                val seen=HashSet<String>()
                val existing=list(patient,kind).associateBy {it.id}
                for(i in 0 until items.length()) {
                    val o=items.getJSONObject(i);val id=o.getString("id");check(seen.add(id));val value=o.getJSONObject("value")
                    require(id.length in 1..96&&id.matches(Regex("[a-zA-Z0-9_-]+")))
                    require(o.get("revision") is Int||o.get("revision") is Long){"INVALID_REVISION"}
                    val revision=o.getLong("revision");require(revision in 1 until Long.MAX_VALUE){"INVALID_REVISION"}
                    val old=existing[id]
                    if(old!=null)check(old.revision==revision&&old.value.toString()==value.toString()) {"IMPORT_CONFLICT"}
                    else {
                        // Import is not a new edit. Retain the source revision so optimistic
                        // edits and its audit history still refer to the same committed value.
                        val encrypted=ProtectedEnvelope.seal(key,aad(patient,kind,id,revision),value.toString().toByteArray(Charsets.UTF_8))
                        db.execSQL("INSERT INTO records(patient,kind,id,revision,payload) VALUES(?,?,?,?,?)",arrayOf(patient,kind,id,revision,encrypted))
                    }
                }
            }
            db.setTransactionSuccessful()
        }finally{db.endTransaction()}
    }
}
