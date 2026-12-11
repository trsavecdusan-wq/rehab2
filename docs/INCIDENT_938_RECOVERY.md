# Bounded startup recovery — candidate 1.2.946 / 11134

Status: IMPLEMENTED; signed build and full recovery emulator VERIFIED in [48897771190](https://github.com/trsavecdusan-wq/rehab2/actions/runs/48897771190), using signed candidate run 48894471175. Three actual Java crashes were also verified in a separate synthetic UID on SM-X306B. Physical production recovery UI remains NOT_TESTED. This is separate from signed and physically verified startup repair 944. Not installed in the patient's app or published yet. Speech fixes are not included in 946.

## Behavior and safety boundary

The device-local startup ledger counts actual uncaught Java errors on the main thread while initializing Application or the foreground communicator/phone screen. It does not count force-stop, task removal or reboot as crashes. Three consecutive failures in the same version route to a minimal native Activity before ordinary MainActivity initialization. A newer signed version gets a normal attempt; a usable foreground for three seconds clears the consecutive count. Android's original crash handler still receives every uncaught error; no background restart loop is added.

The screen shows version, bounded diagnostic fields, export, the existing signed OTA/rollback screen, the existing protected settings catalog/history, and an explicit normal retry. The caregiver must enter the existing administrator PIN before any retry, isolation, settings access or OTA entry. No PIN, kiosk, installer or signing permission is bypassed. The settings catalog retains its existing staging/review/confirmation flow; recovery does not reset a profile or offer an unreviewed full restore.

From a cold recovery startup, the caregiver can choose to skip optional call/capture/report initialization. Original flags, permissions, contacts, credentials and queued reports are retained. The next explicit normal retry reinitializes the optional modules. Isolation is refused if those modules already started in the current process: the recovery screen does not abruptly interrupt live cameras, microphones or calls. Network requests for the isolated call module fail closed. No pictures, speech files, caches, personal preferences or database files are deleted.

The entry also exists in the protected settings center. UI wording uses the same SL/UK catalogs. In recovery, locale selection avoids the patient store. When the shipped catalog itself cannot load, the native screen exposes stable `recovery.*` diagnostic codes as a last resort.

## Evidence and remaining checks

- VERIFIED: 34 deterministic policy checks including threshold, saturation/overflow, new version and module classification. Initial Kotlin/Java compile succeeded (4m20s), subsequent compile (22s) and complete JVM suite passed. All 52 localization tests and 11 targeted backend localization/call-language tests passed. The isolated instrumentation probe compiles. The final signed CI build and Android UI/crash tests are pending.
- PREPARED, NOT_YET_RUN: three real isolated probe process crashes using the signed production guard, privacy of the exported failure, actual recovery UI, wrong PIN, controlled isolation, profile/contact preservation, healthy reset and retry after version change.
- NOT_TESTED: physical recovery screen, signed OTA from recovery, settings review from recovery, corrupted shipped language assets, native failures. No subjective speech result is inferred.

## Limits and external recovery

This does not intercept every Android failure. Native crashes, ANR, OS kills, errors in content providers before Application.onCreate, Activity class/field initialization before the route, corrupted framework/resources, unavailable storage and already-running background services can prevent or outlive this mechanism. A crash occurring after the bounded startup interval is not classified as a startup loop. Optional isolation cannot repair arbitrary patient database corruption. The existing OTA/settings screens retain their own dependencies and can themselves fail; a native fallback code does not guarantee their operation.

If the native screen is unavailable, obtain logcat/exit history first and install an inspected newer APK with the same applicationId and certificate directly over the existing installation (`adb install -r`, targeting only the intended serial, or Android's approved installer). Never uninstall, clear app data or replace the signing identity to make installation succeed. Android package-installer consent and the existing higher-even normal / higher-odd rollback version rules remain mandatory. If Android refuses an update, stop and diagnose the refusal without resetting the patient.
