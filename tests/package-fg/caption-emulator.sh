#!/usr/bin/env bash
# Ephemeral same-package instrumentation on a clean GitHub-hosted AVD only.
set -euo pipefail
trap 'echo "AAC probe failed at line $LINENO"' ERR
test "$GITHUB_ACTIONS" = true
test "$RUNNER_ENVIRONMENT" = github-hosted
test "$GITHUB_REF" = refs/heads/codex/issue12-aac-preview
test -c /dev/kvm
if ! test -w /dev/kvm; then sudo chgrp "$(id -gn)" /dev/kvm; sudo chmod g+rw /dev/kvm; fi
image='system-images;android-34;default;x86_64'
sdkmanager emulator "$image" </dev/null >/dev/null
export ANDROID_AVD_HOME="$RUNNER_TEMP/caption-avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd -n captions -k "$image" -p "$ANDROID_AVD_HOME/captions.avd"
"$ANDROID_HOME/emulator/emulator" -avd captions -port 5554 -no-window -no-snapshot -no-boot-anim -noaudio -gpu swiftshader_indirect -memory 2048 -cores 2 -camera-front none -camera-back none >"$RUNNER_TEMP/captions.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
avd() { timeout 120 "$ANDROID_HOME/platform-tools/adb" -s emulator-5554 "$@"; }
for n in {1..100}; do
  kill -0 "$pid" || { tail -25 "$RUNNER_TEMP/captions.log"; exit 1; }
  if [[ "$(avd shell getprop sys.boot_completed 2>/dev/null || true)" == 1 ]]; then break; fi
  sleep 2
done
[[ "$(avd shell getprop ro.kernel.qemu)" == 1 || "$(avd shell getprop ro.boot.qemu)" == 1 ]]
test "$(avd shell getprop sys.boot_completed)" = 1
avd shell cmd connectivity airplane-mode enable
avd shell wm user-rotation lock 0
# Standard debug artifact has already been checked and uploaded. This build stays on the runner.
test -f app/src/debug/AndroidManifest.xml
test ! -e app/src/debug/java/CaptionProbe.kt
cp tests/package-fg/CaptionProbe.kt app/src/debug/java/
sed -i '/<\/manifest>/i\    <instrumentation android:name="com.rehab2.CaptionProbe" android:targetPackage="com.rehab2"/>' app/src/debug/AndroidManifest.xml
grep -q 'com.rehab2.CaptionProbe' app/src/debug/AndroidManifest.xml
REHAB_VERIFY_MIRROR=1 gradle --offline --no-daemon --max-workers=2 "-Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8" app:assembleDebug
avd install app/build/outputs/apk/debug/app-debug.apk
for size in 1600x1000 1000x1600 720x1440; do
  avd shell wm size "$size"
  sleep 2
  avd shell am instrument -w com.rehab2/com.rehab2.CaptionProbe | tee "$RUNNER_TEMP/$size.txt"
  grep -F "PASS_AAC_200_$(( ${size%x*} / 5 ))x" "$RUNNER_TEMP/$size.txt"
done
