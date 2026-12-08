# Pulse Android — Design Specification

- **Date:** 2026-12-08 (Updated after Frontier Architecture Review)
- **Target Project Path:** `/Users/parsosa/Documents/PulseAndroid`
- **Reference Sources:**
  - Existing Personal Web App & Cloudflare Worker (`/Users/parsosa/study-tracker-app`)
  - Mobile Feature & UX Patterns (`Tareq4322/StudyLog-Releases`)
  - M3 Expressive UI & Motion Patterns (`RookieEnough/Orion-Store`)
- **Architecture Kit:** `Compose MVI + Koin + Navigation 3 + Room + DataStore + Ktor` (`Meet-Miyani/compose-skill` + `kotlin-footguns` + `material-3`)

---

## 1. Product Identity & Scope

Pulse Android is a **native, offline-first personal study companion** built exclusively for the user's medical pre-internship & rotation study schedule (`D01..D70+`), while keeping the **plan structure fully data-driven and dynamically updatable** without rebuilding or reinstalling the APK.

### Core Goals
1. **Zero-Friction Daily Execution (Anti-Freeze):** Open the app and immediately see today's actionable tier (**Floor** guilt-free minimum, **Target**, **Stretch**) with a **Floor-Only Shield** toggle, 1-tap focus timer launch, and fluid swipe gestures.
2. **Dynamic Plan Adaptability:** Separate immutable user progress from versioned plan definitions (`PlanManifest`) so updates published via Cloudflare Worker (`/api/plan`) or imported JSON files update tasks, `dayCap`, phases, and exams cleanly without losing completed checkmarks, study durations, error logs, or mock scores.
3. **Native Mobile Superpowers:** Foreground Focus Timer (`specialUse`) with lockscreen `Chronometer` actions + Quick Settings Tile, Glance home screen widgets, SM-2 spaced repetition with **Snap & Tag** (`shortcuts.xml`) camera/gallery photo capture, `WorkManager` smart reminders, and `UsageStatsManager.queryEvents()` distraction tracking.
4. **Pastel Material 3 Expressive Persian UI:** 100% Persian RTL interface (`Estedad` variable/multi-weight typography, Jalali calendar, `bidiIsolate()` for embedded English medical terms) with pastel M3 tonal surfaces, `MotionScheme.expressive()`, `MorphBlob` indicators, and a calm/instant-motion toggle.

---

## 2. Visual System & Typography (`ui/designsystem`)

- **Theme Foundation & BOM Alignment:**
  - `MaterialExpressiveTheme` using `MotionScheme.expressive()` by default, plus an `InstantMotion` override (`snap()` on all 6 `MotionScheme` specs) for calm/battery-saver mode.
  - Pin aligned Material 3 `1.4.0+`, matching Compose BOM, and `androidx.graphics:graphics-shapes:1.0.1+` in `gradle/libs.versions.toml`, with `-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi` configured in Kotlin compiler options.
- **Pastel M3 Color Palette:**
  - Soft pastel tonal palette (lavender/periwinkle primary, sage-mint completion/positive container, soft peach/amber warning & review container, sky-blue focus/timer container) with optional Android 12+ Dynamic Color support.
  - `ColorScheme.dusk()` surface softening (`lerp(..., onSurface, k)`) and optional OLED pure-black dark mode override.
- **Typography, RTL & Bidi:**
  - Bundled **Estedad** font family (`res/font/`) with weight variants driving expressive `*Emphasized` slots.
  - `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)` at app root; Jalali date formatting via `java.time.LocalDate` in local timezone.
  - `bidiIsolate()` helper wrapping Latin/medical runs with Unicode LRI/PDI markers (`\u2066...\u2069`) so hyphens, parentheses, and numbers never jump in mixed Persian/English task titles.
- **Expressive Primitives & Lightweight Micro-Transitions (Orion-Store + M3E Patterns):**
  - `MorphShape` / `MorphBlob` (`androidx.graphics.shapes.Morph` + `MaterialShapes`: `Gem`, `Sunny`, `Clover4Leaf`, `Cookie6Sided`, `Cookie12Sided`, `Circle`)
  - `Modifier.springClick` (`fastSpatialSpec()`, `0.94f` press scale, haptic tick) on every interactive button, chip, and card
  - `Modifier.reveal(index)` (`index <= 8`, `45ms` stagger, `slowSpatialSpec()`, `rememberSaveable`)
  - `SwipeRow` (1:1 `graphicsLayer` drag with zero recomposition, `88.dp` trip threshold, `.35f` non-destructive rubber-band resistance)
  - `ExpressiveDock` (`HorizontalFloatingToolbar` + `FilledIconToggleButton` + `toggleableShapes()` + `hideOnScroll` + `NavIcon` dip-and-rebound scale)
  - `OrionMessage` (floating `RoundedCornerShape(28.dp)` snackbar cards with leading `MorphBlob`)
  - **Rolling Digit Counters (`AnimatedContent`):** Vertical slide-and-fade digit transitions for daily progress percentage, remaining minutes, timer readout, and SM-2 `dueBadge`.
  - **Fluid List & Shield Choreography (`animateItem()` + `animateContentSize`):** `LazyColumn` task rows animate reorder/completion/deferral smoothly via `Modifier.animateItem()`, and the **Floor-Only Shield** collapses/expands `Target`/`Stretch` groups using `defaultSpatialSpec()`.
  - **Wavy Progress Indicators:** `LinearWavyProgressIndicator` on the HeroCard and subject progress cards; `CircularWavyProgressIndicator` on the active Focus Timer.
  - **Haptic Choreography:** Distinct tactile feedback tiers — light tap on buttons, threshold tick at `88.dp` swipe commit, and celebratory double-pulse when `Floor` hits `100%`.
  - **Zero-Lag Motion Budget (60/120fps Rule):** All scroll/drag/scale/alpha animations run strictly in the draw/graphics phase (`Modifier.graphicsLayer { ... }` with deferred state reads), avoiding layout-phase thrashing or unnecessary offscreen layers on scrolling lists.

