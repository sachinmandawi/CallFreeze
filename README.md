<p align="center">
  <img src="assets/icon.png" width="112" alt="CallFreeze Icon" />
</p>

# CallFreeze

**Freeze Calls, Keep Data.**

CallFreeze is a CleanBar-style Android utility powered by **Shizuku** (non-root) or **Root** (KernelSU / Magisk / APatch) that makes your phone unreachable for cellular calls (*"subscriber unavailable"*) while keeping **mobile data alive** — without Airplane Mode.

## Features
- **1-Tap Freeze & Exact Restore:** Records your exact original network masks, settings, and any disabled IMS packages before applying. Restoring puts everything back — even after switching presets or rebooting.
- **Dual SIM Control:** Freeze `SIM 1`, `SIM 2`, or `Both`.
- **Per-App Auto Freeze:** Automatically freeze calls when selected apps open (BGMI, Free Fire, YouTube, study apps) and restore on exit.
- **DND Sync:** Automatically freeze calls when Do Not Disturb turns ON.
- **Daily Schedule & Auto-Off Timer:** Same-day and overnight schedules plus 15m–4h auto-off timers.
- **Experimental 5G NR Keep-Alive:** Optional `LTE + LTE_CA + NR` mask (`11000001000000000000`) alongside the safe default `LTE + LTE_CA` mask (`01000001000000000000`).
- **Quick Settings Tile & Persistent Notification:** One-tap freeze/restore control.
- **Device-Safe Presets:** Automatically detects Xiaomi HyperOS/MIUI (never disables persistent `com.mediatek.ims`), Samsung One UI (never disables `com.sec.imsservice`), Stock/Pixel, OnePlus, vivo, and Android 9–11.
- **CleanBar Theme Engine & Opt-In Rewarded Unlocks:** Zero banners, zero interstitials, zero startup popups. Sakura Light is free; additional themes unlock permanently with one optional rewarded ad.
- **In-App GitHub Releases Updater** & live **Shell Command Log / Diagnostic Report**.

## Build & CI Secrets
The repository builds cleanly via GitHub Actions (`.github/workflows/android-build.yml`). No keystores or real AdMob credentials are committed.

Optional GitHub Actions Secrets:
- `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — signs release & debug APKs (v1/v2/v3).
- `CALLFREEZE_ADMOB_APP_ID`, `CALLFREEZE_REWARDED_UNIT_ID` — replaces the default Google test AdMob IDs in release builds.

## Privacy & AdMob
- [Privacy Policy](PRIVACY.md) — discloses optional AdMob rewarded ads, UMP consent (`Ad Privacy`), `AD_ID`, GitHub update checks, and local-only storage.
- For production AdMob verification, set `CALLFREEZE_ADMOB_APP_ID` and `CALLFREEZE_REWARDED_UNIT_ID` in GitHub Actions Secrets, and host an `app-ads.txt` file at the root of the developer website linked in your AdMob/store listing:
  ```text
  google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0
  ```

## Notes
- While CallFreeze is active, normal cellular calls and SMS fallback are blocked; emergency call behavior depends on your carrier and firmware.
- Tested on Xiaomi HyperOS 2.0 (Android 15, API 35, MediaTek `mt6835`, Airtel + Jio).
