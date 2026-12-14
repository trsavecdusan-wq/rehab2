package com.rehab2.patient;

import java.io.*;
import java.util.Properties;
import java.util.UUID;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import com.rehab2.data.RecoverableFileStore;
import com.rehab2.data.PlatformAtomicFiles;

/** Private image overlay. Never reads or rewrites AAC/profile JSON or communication profiles.
 * All access in this single-process app is serialized, including separate store instances.
 */
public final class PatientImageStore {
    private static final Object LOCK = new Object();
    private static final long MAX_BYTES = 25L * 1024 * 1024;
    private final File root;
    private static boolean gridTransaction = false;
    public interface Validator { boolean valid(File file); }
    public interface Source { InputStream open() throws IOException; }
    /** Image-only overlays share the identity lock with selection. Lock order stays
     * patient identity -> guarded document, never guarded document -> identity. */
    public <T> T forCurrentPatient(String patientId, RecoverableFileStore.Operation<T> operation) throws Exception {
        synchronized (LOCK) {
            if (!patientId.equals(currentPatientId())) throw new IOException("Patient changed");
            return operation.run();
        }
    }
    public enum SeedResult { IMPORTED, RECOVERED, SKIPPED_EXISTING }

    public PatientImageStore(File root) { this.root = root; }

    public String currentPatientId() throws IOException {
        synchronized (LOCK) {
            Properties state = read(new File(root, "active.properties"));
            String id = state.getProperty("patientId");
            if (id != null) { patientDir(id); return id; }
            if (new File(root, "active.properties").exists()) throw new IOException("Missing patient identity");
            File[] existing=root.listFiles();
            if(existing!=null)for(File file:existing)if(file.isDirectory()) {
                try {if(UUID.fromString(file.getName()).toString().equals(file.getName()))throw new IOException("Patient identity recovery required");}
                catch(IllegalArgumentException notPatient) { /* Non-patient resource directory. */ }
            }
            id = createPatient();
            selectPatient(id);
            return id;
        }
    }

    public String createPatient() throws IOException {
        synchronized (LOCK) {
            ensureDir(root);
            String id = UUID.randomUUID().toString();
            File dir = new File(root, id);
            if (!dir.mkdir()) throw new IOException("Cannot create patient directory");
            return id;
        }
    }

    public void selectPatient(String id) throws IOException {
        synchronized (LOCK) {
            patientDir(id);
            Properties state = read(new File(root, "active.properties"));
            if (state.getProperty("legacyPatientId") == null) state.setProperty("legacyPatientId", id);
            state.setProperty("patientId", id);
            write(new File(root, "active.properties"), state);
        }
    }

    /** Old shared image references belong only to the original single-patient installation. */
    public boolean ownsLegacyImages(String patientId) throws IOException {
        synchronized (LOCK) {
            patientDir(patientId);
            return patientId.equals(read(new File(root, "active.properties")).getProperty("legacyPatientId"));
        }
    }

    /** Copies original bytes to a new filename; replacing a binding never deletes an original. */
    public File importImage(String patientId, String itemId, String extension,
                            InputStream input, Validator validator) throws IOException {
        synchronized (LOCK) {
            checkItem(itemId);
            if (!extension.matches("jpg|jpeg|png|webp")) throw new IOException("Unsupported image format");
            File dir = patientDir(patientId);
            Properties bindings = read(new File(dir, "images.properties"));
            File originals = new File(dir, "originals");
            ensureDir(originals);
            File target = new File(originals, UUID.randomUUID() + "." + extension);
            if (!target.createNewFile()) throw new IOException("Original already exists");
            try {
                copy(input, target);
                if (!validator.valid(target)) throw new IOException("Invalid image");
            } catch (IOException | RuntimeException error) {
                target.delete(); // Only the incomplete/unaccepted new import, never an older original.
                throw error;
            }
            bindings.setProperty(itemId, target.getName());
            write(new File(dir, "images.properties"), bindings);
            return target;
        }
    }

    public boolean hasBinding(String patientId, String itemId) throws IOException {
        synchronized (LOCK) {
            checkItem(itemId);
            return read(new File(patientDir(patientId), "images.properties")).containsKey(itemId);
        }
    }

