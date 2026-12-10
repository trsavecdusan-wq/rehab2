package com.rehab2.aac;

/** Fixed technical vocabulary. Never persist utterances, icon IDs, paths or patient details. */
public final class TechnicalAudioEvent {
    private TechnicalAudioEvent() {}
    public static String redact(String raw) {
        if (raw == null) return "";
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
