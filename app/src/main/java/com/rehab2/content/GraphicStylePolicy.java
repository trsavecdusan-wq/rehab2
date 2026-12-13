package com.rehab2.content;

import java.util.*;

/** Image-only policy shared by AAC, learning and suggestions. Does not mutate a catalogue.
 * An absent override means inherit; EXISTING explicitly opts out of styled graphics.
 * Callers supply the actual displayed category route, nearest parent first.
 */
public final class GraphicStylePolicy {
    private GraphicStylePolicy() {}
    public enum Style { EXISTING, SOCA_DRAWN_A, SOCA_PHOTO_B }
    public enum Source { PERSONAL, SELECTED_STYLE, REFERENCE, EXISTING }

    public static final class Preferences {
        public final Style profile;
        public final Map<String, Style> categories, icons;
        public Preferences(Style profile, Map<String, Style> categories, Map<String, Style> icons) {
            this.profile = Objects.requireNonNull(profile);
            this.categories = freeze(categories);
            this.icons = freeze(icons);
        }
        public static Preferences unchanged() {
            return new Preferences(Style.EXISTING, Collections.emptyMap(), Collections.emptyMap());
        }
        private static Map<String, Style> freeze(Map<String, Style> input) {
            if (input.size() > 10000) throw new IllegalArgumentException("Style override limit");
            Map<String, Style> copy = new LinkedHashMap<>();
            for (Map.Entry<String, Style> entry : input.entrySet()) {
                id(entry.getKey()); copy.put(entry.getKey(), Objects.requireNonNull(entry.getValue()));
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    public static Style selected(Preferences preferences, String itemId, List<String> nearestParents) {
        id(itemId);
        if (preferences.icons.containsKey(itemId)) return preferences.icons.get(itemId);
        if (preferences.categories.containsKey(itemId)) return preferences.categories.get(itemId);
        if (nearestParents.size() > 128) throw new IllegalArgumentException("Category route limit");
        for (String parent : nearestParents) {
            id(parent);
            Style value = preferences.categories.get(parent);
            if (value != null) return value;
        }
        return preferences.profile;
    }

    /** Availability means checksum/decode AND semantic review passed, not merely a file exists.
     * Do not substitute A for an unavailable B (or vice versa) silently.
     * Reference is the retained URI_SOCA_05 image, only if reviewed for this concept.
     */
    public static Source source(Style selected, boolean personalPhoto, boolean protectedLocalChoice,
                                boolean reviewedSelectedImage, boolean reviewedReference) {
        Objects.requireNonNull(selected);
        if (personalPhoto) return Source.PERSONAL;
        if (protectedLocalChoice || selected == Style.EXISTING) return Source.EXISTING;
        if (reviewedSelectedImage) return Source.SELECTED_STYLE;
        if (reviewedReference) return Source.REFERENCE;
        return Source.EXISTING;
    }

    private static void id(String value) {
        if (value == null || !value.matches("[A-Za-z0-9][A-Za-z0-9_.:-]{0,159}"))
            throw new IllegalArgumentException("Invalid semantic ID");
    }
}