    /** One recoverable index commit for the whole reviewed batch. Originals are immutable.
     * Interrupted staging leaves the previous bindings intact. Interrupted index replacement
     * is recovered by read(); the durable backup also remains available for inspection.
     */
    public File importBatch(String patientId, java.util.Map<String, File> sources,
                            java.util.Map<String, String> checksums, boolean replace,
                            Validator validator) throws IOException {
        synchronized (LOCK) {
            if (!patientId.equals(currentPatientId())) throw new IOException("Patient changed");
            if (sources.isEmpty() || sources.size() > 100) throw new IOException("Invalid batch size");
            File dir = patientDir(patientId);
            File index = new File(dir, "images.properties");
            Properties bindings = read(index);
            File originals = new File(dir, "originals");
            ensureDir(originals);
            java.util.List<File> staged = new java.util.ArrayList<>();
            boolean commitStarted = false;
            try {
            for (java.util.Map.Entry<String, File> entry : sources.entrySet()) {
                String id = entry.getKey(); checkItem(id);
                if (!replace && bindings.containsKey(id)) throw new IOException("Replacement not confirmed");
                String hash = checksums.get(id);
                if (hash == null || !hash.matches("[0-9a-f]{64}")) throw new IOException("Missing checksum");
                File target = new File(originals, UUID.randomUUID() + ".png");
                staged.add(target);
                try (InputStream input = new FileInputStream(entry.getValue())) { copy(input, target); }
                if (!digest(target).equals(hash) || !validator.valid(target)) {
                    target.delete(); throw new IOException("Image validation failed");
                }
                bindings.setProperty(id, target.getName());
            }
            File backup = backupLegacy(patientId, index);
            // Includes an empty index for a new profile, so its pre-import state is explicit.
            write(new File(backup, "before.properties"), read(index));
            commitStarted = true;
            write(index, bindings);
            return backup;
            } finally {
                // Never delete an original once index publication could have referenced it.
                if (!commitStarted) for (File file : staged) file.delete();
            }
        }
    }

    /** Grid and image publication share a durable undo journal. Recovery always restores both. */
    private static void recoverGrid(File dir) throws IOException {
        File journal = new File(dir,"grid-pending.properties");
        Properties undo = read(journal);
        if (undo.isEmpty()) return;
        Properties images = new Properties();
        for(String key:undo.stringPropertyNames()) if(key.startsWith("image.")) images.setProperty(key.substring(6),undo.getProperty(key));
        write(new File(dir,"images.properties"),images);
        Properties grid = new Properties(); grid.setProperty("enabled",undo.getProperty("enabled","false"));
        write(new File(dir,"grid-v4.properties"),grid);
        write(journal,new Properties());
    }
    public boolean gridV4(String patientId) throws IOException {
        synchronized(LOCK) { return "true".equals(read(new File(patientDir(patientId),"grid-v4.properties")).getProperty("enabled")); }
    }
    public File importGridV4(String patientId, java.util.Map<String,File> sources,
            java.util.Map<String,String> hashes, Validator validator) throws IOException {
        synchronized(LOCK) {
            if(!patientId.equals(currentPatientId())) throw new IOException("Patient changed");
            File dir=patientDir(patientId), journal=new File(dir,"grid-pending.properties");
            Properties undo=new Properties();undo.setProperty("enabled",Boolean.toString(gridV4(patientId)));
            Properties old=read(new File(dir,"images.properties"));
            for(String key:old.stringPropertyNames())undo.setProperty("image."+key,old.getProperty(key));
            write(journal,undo);
            gridTransaction=true;
            try {
                File backup=importBatch(patientId,sources,hashes,true,validator);
                Properties prior=new Properties();prior.setProperty("enabled",undo.getProperty("enabled"));
                write(new File(backup,"grid-before.properties"),prior);
                Properties grid=new Properties();grid.setProperty("enabled","true");
                write(new File(dir,"grid-v4.properties"),grid);
                write(journal,new Properties());
                return backup;
            } finally { gridTransaction=false;recoverGrid(dir); }
        }
    }
    public java.util.List<String> gridBackups(String patientId) throws IOException {
        synchronized(LOCK) {
            java.util.List<String> result=new java.util.ArrayList<>();
            for(String id:imageBackups(patientId))if(new File(patientDir(patientId),"backups/"+id+"/grid-before.properties").isFile())result.add(id);
            return result;
        }
    }
    public void restoreGrid(String patientId,String backupId) throws IOException {
        synchronized(LOCK) {
            if(!patientId.equals(currentPatientId()))throw new IOException("Patient changed");
            imageBackup(patientId,backupId);
            File dir=patientDir(patientId), previous=new File(dir,"backups/"+backupId+"/grid-before.properties");
            if(!previous.isFile())throw new IOException("Grid backup unavailable");
            Properties grid=read(previous);if(!grid.containsKey("enabled"))throw new IOException("Invalid grid backup");
            File backup=backupLegacy(patientId,new File(dir,"images.properties"));
            write(new File(backup,"before.properties"),read(new File(dir,"images.properties")));
            Properties current=new Properties();current.setProperty("enabled",Boolean.toString(gridV4(patientId)));
            write(new File(backup,"grid-before.properties"),current);
            write(new File(dir,"grid-v4.properties"),grid);
        }
    }

