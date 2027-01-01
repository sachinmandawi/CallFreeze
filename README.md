<p align="center">
  <img src="assets/icon.png" width="112" alt="CallFreeze Icon" />
</p>

# CallFreeze

**Freeze Calls, Keep Data.**

CallFreeze is a lightweight, modern Android utility powered by **Shizuku** (non-root) or **Root** (KernelSU / Magisk / APatch) that blocks incoming cellular calls (*"subscriber unavailable"*) while keeping **mobile data alive** — without Airplane Mode.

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

## Features
- **1-Tap Freeze & Exact Restore:** Records your exact original network masks, settings, and any disabled IMS packages before applying. Restoring puts everything back — even after switching presets or rebooting.
- **Dual-SIM & Single-SIM Detection:** Freeze `SIM 1`, `SIM 2`, or `Both` — empty SIM slots automatically disable cleanly.
- **Per-App Auto Freeze:** Automatically freeze calls when selected apps open (BGMI, Free Fire, YouTube, study apps) and restore on exit.
- **DND Sync:** Automatically freeze calls when Do Not Disturb turns ON.
- **Daily Schedule & Auto-Off Timer:** Same-day and overnight schedules with modern HR:MIN picker plus 15m–4h auto-off timers.
- **Experimental 5G NR Keep-Alive:** Optional `LTE + LTE_CA + NR` mask (`11000001000000000000`) alongside the safe default `LTE + LTE_CA` mask (`01000001000000000000`).
- **Quick Settings Tile & HyperOS-Resilient Notification:** One-tap freeze/restore control with instant silent status visibility.
- **Automatic Device-Safe Detection:** Silently detects Xiaomi HyperOS/MIUI (never disables persistent `com.mediatek.ims`), Samsung One UI (never disables `com.sec.imsservice`), Stock/Pixel, OnePlus/realme, vivo/iQOO, and Android 9–11 in the background — zero manual preset configuration needed.
- **Minimal 3-Tab UI & 44 Themes:** Floating Glass bottom navigation (`Freeze` · `Rules` · `Settings`), slide-over **Logs** screen (`Copy Report` & `Clear`), animated Hero button with snowfall effect while frozen, tap-only haptic feedback, and opt-in rewarded ad unlocks (zero banners, zero interstitials, zero startup popups).
- **In-App GitHub Releases Updater** & live **Logs / Diagnostic Report**.

## Build & CI Secrets
The repository builds cleanly via GitHub Actions (`.github/workflows/android-build.yml`). No keystores or AdMob App/Unit IDs are committed in source control.

GitHub Actions Secrets:
- `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — signs release & debug APKs (v1/v2/v3).
- `CALLFREEZE_ADMOB_APP_ID`, `CALLFREEZE_REWARDED_UNIT_ID` — injects production AdMob IDs in release builds (debug builds always use Google test IDs).

## Privacy & AdMob
- [Privacy Policy](PRIVACY.md) — discloses Google AdMob opt-in rewarded ads, UMP consent (`Ad Privacy`), `AD_ID`, data retention, GitHub update checks, and local-only storage.
- [`app-ads.txt`](app-ads.txt) — authorized seller record (`google.com, pub-5003266731020231, DIRECT, f08c47fec0942fa0`). Host this file at the root of the developer website URL listed in your store/AdMob profile (e.g., `https://<your-domain>/app-ads.txt`) for AdMob verification.

## Credits
- Underlying IMS / network-mask approach and OEM safety matrix inspired by [Foxlape/GhostMode](https://github.com/Foxlape/GhostMode) (`Apache-2.0`).

## Notes
- While CallFreeze is active, normal cellular calls and SMS fallback are blocked; emergency call behavior depends on your carrier and firmware.
- Tested on Xiaomi HyperOS 2.0 (Android 15, API 35, MediaTek `mt6835`, Airtel + Jio).
