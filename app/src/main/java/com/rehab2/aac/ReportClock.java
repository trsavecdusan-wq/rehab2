package com.rehab2.aac;

import java.util.Calendar;
import java.util.Set;
import java.util.TreeSet;
import java.util.TimeZone;

/** Local wall clock, including daylight-saving transitions. Never backfill before opt-in. */
public final class ReportClock {
    private ReportClock() {}
    /** Check stored recipients and sensitive payload again immediately before transport. */
    public static boolean permits(boolean mailEnabled, boolean imageConsent, boolean usesImages,
                                  java.util.List<String> recipients, java.util.List<String> current) {
        return mailEnabled && (!usesImages || imageConsent) && !recipients.isEmpty()
                && current.containsAll(recipients);
    }

    public static boolean expired(long now, long created, boolean summary, long attempted) {
        if (now - created > 7L * 86400000) return true;
        if (summary && attempted == 0) return false;
        return now - (summary ? attempted : created) > 23L * 3600000;
    }

    public static Set<Integer> parse(String value, int limit) {
        Set<Integer> times = new TreeSet<>();
        for (String token : value.split(",", -1)) {
            String s = token.trim();
            if (!s.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) throw new IllegalArgumentException();
            times.add(Integer.parseInt(s.substring(0, 2)) * 60 + Integer.parseInt(s.substring(3)));
        }
        if (times.size() > limit) throw new IllegalArgumentException();
        return times;
    }

    /** Close exactly one pending interval. The caller advances its durable
     * watermark only after accepting the outbox entry. Use local calendar
     * days so a long Sunday is not clipped by one hour at the DST boundary. */
    public static long[] window(long enabled, long last, long now, String times, boolean weekly, TimeZone zone) {
        if (enabled <= 0 || last < 0 || now <= enabled || last >= now) return new long[0];
        long after = Math.max(enabled, last);
        long end = next(after, now, times, weekly, zone);
        if (end == 0) return new long[0];
        Calendar min = Calendar.getInstance(zone);
        min.setTimeInMillis(weekly ? end : now);
        min.add(Calendar.DATE,-7);
        long begin = Math.max(after, min.getTimeInMillis());
        return begin < end ? new long[]{begin,end} : new long[0];
    }

    /** Earliest unscheduled closing time in the past week. Sunday closes a weekly report. */
    public static long next(long after, long now, String value, boolean weekly, TimeZone zone) {
        if (after <= 0 || after >= now) return 0;
        Set<Integer> times = parse(value, weekly ? 1 : 6);
        Calendar d = Calendar.getInstance(zone);
        d.setTimeInMillis(now);
        d.add(Calendar.DATE, -7);
        long earliest = d.getTimeInMillis();
        long due = Long.MAX_VALUE;
        for (int i = 0; i <= 7; i++, d.add(Calendar.DATE, 1)) {
            if (weekly && d.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) continue;
            for (int m : times) {
                Calendar slot = (Calendar)d.clone();
                slot.set(Calendar.HOUR_OF_DAY, m / 60);
                slot.set(Calendar.MINUTE, m % 60);
                slot.set(Calendar.SECOND, 0);
                slot.set(Calendar.MILLISECOND, 0);
                long t = slot.getTimeInMillis();
                if (t > after && t <= now && t > earliest) due = Math.min(due, t);
            }
        }
        return due == Long.MAX_VALUE ? 0 : due;
    }
}
