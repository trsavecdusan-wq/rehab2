import com.rehab2.calls.PhoneStartPolicy;
public final class PhoneStartPolicyTest {
    public static void main(String[] args) {
        String id="a".repeat(48),other="b".repeat(48);int n=0;
        for(boolean binding:new boolean[]{false,true})for(boolean current:new boolean[]{false,true})for(String active:new String[]{null,id,other}){
            PhoneStartPolicy.Action expected=!binding?PhoneStartPolicy.Action.IGNORE:id.equals(active)?PhoneStartPolicy.Action.KEEP_ACTIVE:current&&active==null?PhoneStartPolicy.Action.OPEN:PhoneStartPolicy.Action.END_STALE;
            if(PhoneStartPolicy.INSTANCE.decide(id,binding,current,active)!=expected)throw new AssertionError("Late start/credential/lifecycle collision");n++;
        }
        for(String invalid:new String[]{"","secret","a".repeat(47),"A".repeat(48),id+"\n"}){
            if(PhoneStartPolicy.INSTANCE.decide(invalid,true,true,null)!=PhoneStartPolicy.Action.IGNORE)throw new AssertionError("Invalid call id accepted");n++;
        }
        System.out.println("VERIFIED "+n+" phone start decisions: visible start, page change, pause, active adoption, different call and changed binding");
    }
}
