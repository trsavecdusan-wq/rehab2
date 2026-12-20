import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;
import com.rehab2.workspace.InvitationFormat;

final class InvitationRoundTrip {
    static String decode(String input,int size)throws Exception {
        BitMatrix m=new QRCodeWriter().encode(input,BarcodeFormat.QR_CODE,size,size);
        int[] pixels=new int[size*size];
        for(int y=0;y<size;y++)for(int x=0;x<size;x++)
            pixels[y*size+x]=m.get(x,y)?0xff000000:0xffffffff;
        var source=new RGBLuminanceSource(size,size,pixels);
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();
    }
    static void run()throws Exception{
        String base="https://test.invalid", token="t".repeat(43), id="c".repeat(64)+"."+"7".repeat(48);
        for(int width:new int[]{240,360,600}){
            String device=decode(InvitationFormat.link(base,token),width);
            String invite=decode("novarehab://pair?invite="+id,width);
            if(!token.equals(InvitationFormat.device(device,base)) || InvitationFormat.contact(device)!=null ||
                    !id.equals(InvitationFormat.contact(invite)) || InvitationFormat.device(invite,base)!=null ||
                    InvitationFormat.device(device,"https://other.invalid")!=null)throw new AssertionError();
        }
        System.out.println("PASS paired QR roundtrip, purpose separation and origin check at three sizes");
    }
}
