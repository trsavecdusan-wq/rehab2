package com.rehab2.aac

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Complements the existing image resolver. No catalogue or private binding is rewritten. */
internal object AacSystemImageRecovery {
    private data class Entry(val oldSources: Map<String, Set<String>>, val path: String, val hashes: Map<String, String>)
    @Volatile private var entries: Map<String, Entry>? = null
    @Synchronized private fun entries(c: Context): Map<String, Entry> = entries ?: run {
        val data = JSONObject(c.assets.open("NovaRehab/data/aac_verified_recovery.json").bufferedReader().use { it.readText() })
        check(data.getInt("schemaVersion") == 1)
        val rows = data.getJSONObject("entries")
        rows.keys().asSequence().associateWith { id ->
            val r = rows.getJSONObject(id)
            val hashes = r.getJSONArray("compatibleLegacySha256")
            val oldSources = mutableMapOf(r.getString("legacyPath") to (0 until hashes.length()).map { hashes.getString(it) }.toSet())
            r.optJSONObject("legacySources")?.let { sources ->
                sources.keys().forEach { path ->
                    val allowed = sources.getJSONObject(path).getJSONArray("compatibleSha256")
                    oldSources[path] = (0 until allowed.length()).map { allowed.getString(it) }.toSet()
                }
            }
            val targets = mutableMapOf(r.getString("reviewedPath") to r.getString("reviewedSha256"))
            r.optJSONObject("genderVariants")?.let { variants ->
                for (gender in listOf("female", "male")) {
                    val variant = variants.getJSONObject(gender)
                    targets[variant.getString("imagePath")] = variant.getString("sha256")
                }
            }
            Entry(oldSources, r.getString("reviewedPath"), targets)
        }.also { entries = it }
    }
    private fun root(c: Context) = c.getExternalFilesDir(null)?.let { File(it, "NovaRehab/icons") }
    private val replace = SystemIconUpgrade.AtomicReplace { from, to -> android.system.Os.rename(from.path, to.path) }
    private fun bundled(c: Context, path: String): ByteArray = c.assets.open("NovaRehab/icons/$path").use {
        val bytes = it.readBytes()
        check(bytes.size <= 4 * 1024 * 1024)
        bytes
    }

    fun reviewed(c: Context, item: AacItem): File? = runCatching {
        if (!VerifiedSystemIconRecovery.eligible(item.iconSource.name, item.userEdited, item.locked, item.translationManualOverride)) return null
        // The fixed home pictures already have their own approved overlay.
        if (item.id in AacHomeLayout.ids) return null
        val entry = entries(c)[item.id] ?: return null
        val oldHashes = entry.oldSources[item.imagePath] ?: return null
        // Reuse the existing patient/gender selector; never rewrite the stored item.
        val selected = AacAuditedIcons.variant(item.copy(imagePath = entry.path), AacPatientVoiceSettings.male(c)) ?: entry.path
        val hash = entry.hashes[selected] ?: return null
        VerifiedSystemIconRecovery.reviewed(root(c) ?: return null, item.imagePath, oldHashes,
            selected, hash, bundled(c, selected), replace)
    }.getOrNull()

    fun systemFile(c: Context, path: String): File? = runCatching {
        if (!path.matches(Regex("system/[A-Za-z0-9_-]+\\.(png|jpg|webp)"))) return null
        val file = AacStoragePaths.resolveIconFile(c, path, IconSource.SYSTEM) ?: return null
        if (file.isFile) return file // Preserve even unknown replacements; do not silently repair them.
        val bytes = bundled(c, path) // Only files shipped inside this signed APK are eligible.
        VerifiedSystemIconRecovery.missing(root(c) ?: return null, path, SystemIconUpgrade.sha256(bytes), bytes, replace)
    }.getOrNull()
}
