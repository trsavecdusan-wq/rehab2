#!/usr/bin/env bash
# Ephemeral same-package instrumentation on a clean GitHub-hosted AVD only.
set -euo pipefail
trap 'echo "Correction probe failed at line $LINENO"' ERR
test "$GITHUB_ACTIONS" = true
test "$RUNNER_ENVIRONMENT" = github-hosted
test "$GITHUB_REF" = refs/heads/codex/issue15-1114
test -c /dev/kvm
if ! test -w /dev/kvm; then sudo chgrp "$(id -gn)" /dev/kvm; sudo chmod g+rw /dev/kvm; fi
image='system-images;android-34;default;x86_64'
sdkmanager emulator "$image" </dev/null >/dev/null
export ANDROID_AVD_HOME="$RUNNER_TEMP/correction-avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd -n corrections -k "$image" -p "$ANDROID_AVD_HOME/corrections.avd"
# Start with a native panel at least as large as either target orientation.
# Generic AVDs can silently clamp a forced long edge to 1920 pixels.
ini="$ANDROID_AVD_HOME/corrections.avd/config.ini"
sed -i -E '/^(hw.lcd.(width|height|density)|skin.(name|path|dynamic))[[:space:]]*=/d' "$ini"
printf '%s\n' hw.lcd.width=1200 hw.lcd.height=2340 hw.lcd.density=320 skin.name=1200x2340 skin.path=1200x2340 skin.dynamic=yes >> "$ini"
# The audio clock must advance, but the runner never needs a physical output.
if ! command -v pulseaudio >/dev/null || ! command -v pactl >/dev/null; then
  sudo apt-get update -qq
  sudo apt-get install -y --no-install-recommends pulseaudio pulseaudio-utils
fi
pulseaudio --start --exit-idle-time=-1
pactl load-module module-null-sink sink_name=ciAudio
pactl set-default-sink ciAudio
"$ANDROID_HOME/emulator/emulator" -avd corrections -skin 1200x2340 -port 5554 -no-window -no-snapshot -no-boot-anim -gpu swiftshader_indirect -memory 2048 -cores 2 -camera-front emulated -camera-back emulated >"$RUNNER_TEMP/corrections.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
avd() { timeout 240 "$ANDROID_HOME/platform-tools/adb" -s emulator-5554 "$@"; }
for n in {1..100}; do
  kill -0 "$pid" || { tail -25 "$RUNNER_TEMP/corrections.log"; exit 1; }
  if [[ "$(avd shell getprop sys.boot_completed 2>/dev/null || true)" == 1 ]]; then break; fi
  sleep 2
done
[[ "$(avd shell getprop ro.kernel.qemu)" == 1 || "$(avd shell getprop ro.boot.qemu)" == 1 ]]
test "$(avd shell getprop sys.boot_completed)" = 1
avd shell cmd connectivity airplane-mode enable
avd shell wm user-rotation lock 0
# Standard debug artifact has already been checked. This build stays on the runner.
test -f app/src/debug/AndroidManifest.xml
sed -i '/<\/application>/i\        <activity android:name=".CorrectionHost" android:exported="false"/>' app/src/debug/AndroidManifest.xml
apk=app/build/outputs/apk/debug/app-debug.apk
tools="$ANDROID_HOME/build-tools/34.0.0"
verify(){
  "$tools/aapt" dump badging "$1" > "$RUNNER_TEMP/metadata"
  grep -F "package: name='com.rehab2' versionCode='$2' versionName='1.2.$3'" "$RUNNER_TEMP/metadata"
  "$tools/apksigner" verify --print-certs "$1" | grep 'Signer #1 certificate SHA-256 digest:' > "$RUNNER_TEMP/cert-$2"
}
verify "$apk" 11302 1114
cp "$apk" "$RUNNER_TEMP/clean.apk"
test ! -e app/src/debug/java/CorrectionProbe.kt
cp tests/package-fg/CorrectionProbe.kt app/src/debug/java/
sed -i '/<\/manifest>/i\    <instrumentation android:name="com.rehab2.CorrectionProbe" android:targetPackage="com.rehab2"/>' app/src/debug/AndroidManifest.xml
grep -q 'com.rehab2.CorrectionProbe' app/src/debug/AndroidManifest.xml
REHAB_VERIFY_MIRROR=1 gradle --offline --no-daemon --max-workers=2 "-Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8" app:assembleDebug
# Build the previous source separately and change only its versionCode for recovery.
(
 cd build/recovery-source
 test "$(git rev-parse HEAD)" = 42ce39a20ea35e2b0159532926ba4db4dcc98226
 build_previous(){
   REHAB_VERIFY_MIRROR=1 gradle --offline --no-daemon --max-workers=2 "-Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8" app:assembleDebug
   verify "$apk" "$1" 1112
   cmp "$RUNNER_TEMP/cert-11302" "$RUNNER_TEMP/cert-$1"
 }
 build_previous 11300
 avd install "$apk"
 avd shell run-as com.rehab2 mkdir -p files
 avd shell run-as com.rehab2 touch files/synthetic-preservation
 sed -i 's/versionCode 11300$/versionCode 11303/' app/build.gradle
 test "$(git diff --name-only)" = app/build.gradle
 build_previous 11303
)
avd install -r "$RUNNER_TEMP/clean.apk"
avd shell run-as com.rehab2 test -f files/synthetic-preservation
avd install -r "$apk"
avd shell pm grant com.rehab2 android.permission.CAMERA
failed=0
for spec in 1200x1920:320 1920x1200:320 1080x2340:420 2340x1080:420; do
  avd shell wm density "${spec#*:}"
  avd shell wm size "${spec%:*}"
  avd shell wm size
  avd shell wm density
  avd shell settings put system font_scale 1.3
  sleep 2
  avd shell am instrument -w com.rehab2/com.rehab2.CorrectionProbe | tee "$RUNNER_TEMP/report"
  grep -F "PASS_1114_${spec%:*}" "$RUNNER_TEMP/report" || failed=1
done
avd install -r "build/recovery-source/$apk"
avd shell run-as com.rehab2 test -f files/synthetic-preservation
avd shell dumpsys package com.rehab2 | grep -F 'versionCode=11303 '
test "$failed" = 0
