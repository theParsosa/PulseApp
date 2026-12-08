# Pulse Android Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build **Pulse Android**, a native offline-first Persian RTL personal medical study tracker with pastel Material 3 Expressive (`M3E`) UI, Estedad typography, dynamic updatable `PlanManifest`, two-way Cloudflare Worker sync, Foreground Focus Timer (`specialUse`), Glance widgets, SM-2 Error Box with Snap & Tag photo capture, and `UsageStatsManager.queryEvents()` distraction analytics.

**Architecture:** Pragmatic 2-module layout (`:core:domain` pure Kotlin/JVM + `:app` package-by-feature Android application) managed by a single `gradle/libs.versions.toml` (no `build-logic`). MVI (`BaseViewModel` + `launchGuarded` + `Contract`) with Koin DI, flat `Navigation 3`, Room (zero `@ForeignKey` between `plan_*` and user tables, `localDate`-keyed `day_overrides`, `deletedAt` tombstones), Ktor, and `WorkManager`.

**Tech Stack:** Kotlin 2.x, JDK 21, `compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`, Compose BOM `2026.09.00`, Material 3 `1.5.0-beta01` (`ExperimentalMaterial3ExpressiveApi`), `graphics-shapes:1.0.1+`, Koin, Navigation 3, Room, DataStore, Ktor, Coil 3, Glance, WorkManager, JUnit4, Turbine, Robolectric.

**Spec:** `/Users/parsosa/Documents/PulseAndroid/docs/superpowers/specs/2026-12-08-pulse-android-design.md`

## Global Constraints

- Target project path: `/Users/parsosa/Documents/PulseAndroid` (companion backend edits in `/Users/parsosa/study-tracker-app/worker.js` and `build_public.py`).
- UI language: 100% Persian RTL (`LayoutDirection.Rtl`), `Estedad` font family (`res/font/`), Jalali calendar via `java.time.LocalDate` in local timezone, `bidiIsolate()` on mixed Persian/English strings.
- Pastel M3 palette + `ColorScheme.dusk()` + optional OLED pure-black + `MotionScheme.expressive()` with `InstantMotion` (`snap()`) toggle.
- 60/120fps motion budget: all scroll/drag/scale/alpha animations run strictly in `Modifier.graphicsLayer { ... }` with deferred state reads.
- Zero `@ForeignKey` constraints between `plan_*` tables and user tables (`task_progress`, `study_sessions`, etc.).
- `day_overrides` keyed by `localDate: String` (`YYYY-MM-DD`); tombstones (`deletedAt: Long?`) on all synced user entities; relative filenames only for `error_attachments/`.
- `FocusTimerService` uses `foregroundServiceType="specialUse"` (`PROPERTY_SPECIAL_USE_FGS_SUBTYPE = "study_focus_timer"`).
- Reminders use `WorkManager` (no `SCHEDULE_EXACT_ALARM`).
- Sync uses `ExistingWorkPolicy.KEEP` + 3–5s debounce and preserves unknown top-level JSON keys on `PUT /api/state`.
- Run `python3 ~/.gemini/config/skills/footgun-scan/scripts/scan.py` before every milestone completion.

---

### Task 1: 2-Module Gradle Scaffold & Version Catalog

**Files:**
- Create: `/Users/parsosa/Documents/PulseAndroid/settings.gradle.kts`
- Create: `/Users/parsosa/Documents/PulseAndroid/build.gradle.kts`
- Create: `/Users/parsosa/Documents/PulseAndroid/gradle/libs.versions.toml`
- Create: `/Users/parsosa/Documents/PulseAndroid/gradle.properties`
- Create: `/Users/parsosa/Documents/PulseAndroid/core/domain/build.gradle.kts`
- Create: `/Users/parsosa/Documents/PulseAndroid/app/build.gradle.kts`
- Create: `/Users/parsosa/Documents/PulseAndroid/app/src/main/AndroidManifest.xml`
- Create: `/Users/parsosa/Documents/PulseAndroid/app/src/main/res/font/estedad_regular.ttf` (and `medium`, `semibold`, `bold`)

