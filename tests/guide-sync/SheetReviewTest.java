import com.rehab2.data.RehabDatabase;
import com.rehab2.rehabilitation.*;
import java.util.*;

public class SheetReviewTest {
    private static String hash(byte[] bytes){
        try{return com.rehab2.security.ProfileKeyEnvelope.digest(bytes);}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static byte[] png(int width){
        try{
            var b=new java.awt.image.BufferedImage(width,36,java.awt.image.BufferedImage.TYPE_INT_ARGB);
            b.setRGB(16,16,0xff884400);
            var out=new java.io.ByteArrayOutputStream();
            if(!javax.imageio.ImageIO.write(b,"png",out))throw new AssertionError();
            return out.toByteArray();
        }catch(Exception e){throw new AssertionError(e);}
    }
    static SheetCaption.Shape printed(String text,int top,int left,boolean symbol){
        var img=new java.awt.image.BufferedImage(224,112,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g=img.createGraphics();
        try{
            g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,224,112);
            g.setColor(java.awt.Color.BLACK);
            if(symbol)g.fillOval(30,4,50,32);
            g.setFont(new java.awt.Font("SansSerif",java.awt.Font.PLAIN,24));
            g.drawString(text,left,top);
        }finally{g.dispose();}
        return SheetCaption.INSTANCE.sample(224,112,img.getRGB(0,0,224,112,null,0,224));
    }
    private static void reviewBaseline() {
        int start=GuideSyncTest.checks;
        var sheet=SheetReview.INSTANCE;
        var db=new RehabDatabase();
        var owner=GuideSyncTest.id();
        var original=sheet.reference("tea",png(64));
        var base=sheet.baseline(original,"Čaj","Чай","Čaj.","Чай.");
        var bytes=png(72);
        var proposal=new SheetReview.Candidate("tea",Base64.getEncoder().encodeToString(bytes),hash(bytes),
            "Topel čaj","Теплий чай","Čaj, prosim.","Чаю, будь ласка.",false,true,"",base);
        long version=sheet.save(db,owner,0,Set.of("tea"),List.of(proposal));
        var id=db.record(owner,"state","sheet_review").getValue().getJSONArray("entries").getString(0);
        var row=db.record(owner,"content",id).getValue();
        GuideSyncTest.ok(sheet.matches(row,original,"Čaj","Чай","Čaj.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,sheet.reference("tea",png(65)),"Čaj","Чай","Čaj.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,sheet.reference("tea",null),"Čaj","Чай","Čaj.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,sheet.reference("water",png(64)),"Čaj","Чай","Čaj.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,original,"Voda","Чай","Čaj.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,original,"Čaj","Вода","Čaj.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,original,"Čaj","Чай","Voda.","Чай."));
        GuideSyncTest.ok(!sheet.matches(row,original,"Čaj","Чай","Čaj.","Вода."));
        var legacy=new org.json.JSONObject(row.toString());
        legacy.remove("baseline");
        GuideSyncTest.ok(!sheet.matches(legacy,original,"Čaj","Чай","Čaj.","Чай."));
        GuideSyncTest.ok(db.record(GuideSyncTest.id(),"content",id)==null);
        GuideSyncTest.ok(db.record(owner,"state","sheet_review").getRevision()==version);
        sheet.undo(db,owner,version);
        GuideSyncTest.ok(db.record(owner,"state","sheet_review").getValue().getJSONArray("entries").length()==0);
        System.out.println("Sheet baseline OK "+(GuideSyncTest.checks-start)+" checks");
    }
    static void captions(){
        var labels=List.of(List.of("voda","вода"),List.of("čaj","чай"),List.of("mleko","молоко"),
            List.of("juha","суп"),List.of("kruh","хліб"),List.of("jabolko","яблуко"),
            List.of("dom","дім"),List.of("riž","рис"),List.of("sok","сік"),List.of("kava","кава"));
        var refs=new HashMap<String,SheetCaption.Shape>();
        for(var pair:labels)for(String word:pair){
            refs.put(word,printed(word,60,8,false));
            var upper=word.toUpperCase(Locale.ROOT);
            refs.put(upper,printed(upper,60,8,false));
        }
        int[] matched={0,0};
        for(int i=0;i<100;i++){
            int index=i%10;int lang=i/10%2;
            String value=labels.get(index).get(lang);
            if(i%3==0)value=value.toUpperCase(Locale.ROOT);
            var shape=printed(value,75+i%20,3+i%11,true);
            if(shape==null)continue;
            var options=SheetCaption.INSTANCE.hints(shape,labels,refs::get);
            GuideSyncTest.ok(options.size()<=3);
            if(!options.isEmpty() && options.get(0)==index)matched[lang]++;
        }
        System.out.println("Synthetic printed caption first match SL="+matched[0]+"/50 UK="+matched[1]+"/50");
        GuideSyncTest.ok(matched[0]>=45 && matched[1]>=45);
        var sample=printed("voda",70,5,true);
        GuideSyncTest.ok(SheetCaption.INSTANCE.hints(sample,Collections.nCopies(5,labels.get(0)),refs::get)
            .equals(List.of(0,1,2)));
        GuideSyncTest.ok(SheetCaption.INSTANCE.hints(sample,Collections.nCopies(2049,labels.get(0)),refs::get).isEmpty());
        GuideSyncTest.ok(printed("",80,4,false)==null);
        GuideSyncTest.ok(printed("",80,4,true)==null);
        GuideSyncTest.rejects(()->SheetCaption.INSTANCE.sample(769,1,new int[769]));
        GuideSyncTest.rejects(()->SheetCaption.INSTANCE.hints(sample,labels,k->{throw new IllegalStateException();}));
    }
    static void silhouetteCoverage(){
        int enclosed=0,unflagged=0,corrected=0;
        var sheets=SheetReview.INSTANCE;
        var fingerprints=new HashSet<String>();
        for(int i=0;i<100;i++){
            int w=200,h=152;
            int[] pixels=new int[w*h];
            if(i%2==0)Arrays.fill(pixels,0xffffffff);
            int left=w,top=h,right=0,bottom=0;
            // Each silhouette has distinct radial detail or an uneven, nearly
            // page-wide solid centre with two narrower projections. Half have
            // transparency. The oracle comes from the original foreground mask.
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int dx=x-100,dy=y-76;
                double u=dx-dy*((i%11)-5)/32.0;
                double theta=Math.atan2(dy,u);
                double radius=39+(i%13)*.75 + 7*Math.cos(theta*(i%6+3)+i*.12);
                boolean on=i<60?Math.hypot(u,dy)<radius:
                    (Math.abs(dy)<19+i%7 && Math.abs(dx)<=91 ||
                     Math.abs(dx)<9+i%9 && Math.abs(dy)<42+i%18);
                if(!on)continue;
                pixels[y*w+x]=0xff26486a;
                left=Math.min(left,x);top=Math.min(top,y);
                right=Math.max(right,x+1);bottom=Math.max(bottom,y+1);
            }
            var bytes=java.nio.ByteBuffer.allocate(w*h*4);
            bytes.asIntBuffer().put(pixels);
            fingerprints.add(hash(bytes.array()));
            var proposed=sheets.regions(w,h,pixels);
            var box=proposed.get(0);
            boolean valid=proposed.size()==1 && box.getX()<=left && box.getY()<=top &&
                box.getRight()>=right && box.getBottom()>=bottom && left-box.getX()<=10 &&
                top-box.getY()<=10 && box.getRight()-right<=10 && box.getBottom()-bottom<=10;
            if(valid)enclosed++;
            if(valid&&!box.getInspect())unflagged++;else corrected++;
        }
        System.out.println("SheetReview silhouettes unique="+fingerprints.size()+" complete="+enclosed+
            " within margin without warning="+unflagged+" requiring review="+corrected);
        GuideSyncTest.ok(fingerprints.size()==100 && enclosed==100 && unflagged+corrected==100);
    }
    private static List<org.json.JSONObject> reopen(RehabDatabase db,String owner){
        var ids=db.record(owner,"state","sheet_review").getValue().getJSONArray("entries");
        return SheetReview.INSTANCE.reviewIndex(ids,id->db.record(owner,"content",id).getValue());
    }
    private static void reviewRates(){
        var db=new RehabDatabase();
        String owner=UUID.randomUUID().toString();
        var sheets=SheetReview.INSTANCE;
        float[] proposed={0,0,1,0,1,1,0,1};
        var ids=new HashSet<String>();
        long version=0;
        for(int batch=0;batch<5;batch++){
            var items=new ArrayList<SheetReview.Candidate>();
            for(int j=0;j<20;j++){
                int n=batch*20+j;
                String id="symbol_"+n;
                ids.add(id);
                var points=proposed.clone();
                if(n%5==0)points[0]=0.05f;
                byte[] source=png(40+n);
                items.add(new SheetReview.Candidate(id,Base64.getEncoder().encodeToString(source),hash(source),
                        "čaj","чай","Čaj.","Чай.",false,sheets.adjusted(proposed,points,0,false)));
            }
            version=sheets.save(db,owner,version,ids,items);
            var view=reopen(db,owner);
            var rate=sheets.reviewedCounts(view);
            GuideSyncTest.ok(rate.getFirst()==16*(batch+1)&&rate.getSecond()==4*(batch+1));
            GuideSyncTest.ok(view.stream().noneMatch(r->r.has("image")||r.has("speechSl")||r.has("sl")));
        }
        var view=reopen(db,owner);
        var unknown=new ArrayList<>(view);
        unknown.add(new org.json.JSONObject());
        unknown.add(new org.json.JSONObject().put("adjusted","false"));
        GuideSyncTest.ok(sheets.reviewedCounts(unknown).equals(sheets.reviewedCounts(view)));
        var legacy=sheets.reviewIndex(new org.json.JSONArray().put("old"),id->new org.json.JSONObject()
                .put("meaning","old").put("hash","legacy").put("module","sheet_review"));
        GuideSyncTest.ok(sheets.reviewedCounts(legacy).getFirst()==0&&sheets.reviewedCounts(legacy).getSecond()==0);
        byte[] source=png(150);
        var replacement=new SheetReview.Candidate("symbol_1",Base64.getEncoder().encodeToString(source),hash(source),
                "čaj","чай","Čaj.","Чай.",false,true);
        version=sheets.save(db,owner,version,ids,List.of(replacement));
        var after=sheets.reviewedCounts(reopen(db,owner));
        GuideSyncTest.ok(after.getFirst()==79&&after.getSecond()==21);
        sheets.undo(db,owner,version);
        GuideSyncTest.ok(sheets.reviewedCounts(reopen(db,owner)).equals(sheets.reviewedCounts(view)));
        GuideSyncTest.ok(db.list(owner,"sync").isEmpty());
        System.out.println("Sheet review audit: 100 scripted crops 80 unchanged 20 adjusted, replacement 79/21, undo 80/20");
    }
    static void boardRectification(){
        int start=GuideSyncTest.checks;
        var review=SheetReview.INSTANCE;
        // Test actual corner sampling contracts. Synthetic planes below represent
        // the expected rectified page, not an Android Canvas rendering.
        for(int i=0;i<100;i++){
            float dx=(i%10+1)/100f,dy=(i/10+1)/100f;
            float[] corners={dx,dy,.94f,.03f,.99f-dx,.98f,.01f,.99f-dy};
            float[] before=corners.clone();
            var board=review.boardPlan(1280,960,corners);
            var icon=review.cropPlan(1280,960,corners,0);
            GuideSyncTest.ok(Arrays.equals(corners,before)&&Arrays.equals(board.getSource(),icon.getSource()));
            GuideSyncTest.ok(board.getWidth()>950 && board.getWidth()<=1536 && board.getHeight()>700 && board.getHeight()<=1536);
            GuideSyncTest.ok(icon.getWidth()<=224 && icon.getHeight()<=224);
            int w=480,h=(int)(480.0*board.getHeight()/board.getWidth());
            int[] pixels=new int[w*h];
            var expected=new ArrayList<int[]>();
            for(int y=0;y<2;y++)for(int x=0;x<3;x++){
                int left=160*x+20+(i+3*x)%13,top=h/2*y+22+(i+7*y)%17;
                int right=left+60+i%25,bottom=top+44+i%23;
                expected.add(new int[]{left,top,right,bottom});
                for(int r=top;r<bottom;r++)Arrays.fill(pixels,w*r+left,w*r+right,0xff264466);
            }
            var boxes=review.regions(w,h,pixels);
            GuideSyncTest.ok(boxes.size()==6);
            for(int j=0;j<6;j++){
                var rectangle=expected.get(j);var box=boxes.get(j);
                GuideSyncTest.ok(box.getX()<=rectangle[0] && box.getY()<=rectangle[1] &&
                    box.getRight()>=rectangle[2] && box.getBottom()>=rectangle[3] &&
                    box.getX()>=160*(j%3) && box.getRight()<=160*(j%3+1));
            }
        }
        float[] full={0,0,1,0,1,1,0,1};
        var page=review.boardPlan(1536,1536,full);
        GuideSyncTest.ok(page.getWidth()==1536 && page.getHeight()==1536);
        GuideSyncTest.rejects(()->review.boardPlan(1537,960,full));
        GuideSyncTest.rejects(()->review.boardPlan(1000,31,full));
        GuideSyncTest.rejects(()->review.boardPlan(500,500,new float[]{0,0,1,1,1,0,0,1}));
        System.out.println("Board geometry and 600 synthetic cell bounds OK "+(GuideSyncTest.checks-start)+" checks");
    }

