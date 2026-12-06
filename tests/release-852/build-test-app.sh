#!/usr/bin/env bash
set -euo pipefail
bt="$ANDROID_HOME/build-tools/34.0.0"
jar="$ANDROID_HOME/platforms/android-34/android.jar"
out=build/ui850/kiosk
mkdir -p "$out/classes" "$out/dex"
javac -source 8 -target 8 -bootclasspath "$jar" -d "$out/classes" tests/release-852/TestApp.java
"$bt/d8" --lib "$jar" --output "$out/dex" "$out/classes/com/novarehab/kiosktest/"*.class
cp tests/release-852/TestManifest.xml "$out/AndroidManifest.xml"
"$bt/aapt" package -f -M "$out/AndroidManifest.xml" -I "$jar" -F "$out/unsigned.apk"
cp "$out/dex/classes.dex" "$out/classes.dex"
(cd "$out" && zip -q unsigned.apk classes.dex)
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
"$bt/apksigner" sign --ks build/ui850/inspector/test.jks --ks-pass pass:android --key-pass pass:android --out "$out/test.apk" "$out/aligned.apk"
