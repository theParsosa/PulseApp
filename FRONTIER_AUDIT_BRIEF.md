# Pulse Android — Complete Project Brief & Frontier Audit Package

> **Purpose:** Give a Frontier model zero-prior-context visibility into **Pulse Android** (`/Users/parsosa/Documents/PulseAndroid`), its companion web app & Cloudflare Pages backend (`/Users/parsosa/study-tracker-app`), every existing file, known UX/sync/architecture gaps, and the exact output format (`WORKER_SPEC.md`) so the implementation agent can execute every fix step-by-step without guesswork.

---

## 1. High-Level Overview & Live Infrastructure

- **Android Project Root:** `/Users/parsosa/Documents/PulseAndroid` (Git branch: `feat/pulse-android`, commit `2cdcd15`)
- **App Title:** `Pulse` (100% Persian RTL UI, Jalali calendar, `Estedad-FD` typography, `bidiIsolate()` for embedded English medical terms)
- **Visual Direction:** Soft Pastel Material 3 Expressive (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, `InstantMotion` calm toggle, `ColorScheme.dusk()`, optional OLED pure-black & Dynamic Color, `Orion-Store`-inspired `MorphBlob`, `SwipeRow`, `ExpressiveDock`, `RollingCounter`, `OrionMessage`, `springClick`, `reveal`).
- **Companion Web App & Backend:** `/Users/parsosa/study-tracker-app`
  - **Live Production URL:** `https://pulse-study-private.pages.dev` (Cloudflare Pages + `_worker.js`, `PULSE_KV` namespace `67c820362d8a4ee2bf009dec99b92d6f`)
  - **Endpoints in `worker.js`:**
    - `POST /api/auth/login` & `POST /api/auth/logout` (PBKDF2 + HMAC `pulse_session` HttpOnly cookie)
    - `GET /api/state` & `PUT /api/state` (`baseRev` optimistic locking; `409 Conflict` returns `{ error: "conflict", rev, state }`; preserves unknown top-level keys)
    - `GET /api/plan` & `POST /api/plan/push` (versioned `PlanManifest` JSON with `checksum`)
    - `GET /api/medofast/status` (read-only Medofast snapshot pushed from Mac)

---

## 2. Tech Stack, Dependencies & Verification Commands

- **Build System:** Gradle `9.7.0`, JDK `21`, `AGP 9.4.1`, `Kotlin 2.4.20`, `KSP 2.3.15` (`ksp.incremental=false` in `gradle.properties`)
- **SDK Pins (`app/build.gradle.kts`):** `compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`
- **Libraries (`gradle/libs.versions.toml`):**
  - Compose BOM `2026.09.00`, `material3:1.5.0-beta01`, `graphics-shapes:1.1.0`, `activity-compose:1.13.0`
  - `navigation3` `1.1.0` (currently `MainActivity` uses `HorizontalPager` + `AnimatedVisibility` overlays for zero-snap tab transitions)
  - `room` `2.8.5`, `datastore-preferences:1.3.0`, `work-runtime-ktx:2.12.0`, `glance:1.1.1`
  - `koin` `4.2.0`, `ktor` `3.6.2`, `coil` `3.6.3`, `kotlinx-serialization-json:1.11.0`, `turbine:1.2.1`, `robolectric:4.17`
- **Compiler Opt-Ins:** `ExperimentalMaterial3Api`, `ExperimentalMaterial3ExpressiveApi`, `ExperimentalLayoutApi`, `ExperimentalFoundationApi`, `ExperimentalSharedTransitionApi`, `ExperimentalCoroutinesApi`

### Standard Verification Commands
```bash
cd /Users/parsosa/Documents/PulseAndroid
./gradlew :core:domain:test :app:testDebugUnitTest :app:assembleDebug --console=plain --no-daemon
python3 ~/.gemini/config/skills/footgun-scan/scripts/scan.py --all app/src core/domain/src
```

---

## 3. Complete File Inventory (61 Kotlin/Test Files + Assets)

### `:core:domain` (Pure Kotlin/JVM — 9 source files, 6 test files)
- `core/domain/src/main/kotlin/com/pulse/domain/model/PlanModels.kt` — `StudyTier` (`FLOOR`, `TARGET`, `STRETCH`), `PlanPhase`, `PlanDay`, `StudyTask`, `ExamEvent`, `PlanManifest`, `SubjectSummary`
- `core/domain/src/main/kotlin/com/pulse/domain/model/UserModels.kt` — `TaskProgress`, `DayOverride` (PK `localDate`), `StudySession`, `ErrorCard`, `ReviewRating`, `MockResult`, `DistractionSummary`
- `core/domain/src/main/kotlin/com/pulse/domain/model/AppError.kt` — Typed error hierarchy (`Offline`, `SessionExpired`, `SyncConflict`, `PermissionRequired`, `StorageError`, `Unknown`)
- `core/domain/src/main/kotlin/com/pulse/domain/text/BidiText.kt` — `bidiIsolate()` (`\u2066...\u2069`), `toPersianDigits()`
- `core/domain/src/main/kotlin/com/pulse/domain/date/JalaliDate.kt` — `JalaliCalendar.fromLocalDate()`
- `core/domain/src/main/kotlin/com/pulse/domain/engine/DailyPlanEngine.kt` — `computeDayView()`, `computeBurnup()`, `computeSubjectSummaries()`
- `core/domain/src/main/kotlin/com/pulse/domain/engine/Sm2Scheduler.kt` — `Sm2Scheduler.review()`
- `core/domain/src/main/kotlin/com/pulse/domain/engine/StateMergeEngine.kt` — `SyncSnapshot` + LWW `merge()` respecting `deletedAt` tombstones
- `core/domain/src/main/kotlin/com/pulse/domain/engine/UsageEventReducer.kt` — `UsageEventReducer.summarize()` pairing `RESUMED -> PAUSED/STOPPED`

