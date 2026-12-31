<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HabitGrid app icon" width="112">

# HabitGrid

### Free, open-source, offline-first habit tracker for Android.

Track daily habits with GitHub-style contribution heatmaps, full-screen call-style habit alarms, earnable **Revive Coins**, **Consistency Scores**, **HabitGrid Wrapped**, and an expressive Material Design 3 liquid-glass UI. No ads, no accounts, no cloud lock-in — everything stays on your phone.

<p>
  <a href="https://github.com/nobrocoding/HabitGrid/releases/latest"><img src="https://img.shields.io/badge/Download-HabitGrid-111111?style=for-the-badge&logo=android&logoColor=white" alt="Download the latest HabitGrid"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/nobrocoding/HabitGrid"><img src="https://img.shields.io/badge/Add%20to-Obtainium-5E35B1?style=for-the-badge&logo=android&logoColor=white" alt="Add HabitGrid to Obtainium"></a>
  <a href="https://github.com/nobrocoding/HabitGrid/issues/new/choose"><img src="https://img.shields.io/badge/Report-an%20issue-3DDC84?style=for-the-badge&logo=github&logoColor=111111" alt="Report a problem or request a feature"></a>
</p>

<p>
  <a href="https://github.com/nobrocoding/HabitGrid/releases">All releases</a>
  · <a href="https://github.com/nobrocoding/HabitGrid/issues">Issues</a>
  · <a href="#build-and-run-from-source">Build from source</a>
</p>

<p>
  <a href="https://github.com/nobrocoding/HabitGrid/stargazers"><img src="https://img.shields.io/github/stars/nobrocoding/HabitGrid?style=flat-square&color=FF9F0A" alt="GitHub stars"></a>
  <a href="https://github.com/nobrocoding/HabitGrid/network/members"><img src="https://img.shields.io/github/forks/nobrocoding/HabitGrid?style=flat-square&color=64D2FF" alt="GitHub forks"></a>
  <a href="https://github.com/nobrocoding/HabitGrid/releases/latest"><img src="https://img.shields.io/github/v/release/nobrocoding/HabitGrid?include_prereleases&style=flat-square&color=0A84FF&label=latest%20release" alt="Latest release"></a>
  <a href="https://github.com/nobrocoding/HabitGrid/releases"><img src="https://img.shields.io/github/downloads/nobrocoding/HabitGrid/total?style=flat-square&color=BF5AF2&label=installs" alt="Total installs from GitHub releases"></a>
  <img src="https://img.shields.io/badge/status-alpha-FF9F0A?style=flat-square" alt="Alpha">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/built%20with-Kotlin%20%26%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  <a href="#license"><img src="https://img.shields.io/badge/license-MIT%20%2F%20Apache--2.0-111111?style=flat-square" alt="License: MIT or Apache-2.0"></a>
</p>

<h3>Star history</h3>

<a href="https://star-history.com/#nobrocoding/HabitGrid&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=nobrocoding/HabitGrid&type=Date&theme=dark">
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=nobrocoding/HabitGrid&type=Date">
    <img alt="Star history of HabitGrid" src="https://api.star-history.com/svg?repos=nobrocoding/HabitGrid&type=Date" width="480">
  </picture>
</a>

</div>

**HabitGrid** brings GitHub-style contribution heatmaps to your daily habits in a fast, bold, frosted liquid-glass Material Design 3 interface. Everything is stored locally in Room — no forced sign-ups, no ads, no trackers, and no subscription paywalls.

## What you can do

### Core Habits & Contribution Heatmaps

