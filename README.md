# MametchiGP + Dolphin Triforce (Android `arm64-v8a`)

MametchiGP replaces Dolphin Android's standard XML home launcher with a clean **Cream & Deep Navy** **Jetpack Compose** cabinet frontend tailored for **Mario Kart Arcade GP** (`GGPE01`) and **Mario Kart Arcade GP 2** (`GGPE02`), wired directly onto **Dolphin Emulator's native C++ Triforce (`AM Baseboard`) core & Vulkan/GLES `SurfaceView`**.

## What Is Included in This Workspace

1. **`dolphin-android/Source/Android/`** — Complete merged Dolphin + MametchiGP Android frontend ready to copy straight into `Source/Android/` of a **`dolphin-emu/dolphin`** clone:
   - **Dolphin Core Forced Offline · App Layer Scalable**: Dolphin CMake flags and native config force the emulator core itself offline (`-DENABLE_ANALYTICS=OFF`, `-DUSE_DISCORD_PRESENCE=OFF`, `-DENABLE_AUTOUPDATE=OFF`, `TriforceIPRedirections = 0.0.0.0/0=127.0.0.1`, Achievements OFF, silent `Analytics.kt`), while keeping the Android app layer (`INTERNET` permissions & Kotlin/Compose architecture) open to scale with cloud features like a Firebase leaderboard later while still playing offline.
   - **64-bit Only (`arm64-v8a`)**: Configured with `abiFilters += listOf("arm64-v8a")` and CMake flexible page size alignment.
   - **MametchiGP UI & Custom Adaptive Icon**: Streamlined Cream (`#FAF4E6`) & Deep Navy (`#162B4D`) typography-first layout with zero preview bloat and custom Mametchi launcher icon.
   - **3-Tab Compose Launcher** (`org.dolphinemu.dolphinemu.opengp.*` + `ui.main.MainActivity`):
     - **Games**: Compact `segaboot.gcm` Triforce IPL BIOS bar & SAF importer (`User/Triforce/segaboot.gcm`), GP2 / GP1 game switcher (`GGPE02` / `GGPE01`), SAF `.iso`/`.gcm`/`.chd` header & `main.dol` SHA-1 verifier, **Play**, and **Test Menu** boot.
     - **Mario Cards**: Local 3×69-byte Sanwa CRP-1231LR `.bin` card & Time Attack ghost `.bin` manager (`User/Triforce/cards/` & `ghosts/`).
     - **Settings**: 7-page cabinet & graphics settings synced directly to Dolphin's `NativeConfig` (`SerialPort1 = 6`, `SIDevice0 = 11`, `TriforceIPRedirections = 0.0.0.0/0=127.0.0.1`, Vulkan/OGL, Aspect Ratio, EFB Scale, VSync, Audio Volume, FPS HUD, Touch/Gyro/Gamepad controls, CameraX NamCam2 preview, Local Wi-Fi LAN discovery).
   - **In-Game `SurfaceView` + Arcade Touch Overlay** (`EmulationActivity.kt` + `TriforceEmulationOverlay.kt`):
     - Runs Dolphin's native `EmulationFragment` `SurfaceView` with MametchiGP's collapsible **13-control arcade touch deck** (`SteerLeft`, `SteerRight`, draggable `TouchWheel`, optional Accelerometer tilt, `Gas`, `Brake`, `Item`, `Cancel`, `Start`, `Coin`, `Service`, `Test`, `Pause`, `FPS`), Cream & Navy Pause Card, Quick Save/Load, Reset, and live Settings sheet bridged via `InputOverrider.registerGameCube(0)` + synthetic operator keys (`KEYCODE_5`, `KEYCODE_F1`, `KEYCODE_F2`).
2. **`app/`** — Standalone MametchiGP Compose app preserved cleanly at the workspace root.

---

## How to Merge & Build in Android Studio

1. Clone **`https://github.com/dolphin-emu/dolphin`** locally **including recursive submodules** (`git clone --recursive https://github.com/dolphin-emu/dolphin.git`).
2. Replace `Source/Android/` inside that Dolphin clone with **`dolphin-android/Source/Android/`** from this workspace.
3. Open the `Source/Android/` folder in **Android Studio**.
4. In **SDK Manager → SDK Tools**, ensure **Android NDK (`30.0.15729638`)** and **CMake (`3.25.0+`)** are installed, then sync Gradle and build/run on your `arm64-v8a` Android device (**Build → Build APK(s)** or **Run**).

## Setup on Your Android Device

1. Install the compiled `arm64-v8a` APK.
2. On the **Games** tab, tap **Import** on the **Triforce BIOS** strip and select your legally obtained **`segaboot.gcm`**.
3. Tap **Verify ISO / CHD** and select your **Mario Kart Arcade GP** (`GGPE01`) or **Mario Kart Arcade GP 2** (`GGPE02`) image, then press **Play**.

## Legal

This repository contains **no copyrighted game code, BIOS files (`segaboot.gcm`), ROMs, or disc ISOs**. Provide your own legally obtained Triforce dumps and BIOS.