### `:app` Data, Network & DI (`app/src/main/kotlin/com/pulse/...`)
- `data/database/PlanEntities.kt`, `UserEntities.kt`, `PlanDao.kt`, `UserDao.kt`, `PulseDatabase.kt`, `DatabaseMappers.kt`
  - **Invariant:** Zero `@ForeignKey` constraints between `plan_*` and user tables. `PlanDao.replacePlanAtomically()` replaces plan tables without touching user tables. Active DAOs filter `WHERE deletedAt IS NULL`.
- `data/preferences/PulsePreferences.kt` — DataStore (`workerBaseUrl = "https://pulse-study-private.pages.dev"`, `sessionCookie`, `lastSyncRev`, `darkMode`, `oledBlack`, `dynamicColor`, `calmMotion`)
- `data/network/PulseApiClient.kt` — Ktor client (`login`, `getPlan`, `getState`, `putState`, `getMedofastStatus`); syncs both web `done`/`doneAt` maps and `mobile` `SyncSnapshot` namespace.
- `data/sync/PulseRepository.kt` & `SyncWorker.kt` — Offline-first writes -> Room -> `PulseWidgetUpdater.updateAll(context)` -> `WorkManager` (`ExistingWorkPolicy.KEEP`, 3s debounce).
- `app/src/main/assets/initial_plan.json` — Exported 70-day / 614-task bundle (`checksum: 0e875a8b0c98074d`) from `study-tracker-app/data.js`.
- `di/AppModule.kt` & `PulseApplication.kt` — Koin setup (guarded by `GlobalContext.getOrNull() == null` for Robolectric) + `ReminderWorker.schedule()`.

### `:app` Design System (`ui/designsystem/`)
- `Theme.kt` (`PulseTheme`, Pastel light/dark schemes, `dusk()`, `oled()`, `InstantMotion`, `LocalLayoutDirection = Rtl`)
- `Typography.kt` (`EstedadFontFamily` using `estedad_{regular,medium,semibold,bold}.ttf`)
- `MotionPrimitives.kt` (`PulseHaptics`, `Modifier.springClick`, `Modifier.reveal(index)`)
- `MorphBlob.kt`, `SwipeRow.kt`, `ExpressiveDock.kt` (fixed `64.dp` height), `RollingCounter.kt`, `OrionMessage.kt`

### `:app` Features, System Services, Navigation & Widgets
- `MainActivity.kt` — Edge-to-edge root (`HorizontalPager` across 4 tabs, `ExpressiveDock` with `hideOnScroll`, `AnimatedVisibility` overlays for `Timer` & `Settings`, no `TopAppBar`)
- `core/mvi/BaseViewModel.kt` — `StateFlow<S>`, `Channel<E>` effects, `launchGuarded`
- `feature/today/`: `TodayContract.kt`, `TodayViewModel.kt`, `TodayScreen.kt` (HeroCard with Day Switcher, Floor-Only Shield, UpNextCard, Backlog banner, segmented task list + `SwipeRow`, collapsible completed tasks, BottomSheet), `FocusTimerScreen.kt`
- `feature/plan/`: `PlanViewModel.kt`, `PlanScreen.kt`, `BurnupChart.kt`
- `feature/errors/`: `ErrorsViewModel.kt`, `ErrorsScreen.kt` (3D `FlipErrorCard`, filters, Photo Picker dialog)
- `feature/analytics/`: `AnalyticsViewModel.kt`, `AnalyticsScreen.kt` (Overall progress ring, Study vs Distraction, Medofast + Add Mock dialog, Subject cards)
- `feature/settings/`: `SettingsViewModel.kt`, `SettingsScreen.kt` (Cloudflare login, manual sync, `plan.json` SAF import, Calm/OLED/Dynamic toggles)
- `system/`: `FocusTimerService.kt` (`specialUse` FGS + lockscreen `Chronometer` with `Pause/+5m/Done`), `PulseQuickTileService.kt`, `DistractionTracker.kt` (`UsageStatsManager.queryEvents`), `ErrorAttachmentStore.kt`, `ReminderWorker.kt`
- `widget/`: `PulseWidget.kt` (`PulseSmallWidget`, `PulseMediumWidget` with `ToggleTaskWidgetAction`)
- `res/`: Adaptive icon (`ic_launcher`, `ic_launcher_round`, `ic_launcher_monochrome`, `ic_pulse_notif`), `shortcuts.xml` (`Snap & Tag`)

