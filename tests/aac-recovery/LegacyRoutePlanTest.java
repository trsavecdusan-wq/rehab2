import com.rehab2.aac.LegacyRoutePlan;
import java.util.*;

public class LegacyRoutePlanTest {
    static int checks;
    static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
    static LegacyRoutePlan.Node n(String id,String... children){return new LegacyRoutePlan.Node(id,List.of(children),false,true);}
    static LegacyRoutePlan.Result plan(List<LegacyRoutePlan.Node> nodes,Set<String> hidden){
        Set<String> historical=new HashSet<>();
        for(var e:LegacyRoutePlan.proposals())historical.add(e.child);
        return LegacyRoutePlan.preview(nodes,List.of("need","pogovor","i_want","feeling","wc"),hidden,historical);
    }
    public static void main(String[] args) {
        List<LegacyRoutePlan.Node> nodes=new ArrayList<>(List.of(n("need","existing"),n("existing"),n("pogovor"),n("i_want"),n("feeling"),n("wc")));
        for(LegacyRoutePlan.Edge e:LegacyRoutePlan.proposals())nodes.add(n(e.child));
        var r=plan(nodes,Set.of());check(r.additions.size()==19,"all orphan proposals");check(r.unresolved.isEmpty(),"synthetic descendants reachable");
        check(nodes.get(0).children.equals(List.of("existing")),"source links immutable");
        List<LegacyRoutePlan.Node> applied=new ArrayList<>();
        for(var node:nodes){List<String> links=new ArrayList<>(node.children);for(var e:r.additions)if(e.parent.equals(node.id))links.add(e.child);applied.add(new LegacyRoutePlan.Node(node.id,links,false,true));}
        check(plan(applied,Set.of()).additions.isEmpty(),"repeat idempotent");
        check(applied.get(0).children.get(0).equals("existing"),"existing link order retained");
        var hidden=plan(nodes,Set.of("care"));check(hidden.unresolved.contains("care"),"hidden target stays hidden");
        check(hidden.conflicts.contains("HIDDEN_OR_INACTIVE:need:care"),"hidden reason explicit");
        List<LegacyRoutePlan.Node> edited=new ArrayList<>(nodes);edited.set(0,new LegacyRoutePlan.Node("need",List.of("existing"),true,true));
        var protectedPlan=plan(edited,Set.of());check(protectedPlan.additions.stream().noneMatch(e->e.parent.equals("need")),"manual parent preserved");
        check(protectedPlan.unresolved.contains("what_root"),"blocked ancestor not claimed reachable");
        int care=0;while(!nodes.get(care).id.equals("care"))care++;
        edited=new ArrayList<>(nodes);edited.set(care,new LegacyRoutePlan.Node("care",List.of(),true,true));
        check(plan(edited,Set.of()).conflicts.contains("PROTECTED:need:care"),"manual target preserved");
        edited.set(care,new LegacyRoutePlan.Node("care",List.of(),false,false));
        check(plan(edited,Set.of()).conflicts.contains("HIDDEN_OR_INACTIVE:need:care"),"inactive target preserved");
        edited.set(care,n("care","need"));
        check(plan(edited,Set.of()).conflicts.contains("CYCLE:need:care"),"new cycle rejected");
        edited.remove(care);check(plan(edited,Set.of()).conflicts.contains("MISSING:need:care"),"missing record not invented");
        edited=new ArrayList<>(nodes);edited.add(n("need"));
        try{plan(edited,Set.of());throw new AssertionError("duplicate accepted");}catch(IllegalArgumentException expected){checks++;}
        // An existing alternative route is sufficient; do not duplicate labels/records.
        edited=new ArrayList<>(nodes);edited.set(1,n("existing","care"));
        check(plan(edited,Set.of()).additions.stream().noneMatch(e->e.child.equals("care")),"existing alternate path retained");
        check(LegacyRoutePlan.preview(nodes,List.of("need"),Set.of(),Set.of()).additions.isEmpty(),"no recovery candidates means no changes");
        System.out.println("Legacy route preview: "+checks+" PASS; no activation or physical UI claimed");
    }
}