**Interfaces:**
- Produces: Compilable `:core:domain` (JVM) and `:app` (Android) Gradle project with Gradle wrapper (`./gradlew`).

- [ ] **Step 1: Initialize Gradle wrapper & version catalog**
Create `gradle/libs.versions.toml` with `[versions]`, `[libraries]`, `[plugins]` pinning `compose-bom = "2026.09.00"`, `material3 = "1.5.0-beta01"`, `graphics-shapes = "1.0.1"`, `room`, `koin`, `ktor`, `navigation3`, `glance`, `work`, `coil = "3.6.3"`, `kotlinx-serialization = "1.11.0"`, `turbine`, `robolectric = "4.17"`. Verify each artifact exists via `./gradlew :core:domain:dependencies`.

- [ ] **Step 2: Configure `settings.gradle.kts`, root `build.gradle.kts`, and module build files**
Include `:core:domain` (`kotlin("jvm")`, `kotlinx-serialization`) and `:app` (`com.android.application`, `compose`, `serialization`, `ksp`, `compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`, Java 21, and `optIn` for `ExperimentalMaterial3ExpressiveApi`, `ExperimentalSharedTransitionApi`, `ExperimentalMaterial3Api`, `ExperimentalCoroutinesApi`).

- [ ] **Step 3: Bundle Estedad font family & baseline `AndroidManifest.xml`**
Download/copy `Estedad` TTF weights (`Regular`, `Medium`, `SemiBold`, `Bold`) into `app/src/main/res/font/`. Declare `INTERNET`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `PACKAGE_USAGE_STATS` (`tools:ignore="ProtectedPermissions"`), and `PulseApplication`.

- [ ] **Step 4: Verify empty project builds cleanly**
Run: `cd /Users/parsosa/Documents/PulseAndroid && ./gradlew :core:domain:test :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**
```bash
git add -A && git commit -m "build: scaffold 2-module Pulse Android project with Estedad font"
```

---

### Task 2: `:core:domain` Models, `bidiIsolate()` & Jalali Calendar Utilities

**Files:**
- Create: `core/domain/src/main/kotlin/com/pulse/domain/model/PlanModels.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/model/UserModels.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/model/AppError.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/text/BidiText.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/date/JalaliDate.kt`
- Test: `core/domain/src/test/kotlin/com/pulse/domain/text/BidiTextTest.kt`
- Test: `core/domain/src/test/kotlin/com/pulse/domain/date/JalaliDateTest.kt`

**Interfaces:**
- Produces:
  - `PlanManifest(version: Int, checksum: String, phases: List<PlanPhase>, days: List<PlanDay>, tasks: List<StudyTask>, exams: List<ExamEvent>)`
  - `StudyTask(id: Int, day: Int, subject: String, title: String, minutes: Int, tier: StudyTier, difficulty: Int, deps: List<Int>, tags: List<String>)`
  - `TaskProgress(taskId: Int, completed: Boolean, completedAt: Long?, actualMinutes: Int, updatedAt: Long)`
  - `DayOverride(localDate: String, customCapMinutes: Int?, movedTasks: Map<Int, String>, updatedAt: Long, deletedAt: Long? = null)`
  - `ErrorCard(id: String, subject: String, question: String, note: String, attachmentName: String?, easeFactor: Double, intervalDays: Int, reps: Int, dueDate: String, updatedAt: Long, deletedAt: Long? = null)`
  - `fun String.bidiIsolate(): String`
  - `object JalaliCalendar { fun fromLocalDate(date: LocalDate): JalaliDate; fun formatShort(date: LocalDate): String }`

- [ ] **Step 1: Write failing tests for `bidiIsolate()` and `JalaliCalendar`**
Test mixed Persian/English strings (`"مرور فصل Neurology - Stroke (D12)"` wraps Latin spans in `\u2066...\u2069`) and exact Gregorian-to-Jalali conversion (`2026-12-08` -> `1405/09/17`, `17 آذر 1405`).

- [ ] **Step 2: Run tests to verify failure**
Run: `./gradlew :core:domain:test --tests "*BidiTextTest*" --tests "*JalaliDateTest*"`
Expected: FAIL (unresolved symbols).

- [ ] **Step 3: Implement domain models, `bidiIsolate()`, and `JalaliCalendar`**
Implement immutable `@Serializable` data classes, `AppError` sealed hierarchy (`Offline`, `SessionExpired`, `SyncConflict`, `PermissionRequired`, `StorageError`, `Unknown`), Unicode LRI/PDI wrapper `bidiIsolate()`, and pure-Kotlin Jalali converter.

- [ ] **Step 4: Run tests and verify pass**
Run: `./gradlew :core:domain:test`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add core/domain && git commit -m "feat(domain): add core models, bidiIsolate, and Jalali calendar"
```

