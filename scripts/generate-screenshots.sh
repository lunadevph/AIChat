#!/usr/bin/env bash
# Run only on a dedicated, disposable emulator. The test uses synthetic app data.
set -euo pipefail
cd "$(dirname "$0")/.."

# Never clear the user's personal app data or select a physical device.
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == "1" ]] || {
  echo "Screenshot capture requires a disposable Android emulator." >&2
  exit 1
}
if [[ "${AI_CHAT_DISPOSABLE_EMULATOR:-}" != "1" ]]; then
  echo "Set AI_CHAT_DISPOSABLE_EMULATOR=1 to confirm this emulator may be reset." >&2
  exit 1
fi
adb shell pm clear com.android5.ai >/dev/null 2>&1 || true
adb shell rm -rf /data/local/tmp/aichat-ci-screenshots

# Narrow phone viewport comparable to an HD+ Android device.
adb shell wm size 720x1600
adb shell wm density 320
trap 'adb shell wm size reset >/dev/null 2>&1 || true; adb shell wm density reset >/dev/null 2>&1 || true' EXIT

output="$PWD/app/build/generated-screenshots"
rm -rf "$output"
mkdir -p "$output"
set +e
./gradlew :app:connectedDebugAndroidTest --stacktrace --no-daemon -PnoBump \
  -Pandroid.testInstrumentationRunnerArguments.class=com.android5.ai.ScreenshotGalleryTest \
  -Pandroid.testInstrumentationRunnerArguments.captureScreenshots=true
test_status=$?
# Staged copies survive AGP uninstallation and require no storage permissions.
adb pull /data/local/tmp/aichat-ci-screenshots/. "$output/"
extract_status=$?
set -e
if (( test_status != 0 )); then
  echo "Gallery tests failed; any captured PNGs remain available for debugging." >&2
  exit "$test_status"
fi
if (( extract_status != 0 )); then
  echo "Screenshot extraction failed." >&2
  exit "$extract_status"
fi
count=$(find "$output" -type f -name '*.png' | wc -l)
[[ "$count" -eq 16 ]] || { echo "Expected 16 screenshots, found $count." >&2; exit 1; }
echo "Captured $count screenshots in $output."
