package com.rehab2.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import java.util.UUID

/** New clinical records live in private SQLite. Sensitive payloads are AES-GCM encrypted with a Keystore key.
 * Existing photos/profile documents are retained; this class does not claim their migration is complete. */
class RehabDatabase(c:Context):SQLiteOpenHelper(c,java.io.File(c.noBackupFilesDir,"rehab-private-v1.db").absolutePath,null,1,PRESERVE_CORRUPTION) {
    private val sourceFile=java.io.File(c.noBackupFilesDir,"rehab-private-v1.db")
    private fun readKey()=com.rehab2.security.DeviceKey.get(ALIAS,false)
    private fun writeKey()=com.rehab2.security.DeviceKey.get(ALIAS,true)
    companion object {
        // Android's default handler deletes a corrupt source, including OPEN_READONLY.
        // Never allow a failed read or backup to erase the only clinical record.
        private val PRESERVE_CORRUPTION=android.database.DatabaseErrorHandler {
            throw android.database.sqlite.SQLiteDatabaseCorruptException("DATABASE_CORRUPT_PRESERVED")
        }
        private const val ALIAS="rehab-private-records-v1"
        /** Catalogue reads must not create a database on an unprovisioned device. */
        fun exists(c:Context):Boolean {
            val file=java.io.File(c.noBackupFilesDir,"rehab-private-v1.db")
            if(!file.exists())return false
            check(file.isFile && file.canonicalFile==java.io.File(c.noBackupFilesDir.canonicalFile,file.name))
            return true
        }
        private val RECORD_KINDS=listOf("state","period","session","result","observation","report","content","sync","archive")
    }
    override fun onConfigure(db:SQLiteDatabase){db.setForeignKeyConstraintsEnabled(true)}
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE patients(number INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL UNIQUE)")
        db.execSQL("CREATE TABLE records(patient TEXT NOT NULL REFERENCES patients(uuid), kind TEXT NOT NULL, id TEXT NOT NULL, revision INTEGER NOT NULL, payload BLOB NOT NULL, PRIMARY KEY(patient,kind,id))")
        db.execSQL("CREATE TABLE migrations(name TEXT PRIMARY KEY, completed INTEGER NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){error("UNSUPPORTED_SCHEMA")}
    private fun patient(id:String){require(UUID.fromString(id).toString()==id)}
    private fun type(kind:String){require(kind in RECORD_KINDS)}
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
    @Synchronized fun record(patient:String,kind:String,id:String):Record? {
        patient(patient);type(kind)
        return readableDatabase.rawQuery("SELECT revision,payload FROM records WHERE patient=? AND kind=? AND id=?",arrayOf(patient,kind,id)).use{q->
            if(!q.moveToFirst())null else {
                val revision=q.getLong(0)
                val bytes=ProtectedEnvelope.open(readKey(),aad(patient,kind,id,revision),q.getBlob(1))
                try{Record(id,revision,JSONObject(String(bytes,Charsets.UTF_8)))}finally{bytes.fill(0)}
            }
        }
    }
    @Synchronized fun list(patient:String,kind:String):List<Record> {
        patient(patient);type(kind)
        return readableDatabase.rawQuery("SELECT id,revision,payload FROM records WHERE patient=? AND kind=? ORDER BY rowid",arrayOf(patient,kind)).use{q->buildList {
            while(q.moveToNext()) {val id=q.getString(0);val rev=q.getLong(1);add(Record(id,rev,JSONObject(String(ProtectedEnvelope.open(readKey(),aad(patient,kind,id,rev),q.getBlob(2)),Charsets.UTF_8))))}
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
            val rev=actual+1;val encrypted=ProtectedEnvelope.seal(writeKey(),aad(patient,kind,id,rev),value.toString().toByteArray(Charsets.UTF_8))
            // Inside the SQLite writer transaction. A new recommendation reads in a
            // transaction on its worker, so it cannot load a pre-edit snapshot after this point.
            if(kind=="state" && id=="usage_settings")
                com.rehab2.rehabilitation.ChoiceOrigin.invalidate(patient)
            db.execSQL("INSERT OR REPLACE INTO records(patient,kind,id,revision,payload) VALUES(?,?,?,?,?)",arrayOf(patient,kind,id,rev,encrypted))
            db.setTransactionSuccessful();return rev
        }finally{db.endTransaction()}
    }
    @Synchronized fun snapshot(patient:String):JSONObject = atomic {
        val root=JSONObject().put("schema",1).put("patient",patient).put("number",number(patient))
        for(kind in RECORD_KINDS) {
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
            for(kind in RECORD_KINDS) {
                // Older clinical exports predate learned content and sync records.
                val items=if(kind in setOf("content","sync"))root.optJSONArray(kind)?:org.json.JSONArray() else root.getJSONArray(kind)
                require(items.length()<=10000)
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
                        val encrypted=ProtectedEnvelope.seal(writeKey(),aad(patient,kind,id,revision),value.toString().toByteArray(Charsets.UTF_8))
                        db.execSQL("INSERT INTO records(patient,kind,id,revision,payload) VALUES(?,?,?,?,?)",arrayOf(patient,kind,id,revision,encrypted))
                    }
                }
            }
            db.setTransactionSuccessful()
        }finally{db.endTransaction()}
    }
    /** Consistent logical export of EVERY table and record kind. Raw Keystore ciphertext is
     * deliberately not portable. The caller must wrap this stream in the encrypted backup.
     * Payloads are streamed one row at a time; no complete database-sized JSON in memory.
     */
    @Synchronized fun exportPortable(output:java.io.OutputStream)=atomic { exportRecords(readableDatabase,output) }
    /** A pre-upgrade backup must not invoke SQLiteOpenHelper creation/migrations, even
     * for a zero-byte/corrupt database. Opening is read-only and never creates a key. */
    @Synchronized fun exportSnapshot(output:java.io.OutputStream) {
        check(sourceFile.canonicalFile==java.io.File(sourceFile.parentFile!!.canonicalFile,sourceFile.name)&&sourceFile.isFile&&sourceFile.length()>=100){"SNAPSHOT_DATABASE_FILE"}
        // beginTransactionNonExclusive is IMMEDIATE (a writer) on older Android.
        // A backup runs with writers quiescent; detect any concurrent commit instead
        // of requesting a write lock or invoking helper creation/migration on the source.
        fun sourceState()=listOf("","-wal","-journal").map{suffix->
            PatientArchive.fingerprint(java.io.File(sourceFile.path+suffix))
        }
        val before=sourceState()
        SQLiteDatabase.openDatabase(sourceFile.path,null,SQLiteDatabase.OPEN_READONLY,PRESERVE_CORRUPTION).use { db->
            check(db.version==1){"SNAPSHOT_DATABASE_VERSION"}
            fun dataVersion()=db.rawQuery("PRAGMA data_version",null).use{q->check(q.moveToFirst());q.getLong(0)}
            val version=dataVersion()
            db.rawQuery("PRAGMA quick_check",null).use{q->check(q.moveToFirst()&&q.getString(0)=="ok"&&!q.moveToNext()){"SNAPSHOT_DATABASE_INTEGRITY"}}
            val tables=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name!='android_metadata'",null).use{q->buildSet{while(q.moveToNext())add(q.getString(0))}}
            check(tables==setOf("patients","records","migrations")){"SNAPSHOT_DATABASE_SCHEMA"}
            exportRecords(db,output)
            check(version==dataVersion()&&before==sourceState()){"SNAPSHOT_DATABASE_CHANGED"}
        }
        check(before==sourceState()){"SNAPSHOT_DATABASE_CHANGED"}
    }
    private fun exportRecords(db:SQLiteDatabase,output:java.io.OutputStream) {
        val out=java.io.DataOutputStream(output)
        fun count(table:String,limit:Long)=db.rawQuery("SELECT COUNT(*) FROM $table",null).use{check(it.moveToFirst());it.getLong(0).also{n->require(n in 0..limit){"ARCHIVE_COUNT"}}}
        fun text(value:String,max:Int){val bytes=value.toByteArray(Charsets.UTF_8);require(bytes.size<=max);out.writeInt(bytes.size);out.write(bytes)}
        out.writeInt(0x52444231)
        out.writeLong(count("patients",10000))
        db.rawQuery("SELECT number,uuid FROM patients ORDER BY number",null).use{q->while(q.moveToNext()){
            out.writeLong(q.getLong(0));text(q.getString(1),36)
        }}
        out.writeLong(count("records",1000000))
        db.rawQuery("SELECT patient,kind,id,revision,payload FROM records ORDER BY patient,kind,id",null).use{q->while(q.moveToNext()){
            val owner=q.getString(0);val kind=q.getString(1);val id=q.getString(2);val revision=q.getLong(3)
            text(owner,36);text(kind,16);text(id,96);out.writeLong(revision)
            val plain=ProtectedEnvelope.open(readKey(),aad(owner,kind,id,revision),q.getBlob(4))
            try{out.writeInt(plain.size);out.write(plain)}finally{plain.fill(0)}
        }}
        out.writeLong(count("migrations",10000))
        db.rawQuery("SELECT name,completed FROM migrations ORDER BY name",null).use{q->while(q.moveToNext()){
            text(q.getString(0),1024);out.writeLong(q.getLong(1))
        }}
        out.writeInt(0x454E4431);out.flush()
    }

