package com.rehab2.data;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** One private snapshot of a content-provider stream. Validate the entire bounded
 * ZIP before a legacy importer is allowed to publish its first entry. This avoids
 * provider replacement between preview/import and late corrupt entries. Publication
 * itself still needs its separate transaction; this class does not claim that. */
public final class VerifiedZipSource implements Closeable {
    private final File file;
    private boolean closed;
    private VerifiedZipSource(File file){this.file=file;}
    public static VerifiedZipSource prepare(InputStream input,File cache)throws IOException {
        return prepare(input,cache,128L*1024*1024);
    }
    static VerifiedZipSource prepare(InputStream input,File cache,long limit)throws IOException {
        Objects.requireNonNull(input);File staged=null;boolean success=false;
        try {
            try(InputStream source=input) {
            if(limit<1||!cache.isDirectory())throw new IOException("ZIP_STAGE_DIRECTORY");
            staged=File.createTempFile("rehab-zip-", ".zip",cache.getCanonicalFile());
            try(FileOutputStream output=new FileOutputStream(staged)) {
                long total=0;byte[] buffer=new byte[16384];int n;
                while((n=source.read(buffer))!=-1){total+=n;if(total>limit)throw new IOException("ZIP_STAGE_LIMIT");output.write(buffer,0,n);}
                output.getFD().sync();
            }
            }
            Map<String,long[]> local=new HashMap<>();
            try(BoundedZipInputStream zip=new BoundedZipInputStream(new FileInputStream(staged))) {
                ZipEntry entry;while((entry=zip.getNextEntry())!=null){zip.closeEntry();local.put(entry.getName(),new long[]{entry.getSize(),entry.getCrc(),entry.getMethod()});}
            }
            if(local.isEmpty())throw new IOException("ZIP_EMPTY");
            // ZipInputStream does not validate the central directory. Match it against
            // the fully read local records, including CRC and expanded size.
            try(ZipFile zip=new ZipFile(staged)) {
                Set<String> seen=new HashSet<>();Enumeration<? extends ZipEntry> entries=zip.entries();
                while(entries.hasMoreElements()) {
                    ZipEntry entry=entries.nextElement();long[] actual=local.get(entry.getName());
                    if(actual==null||!seen.add(entry.getName())||actual[0]!=entry.getSize()||actual[1]!=entry.getCrc()||actual[2]!=entry.getMethod())
                        throw new IOException("ZIP_DIRECTORY_MISMATCH");
                }
                if(seen.size()!=local.size())throw new IOException("ZIP_DIRECTORY_MISMATCH");
            }
            if(!staged.setReadOnly())throw new IOException("ZIP_STAGE_READONLY");
            success=true;return new VerifiedZipSource(staged);
        } finally {if(!success&&staged!=null)remove(staged);}
    }
    public InputStream open()throws IOException {
        if(closed)throw new IOException("ZIP_STAGE_CLOSED");return new FileInputStream(file);
    }
    private static void remove(File file)throws IOException {
        // This is only the exact newly created private temporary file, never a caller path.
        if(file.exists()){file.setWritable(true);if(!file.delete())throw new IOException("ZIP_STAGE_CLEANUP");}
    }
    @Override public void close()throws IOException {if(!closed){remove(file);closed=true;}}
}