---

### Task 3: `:core:domain` Pure Engines (Anti-Freeze, SM-2, Burnup, UsageEvents, LWW Merge)

**Files:**
- Create: `core/domain/src/main/kotlin/com/pulse/domain/engine/DailyPlanEngine.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/engine/Sm2Scheduler.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/engine/StateMergeEngine.kt`
- Create: `core/domain/src/main/kotlin/com/pulse/domain/engine/UsageEventReducer.kt`
- Test: `core/domain/src/test/kotlin/com/pulse/domain/engine/DailyPlanEngineTest.kt`
- Test: `core/domain/src/test/kotlin/com/pulse/domain/engine/Sm2SchedulerTest.kt`
- Test: `core/domain/src/test/kotlin/com/pulse/domain/engine/StateMergeEngineTest.kt`
- Test: `core/domain/src/test/kotlin/com/pulse/domain/engine/UsageEventReducerTest.kt`

**Interfaces:**
- Produces:
  - `DailyPlanEngine.computeDayView(dayDate: LocalDate, manifest: PlanManifest, progress: Map<Int, TaskProgress>, overrides: Map<String, DayOverride>, floorShieldOnly: Boolean): DailyViewSummary`
  - `DailyPlanEngine.computeBurnup(manifest: PlanManifest, progress: Map<Int, TaskProgress>, overrides: Map<String, DayOverride>): List<BurnupPoint>`
  - `Sm2Scheduler.review(card: ErrorCard, rating: ReviewRating, today: LocalDate, nowMillis: Long): ErrorCard`
  - `StateMergeEngine.merge(local: SyncSnapshot, remote: SyncSnapshot): SyncSnapshot`
  - `UsageEventReducer.summarize(events: List<RawUsageEvent>, distractedPackages: Set<String>, windowStartMs: Long, windowEndMs: Long): DistractionSummary`

- [ ] **Step 1: Write failing unit tests for all 4 engines**
Cover: Floor-Only Shield filtering + 100% Floor detection; SM-2 Again/Hard/Good/Easy intervals; `mergeState` per-item `updatedAt` wins + `deletedAt` tombstone suppressing resurrection; `UsageEventReducer` pairing `RESUMED` -> `PAUSED/STOPPED` clamped to `[windowStartMs, windowEndMs]`.

- [ ] **Step 2: Run tests to verify failure**
Run: `./gradlew :core:domain:test`
Expected: FAIL.

- [ ] **Step 3: Implement all 4 pure-Kotlin engines**
Keep every function pure, deterministic, and side-effect free.

- [ ] **Step 4: Run tests and verify pass**
Run: `./gradlew :core:domain:test`
Expected: PASS (all unit tests green).

- [ ] **Step 5: Commit**
```bash
git add core/domain && git commit -m "feat(domain): implement DailyPlan, SM-2, LWW merge, and UsageEvent engines"
```

---

### Task 4: `:app` Room Database, DAOs, Atomic Plan Migration & DataStore

**Files:**
- Create: `app/src/main/kotlin/com/pulse/data/database/PulseDatabase.kt`
- Create: `app/src/main/kotlin/com/pulse/data/database/PlanEntities.kt`
- Create: `app/src/main/kotlin/com/pulse/data/database/UserEntities.kt`
- Create: `app/src/main/kotlin/com/pulse/data/database/PlanDao.kt`
- Create: `app/src/main/kotlin/com/pulse/data/database/UserDao.kt`
- Create: `app/src/main/kotlin/com/pulse/data/preferences/PulsePreferences.kt`
- Create: `app/src/main/assets/initial_plan.json` (exported bundle from `/Users/parsosa/study-tracker-app/data.js`)
- Test: `app/src/test/kotlin/com/pulse/data/database/PlanMigrationTest.kt`

