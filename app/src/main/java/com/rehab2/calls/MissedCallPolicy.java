package com.rehab2.calls;

import java.util.*;

/** Reminder policy is independent of Android UI and server transport. */
public final class MissedCallPolicy {
    public static final long ROTATION_MS = 8000;
    public static final class Entry {
        public final String id, contact, caller, outcome;
        public final long startedAt;
        public Entry(String id, String contact, String caller, String outcome, long startedAt) {
            this.id=id; this.contact=contact; this.caller=caller; this.outcome=outcome; this.startedAt=startedAt;
        }
    }
    public static List<Entry> reminders(List<Entry> history, String role, long midnight) {
        Map<String,Long> returned = new HashMap<>();
        for (Entry e:history) if(e.caller.equals(role))
            returned.put(e.contact,Math.max(returned.getOrDefault(e.contact,Long.MIN_VALUE),e.startedAt));
        List<Entry> candidates = new ArrayList<>();
        for (Entry e:history) if(!e.caller.equals(role) && e.outcome.equals("missed") && e.startedAt>=midnight
                && e.startedAt>returned.getOrDefault(e.contact,Long.MIN_VALUE)) candidates.add(e);
        candidates.sort((a,b)->Long.compare(b.startedAt,a.startedAt));
        Set<String> seen = new HashSet<>();
        candidates.removeIf(e->!seen.add(e.contact));
        return candidates;
    }
    private MissedCallPolicy() {}
}