---

## 3. Pragmatic 2-Module Architecture (`:core:domain` + `:app`)

Avoids multi-module Gradle/KSP overhead while keeping domain logic 100% pure-JVM testable:

### Module 1: `:core:domain` (Pure Kotlin/JVM)
- **Models:** `PlanManifest`, `PlanPhase`, `PlanDay`, `StudyTask`, `ExamEvent`, `StudyTier` (`FLOOR`, `TARGET`, `STRETCH`), `SubjectSummary`, `TaskProgress`, `DayOverride`, `StudySession`, `ErrorCard`, `MockResult`, `DistractionSummary`, `AppError`.
- **Pure Business Logic:** SM-2 spaced repetition scheduler, `Floor/Target/Stretch` & Burnup calculators, LWW `mergeState()` reducer (with tombstone handling), and `UsageStats` event-stream foreground duration reducer.

### Module 2: `:app` (Android Application — Package-by-Feature)
- **Build Config:** Single `gradle/libs.versions.toml` (no `build-logic`).
- **`data/database` (Room + DataStore Preferences):**
  - **Plan tables (atomic `@Transaction` replace on plan update):** `plan_meta`, `plan_days`, `plan_tasks`, `plan_exams`.
  - **User tables (preserved across all plan updates):** `task_progress` (keyed by `taskId`), `day_overrides` (keyed by **`localDate: String` (`YYYY-MM-DD`)**, storing `targetDate: LocalDate` for moved tasks so plan day shifts never orphan overrides), `study_sessions`, `error_cards`, `mock_results`, `sync_outbox`.
  - **Strict Integrity Rules:**
    - **Zero `@ForeignKey` constraints** between `plan_*` tables and user tables (`task_progress`, `study_sessions`) so replacing `plan_tasks` never cascade-deletes user progress.
    - **Soft-delete tombstones (`deletedAt: Long? = null`)** on all synced user entities (`day_overrides`, `error_cards`, `mock_results`, `study_sessions`); active DAOs filter `WHERE deletedAt IS NULL`.
    - **Relative attachment paths only:** `error_cards.attachmentName` stores only a relative filename (`uuid.jpg` inside `filesDir/error_attachments/`); if missing on another device, UI renders a clean "Photo on original device" placeholder.
- **`data/network` (Ktor + `kotlinx.serialization`):**
  - Persistent session cookie storage for existing Cloudflare Worker (`study-tracker-app/worker.js`):
    - `POST /api/auth/login` & `POST /api/auth/logout`
    - `GET /api/state` & `PUT /api/state` (optimistic locking via `baseRev` + `409 Conflict` handling)
    - `GET /api/plan` (versioned `PlanManifest` JSON with `checksum`)
    - `GET /api/medofast/status` (live Medofast exam & percentile snapshot cache)
