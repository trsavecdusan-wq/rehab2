import com.rehab2.video.VideoPolicy;
import java.util.Arrays;
public class VideoPolicyTest {
 public static void main(String[] args) {
    for(String s:Arrays.asList("file:///data","intent://x","http://example.org","https://example.org@bad.com/",
        "https://127.0.0.1/","https://example.org/checkout","https://example.org:443/","https://example.org/a.apk",
        "https://example.org/?payment=true","https://example.org/%2e%2e/","https://localhost/"))
      if(VideoPolicy.allowed(s))throw new AssertionError(s);
    for(String s:Arrays.asList("https://365.rtvslo.si/vzivo/tvs1","https://suspilne.media/news/schedule/tv/"))
      if(!VideoPolicy.allowed(s))throw new AssertionError(s);
    var a=Arrays.asList("sl","uk");
    var b=Arrays.asList("uk","uk","uk","sl");
    if(VideoPolicy.score("sl","sl","sl",a)<=VideoPolicy.score("uk","uk","sl",a))throw new AssertionError();
    if(VideoPolicy.score("uk","uk","sl",b)<=VideoPolicy.score("sl","sl","sl",b))throw new AssertionError();
    if(VideoPolicy.score("new","uk","uk",a)!=0)throw new AssertionError();
    System.out.println("Video policy and independent preference histories OK");
 }
}
