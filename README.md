# OpenGP (Android — Offline Edition)

OpenGP for Android is an **offline-first** Kotlin and Jetpack Compose arcade launcher, disc image verifier, local Mario Card & Time Attack ghost manager, and tablet-friendly Triforce cabinet controller interface for **Mario Kart Arcade GP** (`GGPE01`) and **Mario Kart Arcade GP 2** (`GGPE02`).

This fork intentionally **removes all login systems, online ranking boards, external APIs, and remote website/database dependencies** so the APK operates completely offline on your Android phone or tablet.

## Roadmap & Features

- **100% Offline APK**: No account login, no Discord Rich Presence, no online leaderboard server, and no external database calls.
- **Full Android On-Screen Button Controls (Phone & Tablet)**:
  - Switchable **Full Arcade Buttons** mode (holdable `LEFT` / `RIGHT` steering pads, `GAS`, `BRAKE`, `ITEM`, `BACK / VS Cancel`, `COIN`, `START`, `SERVICE`, `TEST`, `PAUSE`, and `FPS` overlay) or **Wheel & Pedals** drag wheel + optional accelerometer tilt steering.
  - Hardware gamepad and physical keyboard mappings configurable in Settings.
- **Games Library & Disc Verification**: Inspects user-supplied `.iso`, `.gcm`, and `.chd` disc images via Android's Storage Access Framework, validates the GameCube/Triforce header (`0xC2339F3D`), computes `main.dol` SHA-1 checksums, and checks supported releases (`MK2100-4-NA-MPR0-A36` and `MKA3B8`).
- **Local Mario Cards & Time Attack Ghosts**: Creates, selects, formats, renames, imports, and exports 3×69-byte Sanwa CRP-1231LR Mario Card `.bin` files and 32-byte Time Attack ghost recordings stored locally on device.
- **NamCam2 & Local LAN Link**: Uses Android CameraX (or built-in SMPTE color bars) for NamCam2 racer portraits and optional local Wi-Fi UDP discovery for 1–4 linked cabinets.

## Native Runtime Note (Full Android Port Feasibility)

- **Launcher, Storage, Controls & I/O**: Fully native Android (Kotlin + Jetpack Compose + CameraX + DataStore + SAF).
- **Executing Original `main.dol` Game Code on Android**: The original upstream project relies on desktop static recompilation (`gekkorecomp`, which outputs C++ that must be compiled and linked on PC). To execute user-provided Triforce `main.dol` binaries directly inside a standalone Android APK without distributing copyrighted code, the C++ PowerPC Gekko interpreter/JIT (`runtime/ppc/interpreter.cpp`), Triforce hardware/JVS/MagCard HLE, GX-to-Vulkan/GLES3 renderer, and AX audio bridge must be integrated via **Android NDK (C++20 / GameActivity / Vulkan)**. Currently, this APK runs an interactive Kotlin Triforce cabinet I/O simulation alongside full disc verification and local save management.

## Legal

This repository contains **no copyrighted game code, ROMs, ISOs, or assets**. Supply your own legally obtained disc images.
OpenGP is licensed under the **GPL-3.0-or-later** (see [LICENSE](LICENSE)). See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for third-party licenses including M PLUS Rounded 1c (OFL).