**Interfaces:**
- Consumes: `:core:domain` models (`PlanManifest`, `TaskProgress`, `DayOverride`, `ErrorCard`, `StudySession`, `MockResult`).
- Produces: `PlanDao.replacePlanAtomically(manifest: PlanManifest)` (single `@Transaction`), `UserDao` reactive `Flow` queries (filtered `WHERE deletedAt IS NULL`, null-guarded `NOT IN`), `PulsePreferences`.

- [ ] **Step 1: Write failing Robolectric/In-Memory Room test `PlanMigrationTest`**
Insert `TaskProgress(taskId = 22, completed = true)` and `ErrorCard`, call `PlanDao.replacePlanAtomically(updatedManifest)` where task `22` moves day and a new task `614` is added, and assert `taskId = 22` remains `completed = true` and `ErrorCard` is untouched.

- [ ] **Step 2: Run test to verify failure**
Run: `./gradlew :app:testDebugUnitTest --tests "*PlanMigrationTest*"`
Expected: FAIL.

- [ ] **Step 3: Implement Room entities (zero `@ForeignKey` on `plan_*`), DAOs, and `initial_plan.json` seeder**
Write a small Python script to export `/Users/parsosa/study-tracker-app/data.js` cleanly into `app/src/main/assets/initial_plan.json` with SHA-256 `checksum` so the app works immediately out of the box on first launch.

- [ ] **Step 4: Run test and verify pass**
Run: `./gradlew :app:testDebugUnitTest --tests "*PlanMigrationTest*"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add app/src && git commit -m "feat(data): add Room database with atomic plan updates and initial plan asset"
```

---

### Task 5: Cloudflare Worker Sync (`worker.js` + Ktor Client + `SyncWorker`)

**Files:**
- Modify: `/Users/parsosa/study-tracker-app/worker.js` (add `GET /api/plan`, `POST /api/plan/push` with `SYNC_TOKEN`, and `/api/state/mobile` or unknown-key preservation)
- Create: `app/src/main/kotlin/com/pulse/data/network/PulseApiClient.kt`
- Create: `app/src/main/kotlin/com/pulse/data/sync/PulseRepository.kt`
- Create: `app/src/main/kotlin/com/pulse/data/sync/SyncWorker.kt`
- Test: `app/src/test/kotlin/com/pulse/data/network/PulseApiClientTest.kt`
- Test: `app/src/test/kotlin/com/pulse/data/sync/PulseRepositoryTest.kt`

**Interfaces:**
- Consumes: `PlanDao`, `UserDao`, `StateMergeEngine`, `PulsePreferences`.
- Produces: `PulseRepository` (offline-first writes -> Room -> `PulseWidget().updateAll(context)` -> `WorkManager` `ExistingWorkPolicy.KEEP` with 3s debounce).

- [ ] **Step 1: Write failing `MockEngine` tests for login, `/api/plan` checksum skip, and `409 Conflict` merge + unknown-key preservation**
Verify that `PUT /api/state` preserves arbitrary top-level JSON keys from web state and resolves `409` via `StateMergeEngine.merge()`.

- [ ] **Step 2: Run tests to verify failure**
Run: `./gradlew :app:testDebugUnitTest --tests "*PulseApiClientTest*" --tests "*PulseRepositoryTest*"`
Expected: FAIL.

- [ ] **Step 3: Update `worker.js` and implement `PulseApiClient`, `PulseRepository`, and `SyncWorker`**
Add `GET /api/plan` and `POST /api/plan/push` to `worker.js`; implement Ktor cookie auth, unknown-key-preserving JSON merge in `PulseApiClient`, and serialized `SyncWorker` (`ExistingWorkPolicy.KEEP`, 3s initial delay).

