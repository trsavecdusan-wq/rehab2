# 938 speech investigation — source findings, not an audible verification

Status IN_PROGRESS. No speech processing, voice selection or speed change is included in startup repair 944. Do not confuse an available signed startup repair with completion of the urgent speech/recovery package.

Physical settings inspection after in-place upgrade to 944: the second tablet's existing speech screen shows voice `echo` and speed `0.75`. A provider credential is present (value not read/exported). The fields were only inspected, not saved or changed. Both real contacts retain their phone fields. This confirms that the user's selected generation parameters persist; it does not prove which voice/rate the AAC player actually used. Audible verification and the common patient-role preference repair are still pending.

## Trace through current code

| Entry/path | Finding | Evidence/limit |
| --- | --- | --- |
| SettingsActivity saveSpeechApiSettings | Voice and speed are stored in the device speech API JSON. Saving refuses an empty API key, including when a therapist only wants to change an offline speech preference. | Source verified; the second tablet's private config has not been read. |
| SettingsActivity btnTestSpeechApi | Test first **saves** the edited settings, then reads them for generation. It is not a reversible unsaved preview. It selects the config voice. | Source verified. |
| AacPatientVoiceSettings.voice | AAC uses per-patient, per-role and grammar-gender voice preferences, defaulting through PatientSpeechGrammar. It does not resolve the voice from the SettingsActivity API field. | Proven mismatch between two settings paths. The actual field used by the user still needs inspection. |
| AacAudioPlayer.speakItem | Exact generated cache wins. Otherwise existing item recording can immediately play before generation. That recording's selected voice/rate provenance is unknown and MediaPlayer starts without PlaybackParams. | A saved recording can audibly remain unchanged after editing generation parameters. Personal originals must be retained. |
| AacAudioPlayer.playGeneratedSpeechOrFallback | Current generated cache, then legacy cache, then generation/previous-voice/local fallback. Legacy returns immediately. Previous voice is logged technically but is not clearly identified to the user on every path. | Must distinguish requested from actual source and voice. Do not label old recordings compliant. |
| AacSpeechCache | Current key includes text, language, voice, speed and generation identity (model/format/provider/base/instructions). Legacy keys are distinct. | No full cache deletion needed or authorized. |
| OpenAiAacSpeechApiClient | Request includes selected voice/speed. Current failed-response logging includes an arbitrary provider response excerpt. | Remove that excerpt in the speech patch; keep code/type only. No test provider request made in this incident. |
| Android TTS | Local synthesis uses configured speed; a local engine voice is not an OpenAI voice such as marin. | Actual fallback voice must be shown as local; cannot claim identical timbre. |
| LearningSpeech | Its explicit local voice route synthesizes at 1.0; fallback generated lookup uses config voice rather than the AAC patient-role voice. | Separate path requires review against intentional learning-specific voice settings. |
| CallSpeechRenderer | Same-language call sends the original prepared file; translated speech regenerates from patient-role voice and config rate. | A fix solely using tablet MediaPlayer playbackRate would not automatically affect the file heard on the phone. A common effective-speech contract is required. |

## Required repair and evidence before declaring success

Use the existing patient-role settings as the common source of preferences, separating them from service/API credentials. Save speed/voice independently of whether a provider key exists. Preserve existing patient/guide and explicit learning voice choices; no blanket reset or copied credentials. Stage previews without committing, with Save/Cancel and explicit SL/UK examples. Reject stale profile/request completions.

Attach source/voice/rate provenance to playback. New generated files already encode generation speed and must not be sped a second time. Original personal and unknown legacy recordings remain retained; their source rate cannot be invented. Any relative playback adjustment must also be carried to the remote phone path, preserving pitch and the established microphone speech gate. Keep radio settings and prior acoustic processing unchanged unless measured evidence requires a separate fix.

Diagnostics must record requested/actual voice and speed, source, language and bounded technical failure, with no spoken text, telephone numbers, tokens, private paths or provider response bodies. Show an understandable fallback notice instead of claiming the requested online voice was used offline.

NOT_TESTED: two audible voices, measured durations at three rates, actual SL/UK output on this tablet, radio/ducking, translated call speech, offline behavior after a voice change, preview cancellation and repeated selection. Do not infer these from tests of cache identity or APK compilation. Keep the existing recordings until replacements have been generated and validated.

Bounded startup recovery (independent minimal UI, diagnostics export, existing signed OTA route, protected module isolation/retry, documented native/provider initialization limits) remains a separate required part of this incident. No recovery hook or data-reset switch has been shipped in 944.