    public String confirmedSeedPatient(String packId) throws IOException {
        synchronized (LOCK) {
            checkPack(packId);
            return read(new File(root, "seed-consent.properties")).getProperty(packId);
        }
    }

    public java.util.Map<String, File> imageBindings(String patientId) throws IOException {
        synchronized (LOCK) { return bindingFiles(patientId, read(new File(patientDir(patientId), "images.properties"))); }
    }
    private java.util.Map<String, File> bindingFiles(String patientId, Properties values) throws IOException {
        java.util.Map<String, File> result = new java.util.TreeMap<>();
        File originals = new File(patientDir(patientId), "originals");
        for (String id : values.stringPropertyNames()) {
            checkItem(id); String name = values.getProperty(id);
            if (!name.matches("[0-9a-f-]{36}\\.(jpg|jpeg|png|webp)")) throw new IOException("Invalid original reference");
            File file = new File(originals, name);
            if (!file.getCanonicalFile().getParentFile().equals(originals.getCanonicalFile()) || !file.isFile())
                throw new IOException("Backup original missing");
            result.put(id, file);
        }
        return result;
    }
    private File imageBackup(String patientId, String backupId) throws IOException {
        if (backupId == null || !backupId.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) throw new IOException("Invalid backup ID");
        File dir = new File(patientDir(patientId), "backups/" + backupId);
        File file = new File(dir, "before.properties");
        if (!file.isFile()) throw new IOException("Backup unavailable");
        return file;
    }
    public java.util.List<String> imageBackups(String patientId) throws IOException {
        synchronized (LOCK) {
            File[] dirs = new File(patientDir(patientId), "backups").listFiles();
            java.util.List<File> matches = new java.util.ArrayList<>();
            if (dirs != null) for (File dir : dirs) if (new File(dir, "before.properties").isFile()) matches.add(dir);
            java.util.Collections.sort(matches, (a,b) -> Long.compare(new File(b,"before.properties").lastModified(),new File(a,"before.properties").lastModified()));
            java.util.List<String> result = new java.util.ArrayList<>(); for (File file : matches) result.add(file.getName()); return result;
        }
    }
    public long imageBackupTime(String patientId, String backupId) throws IOException {
        synchronized (LOCK) { return imageBackup(patientId,backupId).lastModified(); }
    }
    public java.util.Map<String, File> imageBackupBindings(String patientId, String backupId) throws IOException {
        synchronized (LOCK) { return bindingFiles(patientId, read(imageBackup(patientId,backupId))); }
    }
    /** Restore only image mappings. Snapshot the current mappings first so restoration is reversible. */
    public void restoreImages(String patientId, String backupId, Validator validator) throws IOException {
        synchronized (LOCK) {
            if (!patientId.equals(currentPatientId())) throw new IOException("Patient changed");
            Properties previous = read(imageBackup(patientId,backupId));
            for (File original : bindingFiles(patientId,previous).values())
                if (!validator.valid(original)) throw new IOException("Backup image invalid");
            File index = new File(patientDir(patientId), "images.properties");
            File backup = backupLegacy(patientId,index);
            write(new File(backup,"before.properties"),read(index));
            write(index,previous);
        }
    }

    /** Only call after an explicit local caregiver confirmation, never infer from a profile name. */
    public void confirmSeedPatient(String packId, String patientId) throws IOException {
        synchronized (LOCK) {
            checkPack(packId);
            if (!currentPatientId().equals(patientId)) throw new IOException("Patient changed");
            Properties consent = read(new File(root, "seed-consent.properties"));
            String old = consent.getProperty(packId);
            if (old != null && !old.equals(patientId)) throw new IOException("Package belongs to another patient");
            consent.setProperty(packId, patientId);
            write(new File(root, "seed-consent.properties"), consent);
        }
    }

