import com.rehab2.data.RecoverableFileStore;
import com.rehab2.patient.SetupCommit;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class SetupCommitTest implements SetupCommit.Host {
    private static int assertions;
    static void check(boolean b){assertions++;if(!b)throw new AssertionError();}
    final File base,marker,document,photo,prefs;
    String owner="owner1";
    int count,fail;
    boolean after;
    SetupCommitTest()throws Exception{
        base=Files.createTempDirectory("setup-").toFile();
        marker=new File(base,"setup");document=new File(base,"document");photo=new File(base,"photo");prefs=new File(base,"grid");
        for(File f:new File[]{document,photo,prefs}) Files.write(f.toPath(),new byte[]{3});
    }
    void boundary(boolean completed)throws IOException{
        if(!completed)count++;
        if(fail==count&&after==completed)throw new IOException("simulated stop");
    }
    void replace(File src,File dst)throws Exception{
        boundary(false);
        Files.move(src.toPath(),dst.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        boundary(true);
    }
    RecoverableFileStore store(File f){
        return new RecoverableFileStore(f,128,x->{if(x[0]<1)throw new IOException();},this::replace);
    }
    public String owner(){return owner;}
    public RecoverableFileStore photo(String ext){check(ext.equals("png"));return store(photo);}
    public void preferences(int grid,byte[] doc)throws Exception{
        check(grid==doc[0]);boundary(false);
        Files.write(prefs.toPath(),new byte[]{(byte)grid});boundary(true);
    }
    SetupCommit session(){return new SetupCommit(marker,this::replace,store(document),this);}
    void publish()throws Exception{
        byte[] old=SetupCommit.stamp(new byte[]{3});
        session().publish("owner1",old,new byte[]{5},5,"png",new byte[]{5},old);
    }
    void expect(int n)throws Exception{
        for(File f:new File[]{document,photo,prefs})check(Arrays.equals(Files.readAllBytes(f.toPath()),new byte[]{(byte)n}));
    }
    void reject(RecoverableFileStore.Recovery action)throws Exception{
        try{action.run();throw new AssertionError("Unexpected write");}catch(IOException expected){assertions++;}
    }
    public static void main(String[] args)throws Exception{
        SetupCommitTest ok=new SetupCommitTest();ok.publish();ok.expect(5);
        ok.reject(ok::publish);ok.expect(5);
        for(int i=1;i<=ok.count;i++)for(boolean after:new boolean[]{false,true}){
            SetupCommitTest t=new SetupCommitTest();t.fail=i;t.after=after;
            t.reject(t::publish);t.fail=-1;
            t.session().recover();t.session().recover();
            t.expect(i==1&&!after?3:5);
        }
        SetupCommitTest t=new SetupCommitTest();t.fail=1;t.after=true;t.reject(t::publish);
        t.owner="other";t.reject(t.session()::recover);t.expect(3);
        t.owner="owner1";Files.write(t.photo.toPath(),new byte[]{7});t.reject(t.session()::recover);
        check(Files.readAllBytes(t.photo.toPath())[0]==7);
        byte[] damaged=Files.readAllBytes(t.marker.toPath());damaged[10]^=1;
        Files.write(t.marker.toPath(),damaged);t.reject(t.session()::recover);
        check(Files.readAllBytes(t.document.toPath())[0]==3);
        SetupCommitTest empty=new SetupCommitTest();
        Files.delete(empty.document.toPath());Files.delete(empty.photo.toPath());
        empty.session().publish("owner1",SetupCommit.stamp(null),new byte[]{5},5,"",null,null);
        check(!empty.photo.exists()&&Files.readAllBytes(empty.document.toPath())[0]==5);
        System.out.println("PASS "+assertions+" setup checks across "+ok.count+" publication boundaries");
    }
}