- **GitHub / HabitKit-Style Heatmap Grids:** Rounded-square contribution grids with a 5-level stepped intensity scale (empty + levels 1–4), crisp outlined `"today"` tile, and horizontal auto-scroll anchored to today.
- **Multiple Home Views & Filters:** Switch between `Heatmap` / `Weekly` / `Measure` / `Tick` views with `All`, `Active`, and `Archived` filter chips.
- **Daily Summary Hero Card:** Shows today's date, `X of Y done today` (counting only habits due today), an animated M3 progress bar, and a celebratory 100% state.
- **Drag-to-Reorder Habits:** Long-press any habit card to lift and drag-reorder priority habits, persisted locally (`sortOrder`) and included in backups.
- **Build & Quit (Negative) Habits:** Track both positive **Build** habits (≥ target) and **Quit / Avoid** habits (zero-tolerance clean streaks or under-limit counters).
- **Flexible Habit Schedules:** Daily, specific days of the week, `X× / week`, `X× / month`, and interval (`every N days`) schedules — rest days never break streaks or trigger expiry alarms.
- **Custom Units & Quick-Step Increments:** Type-to-filter unit input with one-tap custom unit creation (`pages`, `glasses`, `ml`, `L`, `km`, `min`, or anything you type) plus custom `+` / `-` step sizes.
- **1-Line Notes on Heatmap Tiles:** Attach an optional note to any date tile (subtle dot indicator), viewable and editable in the tile popover and Habit Detail sheet.
- **Habit Stacking (`After X → Do Y`):** Chain habits into sequential routines with loop prevention, compact `↳ After ...` card chip, full chain view inside Habit Detail, and one-tap **`Up next`** prompt on completion.
- **Exceptions & Pause / Vacation Mode:** Pre-schedule upcoming ranges (**Holiday**, **Trip**, **Safari**, or **Custom** label) for all or selected habits, tap **`Sick today`** day-by-day (no end date required), or enable per-habit **Pause** / global **Vacation Mode** — freezes streaks and Revive Coin progress, suppresses expiry warnings and alarms, excludes covered days from denominators, and renders distinct Exception/Paused tiles.

### Streaks, Revive Coins & Call-Style Alarm

- **Daily Consecutive Streaks:** Tracks active and longest streaks per habit.
- **24-Hour Expiry & 1-Hour Warning Notification:** Local warning 1 hour before a streak's 24-hour window closes if incomplete (auto-cancels on completion); resets active streak to `0` on expiry.
- **Revive Coin System (30-Day Milestones):** Earn **`+1 Revive Coin`** every time any habit hits a multiple of **30 consecutive days** (`30`, `60`, `90`, `120`, …) with double-claim protection. Tap the **Revive Coin pill** to view rules and the transaction ledger (`+1 earned` / `-1 used`), and restore expired streaks for `1` coin (marked with a distinct **revived tile**).
- **Full-Screen Call-Style Habit Alarm:** Lock-screen **incoming-call / Samsung Clock-style overlay** with single ambient aura, pulsing rounded-square icon badge, bold clock, streak display, and central **`X` cross gesture hub**:
  - **Top-Left:** `Complete` · **Top-Right:** `Remind Later` · **Bottom-Left:** `Snooze` · **Bottom-Right:** `Skip Day` *(requires explicit confirmation)*
- **Ringer-Aware Celebrations:** Confetti, sound, and haptics on big wins (all daily habits done, coin milestones, revived streaks), adapting automatically to **Ring**, **Vibrate**, and **Silent** modes with Settings toggles.

### Stats, Consistency Score & HabitGrid Wrapped

- **Top-Bar Stats Screen** *(opened from the frosted Stats pill beside Settings)*:
  - **Consistency Score (`0–100%`):** Across **Week**, **Month**, and **Year**, excluding rest, paused, exception, and archived days so scores stay fair.
  - **Weekly Performance** 7-day chart (honors Week Start Day), **6-Month Trend** deltas, **Yearly Projection** (projected completions & estimated Revive Coins), **Time-of-Day & Rhythm** summary, and ranked **Per-Habit Breakdown**.