    public boolean seedComplete(String packId, String patientId) throws IOException {
        synchronized (LOCK) {
            requireSeedIdentity(packId, patientId);
            return read(new File(patientDir(patientId), "seed-results.properties")).containsKey(packId);
        }
    }

    /** Caller invokes this only after every package entry has imported or preserved a valid image. */
    public void completeSeed(String packId, String patientId, String result) throws IOException {
        synchronized (LOCK) {
            requireSeedIdentity(packId, patientId);
            File file = new File(patientDir(patientId), "seed-results.properties");
            Properties results = read(file);
            results.setProperty(packId, result);
            write(file, results);
        }
    }

    /** Resumable seed import: immutable deterministic original, staged copy, then atomic binding.
     * A crash after rename but before index commit reuses the same verified original on retry.
     */
    public SeedResult importSeed(String packId, String patientId, String itemId, String sha256,
                                  Source source, Validator validator, File... legacyFiles) throws IOException {
        synchronized (LOCK) {
            requireSeedIdentity(packId, patientId);
            checkItem(itemId);
            if (!sha256.matches("[0-9a-f]{64}")) throw new IOException("Invalid checksum");
            File existing = resolve(patientId, itemId);
            if (existing != null && validator.valid(existing)) return SeedResult.SKIPPED_EXISTING;
            File dir = patientDir(patientId);
            File originals = new File(dir, "originals");
            ensureDir(originals);
            String name = UUID.nameUUIDFromBytes((packId + ":" + itemId + ":" + sha256).getBytes("UTF-8")) + ".png";
            File original = new File(originals, name);
            File pending = new File(originals, name + ".pending");
            boolean recovered = original.isFile();
            if (recovered) {
                if (!digest(original).equals(sha256) || !validator.valid(original))
                    throw new IOException("Existing seed original is invalid; preserved for inspection");
            } else {
                try {
                    try (InputStream input = source.open()) { copy(input, pending); }
                    if (!digest(pending).equals(sha256) || !validator.valid(pending))
                        throw new IOException("Package image validation failed");
                    if (original.exists() || !pending.renameTo(original)) throw new IOException("Cannot publish original");
                } finally { pending.delete(); }
            }
            File[] backups = java.util.Arrays.copyOf(legacyFiles, legacyFiles.length + 1);
            backups[legacyFiles.length] = new File(dir, "images.properties");
            backupLegacy(patientId, backups); // No binding changes unless the backup succeeded.
            Properties bindings = read(new File(dir, "images.properties"));
            bindings.setProperty(itemId, name);
            write(new File(dir, "images.properties"), bindings);
            return recovered ? SeedResult.RECOVERED : SeedResult.IMPORTED;
        }
    }

    private void requireSeedIdentity(String packId, String patientId) throws IOException {
        checkPack(packId);
        if (!patientId.equals(currentPatientId()) || !patientId.equals(confirmedSeedPatient(packId)))
            throw new IOException("Patient identity not confirmed for this package");
    }

    private static void checkPack(String packId) throws IOException {
        if (packId == null || !packId.matches("[0-9a-f]{64}")) throw new IOException("Invalid package ID");
    }

