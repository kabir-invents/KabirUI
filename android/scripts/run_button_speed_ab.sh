#!/usr/bin/env bash
set -euo pipefail
root="${RUNNER_TEMP:?}/button-ab"
app=com.kabirinvents.kabirlauncher
test="$app.test"
test_class="$app.ButtonFrameBenchmark"
mkdir -p "$root/results"
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put global animator_duration_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global window_animation_scale 1
: > "$root/results/frames.txt"
sample=0
for variant in glass flat flat glass glass flat; do
  sample=$((sample+1))
  adb shell am force-stop "$app"
  adb install -r "$root/$variant/app.apk"
  adb install -r "$root/$variant/test.apk"
  adb shell pm clear "$app"
  adb logcat -c
  adb shell am instrument -w -r -e class "$test_class" "$test/androidx.test.runner.AndroidJUnitRunner" |
    tee "$root/results/sample-$sample-$variant.txt"
  grep -Fq 'OK (1 test)' "$root/results/sample-$sample-$variant.txt"
  line="$(adb logcat -d -s KabirButtonAB:I | grep -E 'presses=[0-9]+ frames=[0-9]+ late=[0-9]+ p50_ms=[0-9.]+ p95_ms=[0-9.]+' | tail -1)"
  printf '%s %s %s\n' "$sample" "$variant" "${line##*KabirButtonAB: }" | tee -a "$root/results/frames.txt"
done
if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
  { echo '### Button frame measurements'; echo '~~~'; cat "$root/results/frames.txt"; echo '~~~'; } >> "$GITHUB_STEP_SUMMARY"
fi