- **HabitGrid Wrapped (Spotify Wrapped-Style Story Deck):**
  - Full-screen **9:16 swipeable story deck** with auto-advancing timer, tap left/right, hold to pause, kinetic staggered animations, Canvas-rendered heatmaps (60/120fps), and strict slide clipping (zero overlap).
  - Includes **Intro**, **Totals & Custom Units**, **Rhythm & Streaks**, **Habit Persona** (pure circular glow badge), **MVP Habit**, **Full Heatmap Poster**, and **Gradient Share Card PNG** export (full-card adaptive gradient + frosted inner glass tiles + 6-theme & Light/Dark switcher).
  - **Automatic Prompts:** Monthly prompt on the **1st of every month** (`Open` / `Skip`) and Yearly prompt on **Jan 1st / first open of a new year** (no double-popup spam), plus **late-starter friendly** calculation over active days only.

### Local Tasks (`Timeline | All Tasks`)

- Streamlined **2-tab floating frosted pill bar** (`Habits` | `Tasks`) with a sliding active pill and detached morphing `+` FAB (`+` New Habit / `Check +` New Task) — **toggleable OFF anytime in Settings** without deleting saved tasks.
- **`Timeline` View:** `TODAY` marker, overdue tint, upcoming quick `+` buttons, and collapsible `Completed`.
- **`All Tasks` View:** Searchable list grouped by Today / Upcoming / Anytime / Completed with due date/time, notes, priority flag, and check-off with **Undo** snackbar.

### Optional Gemini AI & Data Logging

- **Optional BYO Gemini API Key:** Stored locally on-device — HabitGrid works completely offline without any key.
- **Customizable Gemini Model Picker:** Live fetch of available generation models for your key, **Custom Model ID** input (free, paid, and preview models), and a **Test Model** ping button.
- **Safety Guardrails:** User-configurable **Token Usage Limit** (daily/monthly cap + progress bar), **RPM Limit**, and `"Local Only"` mode toggle.
- **AI Insights in Stats:** Pattern recognition & natural-language summaries with graceful fallback to local stats when unconfigured, offline, or over limit.
- **AI Motivation Lines (Gemini-Only, OFF by Default):** Subtle, inline, 1-line contextual motivation (no pop-ups, no generic local fallback, resets to OFF if the key is cleared).
- **Silent Midnight Plain-Text Data Collection:** Every night at 12:00 AM (with catch-up), appends a compact plain-text daily log locally on-device (date, day of week, habit, status, value/target + unit, exact completion time, and optional note) — **saved locally only, never analyzed automatically**.

### Design System, Themes & Branding

- **Material Design 3 Expressive + Heavy Frosted Liquid Glass:** 100% transparent scroll header (`"HabitGrid"` morphs into a floating frosted glass pill alongside Revive Coin, Stats, and Settings pills), strong real GPU backdrop blur (with high-opacity fallback on Android < 12), and a soft progressive blur/fade scrim behind the **top status bar / camera cutout**.
- **Bold Geometric Typography:** **`Plus Jakarta Sans`** bundled across `Medium (500)`, `SemiBold (600)`, `Bold (700)`, and `ExtraBold (800)` with tabular figures (`tnum`) and generous line height.
- **6 Color Palettes × Light / Dark / System + High Contrast:** **Vermilion**, **Botanical**, **Cobalt**, **Terracotta**, **Ultraviolet**, and **Monochrome**, plus optional Android Wallpaper Dynamic Color and refined **High Contrast** mode.
- **Locked App Icon:** Fixed **Monochrome Dark 4×4 Contribution Grid** launcher icon everywhere in-app (no theme recoloring), plus Android 13+ Material You `monochrome` adaptive icon layer.

### Onboarding, Widgets, Shortcuts, Privacy & Backup

