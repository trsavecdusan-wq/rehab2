import com.rehab2.music.MusicPreferences;
import java.util.*;
import org.json.*;
public class MusicTest {
 static int checks;
 static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 static void reject(Runnable action){boolean rejected=false;try{action.run();}catch(Exception e){rejected=true;}check(rejected,"Invalid music preference accepted");}
 public static void main(String[] args)throws Exception{
  MusicPreferences p=MusicPreferences.INSTANCE;String a=UUID.randomUUID().toString(),b=UUID.randomUUID().toString(),track=UUID.randomUUID().toString();
  Set<String> ids=new LinkedHashSet<>();ids.add(track);JSONObject value=p.snapshot(a,ids);ids.clear();
  check(p.favorites(a,new JSONObject(value.toString())).contains(track),"Favourites lost after serialization");
  reject(()->p.favorites(b,value));reject(()->p.favorites(a,new JSONObject()));
  reject(()->p.snapshot(a,Collections.singleton("../private")));
  Set<String> tooMany=new HashSet<>();for(int i=0;i<501;i++)tooMany.add(UUID.randomUUID().toString());reject(()->p.snapshot(a,tooMany));
  check(p.favorites(a,null).isEmpty(),"New profile has invented favourites");
  MusicPreferences.Rhythm rhythm=new MusicPreferences.Rhythm();
  check(!rhythm.tap(-1)&&rhythm.tap(0)&&!rhythm.tap(0)&&!rhythm.tap(99)&&rhythm.tap(100),"Tap debounce");
  check(!rhythm.tap(98)&&rhythm.getTaps()==2,"Clock went backwards");
  for(int i=2;i<1000;i++)check(rhythm.tap(i*100L),"Regular tap missing");
  check(!rhythm.tap(100000)&&rhythm.getTaps()==1000,"Unbounded tap count");rhythm.reset();check(rhythm.getTaps()==0&&rhythm.tap(0),"Reset failed");
  System.out.println("PASS: "+checks+" music preference ownership/immutability/bounds and transient rhythm checks; no clinical or audio quality claim");
 }
}
