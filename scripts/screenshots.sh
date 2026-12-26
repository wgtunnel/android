#!/usr/bin/env bash
# Generates store screenshots on a phone and an Android TV emulator and writes them to fastlane.
#
# Usage: scripts/screenshots.sh [phone|tv|all]
#
# Creates its own emulators (wgt_shots_phone, wgt_shots_tv) on first run and installs their system
# images if missing. Needs ANDROID_HOME or ANDROID_SDK_ROOT, or the SDK in ~/Android/Sdk.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
SDKMANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"
AVDMANAGER="$SDK/cmdline-tools/latest/bin/avdmanager"
EMULATOR="$SDK/emulator/emulator"
ADB="$SDK/platform-tools/adb"

# A Play image, so the split tunneling screen lists Chrome and YouTube
PHONE_IMAGE="${PHONE_IMAGE:-system-images;android-37.1;google_apis_playstore_ps16k;x86_64}"
TV_IMAGE="${TV_IMAGE:-system-images;android-36;android-tv;x86_64}"
VARIANT=FdroidDebug
APP_ID=com.zaneschepke.wireguardautotunnel.debug
RUNNER=androidx.test.runner.AndroidJUnitRunner
TEST_CLASS=com.zaneschepke.wireguardautotunnel.screenshots.ScreenshotTest
IMAGES="$ROOT/fastlane/metadata/android/en-US/images"
EMULATOR_GPU="${EMULATOR_GPU:-swiftshader_indirect}"

ensure_avd() {
    local name=$1 image=$2 device=$3
    if ! "$AVDMANAGER" list avd -c 2>/dev/null | grep -qx "$name"; then
        yes | "$SDKMANAGER" "$image" >/dev/null 2>&1
        echo no | "$AVDMANAGER" create avd -n "$name" -k "$image" -d "$device" >/dev/null
    fi
}

# avdmanager and the emulator don't always agree on where AVDs live, so ask avdmanager
avd_home() {
    "$AVDMANAGER" list avd 2>/dev/null | sed -n "s|^ *Path: \(.*\)/$1\.avd/\{0,1\}$|\1|p" | head -1
}

boot() {
    local name=$1 port=$2
    ANDROID_AVD_HOME="$(avd_home "$name")" "$EMULATOR" -avd "$name" -port "$port" -no-window -no-snapshot -no-audio -no-boot-anim \
        -gpu "$EMULATOR_GPU" >"$ROOT/build/screenshots-$name.log" 2>&1 &
    "$ADB" -s "emulator-$port" wait-for-device
    until [ "$("$ADB" -s "emulator-$port" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do
        sleep 2
    done
    # Keeps the screen on and animations quick, so captures don't catch a transition
    "$ADB" -s "emulator-$port" shell svc power stayon true
    "$ADB" -s "emulator-$port" shell input keyevent KEYCODE_WAKEUP
    "$ADB" -s "emulator-$port" shell wm dismiss-keyguard || true
    for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
        "$ADB" -s "emulator-$port" shell settings put global "$scale" 0
    done
}

capture() {
    local name=$1 port=$2 out=$3
    local serial="emulator-$port"
    STARTED+=("$serial")
    boot "$name" "$port"

    ANDROID_SERIAL="$serial" "$ROOT/gradlew" -p "$ROOT" --console=plain -q \
        ":app:install$VARIANT" ":app:install${VARIANT}AndroidTest"

    local result
    result=$("$ADB" -s "$serial" shell am instrument -w -e screenshots true -e class "$TEST_CLASS" \
        "$APP_ID.test/$RUNNER")
    echo "$result"

    local pulled="$ROOT/build/screenshots/$name"
    rm -rf "$pulled"
    mkdir -p "$pulled"
    "$ADB" -s "$serial" pull "/sdcard/Android/data/$APP_ID/files/screenshots/." "$pulled" >/dev/null || true
    if ! grep -q "^OK (" <<<"$result"; then
        echo "Screenshot test failed on $name, see ${pulled#"$ROOT/"}/failure.png" >&2
        return 1
    fi

    mkdir -p "$out"
    rm -f "$out"/*.png
    cp "$pulled"/*.png "$out"/
    echo "Saved $(ls "$out" | wc -l) screenshots to ${out#"$ROOT/"}"
    "$ADB" -s "$serial" emu kill >/dev/null 2>&1 || true
}

STARTED=()
cleanup() {
    for serial in "${STARTED[@]}"; do "$ADB" -s "$serial" emu kill >/dev/null 2>&1 || true; done
}
trap cleanup EXIT

target="${1:-all}"
mkdir -p "$ROOT/build"
if [ ! -x "$EMULATOR" ] || [ ! -x "$ADB" ]; then
    yes | "$SDKMANAGER" emulator platform-tools >/dev/null 2>&1
fi
if [ "$target" = phone ] || [ "$target" = all ]; then
    ensure_avd wgt_shots_phone "$PHONE_IMAGE" pixel_7
    capture wgt_shots_phone 5580 "$IMAGES/phoneScreenshots"
fi
if [ "$target" = tv ] || [ "$target" = all ]; then
    ensure_avd wgt_shots_tv "$TV_IMAGE" tv_1080p
    capture wgt_shots_tv 5582 "$IMAGES/tvScreenshots"
fi