    /** Transactional import into an EMPTY staged database only. Never erases or merges a live
     * profile. Caller still has to publish the complete files/database/preferences transaction.
     */
    @Synchronized fun restorePortable(input:java.io.InputStream)=atomic {
        val db=writableDatabase;val data=java.io.DataInputStream(input)
        fun count(limit:Long):Long=data.readLong().also{require(it in 0..limit){"ARCHIVE_COUNT"}}
        fun bytes(max:Int):ByteArray {val size=data.readInt();require(size in 0..max){"ARCHIVE_FIELD_SIZE"};return ByteArray(size).also{data.readFully(it)}}
        fun text(max:Int):String {val raw=bytes(max);val value=String(raw,Charsets.UTF_8);require(value.toByteArray(Charsets.UTF_8).contentEquals(raw)){"ARCHIVE_ENCODING"};return value}
        for(table in listOf("patients","records","migrations"))db.rawQuery("SELECT COUNT(*) FROM $table",null).use{check(it.moveToFirst()&&it.getLong(0)==0L){"RESTORE_STAGE_NOT_EMPTY"}}
        require(data.readInt()==0x52444231){"ARCHIVE_SCHEMA"}
        repeat(count(10000).toInt()) {
            val number=data.readLong();val id=text(36);patient(id);require(number>0)
            db.execSQL("INSERT INTO patients(number,uuid) VALUES(?,?)",arrayOf(number,id))
        }
        val records=count(1000000);var index=0L
        while(index++<records) {
            val owner=text(36);patient(owner);val kind=text(16);type(kind);val id=text(96)
            require(id.length in 1..96&&id.matches(Regex("[a-zA-Z0-9_-]+")))
            val revision=data.readLong();require(revision in 1 until Long.MAX_VALUE)
            val plain=bytes(ProtectedEnvelope.LIMIT)
            try {
                val decoded=String(plain,Charsets.UTF_8);require(decoded.toByteArray(Charsets.UTF_8).contentEquals(plain))
                val parser=org.json.JSONTokener(decoded);require(parser.nextValue() is JSONObject&&parser.nextClean()=='\u0000')
                val encrypted=ProtectedEnvelope.seal(writeKey(),aad(owner,kind,id,revision),plain)
                db.execSQL("INSERT INTO records(patient,kind,id,revision,payload) VALUES(?,?,?,?,?)",arrayOf(owner,kind,id,revision,encrypted))
            }finally{plain.fill(0)}
        }
        repeat(count(10000).toInt()) {
            val name=text(1024);require(name.isNotEmpty());val completed=data.readLong()
            db.execSQL("INSERT INTO migrations(name,completed) VALUES(?,?)",arrayOf(name,completed))
        }
        require(data.readInt()==0x454E4431&&data.read()==-1){"ARCHIVE_TRAILING_OR_TRUNCATED"}
    }

}
