#!/usr/bin/env bash
set -euo pipefail
mkdir -p launch-capture
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# Reduce the virtual display and encoder workload without slowing animation time.
adb shell wm size 480x1068
adb shell wm density 184
for setting in animator_duration_scale transition_animation_scale window_animation_scale; do
    adb shell settings put global "$setting" 1
done
adb shell am force-stop com.android.settings
adb shell screenrecord --size 480x1068 --bit-rate 4000000 --time-limit 24 /sdcard/kabirui-launch-native.mp4 &
capture_pid=$!
sleep 1
status=0
adb shell am instrument -w -r -e verifyLaunchMotion true \
    -e class 'com.kabirinvents.kabirlauncher.LaunchAnimationTest#realAppLaunchSendsIconThumbnailForColdAndRepeatLaunches' \
    com.kabirinvents.kabirlauncher.test/androidx.test.runner.AndroidJUnitRunner \
    | tee launch-capture/launch-test.log || status=$?
wait "$capture_pid"
adb pull /sdcard/kabirui-launch-native.mp4 launch-capture/kabirui-launch-native.mp4
ffprobe -v error -select_streams v:0 -show_entries stream=avg_frame_rate,nb_frames,duration -of json launch-capture/kabirui-launch-native.mp4 | tee launch-capture/frames.json
ffprobe -v error -select_streams v:0 -show_entries frame=best_effort_timestamp_time -of csv=p=0 launch-capture/kabirui-launch-native.mp4 > launch-capture/timestamps.csv
grep -Eq 'OK \(1 test\)' launch-capture/launch-test.log
! grep -Eq '(INSTRUMENTATION_STATUS_CODE: -[234]|FAILURES!!!)' launch-capture/launch-test.log
test "$status" -eq 0
