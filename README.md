# Reward Cards Offline

Offline loyalty card barcodes for Android widgets and a Linux desktop app. One Compose Multiplatform 1.13.0 codebase in `shared/` draws the same screens for both.

Cards are stored on the device only. The Android app requests no permissions, opts out of cloud backup and device-to-device transfer, and blocks cleartext traffic.

## What it does

- **Saved cards.** Each card holds a name, a barcode value, a barcode format and an optional member code (1-8 digits) for tills that type the number in instead of scanning. Built-in suggestions cover Everyday Rewards, Flybuys, Betty's Burgers and Gelatissimo.
- **Barcodes.** Code 128, QR code, EAN-13, EAN-8, UPC-A, UPC-E, Code 39, Code 93, ITF, Codabar, PDF417, Data Matrix and Aztec. A value that does not fit its chosen format falls back to Code 128 where possible.
- **Android widget.** A home-screen widget shows one saved card's barcode. Pick the card from the widget's configuration screen or from the app. Removing a card tells you any widget showing it will stop drawing its barcode.
- **Full-screen card.** Tap a card to show it full screen at maximum brightness, with the member code under the barcode when one is saved.
- **Desktop app.** The same card list, editor and full-screen view, stored in a `cards.properties` file under the user's data folder (`~/.local/share/rewardcards` on Linux).
- **Themes.** Light and dark colours follow the system setting.

## Layout

- `shared/` - Compose Multiplatform screens, card model, barcode rendering and storage interfaces.
- `app/` - Android app, widget and activities (`com.local.rewardcards`).
- `desktopApp/` - Linux, macOS and Windows desktop packaging.
- `baselineprofile/` - Android baseline profile module.
- `mutants/` - mutation patches for the test suite.
- `tools/run-instrumented-test.sh` - runs one instrumented test class on a private headless emulator.

## Build and test

Use the checked-in Gradle wrapper, JDK 17 and Android SDK 37.1, which Compose Multiplatform 1.13.0 needs (`compileSdk 37.1`, `targetSdk 36`, `minSdk 26`).

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :shared:desktopTest :desktopApp:test
./gradlew :desktopApp:createDistributable
```

`scripts/install-desktop.sh` puts the built desktop app in the app menu; `--uninstall` removes it. `tools/run-instrumented-test.sh TEST_CLASS [API_LEVEL]` runs an instrumented test on a private emulator, for example `tools/run-instrumented-test.sh all 35`.

Debug and release builds use this app's own key from the git-ignored `.signing/` directory (`signing.properties`: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without it, builds fall back to the machine's debug key, which Android rejects as an update to an installed copy.

`.github/workflows/ci.yml` runs the unit tests, builds the debug APK and runs the desktop tests on push and pull requests.

## Licence

MIT in `LICENSE`.
