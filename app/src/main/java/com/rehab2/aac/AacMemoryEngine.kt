package com.rehab2.aac

import android.content.Context
import org.json.JSONObject
import java.io.File

object AacMemoryEngine {
    private const val MEMORY_FILE = "NovaRehab/data/aac_memory.json"

    data class Transition(
        val rootId: String,
        val nextItemId: String,
        val count: Int,
        val lastUsedAt: Long
    )

    fun recordTransition(
        context: Context,
        rootId: String,
        nextItemId: String
    ): Boolean {
        val owner = com.rehab2.aac.ai.AacObservation.enabledPatient(context) ?: return false
        val safeRootId = rootId.trim()
        val safeNextItemId = nextItemId.trim()
        if (safeRootId.isBlank() || safeNextItemId.isBlank()) {
            return false
        }

        return try {
            val store = AacPatientImages.store(context)
            store.forCurrentPatient(owner) {
                val file = memoryFile(context, store, owner) ?: return@forCurrentPatient false
                com.rehab2.data.RecoverableFileStore.atomic {
                    val document=AacDocumentStore.rawStore(file,false)
                    val before=document.readWithLegacyBackup()
                    val memory=before?.let{JSONObject(String(it,Charsets.UTF_8))}?:JSONObject()
                    for(rootKey in memory.keys()) {
                        val values=memory.getJSONObject(rootKey)
                        for(nextKey in values.keys()) {
                            val value=values.getJSONObject(nextKey)
                            check(value.get("count") is Int&&value.getInt("count")>=0)
                            val at=value.get("lastUsedAt");check((at is Int||at is Long)&&value.getLong("lastUsedAt")>=0)
                        }
                    }
                    val root = memory.optJSONObject(safeRootId) ?: JSONObject().also { newRoot ->
                        memory.put(safeRootId, newRoot)
                    }
                    val transition = root.optJSONObject(safeNextItemId) ?: JSONObject()
                    val count = (transition.optLong("count", 0)+1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    transition
                        .put("count", count)
                        .put("lastUsedAt", System.currentTimeMillis().coerceAtLeast(transition.optLong("lastUsedAt",0)))
                    root.put(safeNextItemId, transition)
                    document.commit(before,memory.toString().toByteArray(Charsets.UTF_8))
                    true
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    fun topTransitions(
        context: Context,
        rootId: String,
        limit: Int
    ): List<Transition> {
        val safeRootId = rootId.trim()
        if (safeRootId.isBlank() || limit <= 0) {
            return emptyList()
        }

        val file = memoryFile(context) ?: return emptyList()
        if (!file.exists() || !file.isFile) {
            return emptyList()
        }

        return try {
            val root = readMemory(file).optJSONObject(safeRootId) ?: return emptyList()
            root.keys().asSequence()
                .mapNotNull { nextItemId ->
                    val transition = root.optJSONObject(nextItemId) ?: return@mapNotNull null
                    Transition(
                        rootId = safeRootId,
                        nextItemId = nextItemId,
                        count = transition.optInt("count", 0).coerceAtLeast(0),
                        lastUsedAt = transition.optLong("lastUsedAt", 0L).coerceAtLeast(0L)
                    )
                }
                .filter { transition -> transition.count > 0 }
                .sortedWith(
                    compareByDescending<Transition> { transition -> transition.count }
                        .thenByDescending { transition -> transition.lastUsedAt }
                        .thenBy { transition -> transition.nextItemId }
                )
                .take(limit)
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun memoryFile(context: Context): File? {
        val store = AacPatientImages.store(context)
        val owner = store.currentPatientId()
        return memoryFile(context, store, owner)
    }

    private fun memoryFile(context: Context, store: com.rehab2.patient.PatientImageStore, owner: String): File? {
        if (!store.ownsLegacyImages(owner)) return File(context.noBackupFilesDir, "aac-patients/$owner/aac_memory.json")
        val externalFilesDir = context.getExternalFilesDir(null) ?: return null
        return File(externalFilesDir, MEMORY_FILE)
    }

    private fun readMemory(file: File): JSONObject {
        if (!file.exists() || !file.isFile) {
            return JSONObject()
        }
        val raw = file.readText(Charsets.UTF_8).trim()
        if (raw.isBlank()) {
            return JSONObject()
        }
        return JSONObject(raw)
    }
}
