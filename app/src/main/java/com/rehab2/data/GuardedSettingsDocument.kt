package com.rehab2.data

import java.io.File
import org.json.JSONObject
import org.json.JSONTokener

/** Small settings documents use the same checked writer as patient communication data.
 * Read fallback is memory-only. Updates retain unknown fields and the previous generation;
 * corrupt, missing-with-history and ambiguous legacy documents cannot be replaced by defaults.
 */
object GuardedSettingsDocument {
    private const val LIMIT=65536
    private fun parse(bytes:ByteArray):JSONObject {
        val text=String(bytes,Charsets.UTF_8);require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes))
        val parser=JSONTokener(text);val value=parser.nextValue()
        require(value is JSONObject&&parser.nextClean()=='\u0000'){"SETTINGS_FORMAT"};return value
    }
    fun store(file:File)=RecoverableFileStore(file,LIMIT,{parse(it)},{a,b->PlatformAtomicFiles.replace(a,b)})
    fun read(file:File):JSONObject=store(file).readWithLegacyBackup()?.let{parse(it)}?:JSONObject()
    fun update(file:File,changes:JSONObject)=RecoverableFileStore.atomic {
        val document=store(file);val before=document.readWithLegacyBackup()
        val next=before?.let{parse(it)}?:JSONObject()
        for(key in changes.keys())next.put(key,changes.get(key))
        document.commit(before,next.toString().toByteArray(Charsets.UTF_8))
    }
}