### Existing Tests (All 11 Passing)
- `:core:domain`: `BidiTextTest`, `JalaliDateTest`, `DailyPlanEngineTest`, `Sm2SchedulerTest`, `StateMergeEngineTest`, `UsageEventReducerTest`
- `:app`: `PlanMigrationTest`, `PulseApiClientTest`, `TodayViewModelTest`, `ErrorsViewModelTest`, `AnalyticsViewModelTest`

---

## 4. Known Gaps, Discrepancies & Polish Targets (To Audit & Solve)

1. **Gesture Conflict (`HorizontalPager` vs `SwipeRow`):**
   - `MainActivity` puts `TodayScreen` inside a `HorizontalPager`, while each task row uses `SwipeRow` (`detectHorizontalDragGestures`). Horizontal swipes on task rows may fight with or lose to `HorizontalPager` page swipes unless handled cleanly (e.g., `userScrollEnabled` or directional disambiguation / action buttons / nested gesture handling).
2. **Web App Parity Gaps (`study-tracker-app` vs `PulseAndroid`):**
   - **Task Dependencies (`deps`):** `StudyTask.deps` exists in the model, and web `core.js` / `today.js` tracks sequential dependencies (`SEQ_PATTERNS` / blocked warning), but `TodayScreen` does not yet surface dependency badges or blocked-prerequisite warnings.
   - **Web `days` / `taskEdits` / `customTasks` / `errors` / `mocks` Sync:** `PulseApiClient` currently maps web `done`/`doneAt` + `mobile` namespace, but does NOT yet bi-directionally map web `S.days` (task day moves), `S.errors`, `S.mocks`, or `S.customTasks` (`core.js` schema) with Android's `dayOverrides`, `errorCards`, and `mockResults`.
   - **Spaced Repetition Hub & Audio/Media Speed Metadata:** Web `data.js` has `min1x`, `speed` (`1.5x` / `1.75x`), `type` (`Media` / `QB` / `Review`), and `today.js` shows Spaced Hub & difficulty/type chips; Android `initial_plan.json` currently drops `min1x`/`speed` and only renders basic subject/minutes/tier.
   - **Manual Task Creation & Minute Logging:** Users cannot yet add a quick custom study task (`customTasks`) or edit a task's duration/notes directly on Android.
3. **Runtime Permission & Camera Gaps:**
   - `FocusTimerService` starts foreground notifications, but `TodayScreen` / `FocusTimerScreen` does not yet trigger an explicit `ActivityResultContracts.RequestPermission(POST_NOTIFICATIONS)` prompt on Android 13+ before starting the timer.
   - `ErrorsScreen` has Photo Picker (`PickVisualMedia`) for gallery images, but does not yet offer direct Camera capture (`TakePicture` + `FileProvider`) inside the Snap & Tag dialog.
   - `DistractionTracker` hardcodes 5 package names (`defaultDistractors`); there is no UI in `Settings` or `Analytics` to pick/toggle which installed apps count as distractors.
4. **Visual Craft, Micro-UX & Navigation Polish:**
   - `FocusTimerScreen` `sharedElement` (`task-icon-$taskId`) is only wired on `FocusTimerScreen`, while `TodayScreen` removed its matching `sharedElement` modifier when `TodayRoute` moved inside `HorizontalPager` (`animatedScope = null`), so the shared-element transition is currently inactive.
   - `SettingsScreen` is missing: (a) dark/light/system theme mode selector (`setDarkMode` exists in `PulsePreferences` but has no UI!), (b) JSON state backup Export/Import, (c) reminder hour picker, and (d) explicit Usage Access / Notification permission status rows.
   - `AnalyticsScreen` Medofast card shows text only (no visual trend sparkline/chart yet) and no visual comparison bar between Study vs Distraction minutes.
   - `PlanScreen` timeline chips don't show per-day completion progress or overload warning color when `totalMinutes > effectiveCapMinutes`.
   - `Glance` widgets (`PulseSmallWidget`, `PulseMediumWidget`) have basic unstyled `Column` text without rounded card padding polish or `RTL` visual alignment / next-task Play deep-link.

---

## 5. Required Output Format for the Frontier Model (`WORKER_SPEC.md`)

When auditing this brief and generating the execution spec for the worker agent, **output a single, self-contained `WORKER_SPEC.md`** with:
1. **Prioritized Work Packages (P0 Bugs/Blockers -> P1 Web Parity & Core UX -> P2 Visual Polish & Delights)**
2. **Exact File-by-File Patch Instructions** naming exact file paths, exact class/function signatures, state fields, and Kotlin/Compose patterns (respecting all existing invariants: 2-module structure, zero `@ForeignKey`, `localDate` PK, `deletedAt` tombstones, `graphicsLayer` draw-phase animations, `bidiIsolate()`, `Estedad`).
3. **Exact Test Cases to Add** (`:core:domain` JVM + `:app` Robolectric/Turbine/MockEngine tests).
4. **Exact Verification Gate Commands** (`./gradlew :core:domain:test :app:testDebugUnitTest :app:assembleDebug` + `footgun-scan`).
