package com.rehab2.content;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Immutable local library. Import does not bind images, edit a catalogue, or activate a patient overlay. */
public final class SocaCollectionStore {
    private SocaCollectionStore() {}
    public interface Validator {void validate(File collection) throws Exception;}

    public static String collectionId(Map<String,String> manifest) throws Exception {
        ContentPackageStage.validateManifest(manifest,true);
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        for(var e:new TreeMap<>(manifest).entrySet())
            digest.update((e.getKey()+"\t"+e.getValue()+"\n").getBytes(StandardCharsets.UTF_8));
        return hex(digest.digest());
    }

    /** Caller passes app-owned persistent ContentPacks/URI_SOCA, never cache or patient photo storage. */
    public static synchronized File importCollection(InputStream archive,File root,Map<String,String> expected) throws Exception {
        return importCollection(archive,root,expected,collection -> {});
    }
    public static synchronized File importCollection(InputStream archive,File root,Map<String,String> expected,Validator validator) throws Exception {
        Map<String,String> manifest=new LinkedHashMap<>(expected);
        String id=collectionId(manifest);
        Path base=root.toPath().toAbsolutePath().normalize();
        rejectLinks(base);
        Files.createDirectories(base);
        Path destination=base.resolve(id);
        if(Files.exists(destination,LinkOption.NOFOLLOW_LINKS)) {
            verifyStored(destination.toFile(),manifest);
            validator.validate(destination.toFile());
            return destination.toFile();
        }
        Path pending=base.resolve("pending-"+UUID.randomUUID());
        try {
            ContentPackageStage.verifySoca(archive,pending.toFile(),manifest);
            verifyStored(pending.toFile(),manifest);
            validator.validate(pending.toFile());
            // Same-filesystem directory move; deliberately no REPLACE_EXISTING.
            Files.move(pending,destination);
            return destination.toFile();
        } finally {
            // Only our random staging directory, never an existing version or patient files.
            if(Files.exists(pending,LinkOption.NOFOLLOW_LINKS)) {
                try(var paths=Files.walk(pending)) {
                    for(Path path:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(path);
                }
            }
        }
    }

    /** Reopen any approved version after restart or rollback without extracting
     * it again. The caller supplies its independently pinned manifest and schema.
     * This never selects a version for a different profile or writes a pointer. */
    public static synchronized File reopen(File root,String approvedId,int schema,Map<String,String> expected,
                                           Validator validator)throws Exception {
        Map<String,String> manifest=new LinkedHashMap<>(expected);
        String id=collectionId(manifest);
        if(!id.equals(approvedId) || schema!=(ContentPackageStage.styled(manifest)?2:1))
            throw new IOException("Unapproved collection or schema");
        File collection=root.toPath().toAbsolutePath().normalize().resolve(id).toFile();
        verifyStored(collection,manifest);
        validator.validate(collection);
        verifyStored(collection,manifest);
        return collection;
    }

    public static void verifyStored(File directory,Map<String,String> manifest) throws Exception {
        ContentPackageStage.validateManifest(manifest,true);
        Path base=directory.toPath().toAbsolutePath().normalize(); rejectLinks(base);
        if(!Files.isDirectory(base,LinkOption.NOFOLLOW_LINKS))throw new IOException("Collection unavailable");
        HashSet<String> found=new HashSet<>(); long total=0;
        try(var paths=Files.walk(base,3)) {
            Iterator<Path> iterator=paths.iterator(); int visited=0;
            while(iterator.hasNext()) {
                Path path=iterator.next();
                if(++visited>(ContentPackageStage.styled(manifest)?1245:831))throw new IOException("Collection entry limit");
                if(Files.isSymbolicLink(path))throw new IOException("Collection link");
                if(path.equals(base))continue;
                String name=base.relativize(path).toString().replace(File.separatorChar,'/');
                if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)) {
                    if(!ContentPackageStage.collectionDirectory(name,ContentPackageStage.styled(manifest)))throw new IOException("Unexpected collection directory");
                    continue;
                }
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||!manifest.containsKey(name)||!found.add(name))throw new IOException("Unexpected collection file");
                long size=Files.size(path); total+=size;
                if(size<=0||size>ContentPackageStage.FILE_LIMIT||total>ContentPackageStage.collectionLimit(manifest))throw new IOException("Collection size limit");
                MessageDigest digest=MessageDigest.getInstance("SHA-256");long read=0;
                try(InputStream input=Files.newInputStream(path)) {
                    byte[] buffer=new byte[8192];int n;
                    while((n=input.read(buffer))!=-1) {
                        read+=n;if(read>size)throw new IOException("Collection changed during verification");
                        digest.update(buffer,0,n);
                    }
                }
                if(read!=size||!hex(digest.digest()).equals(manifest.get(name)))throw new IOException("Collection hash mismatch");
            }
        }
        if(!found.equals(manifest.keySet()))throw new IOException("Incomplete collection");
    }

    private static void rejectLinks(Path path) throws IOException {
        for(Path p=path;p!=null;p=p.getParent())
            if(Files.isSymbolicLink(p))throw new IOException("Collection path link");
    }
    private static String hex(byte[] value) {
        StringBuilder text=new StringBuilder();for(byte b:value)text.append(String.format(Locale.ROOT,"%02x",b));return text.toString();
    }
}
