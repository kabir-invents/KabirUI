#!/usr/bin/env bash
# Run only on the disposable Android emulator in the visual QA workflow.
set -euo pipefail
phase=$1
out=$2/dogfood
pkg=com.kabirinvents.kabirlauncher
mkdir -p "$out"
device() { agent-device "$@" --session "kabir-$phase" --platform android; }
screen() {
  local name=$1
  device audit | tee "$out/$name-audit.txt"
  device snapshot -i | tee "$out/$name-tree.txt"
  device screenshot "$out/$name.png"
}
device open "$pkg" --activity "$pkg/.MainActivity" --no-test-ime
trap 'device close' EXIT
if [[ $phase == intro ]]; then
  device wait text Continue 20000
  screen language
  device press 'text="Continue"' --settle
  device wait text Introducing 15000
  screen welcome
  device back --system --settle
  device wait text Continue 15000
  screen language-after-back
else
  # Swipe along the same Home path as the CI gesture test at 960 x 2130.
  device wait stable 700 10000
  screen home
  device swipe 480 1746 480 852 --settle
  device wait text 'All Apps' 12000
  screen drawer
  device press 'App drawer actions' --settle
  screen drawer-menu
  device press 'App drawer settings' --settle
  device wait text 'App drawer' 12000
  screen drawer-settings
fi