    private static String digest(File file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = new FileInputStream(file)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            StringBuilder result = new StringBuilder();
            for (byte value : digest.digest()) result.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
            return result.toString();
        } catch (NoSuchAlgorithmException impossible) { throw new IOException(impossible); }
    }

    public File resolve(String patientId, String itemId) throws IOException {
        synchronized (LOCK) {
            checkItem(itemId);
            File dir = patientDir(patientId);
            String name = read(new File(dir, "images.properties")).getProperty(itemId);
            if (name == null) return null;
            if (!name.matches("[0-9a-f-]{36}\\.(jpg|jpeg|png|webp)")) throw new IOException("Invalid image reference");
            File originals = new File(dir, "originals");
            File file = new File(originals, name);
            if (!file.getCanonicalFile().getParentFile().equals(originals.getCanonicalFile()))
                throw new IOException("Image outside patient directory");
            return file.isFile() && file.length() > 0 ? file : null;
        }
    }

    public void clearBinding(String patientId, String itemId) throws IOException {
        synchronized (LOCK) {
            checkItem(itemId);
            File index = new File(patientDir(patientId), "images.properties");
            Properties bindings = read(index);
            bindings.remove(itemId);
            write(index, bindings);
        }
    }

    /** A completed snapshot gates a migration; failures never mark it as safe to write. */
    public File backupMigrationOnce(String patientId, String migrationId, File... sources) throws IOException {
        synchronized (LOCK) {
            if (!migrationId.matches("[a-z0-9-]+")) throw new IOException("Invalid migration ID");
            File index = new File(patientDir(patientId), "migration-backups.properties");
            Properties state = read(index);
            String saved = state.getProperty(migrationId);
            if (saved != null) {
                File existing = new File(patientDir(patientId), "backups/" + saved);
                if (!existing.isDirectory()) throw new IOException("Migration backup missing");
                return existing;
            }
            File backup = backupLegacy(patientId, sources);
            state.setProperty(migrationId, backup.getName());
            write(index, state);
            return backup;
        }
    }

    /** One immutable snapshot per import. Missing legacy files are legitimate on a fresh install. */
    public File backupLegacy(String patientId, File... sources) throws IOException {
        synchronized (LOCK) {
            File backup = new File(patientDir(patientId), "backups/" + UUID.randomUUID());
            ensureDir(backup);
            for (int i = 0; i < sources.length; i++) {
                File source = sources[i];
                if (source == null || !source.exists()) continue;
                if (!source.isFile()) throw new IOException("Legacy source is not a file");
                File target = new File(backup, i + "-" + source.getName());
                if (!target.createNewFile()) throw new IOException("Backup already exists");
                try (InputStream input = new FileInputStream(source)) { copy(input, target); }
            }
            return backup;
        }
    }

    private File patientDir(String id) throws IOException {
        if (id == null || !id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
            throw new IOException("Invalid patient ID");
        File dir = new File(root, id);
        if (!dir.isDirectory() || !dir.getCanonicalFile().getParentFile().equals(root.getCanonicalFile()))
            throw new IOException("Unknown patient");
        if (!gridTransaction) recoverGrid(dir);
        return dir;
    }

    private static void checkItem(String id) throws IOException {
        if (id == null || id.trim().isEmpty() || id.equals("_version") || id.length() > 256) throw new IOException("Invalid AAC ID");
    }

    private static void ensureDir(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create private directory");
    }

    private static void copy(InputStream input, File target) throws IOException {
        try (FileOutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            long total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_BYTES) throw new IOException("Import exceeds 25 MiB");
                output.write(buffer, 0, count);
            }
            if (total == 0) throw new IOException("Empty import");
            output.getFD().sync();
        }
    }

    private static Properties read(File file) throws IOException {
        try {byte[] bytes=index(file).readWithLegacyBackup();return bytes==null?new Properties():parse(bytes);}
        catch(IOException error){throw error;}
        catch(Exception error){throw new IOException("Cannot read patient index",error);}
    }

    private static RecoverableFileStore index(File file) {
        return new RecoverableFileStore(file,16*1024*1024,PatientImageStore::parse,PlatformAtomicFiles::replace);
    }
    private static Properties parse(byte[] bytes)throws IOException {
        Properties properties = new Properties() {
            @Override public Object put(Object key,Object value) {
                if(containsKey(key))throw new IllegalArgumentException("Duplicate patient index key");
                return super.put(key,value);
            }
        };
        try(InputStream input=new ByteArrayInputStream(bytes)){properties.load(input);}
        catch(IllegalArgumentException error){throw new IOException("Invalid patient index",error);}
        if (!"1".equals(properties.getProperty("_version"))) throw new IOException("Unsupported index version");
        properties.remove("_version");
        Properties result=new Properties();result.putAll(properties);return result;
    }

    /** Recoverable atomic replacement: old index remains available until the new one is durable. */
    private static void write(File file, Properties properties) throws IOException {
        Properties serialized = new Properties();
        serialized.putAll(properties);
        serialized.setProperty("_version", "1");
        try {
            RecoverableFileStore store=index(file);byte[] before=store.readWithLegacyBackup();
            ByteArrayOutputStream output=new ByteArrayOutputStream();serialized.store(output,"NovaRehab private patient images");
            store.commit(before,output.toByteArray());
        } catch(IOException error){throw error;}
        catch(Exception error){throw new IOException("Cannot commit patient index",error);}
    }
}