    static void pageMargins(){
        var sr=SheetReview.INSTANCE;
        int bounded=0;
        for(int page=0;page<100;page++){
            int w=401,h=264;
            int[] p=new int[w*h];
            Arrays.fill(p,(page%2==0)?0xffffffff:0x00112233);
            int[] xs={29+page%7,118+page%17,245-page%18,340+page%29};
            int[] ys={34+page%5,128+page%9,222+page%14};
            int stroke=1+page%3;
            for(int x:xs)for(int y=ys[0];y<ys[2]+stroke;y++)
                Arrays.fill(p,y*w+x,y*w+x+stroke,0xff333333);
            for(int y:ys)for(int j=0;j<stroke;j++)
                Arrays.fill(p,(y+j)*w+xs[0],(y+j)*w+xs[3]+stroke,0xff333333);
            for(int j=0;j<2;j++)for(int i=0;i<3;i++){
                for(int y=ys[j]+10;y<ys[j+1]-10;y++){
                    Arrays.fill(p,y*w+xs[i]+9,y*w+xs[i]+20,0xff661122);
                    Arrays.fill(p,y*w+xs[i+1]-19,y*w+xs[i+1]-6,0xff113366);
                }
            }
            var boxes=sr.regions(w,h,p);
            GuideSyncTest.ok(boxes.size()==6);
            for(int i=0;i<6;i++){
                var box=boxes.get(i);
                int col=i%3,row=i/3;
                GuideSyncTest.ok(box.getX()>=xs[col]+stroke && box.getX()<=xs[col]+9 &&
                    box.getRight()>=xs[col+1]-6 && box.getRight()<=xs[col+1] &&
                    box.getY()>=ys[row]+stroke && box.getY()<=ys[row]+10 &&
                    box.getBottom()>=ys[row+1]-10 && box.getBottom()<=ys[row+1]);
                bounded++;
            }
            // Outside the frame is a real additional object. Preserve it.
            for(int y=3;y<16;y++)Arrays.fill(p,y*w+1,y*w+17,0xff224433);
            GuideSyncTest.ok(sr.regions(w,h,p).stream().anyMatch(a->a.getX()<=1 && a.getY()<=3 &&
                a.getRight()>=17 && a.getBottom()>=16));
        }
        System.out.println("Sheet margins: "+bounded+" two-piece symbols contained; 100 outside marks retained");
    }

