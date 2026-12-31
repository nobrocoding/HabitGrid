# Privacy Policy for HabitGrid

## 1. Overview

HabitGrid is a free, open-source, **offline-first** habit tracker for Android. Your privacy is a core principle of the app: **HabitGrid does not require an account, contains no ads or trackers, and stores your habit data locally on your device.**

## 2. Data Storage

- **Local-First Storage:** All habits, completion logs, streaks, Revive Coin transactions, notes, exceptions, local tasks, preferences, and daily plain-text history logs are stored exclusively on your device using Room and local app preferences.
- **No Developer Servers:** HabitGrid does not operate any backend server and never sends your data to `@nobrocoding`.

## 3. Optional Gemini API Integration

- HabitGrid includes an **optional** Bring-Your-Own **Gemini API** integration for AI Insights and opt-in AI Motivation Lines (off by default).
- If you choose to enter your own Gemini API key:
  - Your key is stored securely on your device and is **never** included in manual backups.
  - Requests go **directly** from your device to Google's Gemini API using your own key, subject to your configured Token Limit and RPM Limit.
  - Google's handling of API requests is governed by Google's own privacy and API terms.
- If you do **not** configure a Gemini API key, HabitGrid makes **zero** AI network calls.

## 4. Data Collection & Analytics

- **Zero Telemetry:** HabitGrid contains **no** analytics SDKs, advertising networks, tracking pixels, or third-party crash reporters.
- **No Accounts:** You do not need to sign up, log in, or provide an email address or phone number.

## 5. Permissions & Features

- **Notifications & Full-Screen Alarms:** Used solely on-device to deliver scheduled habit reminders and 1-hour streak expiry warnings.
- **Biometrics / Device Lock:** Used solely on-device via Android's system `BiometricPrompt` to unlock the app. Biometric data never leaves your device.
- **Export / Import Backups:** Exporting creates a local backup file that you control. Keep exported files somewhere safe.
- **App Actions / Shortcuts / Share Sheet:** Processed locally on-device and can be toggled off anytime in Settings.

## 6. Contact

If you have questions about this Privacy Policy, please open an issue at [github.com/nobrocoding/HabitGrid/issues](https://github.com/nobrocoding/HabitGrid/issues).
