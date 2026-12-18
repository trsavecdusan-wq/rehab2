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
        System.out.println("ReportClock OK");
    }
}
