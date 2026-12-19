import com.rehab2.aac.WakePlan;

class WakePlanTest extends GuideSyncTest {
    static void run(){
        for(int mask=0;mask<32;mask++){
            boolean recovery=(mask&1)>0,peer=(mask&2)>0,reports=(mask&4)>0,profile=(mask&8)>0,same=(mask&16)>0;
            WakePlan plan=WakePlan.Companion.choose(recovery,peer,reports,profile);
            int[] used={0,0};
            plan.execute(()->same,()->{used[0]++;return kotlin.Unit.INSTANCE;},
                ()->{used[1]++;return kotlin.Unit.INSTANCE;});
            boolean blocked=!same||recovery||peer;
            ok(used[1]==(!blocked&&reports?1:0));
            ok(used[0]==(!blocked&&profile&&!reports?1:0));
        }
    }
}
