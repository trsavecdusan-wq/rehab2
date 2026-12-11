import com.rehab2.aac.*;
import java.nio.file.Path;
import java.util.*;
import org.json.*;

public final class CompositionLanguageTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    private static List<AacItem> icons(String ids) {
        List<AacItem> result=new ArrayList<>();
        for(String id:ids.split(","))result.add(DraftContent.INSTANCE.toItem(new JSONObject().put("id",id).put("labelSl",id)));
        return result;
    }
    public static void main(String[] args)throws Exception {
        LoadLanguagePacks.initialize(Path.of(args[0]));
        String[][] natural={
            {"help","Prosim, pomagajte mi.","Будь ласка, допоможіть мені."},
            {"no_understand","Ne razumem.","Я не розумію."},
            {"yes","Da.","Так."},{"no","Ne.","Ні."},
            {"want,cold_water,sparkling_water","Rada bi mrzlo gazirano vodo.","Я хочу холодної газованої води."},
            {"want,warm_water,non_sparkling_water","Rada bi toplo negazirano vodo.","Я хочу теплої негазованої води."},
            {"want,tea","Rada bi čaj.","Я хочу чаю."},
            {"want,food","Rada bi jedla.","Я хочу їсти."},
            {"pain,head","Boli me glava.","У мене болить голова."},
            {"care,diaper","Prosim, zamenjajte mi plenico.","Будь ласка, змініть мені підгузок."},
            {"care,dressing","Prosim, pomagajte mi pri oblačenju.","Будь ласка, допоможіть мені одягнутися."},
            {"go,home","Rad bi šel domov.","Я хочу піти додому."}
        };
        for(String[] row:natural)for(int n=1;n<=2;n++) {
            String language=n==1?"sl":"uk";
            check(AacNaturalSentenceBuilder.INSTANCE.buildSentence(Arrays.asList(row[0].split(",")),language).equals(row[n]),"Natural composition mismatch: "+row[0]+"/"+language);
        }
        String[][] wc={
            {"wc_wet","Mokra sem.","Я мокра."},
            {"wc_wet_and_dirty,wc_pain","Mokra in umazana sem. Boli me.","Я мокра й брудна. Мені боляче."},
            {"wc_diaper_change,wc_please,wc_now","Prosim, takoj potrebujem menjavo plenice.","Будь ласка, мені потрібно негайно змінити підгузок."},
            {"wc_diaper_change,wc_very_urgent","Zelo nujno potrebujem menjavo plenice.","Мені вкрай терміново потрібно змінити підгузок."},
            {"wc_very_urgent,wc_blood","Zelo nujno, vidim kri.","Вкрай терміново: я бачу кров."},
            {"wc_call_nurse","Prosim, pokličite medicinsko sestro.","Будь ласка, покличте медсестру."}
        };
        for(String[] row:wc)for(int n=1;n<=2;n++)check(AacWcV1SentenceBuilder.INSTANCE.buildSentence(icons(row[0]),n==1?"sl":"uk").equals(row[n]),"WC composition mismatch: "+row[0]);
        check(AacNaturalSentenceBuilder.INSTANCE.buildSentence(Arrays.asList("want","unknown"),"uk").isEmpty(),"Stable IDs spoken as UK");
        check(AacNaturalSentenceBuilder.INSTANCE.buildSentence(Arrays.asList("go","home"),"de").isEmpty(),"Unsupported language spoken as SL");
        check(AacWcV1SentenceBuilder.INSTANCE.buildSentence(icons("wc_wet"),"de").isEmpty(),"Unsupported WC language spoken as SL");
        check(AacNaturalSentenceBuilder.INSTANCE.buildSentence(Arrays.asList("Moj izvirnik {name}")).equals("Moj izvirnik {name}."),"Legacy source fallback interpolated or replaced");
        Locale previous=Locale.getDefault();try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            check(AacNaturalSentenceBuilder.INSTANCE.buildSentence(Arrays.asList("PAIN","HEAD"),"uk").equals("У мене болить голова."),"Device locale changed semantic IDs");
        } finally {Locale.setDefault(previous);}
        System.out.println("PASS: "+checks+" multilingual composition, original fallback and stable token checks");
    }
}
