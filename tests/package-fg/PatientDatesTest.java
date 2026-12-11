import com.rehab2.patient.PatientDates;
import com.rehab2.settings.L10n;
import com.rehab2.aac.PatientProfileSettings;
import java.util.*;
import java.nio.file.Path;

/** Fixed clocks and synthetic dates; no writes to patient data. */
public final class PatientDatesTest {
    static int checks;
    static final PatientDates D=PatientDates.INSTANCE;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static void age(String birth,String reference,Integer expected){check(Objects.equals(D.age(birth,reference),expected),birth+" at "+reference);}
    static void rejected(Runnable action){boolean rejected=false;try{action.run();}catch(IllegalArgumentException ex){rejected=true;}check(rejected,"Invalid interval accepted");}
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        age("1990-12-11","2026-12-10",35);age("1990-12-11","2026-12-11",36);age("1990-12-11","2026-12-12",36);
        age("11. 12. 1990","2026-12-11",36);age("11.12.1990","2026-12-11",36);
        age("2000-02-29","2025-02-28",24);age("2000-02-29","2025-03-01",25);
        age("2000-02-29","2024-02-28",23);age("2000-02-29","2024-02-29",24);
        age("2000-12-31","2026-01-01",25);age("2000-01-01","2026-01-01",26);
        for(String invalid:new String[]{"","42","01/02/1990","unknown","1990","2026-02-29","1900-02-29","0000-01-01","2027-01-01"," 1990-12-11","1990-12-11 ","31. 4. 1990"})age(invalid,"2026-12-11",null);
        age("2026-12-11","2026-12-11",0);age("2026-12-12","2026-12-11",null);age("1990-12-11","bad",null);
        age("1989-12-11","2026-12-11",37); // explicit source correction, no stale stored age
        for(int year=2001;year<=2100;year++){
            age("2000-02-29",year+"-02-28",year-2001);
            age("2000-02-29",year+"-03-01",year-2000);
        }
        long boundary=java.time.Instant.parse("2026-12-10T23:00:00Z").toEpochMilli();
        for(String zone:new String[]{"Europe/Ljubljana","Europe/Kyiv","America/New_York","Pacific/Kiritimati"}){
            TimeZone tz=TimeZone.getTimeZone(zone);
            String reference=D.today(boundary,tz);
            int expected=zone.equals("America/New_York")?35:36;
            age("1990-12-11",reference,expected);
        }
        TimeZone lj=TimeZone.getTimeZone("Europe/Ljubljana");
        age("1990-12-11",D.today(boundary-1,lj),35);age("1990-12-11",D.today(boundary,lj),36);
        check(D.daysBetween("2026-03-28","2026-03-30")==2,"DST changed calendar days");
        var dates=com.rehab2.settings.ReportDates.INSTANCE;
        for(String[] item:new String[][]{{"2026-03-29","Europe/Ljubljana","23"},{"2026-10-25","Europe/Ljubljana","25"},{"2018-11-04","America/Sao_Paulo","23"},{"2015-11-01","America/Havana","25"},{"2011-12-29","Pacific/Apia","24"},{"2026-12-11","Pacific/Kiritimati","24"}}) {
            TimeZone zone=TimeZone.getTimeZone(item[1]);long start=dates.calendarDay(item[0],zone),end=dates.dayEnd(start,zone);
            check(D.today(start,zone).equals(item[0]),"Calendar selection changed civil date");
            check(end-start+1==Long.parseLong(item[2])*3600000L,"Calendar-selected range has wrong DST duration: "+Arrays.toString(item));
            check(D.today(end,zone).equals(item[0]),"Calendar-selected end includes another day");
        }
        rejected(()->dates.calendarDay("2011-12-30",TimeZone.getTimeZone("Pacific/Apia")));
        rejected(()->dates.calendarDay("",lj));rejected(()->dates.calendarDay("2026-02-29",lj));
        // Independent java.time oracle on the JVM, while app code remains API 21 compatible.
        for(String zoneId:java.time.ZoneId.getAvailableZoneIds()) {
            var zone=java.time.ZoneId.of(zoneId);var tz=TimeZone.getTimeZone(zone);
            for(String date:new String[]{"2026-03-29","2026-10-25","2026-11-01","2018-11-04","2011-12-29","2011-12-31"}) {
                var civil=java.time.LocalDate.parse(date);long expected=civil.atStartOfDay(zone).toInstant().toEpochMilli();
                if(!D.today(expected,tz).equals(date))continue;
                long actual=dates.calendarDay(date,tz);
                check(actual==expected,"Day start disagrees with time-zone rules: "+zoneId+" "+date);
                check(dates.dayStart(actual+3600000,tz)==actual,"First repeated hour omitted: "+zoneId+" "+date);
                check(dates.dayEnd(actual,tz)==civil.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1,"Day end disagrees with time-zone rules: "+zoneId+" "+date);
            }
        }
        check(D.daysBetween("2026-10-24","2026-10-26")==2,"Autumn DST changed calendar days");
        check(D.daysBetween("2026-12-10","2026-12-09")==null,"Reversed period");
        check(D.daysBetween("2026-12-10","2026-12-12")==2,"Future planned end rejected");
        List<PatientDates.Period> periods=Arrays.asList(new PatientDates.Period("2026-01-01","2026-01-11"),new PatientDates.Period("2026-01-06","2026-01-15"),new PatientDates.Period("2026-01-20",null));
        check(D.activeDays(periods,"2026-01-25")==19,"Overlaps or interruption double counted");
        check(D.activeDays(periods,"2026-01-08")==7,"Historical report included future days");
        check(D.activeDays(Collections.singletonList(new PatientDates.Period("2026-01-01","2026-01-11")),"2026-12-11")==10,"Closed duration advanced");
        check(D.activeDays(Collections.singletonList(new PatientDates.Period("2027-01-01",null)),"2026-12-11")==0,"Planned future active start");
        rejected(()->D.activeDays(Collections.singletonList(new PatientDates.Period("2026-01-11","2026-01-01")),"2026-12-11"));
        check(D.union(Arrays.asList(new PatientDates.Interval(10,30),new PatientDates.Interval(10,30),new PatientDates.Interval(20,40),new PatientDates.Interval(40,50),new PatientDates.Interval(60,70)))==50,"Concurrent/duplicate activity counted twice");
        check(D.union(Collections.emptyList())==0,"Absent records invented usage");
        rejected(()->D.union(Collections.singletonList(new PatientDates.Interval(2,1))));
        rejected(()->D.union(Collections.singletonList(new PatientDates.Interval(Long.MIN_VALUE,Long.MAX_VALUE))));
        for(String[] row:new String[][]{{"0","let","років"},{"1","leto","рік"},{"2","leti","роки"},{"3","leta","роки"},{"4","leta","роки"},{"5","let","років"},{"11","let","років"},{"12","let","років"},{"21","let","рік"},{"22","let","роки"},{"101","leto","рік"},{"102","leti","роки"}}){
            for(int i=1;i<=2;i++){String lang=i==1?"sl":"uk";check(L10n.INSTANCE.quantity("patient.years",Long.parseLong(row[0]),lang).equals(row[0]+" "+row[i]),"Age plural "+lang);}
        }
        PatientProfileSettings legacy=new PatientProfileSettings("","","FEMALE","62","","","","","","","");
        for(String[] row:new String[][]{{"0","dni","днів"},{"1","dan","день"},{"2","dneva","дні"},{"3","dni","дні"},{"4","dni","дні"},{"5","dni","днів"},{"11","dni","днів"},{"21","dni","день"},{"101","dan","день"},{"102","dneva","дні"},{"-1","dan","день"},{"-2","dneva","дні"}}){
            for(int i=1;i<=2;i++){String lang=i==1?"sl":"uk";long count=Long.parseLong(row[0]);String actual=L10n.INSTANCE.measure(count,"days",lang);check(actual.equals(L10n.INSTANCE.number(count,lang)+" "+row[i]),"Day plural "+lang+" "+row[0]+": "+actual);}
        }
        check(legacy.speechForItem("my_age","sl","2026-12-11").equals(L10n.INSTANCE.text("content.profile.empty","sl",new kotlin.Pair[0])),"Manual age substituted for unknown DOB");
        check(legacy.getAge().equals("62")&&legacy.getBirthDate().isEmpty(),"Migration invented DOB or removed original");
        System.out.println("PASS: "+checks+" reference dates, birthdays, DST, historical periods, overlaps and age language checks");
    }
}
