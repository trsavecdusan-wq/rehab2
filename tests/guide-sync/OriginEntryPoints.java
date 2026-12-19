import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Direct references in the compiled application, including Kotlin lambdas,
 * generated default arguments and Java classes. A new presenter/producer must
 * be reviewed for actor, session and permission before updating this list.
 * Complements runtime tests. This is not a proof about reflection or JS. */
final class OriginEntryPoints {
    private static final String APP="com/rehab2/";
    private static final Map<String,Set<String>> AUDITED=Map.ofEntries(
        Map.entry("PersonalGuide.choice",Set.of("LearningActivity")),
        Map.entry("PersonalGuide.answer",Set.of("aac/AnswerMemory")),
        Map.entry("PersonalGuide.rankAnswers",Set.of("aac/AnswerMemory")),
        Map.entry("PersonalGuide.music",Set.of("MusicActivity")),
        Map.entry("PersonalGuide.selectedMusic",Set.of("MusicActivity")),
        Map.entry("PersonalGuide.practice",Set.of("GamesActivity","calls/CallActivities")),
        Map.entry("PersonalGuide.video",Set.of("video/VideoCatalog")),
        Map.entry("PersonalGuide.recommendations",Set.of("MusicActivity")),
        Map.entry("PersonalGuide.levels",Set.of("GamesActivity","calls/CallActivities")),
        Map.entry("ActivityGuide.daily",Set.of("LearningActivity")),
        Map.entry("ActivityGuide.recommendations",Set.of("rehabilitation/PersonalGuide")),
        Map.entry("ActivityGuide.levels",Set.of("rehabilitation/PersonalGuide"))
    );
    private static String outer(String name){
        int at=name.indexOf('$');
        return at<0?name:name.substring(0,at);
    }
    private static void collect(Path file,Map<String,Set<String>> sites)throws IOException{
        try(DataInputStream d=new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))){
            if(d.readInt()!=0xcafebabe)throw new IOException("invalid class");
            d.readInt();
            int size=d.readUnsignedShort();
            String[] words=new String[size];
            int[] tag=new int[size],a=new int[size],b=new int[size];
            for(int i=1;i<size;i++){
                switch(tag[i]=d.readUnsignedByte()){
                    case 1 -> words[i]=d.readUTF();
                    case 3,4 -> d.readInt();
                    case 5,6 -> { d.readLong();i++; }
                    case 7,8,16,19,20 -> a[i]=d.readUnsignedShort();
                    case 9,10,11,12,17,18 -> {a[i]=d.readUnsignedShort();b[i]=d.readUnsignedShort();}
                    case 15 -> {d.readUnsignedByte();d.readUnsignedShort();}
                    default -> throw new IOException("unknown class entry");
                }
            }
            d.readUnsignedShort();
            String caller=outer(words[a[d.readUnsignedShort()]]);
            if(!caller.startsWith(APP))return;
            for(int i=1;i<size;i++){
                if(tag[i]!=10 && tag[i]!=11)continue;
                String owner=words[a[a[i]]];
                if(owner.equals(caller) || !owner.startsWith(APP+"rehabilitation/"))continue;
                String method=owner.substring((APP+"rehabilitation/").length())+"."+outer(words[a[b[i]]]);
                if(AUDITED.containsKey(method))
                    sites.computeIfAbsent(method,key->new TreeSet<>()).add(caller.substring(APP.length()));
            }
        }
    }
    static void audit()throws IOException{
        var sites=new TreeMap<String,Set<String>>();
        for(String dir:List.of("app/build/tmp/kotlin-classes/debug",
                "app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes")){
            try(var files=Files.walk(Path.of(dir,APP))){
                for(var file:files.filter(p->p.toString().endsWith(".class")).toList())collect(file,sites);
            }
        }
        for(var item:AUDITED.entrySet()){
            var actual=sites.getOrDefault(item.getKey(),Set.of());
            if(!item.getValue().equals(actual))
                System.out.println("Origin review required: "+item.getKey()+" actual "+actual+" expected "+item.getValue());
        }
        if(!sites.equals(AUDITED))throw new AssertionError("Review callers before accepting preference evidence");
        System.out.println("AI18 compiled caller audit OK "+sites.size()+" methods, "+
            sites.values().stream().mapToInt(Set::size).sum()+" caller relationships");
    }
}
