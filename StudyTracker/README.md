# Study Tracker

A lightweight, 100% offline Android productivity, screen-time management, app-control, and study-tracking application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **UsageStatsManager**, and a **100% Banking & UPI-Safe Zero-Accessibility Blocker** (`UsageStatsManager` + `SYSTEM_ALERT_WINDOW`).

No accounts, no ads, no cloud servers, no root/ADB/Device Owner required.

## Highlights

- **Premium Dark AMOLED + Warm Orange UI** (`#090A0C` / `#191C22` / `#FF8A32` / `#FFC46B`), plus **Light** and **Follow System** themes.
- **Full English & Hindi (`हिंदी`) Localization** switchable live from Settings.
- **Accurate Screen-Time Tracking** via `UsageStatsManager` granular event pairing (`UsageSessionCalculator`) that prevents overlapping activity double counting, respects screen-off periods, tracks phone unlocks and app launches, and snapshots daily summaries to Room so history survives Android event retention.
- **App Control** for installed launchable apps with custom daily limits, manual category correction, Warning-Only vs Strict Restriction modes, and deduplicated 80%/90%/100% alerts.
- **Strict Study Mode** with 30 / 60 / 90 minute presets, up to **4 user-selected allowed apps**, monotonic countdown deadline with reboot wall-clock recovery, persistent foreground notification, and safe access to Emergency, Phone, SMS, Launcher, Keyboard, and Settings.
- **Study Productivity Suite** featuring **Stopwatch**, **Countdown**, **Pomodoro** (25/5, 50/10, and custom intervals with break transition & reminders), **Subject CRUD**, daily/weekly goals, and study streak tracking.
- **Reports & Analytics** with Screen Time / Study / Insights tabs, Today / 7D / 30D / Custom date range picker, pure Compose Canvas bar & donut charts, period comparisons, and a **transparent Focus Score** (`Goal 45 pts + Screen Discipline 35 pts + 7-Day Consistency 20 pts`).
- **Data Management** with validated, non-destructive **JSON Backup & Restore** and **CSV Report Export** via Android Storage Access Framework (SAF).

## Tech Stack

- Kotlin `2.0.21` + Jetpack Compose (BOM `2024.12.01`) + Material 3
- Architecture: MVVM + Clean Architecture layers (`data`, `domain`, `ui`, `service`, `receiver`, `worker`)
- Persistence: Room `2.6.1` (schema export enabled) + DataStore Preferences `1.1.1`
- Concurrency: Kotlin Coroutines & Flow
- Background: `WorkManager` (hourly snapshots & alert checks only — never second-by-second countdowns), `AlarmManager`, `BootAndTimeReceiver`, `StudyTimerService`
- Serialization: `kotlinx-serialization-json` (no Gson/Moshi/Hilt/Lottie bloat)
- SDK: `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`

## Permissions & Privacy

| Permission | Purpose |
| --- | --- |
| `PACKAGE_USAGE_STATS` | Reads app foreground events and durations for dashboard, limits, and reports |
| `SYSTEM_ALERT_WINDOW` (Display Over Other Apps) | Authorizes Android 10+ background launch of the focus lock screen when a blocked app opens (zero persistent overlays drawn, zero `AccessibilityService` — 100% safe for BHIM UPI, YONO SBI & banking apps) |
| `POST_NOTIFICATIONS` | Optional on Android 13+ for 80/90/100% alerts, break reminders, and session completions |
| `RECEIVE_BOOT_COMPLETED` | Restores active Focus Mode & Study Timer deadlines after reboot |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Persistent countdown notification only while an active Focus Mode session is running |

No contacts, microphone, camera, location, or internet permissions are requested.

## Android 13 & OnePlus (OxygenOS) Setup Tips

1. **100% Banking & UPI Safe (No Accessibility Permission):** Study Tracker does not declare or request any `AccessibilityService`, so BHIM UPI, YONO SBI, PhonePe, GPay, and other banking apps run with zero "suspicious accessibility permission" warnings.
2. **Battery Optimization:** On OnePlus / OxygenOS devices, set **Battery Usage → Allow background activity / Don't optimize (Unrestricted)** so the OS does not kill `StudyTimerService` during long focus sessions.

## Known Android Limitations

- Without Device Owner provisioning or root access, UsageStatsManager + Display Over Other Apps foreground blocking is **best-effort enforcement**. A restricted app may briefly flash before the restriction screen opens.
- **Settings**, force-stop, uninstall, system dialogs, and aggressive OEM battery killers can provide bypasses. Essential calling, emergency, SMS, launcher, keyboard, and Settings packages are intentionally kept unblocked as safe recovery routes.
- Phone unlock counts depend on `UsageEvents.Event.KEYGUARD_HIDDEN` and may vary on certain OEM ROMs.

## Building & Testing

### Local Gradle Build

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk` (unsigned unless signing secrets are provided via `keystore.properties` or environment variables)

### Release Signing (Never Commit Secrets)

Provide either environment variables (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or a local gitignored `keystore.properties` file:

```properties
storeFile=/path/to/release.jks
storePassword=***
keyAlias=***
keyPassword=***
```

### GitHub Actions CI

`.github/workflows/android-build.yml` runs unit tests and builds `app-debug.apk` on every push. If you configure repository secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), it also builds and uploads a signed `app-release.apk` artifact under **Actions → Latest Run → Artifacts**.
