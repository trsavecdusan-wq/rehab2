import com.rehab2.aac.IconPathBoundary;
import java.io.*;
import java.nio.file.*;
public final class IconPathBoundaryTest {
    static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError("Icon path check "+checks);}
    public static void main(String[] args)throws Exception {
        File parent=Files.createTempDirectory("rehab-icon-boundary-").toFile(),root=new File(parent,"icons");check(root.mkdir());
        File own=new File(root,"patient/Моя čšž.png");check(own.getParentFile().mkdir());Files.write(own.toPath(),new byte[]{1,2,3});
        check(IconPathBoundary.resolve(root,own).equals(own.getCanonicalFile()));
        check(IconPathBoundary.resolve(root,new File(root,"system/missing.png"))!=null); // resolution is separate from existence
        for(File rejected:new File[]{root,new File(parent,"secret.json"),new File(parent,"icons-other/photo.png"),new File(root,"../secret.json"),new File(root,"patient/../../secret.json"),new File(root,"patient/./photo.png"),new File(root,"token:secret"),new File(root,"bad\nname.png")})check(IconPathBoundary.resolve(root,rejected)==null);
        check(IconPathBoundary.resolve(null,own)==null);check(IconPathBoundary.resolve(root,null)==null);
        if(File.separatorChar=='/') {
            File secret=new File(parent,"secret");check(secret.mkdir());File link=new File(root,"linked");Files.createSymbolicLink(link.toPath(),secret.toPath());
            check(IconPathBoundary.resolve(root,new File(link,"private.png"))==null);Files.delete(link.toPath());
        }
        check(Files.readAllBytes(own.toPath()).length==3);
        System.out.println("PASS "+checks+" icon boundary checks; personal original unchanged");
    }
}
