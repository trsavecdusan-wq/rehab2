#!/usr/bin/env bash
set -euo pipefail
# Local output contains no credentials. Signing is a separate CI step using existing secrets.
candidate=$1
out=build/s0-backup-reader
bt="$ANDROID_HOME/build-tools/34.0.0"
jar="$ANDROID_HOME/platforms/android-34/android.jar"
mkdir -p "$out/classes" "$out/dex" "$out/assets"
cp "$candidate" "$out/assets/candidate.apk"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar" -d "$out/classes" tests/beta-s0/backup-reader/BackupReader.java tests/beta-s0/backup-reader/RecoveryHandoff.java
jar cf "$out/classes.jar" -C "$out/classes" .
"$bt/d8" --min-api 26 --lib "$jar" --output "$out/dex" "$out/classes.jar"
"$bt/aapt" package -f -M tests/beta-s0/backup-reader/AndroidManifest.xml -A "$out/assets" -I "$jar" -F "$out/unsigned.apk"
jar uf "$out/unsigned.apk" -C "$out/dex" classes.dex
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