- [ ] **Step 4: Run tests and verify pass**
Run: `./gradlew :app:testDebugUnitTest --tests "*PulseApiClientTest*" --tests "*PulseRepositoryTest*"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add app/src && git commit -m "feat(sync): implement Ktor Cloudflare client and serialized SyncWorker"
```

---

### Task 6: Pastel M3 Expressive Design System (`Orion-Store` Primitives + Estedad + Micro-Transitions)

**Files:**
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/Theme.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/Typography.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/MotionPrimitives.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/MorphBlob.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/SwipeRow.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/ExpressiveDock.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/RollingCounter.kt`
- Create: `app/src/main/kotlin/com/pulse/ui/designsystem/OrionMessage.kt`

**Interfaces:**
- Produces: `PulseTheme`, `InstantMotion`, `Modifier.springClick`, `Modifier.reveal`, `MorphBlob`, `SwipeRow`, `ExpressiveDock`, `RollingCounter`, `OrionMessage`, `PulseHaptics`.

- [ ] **Step 1: Implement Pastel M3 `PulseTheme` + `Estedad` Typography + `LocalLayoutDirection = Rtl`**
Define pastel light/dark color schemes + `ColorScheme.dusk()` + OLED pure-black + `InstantMotion` (`snap()` on all 6 `MotionScheme` specs) + `Estedad` font family with `*Emphasized` slots.

- [ ] **Step 2: Implement draw-layer motion primitives (`springClick`, `reveal`, `MorphBlob`, `SwipeRow`, `RollingCounter`, `PulseHaptics`)**
Ensure zero layout-phase animation thrashing on scrolling lists: `SwipeRow` uses `graphicsLayer { translationX = ... }` with `88.dp` trip, `.35f` rubber-band, and threshold haptic tick; `RollingCounter` uses vertical `AnimatedContent` with `fastSpatialSpec()`.

- [ ] **Step 3: Implement `ExpressiveDock` (`HorizontalFloatingToolbar` + `toggleableShapes` + `hideOnScroll`) & `OrionMessage`**
Include `@Preview` functions for light/dark/RTL inspection via `compose-preview`.

- [ ] **Step 4: Compile & run `footgun-scan`**
Run: `./gradlew :app:compileDebugKotlin && python3 ~/.gemini/config/skills/footgun-scan/scripts/scan.py`
Expected: `BUILD SUCCESSFUL`, zero unresolved hits.

- [ ] **Step 5: Commit**
```bash
git add app/src/main/kotlin/com/pulse/ui/designsystem && git commit -m "feat(ui): add Pastel M3 Expressive design system with Estedad and motion primitives"
```

---

### Task 7: MVI Core, Koin DI & Flat `Navigation 3` Shell

**Files:**
- Create: `app/src/main/kotlin/com/pulse/core/mvi/BaseViewModel.kt`
- Create: `app/src/main/kotlin/com/pulse/di/AppModule.kt`
- Create: `app/src/main/kotlin/com/pulse/PulseApplication.kt`
- Create: `app/src/main/kotlin/com/pulse/MainActivity.kt`
- Create: `app/src/main/kotlin/com/pulse/navigation/PulseNavHost.kt`

**Interfaces:**
- Produces: `BaseViewModel<S, I, E>` with `launchGuarded`, `Channel<E>` for one-shot effects, `MainActivity` with `enableEdgeToEdge()`, `SharedTransitionLayout`, `ExpressiveDock` (4 tabs: Today, Plan, Errors, Stats + TopBar Settings trigger).

- [ ] **Step 1: Implement `BaseViewModel` with `launchGuarded` & typed `AppError` emission**
Separate durable `StateFlow<S>` from transient `Flow<E>` (`Channel(BUFFERED)`).

- [ ] **Step 2: Wire Koin `AppModule` & flat `Navigation 3` backstack**
Keep root tabs flat + modal/detail destinations (`FocusTimer`, `Settings`) with `SharedTransitionLayout`.

- [ ] **Step 3: Verify compilation**
Run: `./gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**
```bash
git add app/src && git commit -m "feat(app): wire MVI BaseViewModel, Koin DI, and flat Navigation 3 shell"
```

---

### Task 8: `Today` Feature + `FocusTimerService` (`specialUse`) + `QuickSettingsTile`

