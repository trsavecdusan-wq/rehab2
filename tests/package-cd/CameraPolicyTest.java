import com.rehab2.camera.*;
import java.util.*;
public class CameraPolicyTest {
    static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    static class Client implements CameraArbiter.Client {
        int starts,stops;long token;Runnable released;
        public void granted(long t){token=t;starts++;}
        public void revoked(long t,Runnable r){check(t==token);stops++;released=r;}
    }
    public static void main(String[] args) {
        for(int i=0;i<100;i++) {
            CameraArbiter a=new CameraArbiter(); Client ai=new Client(),mirror=new Client(),call=new Client();
            CameraArbiter.Ticket observation=a.request(10,ai);a.reconcile();check(ai.starts==1);
            CameraArbiter.Ticket m=a.request(20,mirror);a.reconcile();check(ai.stops==1&&mirror.starts==0);
            Runnable old=ai.released;old.run();check(mirror.starts==1&&m.active(mirror.token));
            CameraArbiter.Ticket c=a.request(100,call);a.reconcile();check(!m.active(mirror.token)&&call.starts==0);
            mirror.released.run();check(call.starts==1);old.run();check(call.starts==1&&c.active(call.token));
            observation.cancel();c.cancel();check(mirror.starts==1);call.released.run();check(mirror.starts==2);
            m.cancel();mirror.released.run();check(ai.starts==1); // disabled AI never resumes
        }
        MirrorPolicy p=new MirrorPolicy();
        for(int i=0;i<100;i++) {
            long open=p.open();check(p.isFront());long rear=p.switchLens();check(!p.isFront());
            check(!p.returnToFront(open));check(p.returnToFront(rear));check(p.isFront());
            long older=p.switchLens();p.close();p.open();check(!p.returnToFront(older));p.close();check(!p.current(p.generation()));
        }
        CameraArbiter a=new CameraArbiter();Client one=new Client(),cancelled=new Client();
        a.request(20,one);a.reconcile();CameraArbiter.Ticket wait=a.request(100,cancelled);a.reconcile();wait.cancel();
        one.released.run();check(cancelled.starts==0&&one.starts==2);
        check(MirrorPolicy.validDelay(0)&&MirrorPolicy.validDelay(30)&&!MirrorPolicy.validDelay(-1)&&!MirrorPolicy.validDelay(3600));
        System.out.println("VERIFIED: "+checks+" camera ownership/timer checks; 100 lease cycles and 100 lens/timer cycles. Hardware not simulated.");
    }
}
