package com.rehab2.aac;

import java.util.*;

/** Read-only proposal for reviewed historical IDs. No filesystem, preferences or activation.
 * The caller must supply effective links AND hidden IDs, bind the result to a full snapshot,
 * review language/image conflicts, and back up before applying any proposal.
 */
public final class LegacyRoutePlan {
    private LegacyRoutePlan() {}
    public static final class Node {
        public final String id;
        public final List<String> children;
        public final boolean protectedEntry, active;
        public Node(String id, List<String> children, boolean protectedEntry, boolean active) {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("Missing ID");
            this.id=id; this.children=Collections.unmodifiableList(new ArrayList<>(children));
            this.protectedEntry=protectedEntry; this.active=active;
        }
    }
    public static final class Edge {
        public final String parent, child;
        Edge(String parent,String child){this.parent=parent;this.child=child;}
        @Override public String toString(){return parent+" -> "+child;}
    }
    public static final class Result {
        public final List<Edge> additions;
        public final List<String> conflicts;
        public final Set<String> unresolved;
        Result(List<Edge> additions,List<String> conflicts,Set<String> unresolved){
            this.additions=Collections.unmodifiableList(new ArrayList<>(additions));
            this.conflicts=Collections.unmodifiableList(new ArrayList<>(conflicts));
            this.unresolved=Collections.unmodifiableSet(new LinkedHashSet<>(unresolved));
        }
    }
    private static final List<Edge> PROPOSALS;
    static {
        List<Edge> edges=new ArrayList<>();
        add(edges,"need","care","health","problem","more");
        // POGOVOR -> KAJ would cycle through the preserved KAJ -> ACTIVITIES link.
        add(edges,"more","what_root","where_root");
        add(edges,"pogovor","message");
        add(edges,"i_want","other");
        add(edges,"feeling","cold_hot");
        add(edges,"wc","wc_now","wc_soon","wc_very_urgent","wc_help","wc_burning",
            "wc_blood","wc_itching","wc_pain","wc_please","wc_call_nurse");
        PROPOSALS=Collections.unmodifiableList(edges);
    }
    private static void add(List<Edge> out,String parent,String...children){
        for(String child:children)out.add(new Edge(parent,child));
    }
    public static List<Edge> proposals(){return PROPOSALS;}
    public static Result preview(Collection<Node> source,Collection<String> roots,
                                 Set<String> hidden,Set<String> historicalIds) {
        if(source.size()>10000)throw new IllegalArgumentException("Catalogue limit");
        Map<String,Node> nodes=new LinkedHashMap<>();
        for(Node n:source)if(nodes.put(n.id,n)!=null)throw new IllegalArgumentException("Duplicate ID");
        Map<String,Set<String>> graph=new LinkedHashMap<>();
        for(Node n:source)if(n.active&&!hidden.contains(n.id)) {
            Set<String> links=new LinkedHashSet<>();
            for(String child:n.children){Node target=nodes.get(child);
                if(target!=null&&target.active&&!hidden.contains(child))links.add(child);}
            graph.put(n.id,links);
        }
        List<Edge> additions=new ArrayList<>();List<String> conflicts=new ArrayList<>();
        for(Edge e:PROPOSALS) {
            if (!historicalIds.contains(e.child)) continue; // Never expand an unrelated/new profile.
            if(reachable(graph,roots).contains(e.child))continue; // Already available: no extra alias.
            Node parent=nodes.get(e.parent),child=nodes.get(e.child);
            String reason=parent==null||child==null?"MISSING":
                parent.protectedEntry||child.protectedEntry?"PROTECTED":
                !graph.containsKey(e.parent)||!graph.containsKey(e.child)?"HIDDEN_OR_INACTIVE":
                !reachable(graph,roots).contains(e.parent)?"PARENT_UNREACHABLE":
                reachable(graph,Collections.singleton(e.child)).contains(e.parent)?"CYCLE":null;
            if(reason!=null){conflicts.add(reason+":"+e.parent+":"+e.child);continue;}
            graph.get(e.parent).add(e.child);additions.add(e);
        }
        Set<String> unresolved=new TreeSet<>(historicalIds);unresolved.removeAll(reachable(graph,roots));
        return new Result(additions,conflicts,unresolved);
    }
    private static Set<String> reachable(Map<String,Set<String>> graph,Collection<String> starts) {
        Set<String> seen=new LinkedHashSet<>();ArrayDeque<String> queue=new ArrayDeque<>(starts);
        while(!queue.isEmpty()) {String id=queue.removeFirst();
            if(!graph.containsKey(id)||!seen.add(id))continue;
            queue.addAll(graph.get(id));
        }
        return seen;
    }
}