**Files:**
- Create: `app/src/main/kotlin/com/pulse/feature/today/TodayContract.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/today/TodayViewModel.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/today/TodayScreen.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/today/FocusTimerScreen.kt`
- Create: `app/src/main/kotlin/com/pulse/system/FocusTimerService.kt`
- Create: `app/src/main/kotlin/com/pulse/system/PulseQuickTileService.kt`
- Test: `app/src/test/kotlin/com/pulse/feature/today/TodayViewModelTest.kt`

**Interfaces:**
- Consumes: `PulseRepository`, `DailyPlanEngine`, `FocusTimerService`.
- Produces: HeroCard with **Floor-Only Shield** toggle (`animateContentSize` + `animateItem()`), `LinearWavyProgressIndicator`, `SwipeRow` (complete / defer to next day), `FocusTimerScreen` (`SharedTransitionLayout` + `CircularWavyProgressIndicator`), lockscreen `Chronometer` notification (`Pause / +5m / Done`), and `QuickSettingsTileService`.

- [ ] **Step 1: Write failing `TodayViewModelTest` using `Turbine`**
Verify Floor-Only Shield toggle filters tasks, 100% Floor completion emits `CelebrationHaptic` effect, and swipe-complete updates Room & enqueues sync.

- [ ] **Step 2: Run test to verify failure**
Run: `./gradlew :app:testDebugUnitTest --tests "*TodayViewModelTest*"`
Expected: FAIL.

- [ ] **Step 3: Implement `TodayScreen`, `FocusTimerScreen`, `FocusTimerService` (`specialUse`), and `PulseQuickTileService`**
Ensure `FocusTimerService` requests `POST_NOTIFICATIONS` just-in-time on first timer start and degrades cleanly if denied.

