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
else
    # This method runs below with Android animations enabled.
    args+=("-Pandroid.testInstrumentationRunnerArguments.notClass=com.kabirinvents.kabirlauncher.LaunchAnimationTest#realAppLaunchSendsIconThumbnailForColdAndRepeatLaunches")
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

launch_motion_status=0
if [[ -z ${TEST_CLASS:-} && -f android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk ]]; then
    # The standard suite runs with motion disabled for deterministic layouts.
    # Run the real app launch separately with Android's transitions enabled.
    adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    for setting in animator_duration_scale transition_animation_scale window_animation_scale; do
        adb shell settings put global "$setting" 1
    done
    adb shell am force-stop com.android.settings
    adb shell screenrecord --size 720x1280 --bit-rate 6000000 --time-limit 30 /sdcard/kabirui-app-launch.mp4 &
    capture_pid=$!
    adb shell am instrument -w -r \
        -e verifyLaunchMotion true \
        -e class com.kabirinvents.kabirlauncher.LaunchAnimationTest#realAppLaunchSendsIconThumbnailForColdAndRepeatLaunches \
        com.kabirinvents.kabirlauncher.test/androidx.test.runner.AndroidJUnitRunner \
        | tee "$reports/launch-motion-enabled.log" || launch_motion_status=$?
    # am instrument can exit zero after a reported test failure or assumption skip.
    grep -Eq 'OK \(1 test\)' "$reports/launch-motion-enabled.log" || launch_motion_status=1
    if grep -Eq '(INSTRUMENTATION_STATUS_CODE: -[234]|FAILURES!!!)' "$reports/launch-motion-enabled.log"; then
        launch_motion_status=1
    fi
    wait "$capture_pid" || true
    adb pull /sdcard/kabirui-app-launch.mp4 "$reports/kabirui-app-launch.mp4" || true
    for setting in animator_duration_scale transition_animation_scale window_animation_scale; do
        adb shell settings put global "$setting" 0
    done
fi
printf 'Smoke exit: %s; instrumented exit: %s; motion-enabled exit: %s\n' "$smoke_status" "$instrumentation_status" "$launch_motion_status"
(( smoke_status == 0 && instrumentation_status == 0 && launch_motion_status == 0 ))
