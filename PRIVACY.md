# Privacy Policy — CallFreeze

**Effective Date:** December 31, 2026  
**App:** CallFreeze (`com.callfreeze.app`)  
**Live URL:** https://sachinmandawi.github.io/callfreeze-privacy/  
**Repository:** https://github.com/sachinmandawi/CallFreeze

CallFreeze respects your privacy. This policy explains what stays on your device and what limited data is processed by third-party services used in the app.

## 1. Local Data & Device Control
- **Network Snapshots & Settings:** Your saved network masks, VoLTE/IMS preferences, SIM slot choice, timers, schedules, per-app auto-freeze rules, theme unlocks, and diagnostic logs are stored **locally on your device** in Android SharedPreferences and app storage.
- **No CallFreeze Servers:** CallFreeze does not operate a backend server and does not collect, sell, or upload your call logs, contacts, phone numbers, SMS, or installed app list.
- **Shizuku / Root Access:** Privileged shell commands run locally on your phone solely to freeze/restore cellular calling settings and inspect the foreground package when Per-App Auto Freeze is enabled.
- **Device Backups:** Only theme preferences (`app_theme_prefs.xml`) and unlocked themes (`callfreeze_theme_unlocks.xml`) are included in Android cloud backup / device transfer. Active network snapshots are never backed up.

## 2. Advertising (Google AdMob) & Consent (UMP)
CallFreeze uses **Google AdMob** (Publisher ID: `pub-5003266731020231`, Google LLC) solely for **optional, user-initiated rewarded ads** to permanently unlock extra themes. There are **no banner ads**, **no automatic interstitial ads**, and **no startup ad popups**.

When you consent and choose to load or watch a rewarded ad, Google Mobile Ads SDK may collect and process:
- Android **Advertising ID (`AD_ID`)**
- IP address (which may estimate general region/country)
- Device, app, and performance/diagnostic information
- Ad interaction and fraud-prevention signals

**Managing Your Ad Consent:**
- CallFreeze uses Google's **User Messaging Platform (UMP)** to request consent where required (EEA, UK, and applicable regions).
- Where required, an **Ad Privacy** option appears in **Settings → Privacy** so you can review or withdraw consent at any time.
- You can also reset or delete your Android Advertising ID in **Android Settings → Privacy / Google → Ads**.

Learn how Google uses data from apps that use its services:
- [Google Privacy Policy](https://policies.google.com/privacy)
- [How Google uses information from sites or apps that use our services](https://policies.google.com/technologies/partner-sites)

## 3. Update Checks
CallFreeze checks GitHub Releases (`https://api.github.com/repos/sachinmandawi/CallFreeze/releases/latest`) to notify you when a new version is available. That request is governed by [GitHub's Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).

## 4. Permissions Overview
- `INTERNET`, `ACCESS_NETWORK_STATE`, `com.google.android.gms.permission.AD_ID` — rewarded ads (AdMob/UMP) and GitHub update checks.
- `moe.shizuku.manager.permission.API_V23` / optional Root (`su`) — local call freeze/restore commands.
- `FOREGROUND_SERVICE`, `POST_NOTIFICATIONS`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED` — active restore control, schedules, DND sync, and per-app rules.
- `READ_PHONE_STATE` — telephony status compatibility.
- `VIBRATE` — tap feedback on the main Freeze button.
- `REQUEST_INSTALL_PACKAGES` — optional in-app installation of verified GitHub Releases APKs.

## 5. Data Retention, Deletion & Security
- All app settings, snapshots, rules, theme unlocks, and logs stay locally on your device. Clearing app storage or uninstalling CallFreeze permanently deletes all local data.
- Network requests (Google Mobile Ads / UMP and GitHub Releases update checks) use encrypted **HTTPS**.
- For advertising data processed by Google, retention and deletion follow Google's policies and can be managed via **Settings → Privacy → Ad Privacy** (where required) or **Android Settings → Privacy / Google → Ads**.

## 6. Children's Privacy
CallFreeze is a system utility not directed to children under 13, and does not knowingly collect personal information from children.

## 7. Changes & Contact
Updates to this policy will be posted in this repository with an updated effective date.  
Questions or privacy requests: [GitHub Issues](https://github.com/sachinmandawi/CallFreeze/issues).
