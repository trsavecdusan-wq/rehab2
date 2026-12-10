import com.rehab2.rehabilitation.*;
import java.util.*;
public class LearningPolicyTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    static LearningPolicy.Sample sample(String owner,String lang,int help,int wrong,String outcome){return new LearningPolicy.Sample(owner,"objects_same_image",lang,2,3,wrong,help,0,outcome);}
    public static void main(String[] args){
        String a=UUID.randomUUID().toString(),b=UUID.randomUUID().toString();
        for(int i=0;i<100;i++){
            ActivitySession s=new ActivitySession(a,"activity-"+i,"uk");long suggested=s.generation();
            check(!s.resultAllowed(a,suggested));check(s.waitForChoice(a,suggested));check(!s.accept(a,suggested));
            check(!s.accept(b,s.generation()));check(s.accept(a,s.generation()));check(s.state()==ActivitySession.State.ACCEPTED);
            check(!s.resultAllowed(a,s.generation()));check(s.start(a,s.generation()));long running=s.generation();
            check(s.resultAllowed(a,running));s.incomingCall();check(s.state()==ActivitySession.State.PAUSED);check(!s.resultAllowed(a,running));
            long paused=s.generation();s.incomingCall();check(paused==s.generation());check(!s.resumeByPatient(b));check(s.resumeByPatient(a));
            check(!s.resultAllowed(a,running));check(s.resultAllowed(a,s.generation()));s.complete();long complete=s.generation();s.complete();s.stop();check(s.generation()==complete);check(!s.resultAllowed(a,complete));
        }
        ActivitySession refused=new ActivitySession(a,"refused","sl");refused.decline();long declined=refused.generation();refused.decline();check(refused.generation()==declined);check(!refused.accept(a,declined));
        ActivitySession restored=ActivitySession.restorePaused(a,"restored","uk",40);
        check(restored.state()==ActivitySession.State.PAUSED);check(!restored.resultAllowed(a,40));check(!restored.resultAllowed(a,41));
        check(!restored.resumeByPatient(b));check(restored.resumeByPatient(a));check(!restored.resultAllowed(a,41));check(restored.resultAllowed(a,42));
        var good=sample(a,"uk",0,0,"COMPLETED");var history=new ArrayList<LearningPolicy.Sample>();
        check(LearningPolicy.propose(a,good.kind,"uk",2,4,false,history).level==2);
        history.add(good);history.add(good);check(LearningPolicy.propose(a,good.kind,"uk",2,4,false,history).level==2);
        history.add(good);check(LearningPolicy.propose(a,good.kind,"uk",2,4,false,history).level==3);
        check(LearningPolicy.propose(a,good.kind,"sl",2,4,false,history).level==2);
        check(LearningPolicy.propose(b,good.kind,"uk",2,4,false,history).level==2);
        check(LearningPolicy.propose(a,good.kind,"uk",2,2,false,history).level==2);
        check(LearningPolicy.propose(a,good.kind,"uk",2,4,true,history).reason.equals("MANUAL_LEVEL"));
        history.add(sample(a,"uk",1,0,"DECLINED"));check(LearningPolicy.propose(a,good.kind,"uk",2,4,false,history).level==3);
        history.add(sample(a,"uk",1,0,"COMPLETED"));check(LearningPolicy.propose(a,good.kind,"uk",2,4,false,history).level==2);
        var difficult=List.of(new LearningPolicy.Sample(a,"letters","sl",4,1,2,1,0,"COMPLETED"),new LearningPolicy.Sample(a,"letters","sl",4,1,2,1,0,"COMPLETED"),new LearningPolicy.Sample(a,"letters","sl",4,3,0,0,0,"COMPLETED"));
        check(LearningPolicy.propose(a,"letters","sl",4,6,false,difficult).level==3);
        check(LearningPolicy.plan(List.of("letters","objects","colors"),List.of("missing","objects","objects"),2).equals(List.of("objects","letters")));
        check(LearningPolicy.plan(a,"uk",List.of("objects","letters","colors"),List.of(),3,history).equals(List.of("letters","colors","objects")));
        check(LearningPolicy.plan(b,"uk",List.of("objects","letters","colors"),List.of(),3,history).equals(List.of("objects","letters","colors")));
        check(LearningPolicy.plan(a,"sl",List.of("objects","letters","colors"),List.of(),3,history).equals(List.of("objects","letters","colors")));
        check(!LearningPolicy.canSuggest(100,0,0,0));check(!LearningPolicy.canSuggest(100,110,0,20));check(!LearningPolicy.canSuggest(100,0,200,20));check(LearningPolicy.canSuggest(100,70,0,20));
        System.out.println("VERIFIED: "+checks+" learning lifecycle, ownership, language, assistance, adaptation and suggestion checks");
    }
}
