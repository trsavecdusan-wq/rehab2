import com.rehab2.calls.CallImagePolicy;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.nio.file.Files;
import javax.imageio.ImageIO;

// ImageIO supplies synthetic codec input only. Android BitmapFactory and audio/video
// playback still require a device. All limits and geometry use compiled app classes.
class ImageCopyTest extends GuideSyncTest {
    static void run() throws Exception {
        var policy=CallImagePolicy.INSTANCE;
        int[][] orientation={{0,0},{0,1},{180,0},{0,2},{90,1},{90,0},{-90,1},{-90,0}};
        for(int i=1;i<=8;i++){
            ok(policy.rotation(i)==orientation[i-1][0]);
            ok(policy.reflection(i)==orientation[i-1][1]);
        }
        for(int dim:new int[]{1,2,511,512,1024,1025,2048,2049,4097,65536}){
            int step=policy.sample(dim,1);
            ok(Integer.bitCount(step)==1 && (dim+step-1)/step<=1024);
            ok(step==1 || dim>1024*(step/2));
            for(int edge:new int[]{512,256,128}){
                int[] landscape=policy.size(dim,257,edge), portrait=policy.size(257,dim,edge);
                ok(landscape[0]==portrait[1] && landscape[1]==portrait[0]);
                ok(Math.max(landscape[0],landscape[1])==Math.min(edge,Math.max(257,dim)));
                ok(landscape[0]>=1 && landscape[1]>=1);
                ok(Math.abs(landscape[0]*257-landscape[1]*dim)<=Math.max(257,dim));
            }
        }
        rejects(()->policy.sample(0,12));
        rejects(()->policy.sample(1,65537));
        var input=new BufferedImage(1160,800,BufferedImage.TYPE_INT_RGB);
        var random=new Random(7);
        for(int y=0;y<input.getHeight();y++)for(int x=0;x<input.getWidth();x++)input.setRGB(x,y,random.nextInt());
        var root=Files.createTempDirectory("rehab-image");
        var source=root.resolve("original.png");
        ok(ImageIO.write(input,"PNG",source.toFile()));
        byte[] before=Files.readAllBytes(source);
        ok(before.length>2*1024*1024);
        var destination=root.resolve("call/photo");
        var bytes=new ByteArrayOutputStream();
        AacCatalogueTest.denied(()->policy.writeCopy(destination.toFile(),bytes));
        ok(!Files.exists(destination));
        for(int edge:new int[]{512,256,128}){
            int[] size=policy.size(input.getWidth(),input.getHeight(),edge);
            var view=new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);
            var canvas=view.createGraphics();
            try{canvas.drawImage(input,0,0,size[0],size[1],null);}finally{canvas.dispose();}
            bytes.reset();
            ok(ImageIO.write(view,"PNG",bytes));
            if(bytes.size()<=CallImagePolicy.CAP)break;
            AacCatalogueTest.denied(()->policy.writeCopy(destination.toFile(),bytes));
            ok(!Files.exists(destination));
        }
        AacCatalogueTest.denied(()->policy.writeCopy(source.toFile(),bytes));
        ok(Arrays.equals(before,Files.readAllBytes(source)));
        policy.writeCopy(destination.toFile(),bytes);
        ok(Files.size(destination)<=240*1024);
        ok(ImageIO.read(destination.toFile()).getWidth()==256);
        AacCatalogueTest.denied(()->policy.writeCopy(destination.toFile(),bytes));
        ok(Arrays.equals(bytes.toByteArray(),Files.readAllBytes(destination)));
        var crypto=com.rehab2.calls.PhotoEnvelope.INSTANCE;
        var recipient=crypto.receiver();
        var other=crypto.receiver();
        String session="a".repeat(48);
        var envelope=crypto.seal(session,recipient.getPublic().getEncoded(),bytes.toByteArray());
        ok(Arrays.equals(bytes.toByteArray(),crypto.open(session,recipient.getPrivate(),envelope)));
        AacCatalogueTest.denied(()->crypto.open(session,other.getPrivate(),envelope));
        AacCatalogueTest.denied(()->crypto.open("b".repeat(48),recipient.getPrivate(),envelope));
        AacCatalogueTest.denied(()->crypto.seal(session,recipient.getPublic().getEncoded(),before));
        var max=crypto.seal(session,recipient.getPublic().getEncoded(),new byte[CallImagePolicy.CAP]);
        ok(Base64.getUrlEncoder().withoutPadding().encode(max).length<=330000);
        var tampered=envelope.clone();
        tampered[tampered.length-1]^=1;
        AacCatalogueTest.denied(()->crypto.open(session,recipient.getPrivate(),tampered));
        System.out.println("Synthetic image original="+before.length+" transported="+bytes.size()+" unchanged original and immutable copy");
    }
}
