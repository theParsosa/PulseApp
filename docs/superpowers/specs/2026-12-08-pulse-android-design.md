# Pulse Android — Design Specification

- **Date:** 2026-12-08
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
1. **Zero-Friction Daily Execution (Anti-Freeze):** Open the app and immediately see today's actionable tier (**Floor** guilt-free minimum, **Target**, **Stretch**) with 1-tap focus timer launch and fluid swipe gestures.
2. **Dynamic Plan Adaptability:** Separate immutable user progress from versioned plan definitions (`PlanManifest`) so updates published via Cloudflare Worker (`/api/plan`) or imported JSON files update tasks, `dayCap`, phases, and exams cleanly without losing completed checkmarks, study durations, error logs, or mock scores.
3. **Native Mobile Superpowers:** Foreground Focus Timer with lockscreen/Quick Settings Tile controls, Glance home screen widgets, SM-2 spaced repetition with camera/gallery photo capture, Exact Alarm + WorkManager fallback reminders, and `UsageStatsManager` distraction tracking.
4. **Pastel Material 3 Expressive Persian UI:** 100% Persian RTL interface (`Estedad` variable/multi-weight typography, Jalali calendar, clean bidirectional English medical terms) with pastel M3 tonal surfaces, `MotionScheme.expressive()`, `MorphBlob` indicators, and a calm/instant-motion toggle.

---

## 2. Visual System & Typography (`:core:designsystem`)

- **Theme Foundation:** `MaterialExpressiveTheme` using `MotionScheme.expressive()` by default, plus an `InstantMotion` override (`snap()` on all 6 `MotionScheme` specs) for calm/battery-saver mode.
- **Pastel M3 Color Palette:**
  - Soft pastel tonal palette (lavender/periwinkle primary, sage-mint completion/positive container, soft peach/amber warning & review container, sky-blue focus/timer container) with optional Android 12+ Dynamic Color support.
  - `ColorScheme.dusk()` surface softening (`lerp(..., onSurface, k)`) and optional OLED pure-black dark mode override.
- **Typography & RTL:**
  - Bundled **Estedad** font family (`res/font/`) with weight variants driving expressive `*Emphasized` slots.
  - `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)` at app root; Jalali date formatting via `java.time.LocalDate` in local timezone; clean Bidi isolation for embedded English task titles and medical terms.
- **Expressive Primitives (Orion-Store Patterns):**
  - `MorphShape` / `MorphBlob` (`androidx.graphics.shapes.Morph` + `MaterialShapes`: `Gem`, `Sunny`, `Clover4Leaf`, `Cookie6Sided`, `Cookie12Sided`, `Circle`)
  - `Modifier.springClick` (`fastSpatialSpec()`, `0.94f` press scale, haptic tick)
  - `Modifier.reveal(index)` (`index <= 8`, `45ms` stagger, `slowSpatialSpec()`, `rememberSaveable`)
  - `SwipeRow` (1:1 `graphicsLayer` drag with zero recomposition, `88.dp` trip threshold, `.35f` non-destructive rubber-band resistance)
  - `ExpressiveDock` (`HorizontalFloatingToolbar` + `FilledIconToggleButton` + `toggleableShapes()` + `hideOnScroll`)
  - `OrionMessage` (floating `RoundedCornerShape(28.dp)` snackbar cards with leading `MorphBlob`)

---

## 3. Modular Architecture (`:core:*`, `:feature:*`, `:app`)

Strict inward dependency graph with `build-logic` convention plugins and `gradle/libs.versions.toml`:

- **`:core:model`** (pure Kotlin):
  - Plan models: `PlanManifest`, `PlanPhase`, `PlanDay`, `StudyTask`, `ExamEvent`, `StudyTier` (`FLOOR`, `TARGET`, `STRETCH`), `SubjectSummary`
  - User state models: `TaskProgress`, `DayOverride`, `StudySession`, `ErrorCard`, `MockResult`, `DistractionSummary`, `AppError`
- **`:core:database`** (Room + DataStore Preferences):
  - **Plan tables (atomic replace on plan update):** `plan_meta`, `plan_days`, `plan_tasks`, `plan_exams`
  - **User tables (preserved across all plan updates, keyed by immutable `taskId` / `dayNumber`):** `task_progress`, `day_overrides`, `study_sessions`, `error_cards`, `mock_results`, `sync_outbox`
  - **Preferences (DataStore):** auth/sync metadata, theme mode (pastel/dynamic/OLED/calm motion), selected timer defaults, permission dismissal flags
- **`:core:network`** (Ktor + `kotlinx.serialization`):
  - Persistent session cookie storage for existing Cloudflare Worker (`study-tracker-app/worker.js`):
    - `POST /api/auth/login` & `POST /api/auth/logout`
    - `GET /api/state` & `PUT /api/state` (optimistic locking via `baseRev` + `409 Conflict` handling)
    - `GET /api/plan` (new lightweight Worker endpoint returning versioned `PlanManifest` JSON with `checksum`)
    - `GET /api/medofast/status` (live Medofast exam & percentile snapshot cache)