- **`system/`:**
  - **`FocusTimerEngine` & `FocusTimerService`:** `android:foregroundServiceType="specialUse"` with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="study_focus_timer" />` and `FOREGROUND_SERVICE_SPECIAL_USE`. Notification uses native `Chronometer` (`setUsesChronometer(true)`, `setChronometerCountDown(true)`) with **Pause / +5m / Done** lockscreen actions, plus a `QuickSettingsTileService` that starts a 25-min Pomodoro on the next incomplete Floor task.
  - **`DistractionTracker`:** Queries `UsageStatsManager.queryEvents(startOfLocalDayMillis, nowMillis)` on-demand (never polled in a loop) and feeds events into the `:core:domain` foreground-duration reducer.
  - **`ReminderScheduler`:** Uses `WorkManager` (`OneTimeWorkRequest` / periodic checks) for SM-2 due reviews and exam-eve reminders — avoiding `SCHEDULE_EXACT_ALARM` permission friction and Android 14+ `SecurityException` risks.
  - **`ErrorAttachmentStore`:** Standard Android Photo Picker + `TakePicture` contract writing compressed JPEGs to `filesDir/error_attachments/`.
- **`feature/` (MVI: `Contract.kt` + `BaseViewModel` with `launchGuarded` + `Route/Screen/Leaf`):**
  - **`feature/today`:** Daily HeroCard with **Floor-Only Shield** pill toggle (spring-collapses `Target`/`Stretch` to show only guilt-free `Floor` tasks, morphing `MorphBlob` to `Clover4Leaf`/`Sunny` at 100% Floor), segmented task rows with `SwipeRow`, carryover banner, active focus timer screen (`SharedTransitionLayout` + `CircularWavyProgressIndicator`).
  - **`feature/plan`:** Horizontal `D01..D70` Jalali timeline, exam badges (OSCE, Written, Psych, Pre-Internship), interactive touch Burnup chart, `localDate`-keyed day capacity (`dayCap`) & task move editor (`day_overrides`).
  - **`feature/errors`:** SM-2 spaced repetition review deck, camera/gallery photo attachment, subject filtering, due badge count, plus static App Shortcut (`shortcuts.xml`) for 5-second **Snap & Tag** error capture.
  - **`feature/analytics`:** 3-part unified dashboard — (1) Study vs. Distraction (`queryEvents`), (2) Medofast trend chart + offline mock entry, (3) Subject progress pastel cards.
  - **`feature/settings`:** Cloudflare login & manual sync trigger, Plan update status (`checksum` + manual `plan.json` SAF import + JSON backup export), theme/Estedad/calm-motion toggles, just-in-time permission status cards.
- **`widget/` (Glance) & Navigation (`Navigation 3`):**
  - Pin exact `androidx.navigation3` version in `libs.versions.toml` with flat structure (root tabs in `ExpressiveDock` + simple modal/detail backstack; no nested graphs).
  - Glance widgets (Small: daily ring + next task play + Pre-Internship countdown; Medium: top 3 `Floor/Target` tasks with direct check-off). Repository calls `PulseWidget().updateAll(context)` explicitly after every task toggle, plan update, or sync completion.

---

## 4. Dynamic Plan & Two-Way Sync Flows

### Plan Update Flow (Zero Rebuild)
1. App fetches `GET /api/plan` on launch (if online) or manual refresh, or loads user-selected `plan.json` via SAF.
2. Compares incoming `checksum` with `plan_meta.checksum` in Room.
3. If changed, Room runs a single `@Transaction`: replaces `plan_meta`, `plan_days`, `plan_tasks`, `plan_exams` while **never deleting** `task_progress`, `day_overrides`, `study_sessions`, `error_cards`, or `mock_results`.
4. Any `task_progress` whose `taskId` is no longer in `plan_tasks` remains safely archived in DB (never shown in active lists, never lost).

### Two-Way State Sync & Conflict Resolution
1. Every local mutation writes immediately to Room, refreshes Glance widgets (`updateAll`), and schedules a single serialized `SyncWorker` (`ExistingWorkPolicy.KEEP` with a 3–5 second debounce + `NetworkType.CONNECTED`) to avoid Cloudflare KV eventual-consistency races.
2. **Schema Clobber Prevention:** Both Web and Android preserve unknown top-level JSON keys on `PUT /api/state` (or isolate Android-only tables like `study_sessions` and `error_cards` under `/api/state/mobile` in `worker.js`), ensuring web saves never wipe mobile-only data.
3. On `409 Conflict`, client runs `:core:domain`'s `mergeState(local, server)` (per-item LWW by `updatedAt` respecting `deletedAt` tombstones), updates Room, refreshes widgets, and retries `PUT /api/state` with the new `rev`.
4. Companion backend update: add `GET /api/plan` (and `POST /api/plan/push` secured by `SYNC_TOKEN`, plus `/api/state/mobile` or unknown-key preservation) to `study-tracker-app/worker.js`.

---

## 5. Permissions, Error Handling & Verification

### Just-in-Time Permissions
- **First launch requires zero permissions.**
- `POST_NOTIFICATIONS`: requested only when starting the Focus Timer or enabling reminders.
- `PACKAGE_USAGE_STATS`: explanatory card in Stats/Settings linking directly to Android Usage Access settings.
- Camera / Photo Picker: standard Android Photo Picker (no storage permission) + `CAMERA` only on "Take Photo" tap or Snap & Tag shortcut.

### Error Handling & Footgun Prevention
- All async ViewModel work runs via `launchGuarded`, mapping failures into typed `AppError` (`Offline`, `SessionExpired`, `SyncConflict`, `PermissionRequired`, `StorageError`) surfaced cleanly in `OrionMessage`.
- Enforces `kotlin-footguns` invariants: local-timezone `LocalDate` bucketing, null-guarded Room `NOT IN` queries, `collectAsStateWithLifecycle()`, `UiEvent` separated from `UiState`, and draw-layer `graphicsLayer` transforms.

### Verification Plan
- **JVM Unit Tests (`:core:domain` + Room In-Memory):** SM-2 scheduler math, `Floor/Target/Stretch` & Burnup calculations, `mergeState` conflict + tombstone resolution, `UsageStats` event reducer, `bidiIsolate()`, atomic `PlanManifest` migration preserving `TaskProgress`, and MVI `ViewModel` state transitions with `Turbine`.
- **Static & Visual Checks:** `footgun-scan/scripts/scan.py` on every milestone, Compose UI previews via `compose-preview`, and APK build/install verification on emulator/device via `android-cli`.
