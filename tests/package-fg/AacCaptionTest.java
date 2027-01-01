import com.rehab2.aac.AacFallbackSymbol;
import com.rehab2.aac.AacLabelMode;
import com.rehab2.aac.AacHomeLayout;
import java.io.File;
import java.util.HashSet;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

public class AacCaptionTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        var ids = AacHomeLayout.INSTANCE.getIds();
        check(ids.size() == 25 && new HashSet<>(ids).size() == 25);
        var symbols = AacFallbackSymbol.INSTANCE;
        var seen = new HashSet<String>();
        for (String id : ids.subList(0, 5)) {
            var value = symbols.resolve(id);
            check(value != null && !value.isBlank() && seen.add(value));
        }
        check(symbols.resolve("core.no").equals(symbols.resolve("no")));
        check(symbols.resolve(null) == null && symbols.resolve("fixture") == null);
        for (var mode : AacLabelMode.values())
            check(AacLabelMode.Companion.fromPreference(mode.name()) == mode);
        var root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new File("app/src/main/res/layout/item_aac_tile.xml")).getDocumentElement();
        check(root.getTagName().equals("FrameLayout"));
        var image = (Element)root.getElementsByTagName("ImageView").item(0);
        check(image.getAttribute("android:scaleType").equals("fitCenter"));
        for (var axis : new String[]{"width", "height"})
            check(image.getAttribute("android:layout_" + axis).equals("match_parent"));
        var labels = root.getElementsByTagName("TextView");
        var caption = (Element)labels.item(labels.getLength()-1);
        check(caption.getAttribute("android:id").endsWith("/txtAacTileLabel"));
        check(caption.getAttribute("android:layout_gravity").equals("bottom"));
        System.out.println("AAC caption layout and fallback symbols OK");
    }
}
