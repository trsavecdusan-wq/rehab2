import com.rehab2.calls.CallQuestionIds;
import java.util.*;

public final class CallQuestionIdsTest {
    static void expect(String question, List<String> expected,String... available){
        List<String> result=CallQuestionIds.INSTANCE.find(question,new HashSet<>(Arrays.asList(available)));
        if(!result.equals(expected)) throw new AssertionError(result);
    }
    public static void main(String[] args){
        expect("Kaj želiš piti?",Arrays.asList("water","tea","juice"),"tea","water","juice","coffee");
        expect("Що ти хочеш пити?",Arrays.asList("tea","juice"),"tea","juice");
        expect("Kaj želiš piti?",Collections.emptyList(),"yes","no");
        expect("Rekla je »Kaj želiš piti?«",Collections.emptyList(),"water","tea");
        expect("Ne želiš piti?",Collections.emptyList(),"water","tea","yes","no");
        expect("Želim vodo.",Collections.emptyList(),"water","tea");
        expect("Kaj boš pila?",Arrays.asList("water","coffee"),"coffee","water");
        expect("Що ти хочеш з'їсти?",Arrays.asList("soup","bread"),"soup","bread");
        expect("Kaj  želiš za kosilo?",Arrays.asList("food"),"food");
        expect("Куди підемо?",Arrays.asList("outside","shop"),"shop","outside");
        expect("Kam greva?",Arrays.asList("home","outside","room"),"shop","room","outside","home");
        expect("Ne vem, kam greva.",Collections.emptyList(),"home","outside");
        expect("Він запитав «Що тобі налити?»",Collections.emptyList(),"tea");
        System.out.println("PASS: 13 isolated call question fixtures");
    }
}
