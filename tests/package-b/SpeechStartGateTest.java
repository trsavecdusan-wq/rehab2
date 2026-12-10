import com.rehab2.calls.SpeechStartGate;
import java.util.*;

public final class SpeechStartGateTest {
    static int checks;
    static void check(boolean yes) { checks++; if (!yes) throw new AssertionError("check " + checks); }
    public static void main(String[] args) {
        List<String> events=new ArrayList<>();
        SpeechStartGate gate=new SpeechStartGate(new SpeechStartGate.Driver(){
            public void prepare(long t){events.add("prepare:"+t);}
            public void release(long t){events.add("release:"+t);}
        });
        List<Boolean> first=new ArrayList<>(),second=new ArrayList<>();
        long a=gate.begin(first::add);check(first.isEmpty());check(gate.isPending(a));
        long b=gate.begin(second::add);check(first.equals(List.of(false)));check(second.isEmpty());
        gate.acknowledge(a,true);check(second.isEmpty()); // Late WebView acknowledgement.
        gate.acknowledge(b,true);gate.acknowledge(b,true);check(second.equals(List.of(true)));
        check(!gate.isPending(b));gate.cancel();check(events.get(events.size()-1).equals("release:"+b));
        for(int i=0;i<1000;i++){
            List<Boolean> reply=new ArrayList<>();long token=gate.begin(reply::add);
            check(reply.isEmpty());gate.cancel();gate.acknowledge(token,true);
            check(reply.equals(List.of(false)));check(!gate.isPending(token));
        }
        List<Boolean> failure=new ArrayList<>();long t=gate.begin(failure::add);
        gate.acknowledge(t,false);gate.acknowledge(t,true);
        check(failure.equals(List.of(false)));check(events.get(events.size()-1).equals("release:"+t));
        // A callback that starts a new selection must not be overwritten by its caller.
        List<Boolean> newest=new ArrayList<>();long[] newestToken={0};
        gate.begin(ok->{if(!ok)newestToken[0]=gate.begin(newest::add);});
        List<Boolean> superseded=new ArrayList<>();gate.begin(superseded::add);
        check(superseded.equals(List.of(false)));check(gate.isPending(newestToken[0]));
        gate.acknowledge(newestToken[0],true);check(newest.equals(List.of(true)));
        System.out.println("SpeechStartGate: "+checks+" checks passed");
    }
}
