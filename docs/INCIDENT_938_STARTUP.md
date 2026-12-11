# Incident 938 — startup and speech

Status: IN_PROGRESS. Candidate 1.2.944 / 11132. No release/tag/OTA change authorized or made for this repair.

## Evidence and scope

2026-12-11, second tablet Samsung SM-X306B, Android 16/API 36, installed com.rehab2 1.2.938 / 11126. Raw logcat and exit history were captured before any launch, install of REHAB or patient-data change. Eight APP_CRASH records establish the same cause:

```text
L10n$Failure: screen.monitor.caa114206cf8
LiveBackend.deviceToken(LiveBackend.kt:67)
CallPushWork$Companion.binding(CallPushWork.kt:36)
CallPushWork$Companion.history(CallPushWork.kt:46)
CallPush.register(CallPush.kt:28)
CallLobby.<init>(CallLobby.kt:36)
MainActivity.onResume(MainActivity.kt:1239)
```

The first observed crash was entered through CallPush.setup in call settings; subsequent resumes fail before reaching the communicator. The localized failure at line 67 is raised only when opening the backend configuration throws FileNotFoundException. The file is absent **or unreadable**; Android denies direct inspection of the production private directory, so those two filesystem causes are not independently distinguished. Calls may be locally enabled without a readable backend configuration, but history scheduling synchronously reads its credential outside any exception boundary. Contacts are not present in this stack. Credentials are intentionally excluded from Android backup and must never be copied between patients without explicit pairing.

VERIFIED: an isolated instrumentation APK loaded the installed 938 production classes on the same tablet and reproduced this exact exception in CallPushWork.history with a missing configuration. This uses a separate UID with synthetic files, never the patient's private context.

## Implemented minimal repair

- CallBackendAccess probes an existing credential without creating it. Scheduling, push registration and lobby/history startup tolerate missing, corrupt or undecryptable configuration. Existing enabled preferences and permissions are preserved. Call settings explain the problem in SL/UK.
- Worker binding checks are inside the failure boundary; unavailable credentials fail safely, obsolete profile bindings are discarded. No token is put in work data or logs.
- Decrypting LiveBackend no longer creates a replacement encryption key if the old key is unavailable.
- Contact decoding isolates malformed records and **all** members of an ambiguous identity. Original JSON remains untouched. A damaged collection cannot be silently overwritten by an ordinary edit. Permission fields require actual JSON booleans. Writes serialize within the process, validate first and retain the existing SharedPreferences atomic commit. Patient ID is checked before mutation. Photos are not modified.
- No changes to applicationId, signing, OTA selection/download guard, rollback, profile schema, icon placement, radio or speech audio processing.

## Data preservation and tests

- VERIFIED: read-only local backup of 1,051 externally accessible files / 186,331,387 bytes before upgrade. Stored only under ignored build/incident-938-second-tablet; no patient data in Git.
- LIMITATION: release APK is not debuggable; Android denies run-as. This external backup is **not** a complete private database/preferences/Keystore backup. No attempt to bypass Android protection, clear data or uninstall REHAB.
- VERIFIED: baseline reproduction above; 33 new contact-decoding/permission checks, 52 localization tests, complete existing JVM suite, local Kotlin/Java compilation. [Signed Android build and backend contract 48881486572](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48881486572) passed all required jobs.
- VERIFIED: candidate com.rehab2 1.2.944 / 11132; 187,066,823 bytes; SHA-256 `2c8f4609145d24228fbdbbc3818264c5edb86f2698e6edcef1bf423bd095c52c`. Signing certificate SHA-256 remains `b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b`. All 1,240 packaged media files are byte-identical to public 938. No ZIP entries added or removed.
- FAILED_TEST (harness): run 48883167609 treated the intentionally absent file's exit status as an unexpected shell error. Run 48884255807 reproduced the crash but incorrectly required the entire process to remain dead; Android can restart background work independently of the failed Activity. Corrected test requires a new exact crash stack on each baseline launch and a visible communicator after repair. Candidate application code is unchanged. Follow-up run 48885342085 is pending.
- WAITING_FOR_USER_ACTION: second tablet lost ADB after baseline capture/reproduction. Windows exposes Samsung MTP/modem but no Samsung ADB interface; only Huawei remains in adb devices. Requested re-enable USB debugging. REHAB 938 has **not** been replaced. Post-fix isolated physical tests, actual in-place upgrade and external-file hash comparison remain pending.
- NOT_TESTED: full contact interruption/reboot/old-version matrix; subjective speech and three-rate measurements; recovery screen. Compilation alone does not establish these.

## Preserved development and next work

Repair branch codex/hotfix-938-startup starts at published 938 commit 958e9820. F+G through 942 / commit 13dab43d remains committed and pushed on codex/development-package-f-g; no work discarded. Merge/cherry-pick the repair back before resuming features.

Speech investigation and bounded startup recovery remain IN_PROGRESS under the urgent request; see [speech path audit](INCIDENT_938_SPEECH_AUDIT.md). Do not mark the entire urgent package complete with this startup repair.

The common OTA still offers 938. Hiding or replacing that offer and publishing a new normal release requires the user's approval. Existing releases/tags/assets must remain intact.
