package com.rehab2.aac;

/** Fixed technical vocabulary. Never persist utterances, icon IDs, paths or patient details. */
public final class TechnicalAudioEvent {
    private TechnicalAudioEvent() {}
    public static String redact(String raw) {
        if (raw == null) return "";
        if (raw.startsWith("RADIO ")) {
            return raw.matches("RADIO (start|stopped|failed)") ? raw : "";
        }
        if (raw.startsWith("URGENT_")) {
            if (raw.equals("URGENT_SPEECH_REQUEST local_only=true")) return raw;
            if (raw.startsWith("URGENT_LOCAL_VOICE_UNAVAILABLE language=")) return "AUDIO_FAILURE";
            return "";
        }
        // Navigation diagnosis uses complete fixed tokens, never labels, URLs or IDs.
        // Reject even a valid prefix with an appended private payload.
        if (raw.startsWith("NAV ")) {
            if (raw.matches("NAV input kind=(none|device|injected|key) ageMs=[0-9]{1,6} pointers=([0-9]|10)")) return raw;
            if (raw.matches("NAV (language_(opened|selected|cancelled|dismissed)|music_(radio|module)|config orientation=[0-2] font=[0-9]{1,3} call=[01])")) return raw;
            return "";
        }
        if (raw.contains("SPEECH_TIMING") || raw.contains("STATUS_TIMING")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:playerStartMs|firstPositionMs|cacheLookupMs|mediaPosition)=([0-9]{1,9})").matcher(raw);
            StringBuilder result = new StringBuilder("SPEECH_TIMING");
            while (m.find()) result.append(' ').append(m.group());
            return result.toString();
        }
        for (String event : new String[]{"onSpeechStarted", "onSpeechCompleted", "onSpeechCancelled", "notifySpeechError", "input unlocked"})
            if (raw.contains(event)) return event;
        if (raw.contains("error") || raw.contains("failed") || raw.contains("unavailable")) return "AUDIO_FAILURE";
        return "";
    }
}
