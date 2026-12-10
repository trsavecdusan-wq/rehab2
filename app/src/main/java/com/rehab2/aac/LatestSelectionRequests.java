package com.rehab2.aac;

import java.util.HashMap;
import java.util.Map;

/** Deduplicate work, not intent: a repeated selection adopts the in-flight result. */
public final class LatestSelectionRequests {
    private final Map<String, Long> requests = new HashMap<>();
    public synchronized boolean begin(String key, long selection) {
        return requests.put(key, selection) == null;
    }
    public synchronized boolean complete(String key, long currentSelection) {
        Long latest = requests.remove(key);
        return latest != null && latest == currentSelection;
    }
}
