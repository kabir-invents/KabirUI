#!/usr/bin/env bash
set -euo pipefail

reports=android/app/build/reports
mkdir -p "$reports"
bash ./android/gradlew -p android :app:installDebug

smoke_status=0
instrumentation_status=0
python3 -u android/scripts/emu_smoke_test.py 2>&1 | tee "$reports/smoke.log" || smoke_status=$?
adb shell pm clear com.kabirinvents.kabirlauncher || true
adb push assets/aurora.webp /sdcard/Download/aurora.webp || true
args=()
if [[ -n ${TEST_CLASS:-} ]]; then
    args+=("-Pandroid.testInstrumentationRunnerArguments.class=$TEST_CLASS")
fi
bash ./android/gradlew -p android :app:connectedDebugAndroidTest "${args[@]}" 2>&1 | tee "$reports/instrumented.log" || instrumentation_status=$?

adb pull /sdcard/Download/clock_styles "$reports/clock_styles" || true
adb pull /sdcard/Download/battery_weather "$reports/battery_weather" || true
adb pull /sdcard/Download/v6_screenshots "$reports/v6_screenshots" || true
adb pull /sdcard/Android/data/com.kabirinvents.kabirlauncher/files "$reports/ui-captures" || true
# The Android test runner can uninstall its target at teardown.
if ! adb shell pm path com.kabirinvents.kabirlauncher | grep -q '^package:'; then
    adb install -r android/app/build/outputs/apk/debug/app-debug.apk || true
fi
timeout 150s python3 android/scripts/capture_v6_screenshots.py "$reports/screenshots" || true

printf 'Smoke exit: %s; instrumented exit: %s\n' "$smoke_status" "$instrumentation_status"
(( smoke_status == 0 && instrumentation_status == 0 ))
