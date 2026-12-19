import com.rehab2.security.AdminWindow;

final class AdminWindowTest extends GuideSyncTest {
    static void run(){
        var w=new AdminWindow();
        ok(!w.getUsable() && !w.requestOwner(0));
        w.resume();
        long first=w.work();
        ok(!w.getCanSubmit() && !w.requestOwner(0));
        ok(w.finish(first) && !w.finish(first));
        long next=w.work();
        ok(!w.finish(first) && w.finish(next));
        long inFlight=w.work();
        w.pause();w.resume();
        ok(!w.finish(inFlight) && !w.getUsable() && !w.requestOwner(4));
        for(boolean beforeResume:new boolean[]{false,true}){
            var prompt=new AdminWindow();
            prompt.resume();
            ok(!prompt.returned(true,100) && prompt.requestOwner(100));
            prompt.pause();
            if(!beforeResume)prompt.resume();
            ok(prompt.returned(true,200) && !prompt.returned(true,210));
            if(beforeResume){
                ok(!prompt.takeOwner(220) && !prompt.getCanSubmit());
                prompt.resume();
            }
            ok(prompt.takeOwner(230) && !prompt.takeOwner(230) && prompt.getCanSubmit());
            prompt.pause();prompt.resume();ok(!prompt.getUsable());
        }
        for(long now:new long[]{10,300201}){
            var stale=new AdminWindow();stale.resume();
            ok(stale.requestOwner(200));
            stale.pause();ok(!stale.returned(true,now));
            stale.resume();ok(!stale.getUsable() && !stale.takeOwner(now));
        }
        var cancel=new AdminWindow();cancel.resume();
        ok(cancel.requestOwner(50) && !cancel.returned(false,60) && !cancel.getUsable());
        var late=new AdminWindow();late.resume();
        ok(late.requestOwner(100));late.pause();
        ok(late.returned(true,120));late.resume();
        ok(!late.takeOwner(300101) && !late.getUsable());
        var closed=new AdminWindow();closed.resume();
        ok(closed.requestOwner(100));closed.close();closed.resume();
        ok(!closed.returned(true,110) && !closed.getUsable());
        System.out.println("PASS stale administrator UI callbacks, explicit Android owner return and cancellation");
    }
}
