import com.rehab2.aac.*;
import kotlin.Unit;
import java.util.*;

class CaptureVisibilityTest extends GuideSyncTest {
    static void run(){
        for(int mask=0;mask<64;mask++) {
            boolean allowed=CaptureVisibility.INSTANCE.permits((mask&1)>0,(mask&2)>0,(mask&4)>0,
                    (mask&8)>0,(mask&16)>0,(mask&32)>0);
            ok(allowed==(mask==31));
        }
        // Different calls can compare equal. Completion removes just that instance.
        Object a=new String("synthetic"),b=new String("synthetic"),done=new Object(),late=new Object();
        var stopped=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        class Window {
            final CaptureTransfers<Object> calls=new CaptureTransfers<>(this::cancel);
            Unit cancel(Object item) {
                ok(stopped.add(item));
                if(item==a){
                    calls.begin(late);
                    throw new IllegalStateException("synthetic failure");
                }
                return Unit.INSTANCE;
            }
        }
        var registry=new Window().calls;
        registry.begin(a);registry.begin(b);registry.begin(done);registry.end(done);
        registry.stop();
        ok(stopped.size()==2 && stopped.contains(a) && stopped.contains(b));
        registry.end(b);registry.stop();registry.stop();
        ok(stopped.size()==3 && stopped.contains(late) && !stopped.contains(done));
    }
}
