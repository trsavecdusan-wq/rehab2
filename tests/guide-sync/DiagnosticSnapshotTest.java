import com.rehab2.calls.DiagnosticSnapshot;

class DiagnosticSnapshotTest extends GuideSyncTest {
    static void run(){
        DiagnosticSnapshot.Scope a=new DiagnosticSnapshot.Scope("syntheticA",false,4L);
        DiagnosticSnapshot report=new DiagnosticSnapshot(a,"reviewed");
        ok("reviewed".equals(report.display(a)));
        rejects(()->report.display(new DiagnosticSnapshot.Scope("syntheticB",false,4L)));
        rejects(()->report.display(new DiagnosticSnapshot.Scope("syntheticA",true,4L)));
        rejects(()->report.display(new DiagnosticSnapshot.Scope("syntheticA",false,6L)));
        rejects(()->new DiagnosticSnapshot(new DiagnosticSnapshot.Scope("syntheticA",false,5L),"test"));
        rejects(()->new DiagnosticSnapshot(new DiagnosticSnapshot.Scope("",false,4L),"test"));
        for(String event:new String[]{"REQUEST_FAILED","AUDIO_ROUTE","REMOTE_AAC_FINISHED","FINAL_REPORT_PENDING"})
            ok(event.equals(DiagnosticSnapshot.Companion.event(event)));
        for(String invalid:new String[]{"SYNTHETIC_OTHER","OTHER123","TOKEN_ABC","CALL_STATE\n",""})
            ok(DiagnosticSnapshot.Companion.event(invalid)==null);
        ok(DiagnosticSnapshot.Companion.code("error","HTTP_503"));
        ok(DiagnosticSnapshot.Companion.code("code","ICE_701"));
        ok(DiagnosticSnapshot.Companion.code("version","1.2.1092"));
        ok(!DiagnosticSnapshot.Companion.code("version","192.0.2.1"));
        ok(!DiagnosticSnapshot.Companion.code("error","123456"));
        ok(!DiagnosticSnapshot.Companion.code("stage","HTTP_400"));
    }
}