    static void run(){
        pageMargins();
        reviewRates();
        boardRectification();
        var decoder=SheetReview.INSTANCE;
        for(int[] size:List.of(new int[]{1536,1536},new int[]{2592,1944},new int[]{1944,2592},
                new int[]{16000,1},new int[]{1,16000},new int[]{8000,6000},new int[]{1537,1})){
            int sample=decoder.decodeSample(16777216,size[0],size[1]);
            int edge=Math.max(size[0],size[1]);
            GuideSyncTest.ok(Integer.bitCount(sample)==1 && edge<=1536*sample && (sample==1 || edge>768*sample));
        }
        for(int[] bad:List.of(new int[]{0,1,1},new int[]{16777217,1,1},new int[]{1,0,1},new int[]{1,1,-1},
                new int[]{1,8001,6000},new int[]{1,16001,1},new int[]{1,Integer.MAX_VALUE,Integer.MAX_VALUE}))
            GuideSyncTest.rejects(()->decoder.decodeSample(bad[0],bad[1],bad[2]));
        System.out.println("Sheet decode budget: 14 checks");
        silhouetteCoverage();
        captions();
        reviewBaseline();
        int cueStart=GuideSyncTest.checks;
        for(boolean first:List.of(true,false)){
            var cue=new LessonCollections.Cue(92,true);
            GuideSyncTest.ok(!cue.ready(92)&&!cue.delivered(91)&&!cue.pictures(91));
            GuideSyncTest.ok(!(first?cue.delivered(92):cue.pictures(92)));
            GuideSyncTest.ok(!cue.ready(92));
            GuideSyncTest.ok(first?cue.pictures(92):cue.delivered(92));
            GuideSyncTest.ok(cue.ready(92)&&!cue.ready(93));
            GuideSyncTest.ok(!cue.delivered(92)&&!cue.pictures(92));
        }
        var imageOnly=new LessonCollections.Cue(14,false);
        GuideSyncTest.ok(imageOnly.pictures(14)&&imageOnly.ready(14));
        var skipped=new LessonCollections.Cue(15,true);
        GuideSyncTest.ok(!skipped.pictures(15)&&!skipped.delivered(16)&&!skipped.ready(15));
        System.out.println("Lesson cue OK "+(GuideSyncTest.checks-cueStart)+" checks");
        var sheets=SheetReview.INSTANCE;
        int exact=0,review=0,clipped=0;
        for(int i=0;i<100;i++){
            int width=180,height=140;
            int[] p=new int[width*height];Arrays.fill(p,0xffffffff);
            int kind=i%5,x=kind==4?0:12+i%17,y=11+i%15,w=33+i%21,h=34+i%23;
            if(kind==0)for(int a=0;a<width;a++)p[69*width+a]=0xff000000;
            if(kind==2||kind==3)for(int j=0;j<h;j++)Arrays.fill(p,(y+j)*width+112,(y+j)*width+146,0xff884400);
            for(int j=0;j<h;j++){
                int edge=x+(kind==1?j/8:0);
                Arrays.fill(p,(y+j)*width+edge,(y+j)*width+edge+w,0xff113355);
            }
            var boxes=sheets.regions(width,height,p);
            int target=x+w+(kind==1?(h-1)/8:0);
            boolean valid=boxes.size()==(kind==2||kind==3?2:1);
            var first=boxes.get(0);
            valid&=first.getX()<=x&&first.getY()<=y&&first.getRight()>=target&&first.getBottom()>=y+h&&
                first.getRight()<=target+6&&first.getBottom()<=y+h+6;
            if(kind==4){GuideSyncTest.ok(first.getInspect());clipped++;}
            if(valid&&!first.getInspect())exact++;else review++;
        }
        GuideSyncTest.ok(exact==80&&review==20&&clipped==20);
        int bounded=0;
        for(int page=0;page<10;page++){
            int[] x={0,65,123+page,196,264,337};
            int[] y={0,74+page,152};
            int w=338,h=153;
            int[] surface=new int[w*h];
            Arrays.fill(surface,0xffffffff);
            for(int line:x)for(int j=0;j<h;j++)surface[j*w+line]=0xff333333;
            for(int line:y)Arrays.fill(surface,w*line,w*(line+1),0xff333333);
            for(int j=0;j<2;j++)for(int i=0;i<5;i++){
                // One symbol in two pieces, near a neighbour and an irregular separator.
                for(int yy=y[j]+5; yy<y[j+1]-5; yy++){
                    Arrays.fill(surface,yy*w+x[i]+2,yy*w+x[i]+14+page,0xff444455);
                    Arrays.fill(surface,yy*w+x[i+1]-19,yy*w+x[i+1]-2,0xff884400);
                }
            }
            var boxes=sheets.regions(w,h,surface);
            GuideSyncTest.ok(boxes.size()==10);
            for(int i=0;i<10;i++){
                var box=boxes.get(i);
                int col=i%5,row=i/5;
                GuideSyncTest.ok(box.getX()>x[col] && box.getX()<=x[col]+2 &&
                    box.getRight()>=x[col+1]-2 && box.getRight()<=x[col+1] &&
                    box.getY()>y[row] && box.getY()<=y[row]+5 &&
                    box.getBottom()>=y[row+1]-5 && box.getBottom()<=y[row+1] && box.getInspect());
                bounded++;
            }
        }
        System.out.println("SheetReview ruled cells bounded and flagged for inspection="+bounded);
        int[] p1=new int[32*32], p2=new int[64*64], mirrored=new int[64*64];
        for(int y=0;y<32;y++)Arrays.fill(p1,y*32,y*32+16,0xff123456);
        for(int y=0;y<64;y++){
            Arrays.fill(p2,y*64,y*64+32,0xff133557);
            Arrays.fill(mirrored,y*64+32,y*64+64,0xff133557);
        }
        String outline=sheets.pattern(32,32,p1);
        GuideSyncTest.ok(sheets.resembles(outline,sheets.pattern(64,64,p2)));
        GuideSyncTest.ok(!sheets.resembles(outline,sheets.pattern(64,64,mirrored)));
        GuideSyncTest.ok(!sheets.resembles("","")&&!sheets.resembles("x".repeat(64),outline));
        GuideSyncTest.ok(sheets.pattern(32,32,new int[1024]).isEmpty());
        GuideSyncTest.rejects(()->sheets.pattern(20,21,new int[4]));
        var db=new RehabDatabase();
        String owner=UUID.randomUUID().toString();
        var encoder=Base64.getEncoder();
        byte[] source=png(40);
        var seenA=sheets.reference("one",source);
        var seenB=sheets.reference("two",null);
        var seen=Map.of("one",seenA,"two",seenB);
        String active=hash(source),otherHash=hash(png(43));
        GuideSyncTest.ok(sheets.similarReference(seenA,active,"",""));
        GuideSyncTest.ok(sheets.similarReference(seenA,otherHash,outline,sheets.pattern(64,64,p2)));
        GuideSyncTest.ok(!sheets.similarReference(seenB,active,outline,outline));
        GuideSyncTest.ok(!sheets.similarReference(seenA,otherHash,outline,sheets.pattern(64,64,mirrored)));
        GuideSyncTest.ok(!sheets.similarReference(seenA,otherHash,"",""));
        System.out.println("Selected sheet image duplicate hints: 5 checks");
        sheets.verifyReferences(seen.keySet(),seen,key->key.equals("one")?source.clone():null);
        GuideSyncTest.ok(seenA.equals(sheets.reference("one",source.clone())));
        GuideSyncTest.rejects(()->sheets.verifyReferences(seen.keySet(),seen,key->null));
        GuideSyncTest.rejects(()->sheets.verifyReferences(seen.keySet(),seen,key->source));
        GuideSyncTest.rejects(()->sheets.verifyReferences(seen.keySet(),seen,key->key.equals("one")?png(41):null));
        GuideSyncTest.rejects(()->sheets.verifyReferences(Set.of("one"),seen,key->source));
        GuideSyncTest.rejects(()->sheets.verifyReferences(Set.of("two"),Map.of("two",seenA),key->source));
        GuideSyncTest.rejects(()->sheets.reference("one",new byte[0]));
        GuideSyncTest.rejects(()->sheets.reference("",null));
        var data=encoder.encodeToString(source);
        var digest=hash(source);
        GuideSyncTest.ok(Arrays.equals(source,sheets.verifiedPng(data,digest)));
        byte[] corrupt=source.clone();corrupt[40]^=1;
        for(var badBytes:List.of(png(225),corrupt,Arrays.copyOf(source,source.length-12),Arrays.copyOf(source,source.length+2))){
            GuideSyncTest.rejects(()->sheets.verifiedPng(encoder.encodeToString(badBytes),hash(badBytes)));
        }
        var rgba=new int[40*36];
        GuideSyncTest.ok(sheets.quality(40,36,rgba).getEmpty());
        Arrays.fill(rgba,0xffdddddd);
        GuideSyncTest.ok(sheets.quality(40,36,rgba).getFaint());
        rgba[0]=0xff333333;
        GuideSyncTest.ok(sheets.quality(40,36,rgba).getEdge()&&!sheets.quality(40,36,rgba).getFaint());
        GuideSyncTest.ok(sheets.quality(10,10,new int[100]).getTiny());
        var wrongHash=new SheetReview.Candidate("tea",data,"0".repeat(64),"čaj","чай","Čaj.","Чай.",false);
        GuideSyncTest.rejects(()->sheets.save(db,owner,0,Set.of("tea"),List.of(wrongHash)));
        var sample=new SheetReview.Candidate("tea",data,digest,"čaj","чай","Čaj, prosim.","Чаю, будь ласка.",false);
        var labels=List.of(List.of("ČAJNIK","ЧАЙНИК"),List.of("Čaj","Чай"),List.of("Čaj","Чай"));
        GuideSyncTest.ok(sheets.matchingLabels("  ЧАЙ ",labels).equals(List.of(1,2,0)));
        GuideSyncTest.ok(sheets.matchingLabels("C\u030caj",labels).equals(List.of(1,2,0)));
        GuideSyncTest.ok(sheets.matchingLabels("",labels).isEmpty()&&sheets.matchingLabels("X".repeat(301),labels).isEmpty());
        GuideSyncTest.ok(sheets.matchingLabels("чай",Collections.nCopies(6,labels.get(1))).size()==3);
        float[] corners={0,0,1,0,1,1,0,1,1};
        var plan=sheets.cropPlan(800,400,corners,0);
        GuideSyncTest.ok(plan.getWidth()==224 && plan.getHeight()==112);
        float[] skew={0.05f,0.10f,0.91f,0.03f,0.78f,0.93f,0.17f,0.92f};
        for(int turns=0;turns<4;turns++){
            var rect=sheets.cropPlan(960,720,skew,turns);
            GuideSyncTest.ok(rect.getWidth()<=224&&rect.getWidth()>=223&&rect.getHeight()>130&&rect.getHeight()<205);
        }
        for(var badPoints:List.of(new float[8],new float[]{0,0,1,1,1,0,0,1},
                new float[]{0,0,1,0,1,1,0,Float.NaN},new float[]{0,0,1.1f,0,1,1,0,1},
                new float[]{0,0,0.001f,0,1,1,0,1},new float[7])){
            GuideSyncTest.rejects(()->sheets.cropPlan(960,720,badPoints,0));
        }
        GuideSyncTest.rejects(()->sheets.cropPlan(4096,4096,corners,0));
        GuideSyncTest.rejects(()->sheets.cropPlan(100,100,corners,4));
        int[] pale=new int[40*36];
        Arrays.fill(pale,0xffffffff);
        GuideSyncTest.ok(!sheets.quality(40,36,pale).getEdge());
        pale[41]=0x00ffffff;
        GuideSyncTest.ok(sheets.quality(40,36,pale).getEdge());
        Arrays.fill(pale,0x00000000);
        for(int y=4;y<32;y++)Arrays.fill(pale,y*40+4,y*40+35,0xffffffff);
        GuideSyncTest.ok(!sheets.quality(40,36,pale).getEdge()&&!sheets.quality(40,36,pale).getEmpty());
        int[] pair=new int[120*60];
        for(int y=10;y<45;y++)Arrays.fill(pair,y*120+15,y*120+45,0xff113355);
        GuideSyncTest.ok(!sheets.quality(120,60,pair).getSeparated());
        for(int y=10;y<45;y++)Arrays.fill(pair,y*120+78,y*120+108,0xff113355);
        GuideSyncTest.ok(sheets.quality(120,60,pair).getSeparated());
        var changed=corners.clone();changed[0]=0.05f;
        GuideSyncTest.ok(!sheets.adjusted(corners,corners.clone(),0,false));
        GuideSyncTest.ok(sheets.adjusted(corners,changed,0,false));
        GuideSyncTest.ok(sheets.adjusted(corners,corners.clone(),1,false));
        GuideSyncTest.ok(sheets.adjusted(corners,corners.clone(),0,true));
        var adjusted=new SheetReview.Candidate("tea",data,digest,"čaj","чай","Čaj.","Чай.",false,true);
        var counts=sheets.counts(List.of(sample,sample,adjusted));
        GuideSyncTest.ok(counts.getFirst()==2&&counts.getSecond()==1);
        var bad=new SheetReview.Candidate("bad","AQ==","e".repeat(64),"","","","",false);
        GuideSyncTest.rejects(()->sheets.save(db,owner,0,Set.of("tea"),List.of(sample,bad)));
        GuideSyncTest.ok(db.list(owner,"content").isEmpty()&&db.list(owner,"state").isEmpty());
        var remaining=new java.util.concurrent.atomic.AtomicInteger(1);
        GuideSyncTest.rejects(()->sheets.save(db,owner,0,Set.of("tea"),List.of(sample),()->remaining.getAndDecrement()>0));
        GuideSyncTest.ok(db.list(owner,"content").isEmpty()&&db.list(owner,"state").isEmpty());
        var untilCommit=new java.util.concurrent.atomic.AtomicInteger(2);
        GuideSyncTest.rejects(()->sheets.save(db,owner,0,Set.of("tea"),List.of(sample),()->untilCommit.getAndDecrement()>0));
        GuideSyncTest.ok(db.list(owner,"content").isEmpty()&&db.list(owner,"state").isEmpty());
        var reviewed=List.of("tea:čaj:чай","cup:skodelica:чашка");
        GuideSyncTest.ok(sheets.verifiedLinks(reviewed,List.of("cup:cup","tea:čaj:чай"),Set.of("tea"),v->v.split(":")[0]).equals(Set.of("tea")));
        for(var newCatalog:List.of(List.of("tea:čaj:вода"),List.of("tea:voda:чай"),List.of("cup:čaj:чай"),
                List.of("tea:čaj:чай","tea:čaj:чай"))){
            GuideSyncTest.rejects(()->sheets.verifiedLinks(reviewed,newCatalog,Set.of("tea"),v->v.split(":")[0]));
        }
        long rev=sheets.save(db,owner,0,Set.of("tea"),List.of(sample));
        GuideSyncTest.rejects(()->sheets.save(db,owner,0,Set.of("tea"),List.of(sample)));
        GuideSyncTest.rejects(()->sheets.save(db,owner,rev,Set.of("tea"),List.of(sample,sample)));
        GuideSyncTest.rejects(()->sheets.undo(db,owner,rev,()->false));
        GuideSyncTest.ok(db.record(owner,"state","sheet_review").getValue().getJSONArray("entries").length()==1);
        sheets.undo(db,owner,rev);
        GuideSyncTest.ok(db.record(owner,"state","sheet_review").getValue().getJSONArray("entries").isEmpty());
        GuideSyncTest.ok(db.list(owner,"sync").isEmpty());
        var many=new ArrayList<SheetReview.Candidate>();
        var ids=new HashSet<String>();
        for(int i=0;i<25;i++){
            String meaning="synthetic_"+i;ids.add(meaning);
            many.add(new SheetReview.Candidate(meaning,data,digest,"Slika","Зображення","Slika.","Зображення.",false));
        }
        var fresh=UUID.randomUUID().toString();
        long first=sheets.save(db,fresh,0,ids,many.subList(0,24));
        var firstPage=db.record(fresh,"state","sheet_review").getValue().getJSONArray("entries");
        String initial=firstPage.getString(0);
        long second=sheets.save(db,fresh,first,ids,many.subList(24,25));
        var allPages=db.record(fresh,"state","sheet_review").getValue().getJSONArray("entries");
        GuideSyncTest.ok(allPages.length()==25 && allPages.getString(1).equals(initial));
        long correction=sheets.save(db,fresh,second,ids,many.subList(0,1));
        var amended=db.record(fresh,"state","sheet_review").getValue().getJSONArray("entries");
        GuideSyncTest.ok(amended.length()==25&&!initial.equals(amended.getString(0)));
        var priorRecord=db.record(fresh,"content",initial);
        var brokenEntry=priorRecord.getValue().put("hash","0".repeat(64));
        db.put(fresh,"content",initial,priorRecord.getRevision(),brokenEntry);
        GuideSyncTest.rejects(()->sheets.undo(db,fresh,correction));
        GuideSyncTest.ok(db.record(fresh,"state","sheet_review").getRevision()==correction);
        db.put(fresh,"content",initial,priorRecord.getRevision()+1,priorRecord.getValue());
        var untilUndo=new java.util.concurrent.atomic.AtomicInteger(2+allPages.length());
        GuideSyncTest.rejects(()->sheets.undo(db,fresh,correction,()->untilUndo.getAndDecrement()>0));
        GuideSyncTest.ok(db.record(fresh,"state","sheet_review").getRevision()==correction);
        sheets.undo(db,fresh,correction);
        GuideSyncTest.ok(db.record(fresh,"state","sheet_review").getValue().getJSONArray("entries").toString().equals(allPages.toString()));
        GuideSyncTest.ok(db.list(fresh,"sync").isEmpty());
        var afterUndo=db.record(fresh,"state","sheet_review");
        var previous=db.record(fresh,"content",initial);
        db.put(fresh,"content",initial,previous.getRevision(),previous.getValue().put("hash","0".repeat(64)));
        int unchanged=db.list(fresh,"content").size();
        GuideSyncTest.rejects(()->sheets.save(db,fresh,afterUndo.getRevision(),ids,many.subList(0,1)));
        GuideSyncTest.ok(db.record(fresh,"state","sheet_review").getRevision()==afterUndo.getRevision()
            &&db.list(fresh,"content").size()==unchanged);
        var sets=LessonCollections.INSTANCE;
        GuideSyncTest.ok(sets.photoSample(-1,30)==null && sets.photoSample(8000,8000)==null);
        GuideSyncTest.ok(sets.photoSample(240,360)==1 && sets.photoSample(4000,3000)==8);
        GuideSyncTest.ok(sets.photoSample(769,100)==2 && sets.photoSample(900,16001)==null);
        for(int size=2;size<=6;size++){
            for(int start=0;start<size;start++)for(int round=0;round<10;round++){
                int target=(start+round+1)%size;
                int prompt=sets.sequencePrompt(size,target);
                GuideSyncTest.ok(prompt==(start+round)%size && prompt!=target);
            }
        }
        GuideSyncTest.rejects(()->sets.sequencePrompt(0,0));
        GuideSyncTest.rejects(()->sets.sequencePrompt(4,-1));
        for(int count=2;count<=4;count++){
            for(int missing=-1;missing<count;missing++){
                var barrier=new LessonCollections.Presentation(44,count);
                for(int slot=count-1;slot>=0;slot--){
                    GuideSyncTest.ok(!barrier.ready(44) && !barrier.loaded(43,slot,true));
                    GuideSyncTest.ok(barrier.loaded(44,slot,slot!=missing)==(slot==0&&missing==-1));
                    GuideSyncTest.ok(!barrier.loaded(44,slot,true));
                }
                GuideSyncTest.ok(!barrier.ready(45)&&barrier.ready(44)==(missing==-1));
            }
        }
        int optionsStart=GuideSyncTest.checks;
        for(int old=2;old<=6;old++){
            var listed=sets.settingsOptions(old);
            GuideSyncTest.ok(listed.equals(old>3?List.of(2,3,old):List.of(2,3)));
            GuideSyncTest.ok(listed.get(listed.indexOf(old))==old);
            for(int limit=2;limit<=6;limit++){
                GuideSyncTest.ok(sets.visibleCount(old,limit)==Math.min(Math.min(old,limit),3));
            }
        }
        GuideSyncTest.rejects(()->sets.settingsOptions(1));
        GuideSyncTest.rejects(()->sets.settingsOptions(7));
        System.out.println("Lesson limits and retention OK "+(GuideSyncTest.checks-optionsStart)+" checks");
        var all=LearningCatalog.INSTANCE.getCategories();
        sets.set(owner,List.of("personal","objects","objects"));
        GuideSyncTest.ok(sets.groups(owner,List.of("objects")).get("custom").equals(List.of("objects")));
        GuideSyncTest.ok(!sets.groups("other",all).containsKey("custom"));
        sets.clear();
        GuideSyncTest.ok(!sets.groups(owner,all).containsKey("custom"));
        var shown=new ArrayList<String>();
        for(int page=0;page*3<all.size();page++){
            var items=sets.window(all,page);GuideSyncTest.ok(items.size()<=3);shown.addAll(items);
        }
        GuideSyncTest.ok(shown.equals(all));
        for(var category:all){
            var options=sets.modes(category,2);
            var visited=new ArrayList<String>();int start=0;
            do{
                visited.addAll(sets.window(options,start));
                start=sets.nextPage(options.size(),start);
            }while(start!=0 && visited.size()<=options.size());
            GuideSyncTest.ok(visited.equals(options) && !options.isEmpty());
            GuideSyncTest.ok(options.contains("object_photo")==category.equals("personal"));
        }
        GuideSyncTest.ok(!sets.modes("personal",1).contains("object_photo"));
        GuideSyncTest.ok(sets.modes("sequence",0).equals(List.of("sequence_next")));
        var valid=LearningCatalog.INSTANCE.getObjects().get(0);
        var label=new org.json.JSONObject().put("reference",valid.getId()).put("sl","Vaja");
        var a=LearningCatalog.INSTANCE.personal("a",label);
        var duplicate=LearningCatalog.INSTANCE.personal("b",label);
        var missing=LearningCatalog.INSTANCE.personal("c",label.put("reference","unknown"));
        GuideSyncTest.ok(sets.matchingPhotos(List.of(a,duplicate,missing)).equals(List.of(a)));
        var oldOrder=List.of("a","b","c","d","e","f");
        for(int n=2;n<=6;n++){
            var original=oldOrder.subList(0,n);
            for(String target:original){
                var visible=sets.resumedIds(original,target);
                GuideSyncTest.ok(visible.size()==Math.min(3,n)&&visible.contains(target)
                    &&original.stream().filter(visible::contains).toList().equals(visible)
                    &&sets.resumedIds(visible,target).equals(visible));
            }
        }
        for(var invalid:List.of(List.of("a"),List.of("a","b","b"),List.of("b","c"),List.of("a"," "))){
            GuideSyncTest.rejects(()->sets.resumedIds(invalid,"a"));
        }
        GuideSyncTest.rejects(()->sets.nextPage(3,1));
        GuideSyncTest.rejects(()->sets.set(owner,List.of("unknown")));
        System.out.println("SheetReview 100 sampled motifs, bounded proposals="+exact+", needs review="+review+", clipped flagged="+clipped+"; collections="+shown.size());
    }
}
