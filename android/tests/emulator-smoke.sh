#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# CI emulator only. Do not change a physically attached device's resolution.
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
cleanup() {
  adb shell wm size reset || true
  adb shell wm density reset || true
}
trap cleanup EXIT
adb shell wm size 1024x600
adb shell wm density 240
adb shell input keyevent 82
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r launcher/build/outputs/apk/debug/launcher-debug.apk
adb logcat -c
for component in com.vehicortex.inspector/.MainActivity com.vehicortex.launcher/.LauncherActivity; do
  package="${component%%/*}"
  for attempt in 1 2; do
    adb shell am force-stop "$package"
    launch="$(adb shell am start -W -n "$component")"
    printf '%s\n' "$launch"
    grep -q 'Status: ok' <<< "$launch"
    sleep 2
    adb shell pidof "$package"
    adb shell input keyevent 3
    sleep 1
  done
  adb shell am force-stop "$package"
done
# Emulated launch and background/foreground only; not a camera or vehicle test.
if adb logcat -d -s AndroidRuntime:E | grep -E 'Process: com\.vehicortex\.(inspector|launcher),'; then
  adb logcat -d -s AndroidRuntime:E
  exit 1
fi
echo 'PASS: emulator activity lifecycle smoke at 1024x600'