- **`:core:designsystem`**: `PulseTheme`, `Estedad` typography, Pastel M3 schemes, `MorphBlob`, `SwipeRow`, `ExpressiveDock`, Jalali/Persian formatters.
- **`:core:system`**:
  - `FocusTimerEngine` & `FocusTimerService` (Foreground Service + lockscreen media/progress notification + `QuickSettingsTileService` bridge)
  - `DistractionTracker` (`UsageStatsManager` daily summary + active-timer distraction check)
  - `ReminderScheduler` (`AlarmManager` exact alarms for SM-2 due reviews & exam eves, with automatic `WorkManager` fallback if `SCHEDULE_EXACT_ALARM` is denied)
  - `ErrorAttachmentStore` (Photo Picker / CameraX or `TakePicture` contract saving compressed JPEGs inside app-private `filesDir/error_attachments/`)
- **Feature Modules (MVI: `Contract.kt` + `BaseViewModel` with `launchGuarded` + `Route/Screen/Leaf`):**
  - **`:feature:today`**: Daily HeroCard (`Floor`/`Target`/`Stretch` filter + `MorphBlob`), segmented task rows with `SwipeRow` (right = toggle done + haptic, left = smart defer/edit sheet), carryover banner, active focus timer screen (`SharedTransitionLayout` + `CircularWavyProgressIndicator` + Pomodoro/Stopwatch).
  - **`:feature:plan`**: Horizontal `D01..D70` Jalali timeline, exam badges (OSCE, Written, Psych, Pre-Internship), interactive touch Burnup chart, day capacity (`dayCap`) & task move editor (`day_overrides`).
  - **`:feature:errors`**: SM-2 spaced repetition review deck (swipe/tap rating), camera/gallery photo attachment on error cards, subject filtering, due badge count.
  - **`:feature:analytics`**: 3-part unified dashboard — (1) Study vs. Distraction (`UsageStatsManager`), (2) Medofast trend chart + offline mock entry, (3) Subject progress pastel cards.
  - **`:feature:settings`**: Cloudflare login & manual sync trigger, Plan update status (`checksum` + manual `plan.json` SAF import + JSON backup export), theme/font/calm-motion toggles, just-in-time permission status cards.
- **`:app`**: Koin DI root, `Navigation 3` backstack + `ExpressiveDock`, `Glance` home screen widgets (Small: daily ring + next task play + Pre-Internship countdown; Medium: top 3 `Floor/Target` tasks with direct check-off).

---

## 4. Dynamic Plan & Two-Way Sync Flows

### Plan Update Flow (Zero Rebuild)
1. App fetches `GET /api/plan` on launch (if online) or manual refresh, or loads user-selected `plan.json` via SAF.
2. Compares incoming `checksum` with `plan_meta.checksum` in Room.
3. If changed, Room runs a single `@Transaction`: replaces `plan_meta`, `plan_days`, `plan_tasks`, `plan_exams` while **never deleting** `task_progress`, `study_sessions`, `error_cards`, or `mock_results`.
4. Any `task_progress` whose `taskId` is no longer in `plan_tasks` remains safely archived in DB (never shown in active lists, never lost).

### Two-Way State Sync & Conflict Resolution
1. Every local mutation writes immediately to Room and enqueues an idempotent sync marker in `sync_outbox`.
2. `SyncWorker` (`WorkManager` with `NetworkType.CONNECTED`) pushes local state to `PUT /api/state` with `baseRev`.
3. On `409 Conflict`, client runs `mergeState(local, server)` (per-item LWW by `updatedAt` timestamp for `task_progress`, `day_overrides`, `error_cards`, `mock_results`), updates Room, and retries `PUT /api/state` with the new `rev`.
4. Note: Adding `GET /api/plan` (and `POST /api/plan/push` secured by `SYNC_TOKEN`) to the existing `study-tracker-app/worker.js` is part of the companion backend update.

---

## 5. Permissions, Error Handling & Verification

### Just-in-Time Permissions
- **First launch requires zero permissions.**
- `POST_NOTIFICATIONS`: requested only when starting the Focus Timer or enabling reminders.
- `PACKAGE_USAGE_STATS`: explanatory card in Stats/Settings linking directly to Android Usage Access settings.
- `SCHEDULE_EXACT_ALARM`: automatic graceful degradation to `WorkManager` if not granted.
- Camera / Photo Picker: standard Android Photo Picker (no storage permission) + `CAMERA` only on "Take Photo" tap in Error Box.

### Error Handling & Footgun Prevention
- All async ViewModel work runs via `launchGuarded`, mapping failures into typed `AppError` (`Offline`, `SessionExpired`, `SyncConflict`, `PermissionRequired`, `StorageError`) surfaced cleanly in `OrionMessage`.
- Enforces `kotlin-footguns` invariants: local-timezone `LocalDate` bucketing, null-guarded Room `NOT IN` queries, `collectAsStateWithLifecycle()`, `UiEvent` separated from `UiState`, and draw-layer `graphicsLayer` transforms.

### Verification Plan
- **JVM Unit Tests:** SM-2 scheduler math, `Floor/Target/Stretch` & Burnup calculations, `mergeState` conflict resolution, atomic `PlanManifest` migration preserving `TaskProgress`, Room in-memory DAOs, and MVI `ViewModel` state transitions with `Turbine`.
- **Static & Visual Checks:** `footgun-scan/scripts/scan.py` on every milestone, Compose UI previews via `compose-preview`, and APK build/install verification on emulator/device via `android-cli`.
