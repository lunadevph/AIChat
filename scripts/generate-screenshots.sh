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

# Narrow phone viewport comparable to an HD+ Android device.
adb shell wm size 720x1600
adb shell wm density 320
trap 'adb shell wm size reset >/dev/null 2>&1 || true; adb shell wm density reset >/dev/null 2>&1 || true' EXIT

output="$PWD/app/build/generated-screenshots"
rm -rf "$output"
mkdir -p "$output"
# Keep the app installed until the gallery has been copied. Gradle's connected
# test runner can clean up the installation, and UiAutomation shell commands
# cannot reliably stage files in /data/local/tmp.
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --stacktrace --no-daemon -PnoBump
mapfile -t app_apks < <(find app/build/outputs/apk/debug -maxdepth 1 -name '*.apk' -type f)
mapfile -t test_apks < <(find app/build/outputs/apk/androidTest/debug -maxdepth 1 -name '*.apk' -type f)
[[ "${#app_apks[@]}" -eq 1 && "${#test_apks[@]}" -eq 1 ]] || {
  echo "Expected one debug APK and one instrumentation APK." >&2; exit 1;
}
adb install -r -t "${app_apks[0]}"
adb install -r -t "${test_apks[0]}"
adb shell pm clear com.android5.ai
set +e
adb shell am instrument -w -r \
  -e class com.android5.ai.ScreenshotGalleryTest \
  -e captureScreenshots true \
  com.android5.ai.test/androidx.test.runner.AndroidJUnitRunner 2>&1 |
  tr -d '\r' | tee "$output/runner.log"
test_status=$?
# A private run-as stream keeps PNG bytes intact, with no broad storage access.
adb exec-out run-as com.android5.ai tar -cf - files/ci-screenshots | tar -xf - -C "$output"
extract_status=$?
set -e
if (( test_status != 0 )) || ! grep -Eq '^OK \([1-9][0-9]* tests?\)' "$output/runner.log"; then
  echo "Gallery tests failed; captured PNGs (if any) remain available for debugging." >&2
  exit 1
fi
if (( extract_status != 0 )); then
  echo "Screenshot extraction failed." >&2
  exit "$extract_status"
fi
count=$(find "$output" -type f -name '*.png' | wc -l)
[[ "$count" -eq 23 ]] || { echo "Expected 23 screenshots, found $count." >&2; exit 1; }
echo "Captured $count screenshots in $output."
