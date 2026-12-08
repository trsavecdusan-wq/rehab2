import com.rehab2.calls.MissedCallPolicy;
import com.rehab2.calls.MissedCallPolicy.Entry;
import java.util.*;

public class MissedCallPolicyTest {
    static Entry call(String id,String contact,String caller,String outcome,long time){return new Entry(id,contact,caller,outcome,time);}
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        List<Entry> rows=new ArrayList<>(Arrays.asList(
            call("old","C","peer","missed",99),call("1","A","peer","missed",101),
            call("2","A","peer","missed",102),call("3","B","peer","missed",103),
            call("4","D","peer","declined",104),call("5","E","peer","ended",105)));
        List<Entry> visible=MissedCallPolicy.reminders(rows,"patient",100);
        check(visible.size()==2 && visible.get(0).contact.equals("B") && visible.get(1).id.equals("2"));
        rows.add(call("6","A","patient","ringing",106)); // return attempt clears only A
        visible=MissedCallPolicy.reminders(rows,"patient",100);
        check(visible.size()==1 && visible.get(0).contact.equals("B"));
        rows.add(call("7","A","peer","missed",107)); // a later incoming call is new
        check(MissedCallPolicy.reminders(rows,"patient",100).size()==2);
        check(MissedCallPolicy.reminders(rows,"patient",108).isEmpty()); // midnight
        check(rows.size()==8); // reminders never erase history
        check(MissedCallPolicy.ROTATION_MS==8000);
        check(MissedCallPolicy.reminders(Arrays.asList(call("p","A","patient","missed",110)),"peer",100).size()==1);
        System.out.println("Missed-call reminder policy: 8 checks passed");
    }
}
