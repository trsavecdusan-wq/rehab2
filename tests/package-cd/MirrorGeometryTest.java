import com.rehab2.camera.MirrorGeometry;

/** Camera-buffer contract: sensor rotation/front mirroring already happened in
 * the producer. Test visible geometry, not an extra sensor transformation. */
public class MirrorGeometryTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static void near(double a,double b,String message){check(Math.abs(a-b)<0.002,message+": "+a+" != "+b);}
    static void invalid(Runnable r){boolean bad=false;try{r.run();}catch(IllegalArgumentException e){bad=true;}check(bad,"Invalid geometry accepted");}
    public static void main(String[] args) {
        int[][] views={{1104,1112},{1200,1920},{1920,1200},{800,800},{320,960}};
        int[][] buffers={{1920,1080},{1440,1080},{1280,720},{640,480}};
        for(int[] view:views)for(int[] buffer:buffers)for(int sensor=0;sensor<360;sensor+=90)for(int display=0;display<360;display+=90){
            int naturalW=sensor%180==0?buffer[0]:buffer[1],naturalH=sensor%180==0?buffer[1]:buffer[0];
            MirrorGeometry.Transform t=MirrorGeometry.texture(view[0],view[1],buffer[0],buffer[1],sensor,display);
            // An original source-pixel circle must remain circular after the
            // producer's automatic stretch to TextureView and our correction.
            double sx=(double)view[0]/naturalW*t.unscaleX*t.fillScale;
            double sy=(double)view[1]/naturalH*t.unscaleY*t.fillScale;
            near(sx,sy,"Distorted face/source pixels");
            int outputW=display%180==0?naturalW:naturalH,outputH=display%180==0?naturalH:naturalW;
            check(outputW*sx>=view[0]-0.002&&outputH*sy>=view[1]-0.002,"Black bars");
            check(Math.abs(outputW*sx-view[0])<0.002||Math.abs(outputH*sy-view[1])<0.002,"Needlessly cropped both axes");
            check(t.displayCorrection==-display,"Duplicate sensor rotation");
            check(t.unscaleX*t.unscaleY>0,"Duplicate front mirror");
            double retained=MirrorGeometry.retained(view[0],view[1],buffer[0],buffer[1],sensor,display);
            check(retained>0&&retained<=1.000001,"Invalid crop fraction");
        }
        int[][] options={{1920,1080},{640,480},{1440,1080},{4000,3000},{0,480},{1280,960}};
        check(MirrorGeometry.select(1104,1112,options,270,0)==2,"Actual tablet should favor 4:3 over larger 16:9");
        check(MirrorGeometry.select(1080,1920,options,90,0)==0,"Portrait 16:9 needs no crop");
        check(MirrorGeometry.select(1920,1080,options,90,90)==0,"Landscape display correction");
        check(MirrorGeometry.select(600,800,new int[][]{},90,0)==-1,"Empty sizes");
        check(MirrorGeometry.select(600,800,new int[][]{{4000,3000},{-1,400}},90,0)==-1,"Oversized/invalid sizes");
        invalid(()->MirrorGeometry.texture(0,100,640,480,90,0));
        invalid(()->MirrorGeometry.texture(100,100,640,480,45,0));
        invalid(()->MirrorGeometry.texture(100,100,640,480,90,360));
        System.out.println("PASS MirrorGeometry: "+checks+" assertions, 320 preview combinations, fill/aspect/no double rotation or mirror, bounded aspect-first stream choice");
    }
}