- **HabitKit-Inspired Welcome Tour:** 4 fast, skippable, offline-first slides (no account required) with quick theme/notification setup and starter habit templates — replayable from Settings.
- **Customizable Per-Habit Home Screen Widgets:** `Grid Only`, `Grid + Name`, `Grid + Streak`, and `Full Card` presets with live preview config, element toggles, range/auto-fit density, frosted/solid background, and **Quick-Log** directly from the home screen.
- **Android Quick Settings Tile (`TileService`):** Pin habits to the notification shade for 1-tap completion or quick-step increments (respects Paused / Exception / Rest days).
- **App Actions, Deep Links, App Shortcuts & Share Sheet:** `shortcuts.xml` App Actions (`CREATE_TASK`, `OPEN_APP_FEATURE`), `habitgrid://` deep links, long-press launcher shortcuts (`New Task`, `New Habit`, `Stats`), and `ACTION_SEND` Share Sheet (`"Add to HabitGrid Task"`) — toggleable in Settings.
- **Biometric / PIN App Lock:** Native `BiometricPrompt` with device credential fallback, configurable lock timing (`Immediately` / `1m` / `5m` / `15m`), optional `FLAG_SECURE` recents privacy, without blocking alarms or Quick Settings Tile logging.
- **Week Start Day:** Global **`Monday`**, **`Sunday`**, or **`Saturday`** setting.
- **Transfer / Backup & Share:** Manual JSON / `.habitgrid` export & import with Import Preview (`Replace` vs. `Merge`), Share HabitGrid card, and safe exclusion of raw Gemini API keys.

## Theme palettes

| Palette | Character | Modes |
|---|---|---|
| **Vermilion** | Energetic warm red-orange | Light · Dark · High Contrast |
| **Botanical** | Calm organic forest & sage green | Light · Dark · High Contrast |
| **Cobalt** | Crisp technical royal blue | Light · Dark · High Contrast |
| **Terracotta** | Earthy muted clay & rust | Light · Dark · High Contrast |
| **Ultraviolet** | Vibrant modern violet & indigo | Light · Dark · High Contrast |
| **Monochrome** | Minimal grayscale neutral | Light · Dark · High Contrast |

## Supported Android versions

- **Android 8.0 (API 26) or newer** is required for HabitGrid (compile / target SDK 37).
- Package ID: `com.aistudio.habitgrid.mrxqpv`

## Download

<p>
  <a href="https://github.com/nobrocoding/HabitGrid/releases/latest"><img src="https://img.shields.io/badge/Go%20to-Latest%20Release-111111?style=for-the-badge&logo=github&logoColor=white" alt="Go to the latest release page"></a>
</p>

Open the release page and download the signed `.apk` from **Assets**, then install it on your Android device.

> **Upgrading across keystores?** Export your data first via **Settings → Transfer / Backup**, uninstall the old build, install the new signed APK, and import your backup file.

### Install the latest APK via ADB

On Windows (PowerShell):

```powershell
# 1 — download the latest APK
$url = (Invoke-RestMethod "https://api.github.com/repos/nobrocoding/HabitGrid/releases/latest").assets |
       Where-Object { $_.name -like "*.apk" } |
       Select-Object -First 1 -ExpandProperty browser_download_url
Invoke-WebRequest $url -OutFile habitgrid.apk

# 2 — install
adb install -r habitgrid.apk
```

## Privacy and network use

HabitGrid is **offline-first by default**. Your habits, completion logs, streaks, Revive Coins, notes, exceptions, and local tasks are stored exclusively on your device in a local Room database — no accounts, no analytics, and no ads.

The **only** optional network feature is **Bring-Your-Own Gemini API** inside **Settings → AI Insights**, which is disabled unless you enter your own API key (stored locally on-device with user-controlled Token & RPM limits).

## Technology

- **Language:** Kotlin
- **UI:** Jetpack Compose & Material 3 Expressive (`Plus Jakarta Sans`)
- **Database:** Room + KSP
- **Graphics & Effects:** Hardware-accelerated Compose `RenderEffect` blur (API 31+) with frosted fallback & Canvas-drawn heatmaps
- **Security:** `androidx.biometric` & Android Keystore-backed local key storage
- **Optional AI:** User-provided Gemini REST API (model picker, Token & RPM limits)

## Build and run from source

### Requirements

- Android Studio with JDK 17+
- Android SDK Platform 37 (`minSdk = 26`)

