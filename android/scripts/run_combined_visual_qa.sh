#!/usr/bin/env bash
set -euo pipefail
base=android/app/build
out="$base/reports/combined-visual"
mkdir -p "$out"
adb install -r "$base/outputs/apk/debug/app-debug.apk"
adb install -r -t "$base/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
pkg=com.kabirinvents.kabirlauncher
status=0
if [[ "${GITHUB_REF_NAME:-}" == qa/visual-discovery-6 || "${GITHUB_REF_NAME:-}" == qa/liquid-glass-dec12 ]]; then
  adb shell wm size 1080x2340
  adb shell wm density 480
  # Keep the system inset while suppressing status-bar glyphs on release captures.
  adb shell cmd statusbar send-disable-flag clock system-icons notification-icons
  git rev-parse HEAD > "$out/source-sha.txt"
  adb shell dumpsys package "$pkg" | awk '/versionCode=|versionName=/{print}' > "$out/app-version.txt"
fi
for method in qaCaptureLiveLauncher qaCaptureSettingsAndTools qaCaptureOnboarding qaCapturePineGlassStates qaCapturePineGlassDestinations backupReviewDescribesSelectedFileBeforeRestore; do
  timeout 245s adb shell am instrument -w -e class "$pkg.FocusedUiTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
done
if [[ "${GITHUB_REF_NAME:-}" == qa/pine-glass-actions ]]; then
  appearance_cases=(
    appMenuHasOnlyOneModalAndCustomizationIsAccessible
    folderEditorsAndStylePickerInBothAppearances
    collectionEditorsKeepTheirPrimaryActionReachable
    widgetEditorsInBothAppearancesAtLargeText
    drawerMenusAndLargeTextIndexInBothAppearances
  )
  for method in "${appearance_cases[@]}"; do
    timeout 245s adb shell am instrument -w -e class "$pkg.AppearanceCompletionUiTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
    grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  done
fi
if [[ "${GITHUB_REF_NAME:-}" == qa/visual-discovery-6 || "${GITHUB_REF_NAME:-}" == qa/liquid-glass-dec12 ]]; then
  for method in settingsTopicsNavigateAndSearchKeepsResultsOnly allPublicPagesAndEmptyStatesInBothAppearances; do
    timeout 245s adb shell am instrument -w -e class "$pkg.AppearanceCompletionUiTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
    grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  done
fi
if [[ "${GITHUB_REF_NAME:-}" == qa/visual-discovery-6 || "${GITHUB_REF_NAME:-}" == qa/liquid-glass-dec12 ]]; then
  method=quickSearchPhoneWithKeyboard
  timeout 120s adb shell am instrument -w -e class "$pkg.LauncherInstrumentedTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  method=qaCapturePortraitStudios
  timeout 180s adb shell am instrument -w -e class "$pkg.FocusedUiTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  method=captureBatteryPreviewsFromOneByOneThroughThreeByThree
  timeout 120s adb shell am instrument -w -e class "$pkg.WidgetStyleRenderingTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  method=captureAllBuiltInStoreWidgetsAtNineSizes
  timeout 220s adb shell am instrument -w -e class "$pkg.WidgetStyleRenderingTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  method=qaCaptureWidgetsOnHome
  adb shell dumpsys battery unplug
  adb shell dumpsys battery set level 88
  timeout 160s adb shell am instrument -w -e qa_widget_level 88 -e class "$pkg.FocusedUiTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  adb shell dumpsys battery reset
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  method=groupedSettingsAtPhoneWidth
  timeout 120s adb shell am instrument -w -e class "$pkg.AppearanceCompletionUiTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$method.txt" || status=1
  grep -q 'OK (1 test)' "$out/$method.txt" || status=1
  adb shell cmd statusbar send-disable-flag none
  adb shell wm size reset
  adb shell wm density reset
fi
adb pull "/sdcard/Android/data/$pkg/files/." "$out/" || status=1
find "$out" -maxdepth 1 -name 'redesign-qa-*.png' | wc -l
exit "$status"
