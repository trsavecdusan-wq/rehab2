#!/usr/bin/env bash
set -euo pipefail
bt="$ANDROID_HOME/build-tools/34.0.0"
jar="$ANDROID_HOME/platforms/android-34/android.jar"
out=build/incident-938-probe
mkdir -p "$out/classes" "$out/dex"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar" -d "$out/classes" tests/incident-938/IncidentInstrumentation.java
mapfile -t classes < <(find "$out/classes" -name '*.class' -type f)
"$bt/d8" --lib "$jar" --output "$out/dex" "${classes[@]}"
"$bt/aapt" package -f -M tests/incident-938/AndroidManifest.xml -I "$jar" -F "$out/unsigned.apk"
cp "$out/dex/classes.dex" "$out/classes.dex"
(cd "$out" && zip -q unsigned.apk classes.dex)
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
keytool -genkeypair -keystore "$out/test.jks" -storepass android -keypass android -alias test -dname CN=IsolatedRegression -keyalg RSA -validity 2 >/dev/null 2>&1
"$bt/apksigner" sign --ks "$out/test.jks" --ks-pass pass:android --key-pass pass:android --out "$out/probe.apk" "$out/aligned.apk"