### Build a debug APK

```bash
git clone https://github.com/nobrocoding/HabitGrid.git
cd HabitGrid
./gradlew assembleDebug
```

> **Note:** On Windows without `gradlew.bat`, run via Java wrapper:
> `java -classpath gradle\wrapper\gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain assembleDebug`

The generated APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Project layout

| Path | What it is |
|---|---|
| `app/src/main/java/com/example/data/` | Room database, DAO, entities, backup models, daily plain-text logger & repositories |
| `app/src/main/java/com/example/domain/` | Streak calculator, Consistency Score, Exceptions, Habit Stacking, Stats & Wrapped calculators |
| `app/src/main/java/com/example/ai/` | Optional BYO Gemini API client & secure local key storage |
| `app/src/main/java/com/example/navigation/` | App Actions, `habitgrid://` deep link router & Share Sheet manager |
| `app/src/main/java/com/example/ui/screens/` | `DashboardScreen`, `TasksScreen`, `StatsScreen`, `SettingsSheet`, `HabitAlarmActivity`, `WelcomeTourScreen`, `BackupTransferScreen` |
| `app/src/main/java/com/example/ui/components/` | `LiquidGlass`, `FloatingBottomBar`, `HabitCard`, `ContributionHeatmap`, `DailySummaryCard`, `ExceptionsSheet`, `UnitSelectorField` |
| `app/src/main/java/com/example/ui/wrapped/` | Spotify Wrapped-style story deck, poster cards, sound engine & PNG share renderer |
| `app/src/main/java/com/example/ui/theme/` | `Type.kt`, `Palettes.kt`, `Color.kt`, and `Theme.kt` (6 palettes × Light/Dark/High Contrast) |

## Contributing and support

Issues, ideas, and pull requests are welcome.

- [Report a bug](https://github.com/nobrocoding/HabitGrid/issues/new?template=bug_report.yml)
- [Request a feature](https://github.com/nobrocoding/HabitGrid/issues/new?template=feature_request.yml)
- [Browse all issues](https://github.com/nobrocoding/HabitGrid/issues)

If HabitGrid helps you stay consistent, starring the repository helps others discover it.

## License

HabitGrid is dual-licensed under either of the following, at your option:

- **MIT License** — see [LICENSE-MIT](LICENSE-MIT)
- **Apache License, Version 2.0** — see [LICENSE-APACHE](LICENSE-APACHE)

See also: [NOTICE.md](NOTICE.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) · [PRIVACY.md](PRIVACY.md) · [SECURITY.md](SECURITY.md)

## FAQ

<details>
<summary><strong>Does HabitGrid require an account or internet connection?</strong></summary>

No. HabitGrid is offline-first — all habits, streaks, Revive Coins, notes, Stats, Wrapped, and local Tasks work 100% without internet or sign-in.
</details>

<details>
<summary><strong>Do I need a Gemini API key to use HabitGrid?</strong></summary>

No. Gemini AI is completely optional. All Stats, Consistency Scores, Wrapped recaps, alarms, widgets, and heatmaps run locally on your device. If you do add your own Gemini key, you control the model, Token Limit, and RPM Limit.
</details>

<details>
<summary><strong>How do Revive Coins work?</strong></summary>

Every time any habit reaches a multiple of 30 consecutive days (`30`, `60`, `90`, …), you earn **+1 Revive Coin**. If a streak later expires, you can spend `1` coin to restore it and mark the missed day with a revived tile.
</details>

<details>
<summary><strong>Can I hide the Tasks tab if I already use another app?</strong></summary>

Yes. Turn **Tasks** off inside **Settings → Features** and the bottom bar hides cleanly without deleting your saved tasks.
</details>

<details>
<summary><strong>How do I move my habits to a new phone?</strong></summary>

Open **Settings → Transfer / Backup** to export a portable backup file, transfer it to your new device, and restore it with the Import Preview (`Replace` or `Merge`).
</details>

---

Built with ❤️ in India.
