import com.rehab2.settings.SafeCsv;
import java.util.*;
public final class SafeCsvTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("CSV check "+checks);}
    static void bad(String value){try{SafeCsv.read(value);throw new AssertionError("Accepted malformed CSV");}catch(IllegalArgumentException expected){checks++;}}
    public static void main(String[] args){
        List<String> values=Arrays.asList("čšž ČŠŽ", "Її Іі Єє Ґґ Українська", "žena;\"привіт\"\nновий рядок", "", "=SUM(A1)", "+1", "-12.5", "@SUM(A1)", "  =formula", "'original", "\tformula", "🦋");
        for(String value:values){String encoded=SafeCsv.write(List.of(List.of(value)));check(encoded.startsWith("\ufeff\""));check(SafeCsv.read(encoded).get(0).get(0).equals(value));}
        check(SafeCsv.safe("  =formula").startsWith("'"));check(SafeCsv.plain("'hello").equals("'hello"));
        check(SafeCsv.read("a;b;\r\n").equals(List.of(List.of("a","b",""))));
        check(SafeCsv.read("\"a\";\"b\"").equals(List.of(List.of("a","b"))));
        bad("\"unterminated");bad("\"x\"junk");bad("unquoted\"quote");bad("\"zero\u0000byte\"");bad("a\u0000b");
        bad("a".repeat(4097));bad("a;".repeat(32)+"b");bad("a;".repeat(32)+"b\r\n");bad("a\n".repeat(500)+"b");bad("x".repeat(524289));
        for(int columns:new int[]{24,25,26,32}){
            List<String> wide=new ArrayList<>();for(int i=0;i<columns;i++)wide.add(i==columns-1?"=Її;čšž":"field"+i);
            check(SafeCsv.read(SafeCsv.write(List.of(wide))).equals(List.of(wide)));
            check(SafeCsv.read(String.join(";",Collections.nCopies(columns,"value"))).get(0).size()==columns);
        }
        Random random=new Random(981);String alphabet="abcčžЇї;\"\r\n=+-@' ";
        for(int i=0;i<2000;i++){List<List<String>> rows=new ArrayList<>();for(int r=0;r<1+random.nextInt(8);r++){List<String> row=new ArrayList<>();for(int col=0;col<1+random.nextInt(12);col++){StringBuilder v=new StringBuilder();for(int n=0;n<random.nextInt(60);n++)v.append(alphabet.charAt(random.nextInt(alphabet.length())));row.add(v.toString());}rows.add(row);}check(SafeCsv.read(SafeCsv.write(rows)).equals(rows));}
        System.out.println("VERIFIED SafeCsv: "+checks+" checks");
    }
}
