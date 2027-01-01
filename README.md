<p align="center">
  <img src="assets/icon.png" width="112" alt="CallFreeze Icon" />
</p>

<h1 align="center">CallFreeze</h1>

<p align="center">
  <strong>Freeze Calls, Keep Data.</strong><br />
  Block incoming cellular calls (<em>"subscriber unavailable"</em>) while keeping mobile data alive — without Airplane Mode.
</p>

<p align="center">
  <a href="https://github.com/sachinmandawi/CallFreeze/releases/latest">
    <img src="https://img.shields.io/github/v/release/sachinmandawi/CallFreeze?label=release&style=flat-square" alt="Latest Release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-3DDC84?style=flat-square" alt="Android 8.0+ (API 26-35)" />
  <img src="https://img.shields.io/badge/Backend-Shizuku%20%7C%20Root-2F6BFF?style=flat-square" alt="Shizuku or Root" />
</p>

## Download

Get the latest signed release APK (`v1.0.4`, `v1 + v2 + v3` signed) from [GitHub Releases](https://github.com/sachinmandawi/CallFreeze/releases/latest).

**Requirements:**
- Android **8.0+** (`minSdk 26`, `targetSdk 35`)
- **Shizuku** (non-root) **or** **Root** (KernelSU / Magisk / APatch)

## Screenshots

<p align="center">
  <img src="screenshots/01_CallFreeze_Freeze_Calls_Keep_Data.png" width="185" alt="Freeze Calls, Keep Data" />
  <img src="screenshots/02_CallFreeze_Calls_Frozen_5G_Alive.png" width="185" alt="Calls Frozen, 5G Alive" />
  <img src="screenshots/03_CallFreeze_Smart_Auto_Freeze.png" width="185" alt="Smart Auto-Freeze" />
  <img src="screenshots/04_CallFreeze_Device_Safe_Presets.png" width="185" alt="Device-Safe Presets" />
</p>
<p align="center">
  <img src="screenshots/05_CallFreeze_Live_Activity_Logs.png" width="185" alt="Live Activity Logs" />
  <img src="screenshots/06_CallFreeze_Root_Shizuku_Safety.png" width="185" alt="Root, Shizuku & Safety" />
  <img src="screenshots/07_CallFreeze_Color_Themes.png" width="185" alt="44+ Color Themes" />
</p>

<p align="center"><sub>Store preview cards (app v1.0.4 features the minimal 4-tab UI with Slide to Freeze/Restore and silent OEM detection).</sub></p>

## Features

### Core Control (`Freeze` Tab)
- **Animated Slide to Freeze / Restore:** Icon-free, frame-synced hero slider with subtle snowfall and haptic feedback.
- **Exact Automatic Snapshot & Restore:** Silently backs up your original network masks, settings, and any disabled IMS packages before applying. Restoring puts everything back cleanly — even after rebooting — with a safe `Emergency Restore` fallback and reboot re-apply failure reminders.
- **Clean SIM Target Row:** Freeze `SIM 1`, `SIM 2`, or `Both` — absent SIM slots and `Both` hide automatically on single-SIM devices.
- **Custom Auto-Off Timer:** Compact `HR : MIN` duration dialog right on Home.
- **Experimental 5G NR Keep-Alive:** Optional `LTE + LTE_CA + NR` mask (`11000001000000000000`) alongside the safe default `LTE + LTE_CA` mask (`01000001000000000000`).
- **Quick Settings Tile & Persistent Notification:** One-tap freeze/restore control showing active SIM & radio (`SIM 1 · LTE` / `SIM 1&2 · 5G`).

### Per-App Auto Freeze (`Apps` Tab)
- Automatically freezes calls when selected apps open (BGMI, Free Fire, YouTube, study apps) with a **10s exit grace delay** so brief app switches never drop protection.
- Ignores SystemUI, permission popups, and CallFreeze itself.

### Smart Automation & Safety (`Auto` Tab)
- **DND Sync:** Freezes while Do Not Disturb is active and restores when DND turns off.
- **Daily Schedule:** Same-day or overnight schedules using a clean `HR : MIN` picker with Doze-proof exact alarms.
- **Charging Freeze:** Freeze on plug-in and restore when unplugged.
- **Auto-Heal Watchdog:** Checks every **3m** while frozen and re-applies the freeze on confirmed mask drift (capped at 3 consecutive failures, never flaps on unreadable masks).
- **Low-Battery Restore (≤ 15%):** Automatically restores calls when battery drops to 15% or lower.
- **Screen-Off Restore (15m off):** Restores calls automatically after the screen stays off for 15 minutes.

### Diagnostics, Safety & Themes (`Settings` Tab)
- **Slide-Over Logs (`Settings → Diagnostics → Logs`):** Live **`Verify Now`** health check that verifies both network masks and per-slot IMS registration (`mImsRegistered`) so `LTE+NR`-only calls are never mislabeled as frozen, plus equal-size **`Copy Report`** and **`Clear`** buttons (also clears persisted crash logs).
- **Silent Device-Safe Detection:** Automatically detects Xiaomi HyperOS/MIUI (never disables persistent `com.mediatek.ims`), Samsung One UI (never disables `com.sec.imsservice`), Stock/Pixel, OnePlus/realme, vivo/iQOO, and Android 9–11 in the background — no manual preset setup required.
- **4-Tab Floating Glass UI & 44 Themes:** `Freeze` · `Apps` · `Auto` · `Settings` with smooth back-flow handling and opt-in rewarded ad theme unlocks (**zero** banners, **zero** interstitials, **zero** startup popups).
- **In-App GitHub Releases Updater:** Checks `releases/latest` directly from GitHub with one-tap update check notifications.
- **Minimal Permissions:** Does not request `READ_PHONE_STATE`.

## Build & CI Secrets

The repository builds and runs unit tests via GitHub Actions (`.github/workflows/android-build.yml`). No keystores or production AdMob IDs are committed in source control.

GitHub Actions Secrets:
- `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — signs release & debug APKs (`v1 + v2 + v3`).
- `CALLFREEZE_ADMOB_APP_ID`, `CALLFREEZE_REWARDED_UNIT_ID` — injects production AdMob IDs in release builds (debug builds always use Google test IDs).

## Privacy & AdMob

- **Privacy Policy:** [sachinmandawi.github.io/callfreeze-privacy](https://sachinmandawi.github.io/callfreeze-privacy/) ([`PRIVACY.md`](PRIVACY.md)) — discloses Google AdMob opt-in rewarded ads, UMP consent (`Ad Privacy`), `AD_ID`, GitHub update checks, and local-only storage.
- **`app-ads.txt`:** [sachinmandawi.github.io/app-ads.txt](https://sachinmandawi.github.io/app-ads.txt) ([`app-ads.txt`](app-ads.txt)) — authorized seller record (`google.com, pub-5003266731020231, DIRECT, f08c47fec0942fa0`).

## Credits

- Underlying IMS / network-mask approach and OEM safety matrix inspired by [Foxlape/GhostMode](https://github.com/Foxlape/GhostMode) (`Apache-2.0`).

## Notes

- While CallFreeze is active, normal cellular calls and SMS fallback are blocked; emergency call behavior depends on your carrier and firmware.
- Tested on Xiaomi `23124RN87I` (`air`, HyperOS 2.0, Android 15 / API 35, MediaTek `mt6835`, Airtel + Jio).
