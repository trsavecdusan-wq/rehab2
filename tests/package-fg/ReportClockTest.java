import com.rehab2.aac.ReportClock;
import java.time.ZonedDateTime;
import java.util.TimeZone;

public final class ReportClockTest {
    static long ms(String iso) {return ZonedDateTime.parse(iso).toInstant().toEpochMilli();}
    static void expect(boolean ok) { if(!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        TimeZone z = TimeZone.getTimeZone("Europe/Ljubljana");
        long start=ms("2026-03-28T11:00+01:00"), end=ms("2026-03-29T22:00+02:00");
        long t=ReportClock.next(start,end,"10:00, 13:15,13:15",false,z);
        expect(t==ms("2026-03-28T13:15+01:00"));
        expect(ReportClock.next(t,end,"10:00,13:15",false,z)==ms("2026-03-29T10:00+02:00"));
        expect(ReportClock.next(start,end,"21:15",true,z)==ms("2026-03-29T21:15+02:00"));
        expect(ReportClock.next(0,end,"20:00",true,z)==0);
        expect(ReportClock.next(end,end,"20:00",true,z)==0);
        long fall=ms("2026-10-25T04:30+01:00");
        long first=ReportClock.next(ms("2026-10-24T17:00+02:00"),fall,"02:30",false,z);
        expect(first>0 && ReportClock.next(first,fall,"02:30",false,z)==0);
        for(String bad:new String[]{"25:00","10:64","1:30","20:00,","03:15,03:16"}) {
            try { ReportClock.parse(bad,1); throw new AssertionError(); }
            catch(IllegalArgumentException expected){}
        }
        java.util.List<String> a=java.util.Collections.singletonList("a");
        java.util.List<String> b=java.util.Collections.singletonList("b");
        expect(ReportClock.permits(true,true,true,a,a));
        expect(!ReportClock.permits(true,false,true,a,a));
        expect(!ReportClock.permits(true,true,true,a,b));
        expect(!ReportClock.permits(false,true,false,a,a));
        expect(ReportClock.permits(true,false,false,a,a));
        expect(!ReportClock.expired(end,start,true,0));
        expect(ReportClock.expired(end,start,false,0));
        expect(ReportClock.expired(end,start,true,start));
        expect(!ReportClock.expired(end,start,true,end-1000));
        expect(ReportClock.expired(end+8L*86400000,start,true,0));
        // Delayed worker, crash between outbox write and watermark, then one
        // delivery per slot without overlapping intervals or pre-consent data.
        long prev=start;
        for(String iso:new String[]{"2026-03-28T13:15+01:00","2026-03-29T10:00+02:00","2026-03-29T13:15+02:00"}){
            long[] w=ReportClock.window(start,prev,end,"10:00,13:15",false,z);
            expect(w.length==2 && w[0]==prev && w[1]==ms(iso));
            expect(java.util.Arrays.equals(w,ReportClock.window(start,prev,end,"10:00,13:15",false,z)));
            prev=w[1];
        }
        expect(ReportClock.window(start,prev,end,"10:00,13:15",false,z).length==0);
        expect(ReportClock.window(0,prev,end,"10:00",false,z).length==0);
        expect(ReportClock.window(start,prev,start+1,"10:00",false,z).length==0);
        long sunday=ms("2026-10-18T20:30+02:00"), close=ms("2026-10-25T20:30+01:00");
        long[] week=ReportClock.window(sunday,0,close,"20:30",true,z);
        expect(week.length==2 && week[0]==sunday && week[1]==close && close-sunday==169*3600000L);
        expect(java.util.Arrays.equals(week,ReportClock.window(sunday,0,close+3600000L,"20:30",true,z)));
        expect(ReportClock.window(sunday,close,close+1234,"20:30",true,z).length==0);
        expect(ReportClock.window(close-500,sunday,close,"20:30",true,z)[0]==close-500);
        System.out.println("ReportClock OK");
    }
}
