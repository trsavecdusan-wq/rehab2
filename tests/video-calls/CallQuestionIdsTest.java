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
        System.out.println("PASS: 6 isolated call question fixtures");
    }
}
