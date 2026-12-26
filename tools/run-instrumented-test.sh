#!/usr/bin/env bash
# Builds the debug and androidTest APKs, boots a headless emulator and runs one instrumented test
# class (or "all"). The build finishes before the emulator starts, so both never share memory.
# Usage: tools/run-instrumented-test.sh TEST_CLASS [API_LEVEL]
# Needs /dev/kvm and ANDROID_HOME (or a single /nix/store/*androidsdk) with the matching google_apis x86_64
# system image. REWARD_CARDS_EMULATOR_SDK names another SDK for the emulator and its image.
#
# Device safety: every adb call goes to a private adb server (ADB_SERVER_PORT) and names this
# script's own emulator by serial, so a phone or another emulator that is visible on the host's
# shared adb server (port 5037) is never reached. Two runs on one host need different
# EMULATOR_PORT and ADB_SERVER_PORT values.
set -euo pipefail
CLASS="$1"
DEFAULT_API_LEVEL=35
API="${2:-$DEFAULT_API_LEVEL}"
ADB_SERVER_PORT="${ADB_SERVER_PORT:-5039}"
EMULATOR_PORT="${EMULATOR_PORT:-5584}"
EMULATOR_MEMORY_MB=2048
EMULATOR_CORES=4
ADB_WAIT_SECONDS=600
BOOT_POLLS=300
BOOT_POLL_SECONDS=2
BROADCAST_IDLE_SECONDS=300
GRADLE_HEAP=1g
SERIAL="emulator-$EMULATOR_PORT"

export ANDROID_HOME="${ANDROID_HOME:-$(ls -d /nix/store/*androidsdk/libexec/android-sdk | head -1)}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
EMULATOR_SDK="${REWARD_CARDS_EMULATOR_SDK:-$ANDROID_HOME}"
ADB_BIN="$EMULATOR_SDK/platform-tools/adb"

./gradlew --no-daemon --console=plain "-Dorg.gradle.jvmargs=-Xmx$GRADLE_HEAP" -Dorg.gradle.configuration-cache=false \
  :app:assembleDebug :app:assembleDebugAndroidTest

unset ADB_SERVER_SOCKET ANDROID_ADB_SERVER_ADDRESS ANDROID_SERIAL
export ANDROID_ADB_SERVER_PORT="$ADB_SERVER_PORT"
adb_emulator() { "$ADB_BIN" -s "$SERIAL" "$@"; }

# No cleanup trap yet: when the guard below refuses, the server and the emulator belong to another run.
"$ADB_BIN" start-server
devices_output="$("$ADB_BIN" devices)"
if grep -q "^$SERIAL" <<<"$devices_output"; then
  echo "$SERIAL is already on the private adb server (port $ADB_SERVER_PORT); another run uses these ports" >&2
  exit 1
fi

WORK="$(mktemp -d)"
export ANDROID_AVD_HOME="$WORK/avd" ANDROID_USER_HOME="$WORK/user"
mkdir -p "$ANDROID_AVD_HOME" "$ANDROID_USER_HOME"
EMULATOR_PID=""
cleanup() {
  if [ -n "$EMULATOR_PID" ]; then
    adb_emulator emu kill >/dev/null 2>&1 || kill "$EMULATOR_PID" 2>/dev/null || true
    wait "$EMULATOR_PID" 2>/dev/null || true
  fi
  # ANDROID_ADB_SERVER_PORT is the private port, so this never touches the shared server on 5037.
  "$ADB_BIN" kill-server >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

export ANDROID_HOME="$EMULATOR_SDK" ANDROID_SDK_ROOT="$EMULATOR_SDK"
AVDMANAGER="$(ls "$EMULATOR_SDK"/cmdline-tools/*/bin/avdmanager | head -1)"
echo no | "$AVDMANAGER" create avd -n test -k "system-images;android-$API;google_apis;x86_64" -d pixel_6 --force
"$EMULATOR_SDK/emulator/emulator" -avd test -port "$EMULATOR_PORT" -no-window -no-audio -no-boot-anim -no-snapshot \
  -no-metrics -gpu swiftshader_indirect -accel on -memory "$EMULATOR_MEMORY_MB" -cores "$EMULATOR_CORES" -wipe-data \
  > "$WORK/emulator.log" 2>&1 &
EMULATOR_PID=$!

timeout "$ADB_WAIT_SECONDS" "$ADB_BIN" -s "$SERIAL" wait-for-device
booted=""
for _ in $(seq 1 "$BOOT_POLLS"); do
  if [ "$(adb_emulator shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then
    booted=1
    break
  fi
  sleep "$BOOT_POLL_SECONDS"
done
if [ -z "$booted" ]; then
  echo "$SERIAL did not finish booting after $((BOOT_POLLS * BOOT_POLL_SECONDS)) seconds" >&2
  tail -20 "$WORK/emulator.log" >&2
  exit 1
fi

# Nothing below installs or changes a setting until the target is confirmed to be an emulator.
qemu="$(adb_emulator shell getprop ro.kernel.qemu | tr -d '\r')"
if [ "$qemu" != 1 ]; then
  echo "$SERIAL is not an emulator (ro.kernel.qemu=$qemu); refusing to install" >&2
  exit 1
fi
echo "emulator $SERIAL API level: $(adb_emulator shell getprop ro.build.version.sdk | tr -d '\r')"
for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb_emulator shell settings put global "$scale" 0
done

adb_emulator install -r app/build/outputs/apk/debug/app-debug.apk
adb_emulator install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# sys.boot_completed is set before apps get BOOT_COMPLETED. Until they have handled it, screens take seconds to open and
# UiAutomator can miss them.
if ! timeout "$BROADCAST_IDLE_SECONDS" "$ADB_BIN" -s "$SERIAL" shell am wait-for-broadcast-idle; then
  echo "$SERIAL was still delivering broadcasts after $BROADCAST_IDLE_SECONDS seconds" >&2
  exit 1
fi
FILTER=()
if [ "$CLASS" != all ]; then FILTER=(-e class "$CLASS"); fi
mkdir -p emu-out
set +e
adb_emulator shell am instrument -w -r "${FILTER[@]}" com.local.rewardcards.test/androidx.test.runner.AndroidJUnitRunner \
  | tee emu-out/instrument.txt
adb_emulator logcat -d > emu-out/logcat.txt 2>&1
# Names each failed test the way Gradle does.
tr -d '\r' < emu-out/instrument.txt | awk '
  sub(/^INSTRUMENTATION_STATUS: class=/, "") { class = $0; sub(/.*\./, "", class) }
  sub(/^INSTRUMENTATION_STATUS: test=/, "") { test = $0 }
  /^INSTRUMENTATION_STATUS_CODE: -[12]/ { print class " > " test " FAILED" }'
# am instrument exits 0 even when tests fail, so read the verdict from its output.
if grep -q '^INSTRUMENTATION_CODE: -1' emu-out/instrument.txt && ! grep -q 'INSTRUMENTATION_STATUS_CODE: -[12]' emu-out/instrument.txt; then
  exit 0
fi
exit 1
