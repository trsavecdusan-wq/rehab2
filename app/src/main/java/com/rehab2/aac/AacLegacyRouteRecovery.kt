package com.rehab2.aac

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Reviewed per-patient presentation overlay. The original catalogue is never replaced.
 * A changed catalogue invalidates the approval; an editor's later choices always win.
 * Activation is explicit from the protected editor, never from startup or an AI proposal.
 */
object AacLegacyRouteRecovery {
    private const val LIMIT = 25L * 1024 * 1024
    private val lock = Any()
    class Review internal constructor(
        val patient: String, val plan: LegacyRoutePlan.Result,
        internal val files: List<File>, internal val hashes: List<String>,
        internal val patch: LegacyRoutePatch.Prepared,
        internal val grid: Boolean,
        val catalogue: List<AacItem>
    )
    private fun directory(c: Context, patient: String): File {
        require(patient.matches(Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")))
        return File(c.noBackupFilesDir, "aac-patients/$patient").also { check(it.isDirectory) }
    }
    private fun state(c: Context, patient: String) = AtomicFile(File(directory(c, patient), "legacy-routes-v1.json"))
    private fun hash(file: File): String {
        if (!file.exists()) return "missing"
        check(file.isFile && file.length() in 1..LIMIT) { "SNAPSHOT_SOURCE_INVALID" }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192); var total = 0L
            while (true) { val n = input.read(buffer); if (n < 0) break
                total += n; check(total <= LIMIT); digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    private fun fingerprint(files: List<File>, hashes: List<String>) = LegacyRoutePatch.sha(
        files.indices.joinToString("\n") { files[it].canonicalPath + "\u0000" + hashes[it] }.toByteArray(Charsets.UTF_8))
    private fun historical(c: Context): Set<String> = JSONObject(c.assets.open("NovaRehab/data/legacy-route-review.json")
        .bufferedReader().use { it.readText() }).getJSONArray("ids").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
    private fun plan(catalog: List<AacItem>, hidden: Set<String>, historical: Set<String>): LegacyRoutePlan.Result {
        val nodes = catalog.map { item ->
            val children = AacCatalogGraph.storedChildren(item, catalog).map { it.id } +
                if (item.id == "help") listOf("wc_diaper_change", "pain", "please") else emptyList()
            LegacyRoutePlan.Node(item.id, children.distinct(),
                item.userEdited || item.locked || item.translationManualOverride || item.protectedPlacement, item.activeForPatient)
        }
        val roots = AacHomeLayout.homeItems(catalog).filter { it.activeForPatient && it.id !in hidden }.map { it.id }
        return LegacyRoutePlan.preview(nodes, roots, hidden, historical)
    }

    /** Worker-thread only: bounded source hashes, no personal text in logs. */
    fun prepare(c: Context): Review = synchronized(lock) {
        val store = AacPatientImages.store(c); val patient = store.currentPatientId()
        val catalogFile = requireNotNull(AacStoragePaths.getAacItemsFile(c))
        check(catalogFile.isFile && catalogFile.length() in 1..(16L * 1024 * 1024))
        val bytes = catalogFile.readBytes()
        val raw = JSONObject(bytes.toString(Charsets.UTF_8)).getJSONArray("items")
        val storedIds = (0 until raw.length()).map { raw.getJSONObject(it).getString("id") }.toSet()
        val historical = historical(c)
        check(storedIds.containsAll(historical)) { "HISTORICAL_SET_INCOMPLETE" }
        val catalog = AacHomeLayout.baseCatalog(c, AacCatalogMerge.withDefaults(AacStarterContentV1.items(), AacEditorStorage.loadItems(c)))
        val hidden = AacEditorStorage.hiddenItemIds(c)
        val plan = plan(catalog, hidden, historical)
        val privateRoot = File(c.noBackupFilesDir, "aac-patients")
        val prefs = File(c.applicationInfo.dataDir, "shared_prefs")
        val files = (listOf(catalogFile) + listOfNotNull(AacStoragePaths.getPatientProfileFile(c),
            AacStoragePaths.getProfilesDataDir(c)?.let { File(it, "dom.json") }) +
            listOf(File(privateRoot, "active.properties"), File(directory(c, patient), "images.properties"),
                File(directory(c, patient), "grid-v4.properties"), File(prefs, "aac_home_layout.xml"),
                File(prefs, "aac_patient_pages.xml")) + store.imageBindings(patient).values).distinctBy { it.canonicalPath }
        check(files.size <= 1024 && files.sumOf { it.length() } <= 256L * 1024 * 1024) { "SNAPSHOT_LIMIT" }
        val hashes = files.map(::hash)
        check(hashes.first() == LegacyRoutePatch.sha(bytes) && patient == store.currentPatientId()) { "SNAPSHOT_CHANGED" }
        val patch = LegacyRoutePatch.prepare(patient, fingerprint(files, hashes), bytes, hashes.first(), plan)
        Review(patient, plan, files, hashes, patch, AacGridV4.enabled(c), catalog)
    }

    /** Reuses the existing private backup store, verifies every copy, then publishes one small approval. */
    fun activate(c: Context, review: Review) = synchronized(lock) {
        val store = AacPatientImages.store(c)
        check(review.patient == store.currentPatientId() && review.grid == AacGridV4.enabled(c)) { "PROFILE_CHANGED" }
        check(review.plan.additions.isNotEmpty()) { "NO_CHANGES" }
        check(review.files.map(::hash) == review.hashes) { "SNAPSHOT_CHANGED" }
        val backup = store.backupLegacy(review.patient, *review.files.toTypedArray())
        review.files.forEachIndexed { index, file ->
            check(hash(File(backup, "$index-${file.name}")) == review.hashes[index]) { "BACKUP_MISMATCH" }
        }
        check(review.files.map(::hash) == review.hashes && store.currentPatientId() == review.patient &&
            review.grid == AacGridV4.enabled(c)) { "SNAPSHOT_CHANGED" }
        // Exercise the same guarded preparation; do not write its replacement over the patient's catalogue.
        review.patch.replacement(review.patient, fingerprint(review.files, review.hashes),
            review.files.first().readBytes(), File(backup, "0-${review.files.first().name}").readBytes())
        val edges = JSONArray(); review.plan.additions.forEach { edges.put(JSONObject().put("parent", it.parent).put("child", it.child)) }
        val approved = JSONObject().put("version", 1).put("patient", review.patient)
            .put("catalogHash", review.hashes.first()).put("snapshotHash", review.patch.snapshotHash)
            .put("backup", backup.name).put("grid", review.grid).put("edges", edges)
        val target = state(c, review.patient); val stream = target.startWrite()
        try { stream.write(approved.toString().toByteArray(Charsets.UTF_8)); target.finishWrite(stream) }
        catch (failure: Exception) { target.failWrite(stream); throw failure }
    }
    fun disable(c: Context) = synchronized(lock) {
        state(c, AacPatientImages.store(c).currentPatientId()).delete()
        // Catalogue, translations, pictures, audio and immutable backups remain untouched.
    }
    fun hasApproval(c: Context): Boolean = runCatching {
        state(c, AacPatientImages.store(c).currentPatientId()).baseFile.exists()
    }.getOrDefault(false)

    fun apply(c: Context, catalog: List<AacItem>): List<AacItem> = synchronized(lock) {
        runCatching {
            val patient = AacPatientImages.store(c).currentPatientId()
            val file = state(c, patient)
            if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return catalog
            check(file.baseFile.length() <= 16384 && File(file.baseFile.path + ".bak").length() <= 16384)
            val bytes = file.openRead().use { it.readBytes() }; check(bytes.size <= 16384)
            val approved = JSONObject(bytes.toString(Charsets.UTF_8))
            check(approved.getInt("version") == 1 && approved.getString("patient") == patient)
            check(approved.getBoolean("grid") == AacGridV4.enabled(c))
            val source = requireNotNull(AacStoragePaths.getAacItemsFile(c))
            val expected = approved.getString("catalogHash"); check(expected.matches(Regex("[0-9a-f]{64}")) && hash(source) == expected)
            val backupId = approved.getString("backup"); check(backupId.matches(Regex("[0-9a-f-]{36}")))
            check(hash(File(directory(c, patient), "backups/$backupId/0-${source.name}")) == expected)
            val edges = approved.getJSONArray("edges"); check(edges.length() in 1..19)
            val allowed = LegacyRoutePlan.proposals().map { it.parent to it.child }.toSet()
            val additions = (0 until edges.length()).map { i -> edges.getJSONObject(i).let { it.getString("parent") to it.getString("child") } }
            check(additions.distinct().size == additions.size && allowed.containsAll(additions))
            // Validate against the caller's actual effective graph, including runtime defaults.
            // A later APK may already expose a route; it must never gain an unreviewed edge or cycle.
            val current = plan(catalog, AacEditorStorage.hiddenItemIds(c), historical(c))
            check(current.conflicts.isEmpty() && current.unresolved.isEmpty())
            val required = current.additions.map { it.parent to it.child }
            check(additions.containsAll(required))
            val byId = catalog.associateBy { it.id }
            additions.flatMap { listOf(it.first, it.second) }.forEach { id ->
                val item = requireNotNull(byId[id]); check(item.activeForPatient && !item.userEdited && !item.locked && !item.translationManualOverride && !item.protectedPlacement)
            }
            catalog.map { item ->
                val children = required.filter { it.first == item.id }.map { it.second }
                if (children.isEmpty()) item else item.copy(children = (item.children + children).distinct(), opensSubicons = true)
            }
        }.getOrDefault(catalog)
    }
}
