package com.rehab2.data;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;

/** Same-filesystem replace, followed by parent-directory fsync on Android API 21+.
 * Reflection keeps pure JVM storage fault tests independent from Android stubs.
 * Desktop tests use the filesystem's ATOMIC_MOVE; no delete-before-rename fallback.
 */
public final class PlatformAtomicFiles {
    public static void replace(File source,File target)throws Exception {
        Class<?> os;
        try {os=Class.forName("android.system.Os");}
        catch(ClassNotFoundException desktop) {
            Files.move(source.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);return;
        }
        try {
            os.getMethod("rename",String.class,String.class).invoke(null,source.getAbsolutePath(),target.getAbsolutePath());
            syncDirectory(target.getAbsoluteFile().getParentFile());
        } catch(InvocationTargetException error) {throw new IOException("Atomic file publish failed",error.getCause());}
    }
    public static void syncDirectory(File directory)throws Exception {
        if(!directory.isDirectory())throw new IOException("Directory sync requires a directory");
        Class<?> os;
        try {os=Class.forName("android.system.Os");}catch(ClassNotFoundException desktop){return;}
        Class<?> constants=Class.forName("android.system.OsConstants");
        // O_DIRECTORY is not part of Android's public OsConstants API. Open read-only,
        // then verify the descriptor with the public fstat/S_ISDIR API before syncing.
        int flags=constants.getField("O_RDONLY").getInt(null);
        FileDescriptor descriptor=(FileDescriptor)os.getMethod("open",String.class,int.class,int.class).invoke(null,directory.getAbsolutePath(),flags,0);
        try {
            Object stat=os.getMethod("fstat",FileDescriptor.class).invoke(null,descriptor);
            int mode=stat.getClass().getField("st_mode").getInt(stat);
            if(!(Boolean)constants.getMethod("S_ISDIR",int.class).invoke(null,mode))throw new IOException("Directory descriptor required");
            os.getMethod("fsync",FileDescriptor.class).invoke(null,descriptor);
        }
        finally {os.getMethod("close",FileDescriptor.class).invoke(null,descriptor);}
    }
}
