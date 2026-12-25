---
name: verify-rewardcardsoffline
description: Verify Reward Cards Offline on Android after changes to card creation, widget selection or Back navigation.
---

## Doctor

Use Bash in a clean checkout. Set `ANDROID_VERIFY_HOST` to a machine with KVM and `ANDROID_VERIFY_SDK` to its Android SDK with API 35. Run `nomad-heavy --status` and require that machine to be ready. Require executable `gradlew` and `tools/run-instrumented-test.sh`. Check the image, KVM and unused private ports under the lock in Launch. If the check fails, stop. Never attach to an existing device.

## Launch

Submit each `drive` call as a background Bash job with `timeout: 0`. Wait for its exit before reading the log.

```bash
set -eo pipefail
sdk=${ANDROID_VERIFY_SDK:?}
host=${ANDROID_VERIFY_HOST:?}
proof=$(mktemp -d -t rewards-verify.XXXXXXXX)
echo "proof=$proof"
drive() {
  setsid --fork --wait nomad-heavy --host "$host" --mem 8G --env ANDROID_HOME="$sdk" --env ANDROID_SDK_ROOT="$sdk" \
    --lock /tmp/rco-emulator.lock --cleanup --checkout "$PWD" -- bash -ec '
      test -w /dev/kvm
      test -e "$ANDROID_HOME/system-images/android-35/google_apis/x86_64/system.img"
      test -z "$(ss -H -ltn "sport = :5039 or sport = :5584 or sport = :5585")"
      tools/run-instrumented-test.sh "com.local.rewardcards.$1" 35
    ' bash "$1" |& tee "$proof/$1.log"
}
drive WidgetTapShowsTappedCardTest &
```

Require `emulator emulator-5584 API level: 35` and both APK installs before the first method starts.

## Drive

The launch runs both widget journeys. Read `skill://verify-rewardcardsoffline/features/README.md` for the single-method commands and the separate Add card journey. Run serially. Each call starts a wiped emulator.

## Evidence

Check each selected method name and its `INSTRUMENTATION_STATUS_CODE: 0` in the same log. Require `OK (2 tests)` for the widget class or `OK (1 test)` for one method. Require `INSTRUMENTATION_CODE: -1` at the end. If a marker is missing, repeat Doctor before another run.

## Cleanup

The runner stops the emulator and private ADB server and deletes the temporary device. Nomad removes the mirror. Run `ssh "${ANDROID_VERIFY_HOST:?}" 'ss -H -ltn "sport = :5039 or sport = :5584 or sport = :5585"'` and expect no listeners. Retain the logs in `$proof`.
