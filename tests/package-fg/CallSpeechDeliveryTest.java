import com.rehab2.calls.CallSpeechDelivery;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class CallSpeechDeliveryTest {
    private static int n;
    private static void check(boolean value,String why){n++;if(!value)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        CallSpeechDelivery state=new CallSpeechDelivery();
        long old=state.begin(),next=state.begin();
        check(!state.claim(old),"Old selection played after new selection");
        check(state.claim(next)&&!state.claim(next),"Duplicate callback played twice");
        long pending=state.begin();state.cancel();check(!state.claim(pending),"Language/profile/end cancellation accepted stale speech");
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try{for(int i=0;i<200;i++){
            long token=state.begin();CountDownLatch start=new CountDownLatch(1);AtomicInteger heard=new AtomicInteger();
            Callable<Void> attempt=()->{start.await();if(state.claim(token))heard.incrementAndGet();return null;};
            Future<Void> timeout=pool.submit(attempt),generated=pool.submit(attempt);start.countDown();timeout.get();generated.get();
            check(heard.get()==1,"Timeout and late generated audio both played");
        }}finally{pool.shutdownNow();}
        check(!state.current(next),"An earlier delivery reactivated");
        System.out.println("VERIFIED "+n+" delivery checks: racing timeout/result, newest selection, explicit cancellation, one delivery");
    }
}