- [ ] **Step 4: Run tests & `footgun-scan`**
Run: `./gradlew :app:testDebugUnitTest --tests "*TodayViewModelTest*" && python3 ~/.gemini/config/skills/footgun-scan/scripts/scan.py`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add app/src && git commit -m "feat(today): add Floor-Only Shield, SwipeRow, FocusTimerService, and Quick Tile"
```

---

### Task 9: `Plan` Timeline & `Errors` (SM-2 + Camera/Photo Picker + Snap & Tag Shortcut)

**Files:**
- Create: `app/src/main/kotlin/com/pulse/feature/plan/PlanViewModel.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/plan/PlanScreen.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/plan/BurnupChart.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/errors/ErrorsViewModel.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/errors/ErrorsScreen.kt`
- Create: `app/src/main/kotlin/com/pulse/system/ErrorAttachmentStore.kt`
- Create: `app/src/main/res/xml/shortcuts.xml`
- Test: `app/src/test/kotlin/com/pulse/feature/errors/ErrorsViewModelTest.kt`

**Interfaces:**
- Produces: Jalali `D01..D70` timeline + interactive touch `BurnupChart`, `localDate`-keyed day override sheet, SM-2 card deck with swipe ratings, Photo Picker / `TakePicture` attachment store (`filesDir/error_attachments/<uuid>.jpg`), and static `shortcuts.xml` **Snap & Tag** shortcut.

- [ ] **Step 1: Write failing `ErrorsViewModelTest`**
Verify SM-2 review updates `dueDate`, photo capture saves relative filename, and soft-delete sets `deletedAt`.

- [ ] **Step 2: Run test to verify failure**
Run: `./gradlew :app:testDebugUnitTest --tests "*ErrorsViewModelTest*"`
Expected: FAIL.

- [ ] **Step 3: Implement `PlanScreen`, `BurnupChart`, `ErrorsScreen`, `ErrorAttachmentStore`, and `shortcuts.xml`**
Wire `MainActivity` intent handling for the **Snap & Tag** shortcut to open the Error capture sheet pre-tagged with today's active subject.

- [ ] **Step 4: Run tests & `footgun-scan`**
Run: `./gradlew :app:testDebugUnitTest --tests "*ErrorsViewModelTest*"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add app/src && git commit -m "feat(plan,errors): add Jalali Plan timeline, Burnup chart, SM-2 deck, and Snap & Tag"
```

---

### Task 10: `Analytics` (`UsageStatsManager.queryEvents` + Medofast + Subjects) & `Settings`

**Files:**
- Create: `app/src/main/kotlin/com/pulse/system/DistractionTracker.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/analytics/AnalyticsViewModel.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/analytics/AnalyticsScreen.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/settings/SettingsViewModel.kt`
- Create: `app/src/main/kotlin/com/pulse/feature/settings/SettingsScreen.kt`
- Test: `app/src/test/kotlin/com/pulse/feature/analytics/AnalyticsViewModelTest.kt`

**Interfaces:**
- Consumes: `UsageEventReducer`, `PulseRepository`, `PulsePreferences`.
- Produces: 3-section `AnalyticsScreen` (Study vs. Distraction via on-demand `queryEvents()`, Medofast live cache + manual mock entry, pastel Subject cards) and `SettingsScreen` (Cloudflare login, manual sync, `plan.json` SAF import/backup export, theme/OLED/InstantMotion toggles, Usage Access permission card).

- [ ] **Step 1: Write failing `AnalyticsViewModelTest`**
Verify permission-missing state shows explanatory card, and granted state aggregates `UsageEventReducer` + Medofast mocks + subject progress.

- [ ] **Step 2: Run test to verify failure**
Run: `./gradlew :app:testDebugUnitTest --tests "*AnalyticsViewModelTest*"`
Expected: FAIL.

- [ ] **Step 3: Implement `DistractionTracker`, `AnalyticsScreen`, and `SettingsScreen`**
Use `AppOpsManager` check for `PACKAGE_USAGE_STATS` and direct `Settings.ACTION_USAGE_ACCESS_SETTINGS` intent when tapped.

- [ ] **Step 4: Run tests & `footgun-scan`**
Run: `./gradlew :app:testDebugUnitTest --tests "*AnalyticsViewModelTest*"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add app/src && git commit -m "feat(analytics,settings): add UsageStats distraction tracker, Medofast view, and Settings"
```

---

### Task 11: `Glance` Home Widgets, `WorkManager` Reminders & Final Verification

**Files:**
- Create: `app/src/main/kotlin/com/pulse/widget/PulseSmallWidget.kt`
- Create: `app/src/main/kotlin/com/pulse/widget/PulseMediumWidget.kt`
- Create: `app/src/main/kotlin/com/pulse/widget/PulseWidgetReceiver.kt`
- Create: `app/src/main/kotlin/com/pulse/system/ReminderWorker.kt`
- Create: `app/src/main/res/xml/pulse_small_widget_info.xml`
- Create: `app/src/main/res/xml/pulse_medium_widget_info.xml`

**Interfaces:**
- Consumes: `PulseRepository`, `DailyPlanEngine`.
- Produces: Small Glance widget (daily progress ring + Play next task + Pre-Internship countdown), Medium Glance widget (top 3 `Floor/Target` tasks with `ActionCallback` check-off -> Room -> `updateAll(context)` -> `SyncWorker`), and periodic `ReminderWorker` for SM-2 due reviews & exam eves.

- [ ] **Step 1: Implement `PulseSmallWidget`, `PulseMediumWidget`, and `ReminderWorker`**
Ensure widget `ActionCallback` executes quickly and calls `PulseWidget().updateAll(context)`.

- [ ] **Step 2: Run full JVM + Android unit test suite & `footgun-scan` across whole repo**
Run: `cd /Users/parsosa/Documents/PulseAndroid && ./gradlew :core:domain:test :app:testDebugUnitTest && python3 ~/.gemini/config/skills/footgun-scan/scripts/scan.py --all app/src core/domain/src`
Expected: All tests PASS, zero unreviewed `likely` footguns.

- [ ] **Step 3: Build debug APK & verify on connected device/emulator (if attached via `adb`)**
Run: `./gradlew :app:assembleDebug`
Expected: `BUILD SUCCESSFUL` with APK output in `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 4: Final commit**
```bash
git add app/src && git commit -m "feat(widget,reminders): add Glance widgets and WorkManager reminders"
```
