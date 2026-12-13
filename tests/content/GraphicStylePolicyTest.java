import com.rehab2.content.GraphicStylePolicy;
import com.rehab2.content.GraphicStylePolicy.*;
import java.util.*;

public final class GraphicStylePolicyTest {
    static int checks;
    static void check(boolean value) { checks++; if (!value) throw new AssertionError("Style check " + checks); }
    public static void main(String[] args) {
        Map<String, Style> categories = new LinkedHashMap<>();
        categories.put("food", Style.SOCA_DRAWN_A); categories.put("fruit", Style.SOCA_PHOTO_B);
        Map<String, Style> icons = new LinkedHashMap<>(); icons.put("apple", Style.EXISTING);
        Preferences p = new Preferences(Style.SOCA_PHOTO_B, categories, icons);
        categories.clear(); icons.clear(); // The patient's captured choices are immutable.
        check(p.categories.size() == 2 && p.icons.size() == 1);
        check(GraphicStylePolicy.selected(p, "apple", List.of("fruit", "food")) == Style.EXISTING);
        check(GraphicStylePolicy.selected(p, "pear", List.of("fruit", "food")) == Style.SOCA_PHOTO_B);
        check(GraphicStylePolicy.selected(p, "pear", List.of("food")) == Style.SOCA_DRAWN_A);
        check(GraphicStylePolicy.selected(p, "water", List.of()) == Style.SOCA_PHOTO_B);
        check(GraphicStylePolicy.selected(p, "food", List.of()) == Style.SOCA_DRAWN_A);
        check(GraphicStylePolicy.selected(Preferences.unchanged(), "pear", List.of("food")) == Style.EXISTING);
        for (Style style : Style.values()) {
            for (boolean selected : new boolean[]{true, false}) for (boolean reference : new boolean[]{true, false}) {
                check(GraphicStylePolicy.source(style, true, false, selected, reference) == Source.PERSONAL);
                check(GraphicStylePolicy.source(style, false, true, selected, reference) == Source.EXISTING);
            }
        }
        check(GraphicStylePolicy.source(Style.SOCA_DRAWN_A, false, false, true, true) == Source.SELECTED_STYLE);
        check(GraphicStylePolicy.source(Style.SOCA_PHOTO_B, false, false, false, true) == Source.REFERENCE);
        check(GraphicStylePolicy.source(Style.SOCA_PHOTO_B, false, false, false, false) == Source.EXISTING);
        check(GraphicStylePolicy.source(Style.EXISTING, false, false, true, true) == Source.EXISTING);
        List<String> positions = new ArrayList<>(); for (int i=0;i<25;i++) positions.add("tile_"+i);
        List<String> before = new ArrayList<>(positions);
        for (String id : positions) GraphicStylePolicy.selected(p, id, List.of("food"));
        check(positions.equals(before));
        try { new Preferences(Style.EXISTING, Map.of("../photo", Style.SOCA_DRAWN_A), Map.of()); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { checks++; }
        try { p.icons.put("water", Style.SOCA_DRAWN_A); throw new AssertionError(); }
        catch (UnsupportedOperationException expected) { checks++; }
        System.out.println("PASS " + checks + " graphic style policy checks; no artwork activated");
    }
}
