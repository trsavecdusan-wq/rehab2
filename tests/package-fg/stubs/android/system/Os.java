package android.system;

/** Desktop regression adapter only. Directory descriptors are simulated here;
 * only Android instrumentation can verify real directory fsync. */
public final class Os {
    private static final java.util.Set<java.io.FileDescriptor> descriptors = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    public static synchronized java.io.FileDescriptor open(String path,int flags,int mode)throws java.io.IOException {
        if(!new java.io.File(path).isDirectory())throw new java.io.IOException("Missing test directory");
        java.io.FileDescriptor descriptor=new java.io.FileDescriptor();descriptors.add(descriptor);return descriptor;
    }
    public static synchronized void fsync(java.io.FileDescriptor descriptor)throws java.io.IOException {
        if(!descriptors.contains(descriptor))throw new java.io.IOException("Invalid test descriptor");
    }
    public static final class Stat {public final int st_mode=16384;}
    public static synchronized Stat fstat(java.io.FileDescriptor descriptor)throws java.io.IOException {
        if(!descriptors.contains(descriptor))throw new java.io.IOException("Invalid test descriptor");
        return new Stat();
    }
    public static synchronized void close(java.io.FileDescriptor descriptor)throws java.io.IOException {
        if(!descriptors.remove(descriptor))throw new java.io.IOException("Invalid test descriptor");
    }
    public static void rename(String from, String to) throws java.io.IOException {
        java.nio.file.Files.move(java.nio.file.Path.of(from), java.nio.file.Path.of(to),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
}
