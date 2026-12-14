#!/usr/bin/env bash
set -euo pipefail
sdk="${ANDROID_HOME}"
sdkmanager 'platforms;android-34' 'build-tools;34.0.0' >/dev/null
bt="$sdk/build-tools/34.0.0"
jar="$sdk/platforms/android-34/android.jar"
out=build/ui850/inspector
mkdir -p "$out/classes" "$out/dex" "$out/assets"
cp tests/aac-recovery/legacy-route-fixture.json "$out/assets/legacy-route-fixture.json"
cp tests/beta-s0/foreign-signer.apk "$out/assets/foreign-signer.apk"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar" -d "$out/classes" tests/release-850/DumpInstrumentation.java tests/release-850/DesignPreviewActivity.java tests/content/SocaAndroidTest.java tests/content/SocaPreviewActivity.java tests/content/SocaPreviewUiTest.java tests/beta-s0/LegacyImportAndroidTest.java tests/beta-s0/S0AndroidTest.java tests/beta-s0/SnapshotAndroidTest.java tests/beta-s0/PublicationAndroidTest.java tests/beta-s0/IconPathsAndroidTest.java tests/beta-s0/BackendCredentialsAndroidTest.java tests/beta-s0/VerifiedCandidate.java tests/beta-s0/OtaAndroidTest.java
mapfile -t classes < <(find "$out/classes" -name '*.class' -type f)
"$bt/d8" --lib "$jar" --output "$out/dex" "${classes[@]}"
"$bt/aapt" package -f -M tests/release-850/AndroidManifest.xml -A "$out/assets" -I "$jar" -F "$out/unsigned.apk"
cp "$out/dex/classes.dex" "$out/classes.dex"
(cd "$out" && zip -q unsigned.apk classes.dex)
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
keytool -genkeypair -keystore "$out/test.jks" -storepass android -keypass android -alias test -dname CN=CI -keyalg RSA -validity 2 >/dev/null 2>&1
"$bt/apksigner" sign --ks "$out/test.jks" --ks-pass pass:android --key-pass pass:android --out "$out/inspector.apk" "$out/aligned.apk"
