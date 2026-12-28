# MametchiGP

[![Build Guide](https://img.shields.io/badge/Build-Guide-02303A?logo=gradle&logoColor=white)](#building)
![Android](https://img.shields.io/badge/Android-API%2026%E2%80%9336-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Frontend-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Core](https://img.shields.io/badge/Core-Dolphin%20Triforce-0095D5)
[![License: GPL v3+](https://img.shields.io/badge/License-GPLv3%2B-blue.svg)](LICENSE)

Android frontend built with Kotlin and Jetpack Compose for Sega Triforce **Mario Kart Arcade GP** (`GGPE01`) and **Mario Kart Arcade GP 2** (`GGPE02`).

The repository contains two modules: a standalone Compose application (`app/`) for disc verification, card/ghost management, and cabinet configuration, and a merged Dolphin Android frontend (`triforce-engine/Source/Android/`) that compiles against Dolphin's native C++ Triforce (`AM Baseboard`) core.

---

## Repository Structure

### `app/` (Standalone Compose Module)

Standalone Android application (`com.aistudio.opengp.mkgpzr`, `minSdk 26`, `targetSdk 36`) compiled directly from the root Gradle project. It serves as the launcher, asset manager, and configuration interface without an embedded emulator core.

- **Games Library**: Verifies `.iso`, `.gcm`, and `.chd` disc headers and computes `main.dol` SHA-1 checksums against known `GGPE02` (`MK2100-4-NA-MPR0-A36`) and `GGPE01` (`MKA3B8`) dumps via Storage Access Framework (SAF).
- **Mario Cards & Ghosts**: Manages local 3x69-byte (207-byte) Sanwa CRP-1231LR `.bin` card files and Time Attack ghost `.bin` files (`user/cards/`, `user/ghosts/`).
- **Triforce Hardware Config**: Syncs launcher settings to Dolphin `NativeConfig` (`SerialPort1 = 6`, `SIDevice0 = 11`, `TriforceIPRedirections = 0.0.0.0/0=127.0.0.1`, Vulkan/OpenGL backend, EFB scale, aspect ratio, VSync, audio volume).
- **BIOS & Boot Flow**: Adds SAF import for `segaboot.gcm` (~2 MiB Triforce IPL BIOS) to `User/Triforce/segaboot.gcm`, plus **Play** and **Test Menu** launch actions.

---

## Building

### Option A: Standalone Launcher (`app/`)

Open the repository root in Android Studio or build from the command line:

```bash
./gradlew :app:assembleDebug
```

This APK does not execute Triforce games; it verifies disc images and manages local cards, ghosts, and cabinet configuration.

### Option B: Playable Triforce APK (`triforce-engine/`)

Because Dolphin's C++ core (`Source/Core/`, `Externals/`, and the root `CMakeLists.txt`) is not vendored here, the playable APK must be built inside a `dolphin-emu/dolphin` checkout:

1. Clone Dolphin with all submodules:

   ```bash
   git clone --recursive https://github.com/dolphin-emu/dolphin.git
   ```

2. Replace `Source/Android/` in the cloned repository with `triforce-engine/Source/Android/` from this workspace.
3. Open `Source/Android/` in Android Studio.
4. In **SDK Manager -> SDK Tools**, install **CMake** (`3.25.0+`) and **Android NDK** (`30.0.15729638`, or update `ndkVersion` in `app/build.gradle.kts` to match another installed NDK r30 build such as `30.0.16248370`).
5. Sync Gradle and build or run the `arm64-v8a` target.

---

## Device Setup (`triforce-engine` Build)

1. Install the compiled `arm64-v8a` APK on an Android device.
2. In the **Games** tab, tap the **Triforce BIOS** strip and select your `segaboot.gcm` (~2 MiB) file to copy it to `User/Triforce/segaboot.gcm` (recommended for Test Menu access and full IPL checks).
3. Tap **Verify ISO / CHD** and select your `GGPE01` or `GGPE02` image, then tap **Play** or **Test Menu**.

---

## License and Legal

Licensed under the GNU General Public License v3.0 or later; see [LICENSE](LICENSE) and [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

This repository does not include any game binaries, disc images, or Triforce BIOS (`segaboot.gcm`) files. Users must supply their own legally obtained dumps.
