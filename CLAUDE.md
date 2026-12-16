# CLAUDE.md — PulseApp Engineering & Safety Guide

> **Pulse** is a Persian-first, Material 3 Expressive Android daily planner, focus timer, and tri-calendar app (`Kotlin`, `Jetpack Compose`, `Room`, `Koin`, `MVI`).

---

## 1. Git Safety & Branching Rules (CRITICAL)
- **NEVER commit or push directly to `main` or `release`.**
  - Pushing to `release` triggers GitHub Actions to build and publish a public APK release!
- Always work on an experimental/feature branch such as `exp/<topic>` (e.g., `exp/claude-work`).
- Before starting any new major task, ensure `git status` is clean, or commit/stash previous work on your `exp/*` branch so every change can be cleanly reviewed (`git diff main..HEAD`) or reverted (`git checkout main && git branch -D exp/<topic>`).

---

## 2. Build Flavor & Signing Rules
- Work **ONLY on the `public` flavor** (`com.pulse.study`, app name `Pulse`).
- **DO NOT modify** `signingConfigs`, `applicationId`, `versionCode`, `versionName`, or `.github/workflows/release.yml` unless explicitly asked.
- Never run `:app:testPublicDebugUnitTest` and `:app:assemblePublicPreview` in the same `./gradlew` command (parallel KSP tasks race on `app/schemas/`). Run them sequentially (`&&`).

---

## 3. Architecture & Code Conventions
- **Modules:**
  - `:core:domain` — Pure Kotlin domain models, `UniversalPlanEngine`, `RecurrenceEngine`, `JalaliCalendar`, `HijriCalendar`, `CalendarOccasions`, `PersianTaskNlpParser`. Zero Android framework imports.
  - `:app` — MVI (`BaseViewModel`), Room DB (`version = 3` in `PulseDatabase`), Koin DI (`AppModule.kt`), `FocusTimerService`, `AppUpdateChecker`, Compose Material 3 Expressive UI.
- **No Raw Hex Colors in Features:**
  - Never use `Color(0x...)` inside `app/src/main/kotlin/com/pulse/feature/`. Always use `MaterialTheme.colorScheme.*` tokens or `subjectPaletteFor(...)`.
- **Unified Pickers & Terminology:**
  - Use `PulseTimePickerDialog`, `PulseDatePickerDialog`, and `PulseDurationPickerDialog` (`app/src/main/kotlin/com/pulse/ui/designsystem/PulsePickers.kt`) for all time, date, and duration inputs.
  - User-facing Persian terminology: use **«گروه»** (not «درس») and **«وظیفه / وظایف»** (not «تسک»).
  - Priorities follow the 4-level Todoist system (`TaskPriority.P1`..`P4`).
- **RTL & Digits:**
  - Wrap mixed Latin/number strings with `.bidiIsolate()` and format numbers with `.toPersianDigits()`.

---

## 4. Mandatory Verification Before Finishing
Before claiming any task is complete, run and pass:
```bash
! rg -n "Color\(0x" app/src/main/kotlin/com/pulse/feature/
./gradlew :core:domain:test :app:testPublicDebugUnitTest :app:lintPublicDebug --no-configuration-cache
```
To build an installable local preview APK (without touching release signing):
```bash
./gradlew :app:assemblePublicPreview --no-configuration-cache
```
