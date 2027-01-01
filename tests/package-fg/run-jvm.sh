#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/fg-test-libs build/package-fg-jvm
# Test runtime only; not included in the APK or its Gradle dependencies.
json=build/fg-test-libs/json.jar
if [ ! -f "$json" ]; then
  bash tests/package-fg/download-json.sh
fi
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum --check
stdlib=$(find "$HOME/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/1.9.24" -name '*.jar' -print -quit)
test -n "$stdlib"
cp="app/build/tmp/kotlin-classes/debug:app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:$json:$stdlib"
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/OutboxScopeTest.java
java -cp "build/package-fg-jvm:$cp" OutboxScopeTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/ReactionRulesTest.java
java -cp "build/package-fg-jvm:$cp" ReactionRulesTest
# Isolate the synthetic store and Android Base64 stand-in from all other tests.
mkdir -p build/guide-jvm
zxing=$(find "$HOME/.gradle/caches/modules-2/files-2.1/com.google.zxing/core/3.5.3" -name 'core-3.5.3.jar' -print -quit)
test -s "$zxing"
if [[ -f app/build/outputs/apk/debug/app-debug.apk ]]; then
  python3 tools/review_apk_payload.py app/build/outputs/apk/debug/app-debug.apk
fi
javac -encoding UTF-8 -cp "$cp:$zxing" -d build/guide-jvm tests/guide-sync/*.java tests/package-fg/LoadLanguagePacks.java
java -cp "build/guide-jvm:$cp:$zxing" GuideSyncTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-e/IndividualGuideTest.java
java -cp "build/package-fg-jvm:$cp" IndividualGuideTest
# Separate JVM classpath: do not substitute the Android Os stub for host atomic moves.
mkdir -p build/s0-images-jvm
javac -encoding UTF-8 -cp "$cp" -d build/s0-images-jvm tests/patient-images/PatientImageStoreTest.java tests/patient-images/PatientProfileSwitcherTest.java tests/patient-images/SeedImportTest.java tests/patient-images/MigrationBackupTest.java tests/patient-images/PersonalIconZipTest.java tests/patient-images/ImageRestoreTest.java tests/patient-images/GridTransactionTest.java
for test in PatientImageStoreTest PatientProfileSwitcherTest SeedImportTest MigrationBackupTest PersonalIconZipTest ImageRestoreTest GridTransactionTest; do
  java -cp "build/s0-images-jvm:$cp" "$test"
done
javac -encoding UTF-8 -cp "$cp" -d build/s0-images-jvm tests/beta-s0/GuardedSettingsDocumentTest.java
java -cp "build/s0-images-jvm:$cp" GuardedSettingsDocumentTest
javac -encoding UTF-8 -cp "$cp" -d build/s0-images-jvm tests/beta-s0/IconPathBoundaryTest.java
java -cp "build/s0-images-jvm:$cp" IconPathBoundaryTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/beta-s0/AiJsonStoreTest.java
javac -encoding UTF-8 -d build/package-fg-jvm tests/package-fg/stubs/android/system/Os.java tests/package-fg/stubs/android/system/OsConstants.java
java -cp "build/package-fg-jvm:$cp" AiJsonStoreTest
javac -encoding UTF-8 -cp "$json" -d build/package-fg-jvm app/src/main/java/com/rehab2/aac/LegacyRoutePlan.java app/src/main/java/com/rehab2/aac/LegacyRoutePatch.java tests/aac-recovery/LegacyRoutePlanTest.java tests/aac-recovery/LegacyRoutePatchTest.java
java -cp "build/package-fg-jvm:$json" LegacyRoutePlanTest
java -cp "build/package-fg-jvm:$json" LegacyRoutePatchTest
javac -encoding UTF-8 -cp "$cp:$ANDROID_HOME/platforms/android-34/android.jar" -d build/package-fg-jvm tests/package-fg/LoadLanguagePacks.java tests/package-fg/AacCatalogMergeTest.java tests/package-fg/ReviewTransferTest.java
java -cp "build/package-fg-jvm:$cp:$ANDROID_HOME/platforms/android-34/android.jar" ReviewTransferTest
java -cp "build/package-fg-jvm:$cp:$ANDROID_HOME/platforms/android-34/android.jar" AacCatalogMergeTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "$cp:$ANDROID_HOME/platforms/android-34/android.jar" -d build/package-fg-jvm tests/incident-938/ContactsTest.java
java -cp "build/package-fg-jvm:$cp:$ANDROID_HOME/platforms/android-34/android.jar" ContactsTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/incident-938/StartupFailureTest.java
java -cp "build/package-fg-jvm:$cp" StartupFailureTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/incident-938/SpeechPlaybackRateTest.java
java -cp "build/package-fg-jvm:$cp" SpeechPlaybackRateTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/GamesTest.java
java -cp "build/package-fg-jvm:$cp" GamesTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/TargetGamesTest.java
java -cp "build/package-fg-jvm:$cp" TargetGamesTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/SortingGameTest.java
java -cp "build/package-fg-jvm:$cp" SortingGameTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/GardenGameTest.java
java -cp "build/package-fg-jvm:$cp" GardenGameTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/CoffeeGameTest.java
java -cp "build/package-fg-jvm:$cp" CoffeeGameTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/MemoriesGameTest.java
java -cp "build/package-fg-jvm:$cp" MemoriesGameTest
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/LoadLanguagePacks.java tests/package-fg/ProfileSpeechLanguageTest.java tests/package-fg/PatientDatesTest.java tests/package-fg/PatientEventValidationTest.java tests/package-fg/PatientEventReportsTest.java tests/package-fg/RehabilitationDatesTest.java tests/package-fg/TherapyCourseTest.java tests/package-fg/PatientOverviewTest.java tests/package-fg/PatientUsageTest.java tests/package-fg/SettingsCsvLanguageTest.java tests/package-fg/UpdateDiagnosticsTest.java tests/package-fg/UserErrorLanguageTest.java tests/package-fg/MonitoringLanguageTest.java tests/package-fg/DraftContentTest.java tests/package-fg/TranslationSourceTest.java tests/package-fg/CompositionLanguageTest.java tests/package-fg/SentenceBaselineTest.java tests/package-fg/SentenceLanguageTest.java tests/package-fg/AncillaryLanguageTest.java tests/package-fg/LegacyPageLanguageTest.java tests/package-fg/ContextLanguageTest.java tests/package-fg/SampleCatalogLanguageTest.java tests/package-fg/SuggestionLanguageTest.java tests/package-fg/stubs/android/util/Log.java
for test in PatientUsageTest PatientOverviewTest RehabilitationDatesTest TherapyCourseTest PatientEventValidationTest PatientEventReportsTest SettingsCsvLanguageTest PatientDatesTest ProfileSpeechLanguageTest UpdateDiagnosticsTest UserErrorLanguageTest MonitoringLanguageTest DraftContentTest TranslationSourceTest CompositionLanguageTest SentenceBaselineTest SentenceLanguageTest AncillaryLanguageTest LegacyPageLanguageTest ContextLanguageTest SampleCatalogLanguageTest; do
  java -cp "build/package-fg-jvm:$cp" "$test" app/src/main/assets/localization
done
java -cp "build/package-fg-jvm:$cp" SuggestionLanguageTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/SettingsSearchTest.java
java -cp "build/package-fg-jvm:$cp" SettingsSearchTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/SettingsHelpTest.java
java -cp "build/package-fg-jvm:$cp" SettingsHelpTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/SettingsReviewTest.java
java -cp "build/package-fg-jvm:$cp" SettingsReviewTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/SettingsHistoryTest.java
java -cp "build/package-fg-jvm:$cp" SettingsHistoryTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/GameReportsTest.java
java -cp "build/package-fg-jvm:$cp" GameReportsTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/PhotoPuzzleTest.java
java -cp "build/package-fg-jvm:$cp" PhotoPuzzleTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/DrawingTest.java
java -cp "build/package-fg-jvm:$cp" DrawingTest app/src/main/assets/localization
javac -encoding UTF-8 -cp "$cp" -d build/package-fg-jvm tests/package-fg/PhoneStartPolicyTest.java
java -cp "build/package-fg-jvm:$cp" PhoneStartPolicyTest

javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp" -d build/package-fg-jvm tests/package-fg/CallSpeechSelectionTest.java tests/package-fg/CallSpeechDeliveryTest.java
java -cp "build/package-fg-jvm:$cp" CallSpeechSelectionTest app/src/main/assets/localization
java -cp "build/package-fg-jvm:$cp" CallSpeechDeliveryTest
javac -encoding UTF-8 -cp "$cp:$ANDROID_HOME/platforms/android-34/android.jar" -d build/package-fg-jvm tests/package-fg/AacCaptionTest.java
java -cp "build/package-fg-jvm:$cp:$ANDROID_HOME/platforms/android-34/android.jar" AacCaptionTest
javac -encoding UTF-8 -cp "build/package-fg-jvm:$cp:$ANDROID_HOME/platforms/android-34/android.jar" -d build/package-fg-jvm tests/package-fg/AacV10PreviewTest.java
java -cp "build/package-fg-jvm:$cp:$ANDROID_HOME/platforms/android-34/android.jar" AacV10PreviewTest app/src/main/assets/localization
