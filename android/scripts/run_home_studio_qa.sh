#!/usr/bin/env bash
set -euo pipefail
build=android/app/build
out="$build/reports/home-studio"
namespace=com.kabirinvents.kabirlauncher
pkg="$namespace.studioqa"
mkdir -p "$out"
adb install -r "$build/outputs/apk/debug/app-debug.apk"
adb install -r -t "$build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
status=0
for test in HomeStudioUiTest FocusedUiTest#qaCaptureOnboarding; do
  timeout 250s adb shell am instrument -w -e class "$namespace.$test" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$test.txt" || status=1
  grep -q 'OK (1 test)' "$out/$test.txt" || status=1
done
adb pull "/sdcard/Android/data/$pkg/files/." "$out/" || status=1
find "$out" -maxdepth 1 -name '*.png' -printf '%f\n' | sort
exit "$status"
