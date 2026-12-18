package com.rehab2.video;

import java.net.URI;
import java.util.Locale;
import java.util.List;

/** Only an administrator can save destinations. Never pass a URI to Android's intent resolver. */
public final class VideoPolicy {
    private VideoPolicy() {}
    public static boolean allowed(String raw) {
        try {
            if (raw.length()>1024 || !raw.matches("[!-~]+") || raw.contains("\\") || raw.contains("%")) return false;
            URI u = new URI(raw);
            String h = u.getHost();
            if (!"https".equals(u.getScheme()) || h==null || !h.equals(u.getRawAuthority())
                    || !h.matches("[a-z0-9.-]+\\.[a-z]{2,24}") || h.endsWith(".local")
                    || h.endsWith(".localhost") || h.endsWith(".internal")
                    || u.getRawQuery()!=null || u.getRawFragment()!=null || !u.normalize().equals(u)) return false;
            String path=u.getPath().toLowerCase(Locale.ROOT);
            return !path.matches(".*(purchase|checkout|payment|subscribe|billing|\\.apk).*");
        } catch (Exception e) {return false;}
    }
    // A decaying per-profile frequency estimate, with the most recent choice weighted highest.
    // Unknown or removed content never becomes a recommendation.
    public static double score(String id,String language,String preferred,List<String> recent) {
        double score=0, weight=1;
        for(int i=recent.size()-1;i>=0;i--){
            if (id.equals(recent.get(i))) score+=weight;
            weight*=.94;
        }
        return score*(language.equals(preferred)?2.0:1.0);
    }
}
