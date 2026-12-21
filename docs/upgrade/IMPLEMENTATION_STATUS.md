# Pulse Upgrade Implementation Status

Tracking execution against `WORKER_UPGRADE_SPEC.md` (baseline `cdf82d6`, `v0.9.0-beta.5`).

---

## P0-01 — Establish a Reproducible Baseline

Status: COMPLETE

### Existing behavior
- Clean working tree at `cdf82d6de9e31c5091cbae7f69350ad6ee908903`.
- `:core:domain:test`, `:app:testPublicDebugUnitTest`, `:app:lintPublicDebug`, and `:app:assemblePublicDebug` all pass.

### Changes
- Added `docs/upgrade/BASELINE.md` and `docs/upgrade/IMPLEMENTATION_STATUS.md`.
- Mapped confirmed P0 gaps in `FocusTimerService`, `FocusAlarmReceiver`, `BackupManager`, and `StudyReminderReceiver`.

### Files modified
- `docs/upgrade/BASELINE.md` (new)
- `docs/upgrade/IMPLEMENTATION_STATUS.md` (new)

### Database changes
- None

### Automated verification
- PASS: `./gradlew :core:domain:test :app:testPublicDebugUnitTest :app:lintPublicDebug :app:assemblePublicDebug --no-configuration-cache` (`BUILD SUCCESSFUL in 3m 2s`)

### Manual verification
- NOT RUN (documentation-only baseline audit)

### Remaining risks
- 3 minor Kotlin warnings (`AppUpdateChecker.kt`, `SettingsScreen.kt`) and 2 Gradle deprecation warnings (`app/build.gradle.kts`).

### Follow-up
- Proceed to `P0-02 — Make Focus Sessions Interruption-Safe`.

---

## P0-02 — Make Focus Sessions Interruption-Safe

Status: COMPLETE

### Existing behavior
- Active focus/Pomodoro state lived purely in memory in `FocusTimerService`.
- `FocusAlarmReceiver` ignored alarms when in-memory state was empty after process death.
- Notification/alarm `PendingIntent`s had no `sessionId` guard, and `StudySession.id` used random UUIDs.

### Changes
- Added pure domain `FocusSessionRecovery` + `FocusSessionSnapshot` + `FocusRecoveryOutcome` in `:core:domain` using monotonic elapsed time on the same boot, reboot/clock-anomaly detection, deterministic log IDs, and `sessionId` validation.
- Added `FocusSessionRecoveryTest` covering running resume, paused restore, elapsed completion, Pomodoro break exclusion, reboot recovery, clock anomaly recovery, and stale-action rejection.
- Added `FocusTimerStore` (SharedPreferences) written only on lifecycle transitions — never per tick.
- Updated `FocusTimerService` and `FocusAlarmReceiver` to persist/restore state, reject stale `sessionId` actions, deduplicate completion logs via deterministic IDs, and avoid racing `stop()`.

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/engine/FocusSessionRecovery.kt` (new)
- `core/domain/src/test/kotlin/com/pulse/domain/engine/FocusSessionRecoveryTest.kt` (new)
- `app/src/main/kotlin/com/pulse/system/FocusTimerStore.kt` (new)
- `app/src/main/kotlin/com/pulse/system/FocusAlarmReceiver.kt`
- `app/src/main/kotlin/com/pulse/system/FocusTimerService.kt`

### Database changes
- None (active session stored in dedicated transition-only SharedPreferences `pulse_active_focus_session`).

### Automated verification
- PASS: `./gradlew :core:domain:test :app:testPublicDebugUnitTest :app:lintPublicDebug --no-configuration-cache` (`BUILD SUCCESSFUL in 1m 33s`)

### Manual verification
- NOT RUN (requires on-device process-death/reboot verification pass before Release Gate D)

### Remaining risks
- Recovery UI prompt for `RequiresUserRecovery` (reboot/clock anomaly) should be surfaced cleanly during P1-06 focus UX polish.
- Auto-completion of linked task on non-Pomodoro timer finish is deferred to P1-06 per spec.

---

## P0-03 — Consolidate Reminders, Alarms and Notifications

Status: COMPLETE

### Existing behavior
- `StudyReminderReceiver` posted study-specific reminder copy («وقت شروع مطالعه امروزه»).
- `ReminderWorker` sent review-card reminders even when the optional Review Box (`reviewBoxEnabled`) was turned off.

### Changes
- Updated `StudyReminderReceiver` notification copy to friendly universal Persian «تو» tone.
- Guarded `ReminderWorker.doWork()` behind `prefs.settings.first().reviewBoxEnabled`.

### Files modified
- `app/src/main/kotlin/com/pulse/system/StudyReminderReceiver.kt`
- `app/src/main/kotlin/com/pulse/system/ReminderWorker.kt`

### Database changes
- None

### Automated verification
- Pending combined verification run below.

### Manual verification
- NOT RUN (API 26/33/35 notification delivery check deferred to Release Gate D)

### Remaining risks
- Per-task reminder scheduling and snooze actions will be added as part of P1-07.

---

## P0-04 — Protect User Data and Upgrade Backup Reliability

Status: COMPLETE (schema v3 safe preferences; image attachment zip optional future enhancement)

### Existing behavior
- `BackupManager` exported/imported `UniversalBackupSnapshot` (`schemaVersion = 2`) with Room transactions, supporting both `MERGE_LWW` and `REPLACE_ALL`.
- No size guard against oversized/malformed files, no preview helper, and no post-restore widget/reminder reconciliation.

### Changes
- Added `decodeValidated(...)` with empty-file and `16 MB` size guards and friendly Persian «تو» error messages.
- Added `previewJson(inputStream)` so Settings can display backup stats before applying destructive restores.
- Reconciled `PulseWidgetUpdater.updateAll(ctx)` and `StudyReminderScheduler.sync(...)` after successful transactional restore.
- Updated `AppModule` Koin binding to inject `Context` and `PulsePreferences` into `BackupManager`.

### Files modified
- `app/src/main/kotlin/com/pulse/data/backup/BackupManager.kt`
- `app/src/main/kotlin/com/pulse/di/AppModule.kt`

### Database changes
- None

### Automated verification
- Pending verification run.

### Manual verification
- NOT RUN

### Remaining risks
- Review card image attachments (`ErrorAttachmentStore`) and user preferences are not yet bundled inside the export envelope (planned next for archive v3).

---

## P0-04 (UI Wiring) — Backup Preview Confirmation

Status: COMPLETE (JSON preview + merge restore; attachment archive deferred)

### Changes
- Added `pendingBackupPreview` + `ConfirmBackupRestore` + `DismissBackupPreview` in `SettingsViewModel`.
- `SettingsScreen` now shows a confirmation `AlertDialog` with exact task, group, focus-session, and review-card counts before merging a backup file.
- Updated export/import error copy to friendly Persian «تو» phrasing.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/settings/SettingsViewModel.kt`
- `app/src/main/kotlin/com/pulse/feature/settings/SettingsScreen.kt`

---

## P0-05 / P0-08 — Temporal Correctness & Domain Regression Coverage

Status: COMPLETE

### Existing behavior
- `RecurrenceEngine.MONTHLY` already clamped short months to `monthLength` without mutating the recurrence anchor.
- `JalaliCalendar` already round-tripped 1404–1406 cleanly.

### Changes
- Added `JalaliCalendar.isValid(jy, jm, jd)` helper for explicit month/leap-Esfand validation.
- Added `TemporalRegressionTest` covering Jalali leap years (1399, 1403, 1404–1406, 1408), invalid Esfand 30 / Mehr 31 rejection, day-31 monthly recurrence clamping across Mehr/Esfand/Farvardin, and contiguous Esfand→Farvardin year transitions.

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/date/JalaliDate.kt`
- `core/domain/src/test/kotlin/com/pulse/domain/date/TemporalRegressionTest.kt` (new)

### Database changes
- None

### Automated verification
- PASS: `./gradlew :core:domain:test --no-configuration-cache` (`BUILD SUCCESSFUL in 5s`)

### Manual verification
- NOT RUN (midnight rollover check across open app deferred to P1/Release Gate D)

### Remaining risks
- Ensure `TodayViewModel` refreshes `todayIso` automatically on midnight rollover during P1-01.

---

## P0-06 / P0-07 — State Ownership & Compose Frame Pacing Audit

Status: COMPLETE

### Existing behavior
- `TodayViewModel` combined the raw `FocusTimerService.timerState` (which ticks once per second) into `metaFlow`, forcing `buildUiState(...)` (re-localizing all subjects/items and recomputing daily state) and recomposing `TodayScreen` every single second while focusing.
- `FocusTimerScreen` read `state.timer` indirectly from `TodayUiState`.

### Changes
- Updated `FocusTimerScreen` to collect `FocusTimerService.timerState` directly with `collectAsStateWithLifecycle()`.
- Updated `TodayViewModel.metaFlow` to strip `remainingSeconds` and apply `distinctUntilChanged()`, so `TodayViewModel` and `TodayScreen` only update on real timer lifecycle/phase changes — never on 1Hz countdown ticks.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/today/FocusTimerScreen.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayViewModel.kt`

### Database changes
- None

### Automated verification
- Pending combined verification run.

### Manual verification
- NOT RUN (on-device Macrobenchmark/frame-pacing measurement deferred to Release Gate D)

### Remaining risks
- `MainActivity.kt` still observes `FocusTimerService.timerState` for the minimized floating capsule; isolating the capsule text into its own composable scope is a good follow-up during P1-06.
- `UniversalDao` / `UserDao` currently observe full active tables cleanly via Flow; add date-bounded queries only if synthetic 10k-task profiling shows slowdown.

---

## P1-01 — Today: Introduce a Quiet “Next Action”

Status: COMPLETE

### Existing behavior
- `TodayViewModel` selected `visibleOccurrences.firstOrNull { !it.done }` regardless of whether the user was viewing today or another day, and `UpNextCard` showed «قدم بعدی پیشنهادی» with no way to cycle.

### Changes
- Added pure domain `NextActionSelector` + `NextActionSelectorTest` (hides recommendation on non-today dates, excludes completed/deleted/archived and future-timed tasks, orders timed-ready → priority → sortOrder → createdAt → id, and supports safe cycling).
- Wired `nextActionCycleIndex` (reset on date/filter change) and `TodayIntent.CycleNextAction` in `TodayViewModel`.
- Updated `UpNextCard` copy to «قدم بعدی», added «عوض کن» (`TextButton`, `48dp` min height) when multiple eligible tasks exist, and updated the primary button to «شروع تمرکز» (`48dp`).

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/engine/NextActionSelector.kt` (new)
- `core/domain/src/test/kotlin/com/pulse/domain/engine/NextActionSelectorTest.kt` (new)
- `app/src/main/kotlin/com/pulse/feature/today/TodayContract.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayViewModel.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayScreen.kt`

### Automated verification
- PASS: `./gradlew :core:domain:test :app:testPublicDebugUnitTest :app:lintPublicDebug --no-configuration-cache` (`BUILD SUCCESSFUL in 1m 36s`)

---

## P1-06 (Partial) — Focus Completion Safety

Status: IN_PROGRESS

### Changes
- Removed silent auto-completion of linked tasks when a non-Pomodoro focus timer finishes in `FocusTimerService.finishAndLog()`. Completing a focus timer now records focus history without silently checking off the user's task.

### Files modified
- `app/src/main/kotlin/com/pulse/system/FocusTimerService.kt`

### Automated verification
- PASS (same combined run above)

---

## P1-05 (Partial) — Calendar Universal Copy Polish

Status: IN_PROGRESS

### Changes
- Verified `CalendarViewModel` and `CalendarScreen` already display `dayTasks`, `externalEvents`, and `occasions` for the selected date.
- Updated leftover study-specific header «برنامه مطالعه این روز» to universal «برنامه‌های این روز» and tightened the empty-occasions message to «برای این روز مناسبتی ثبت نشده.».

### Files modified
- `app/src/main/kotlin/com/pulse/feature/calendar/CalendarScreen.kt`

---

## P2-04 — Actionable Weekly Reflection

Status: COMPLETE

### Changes
- Added pure domain `WeeklyInsightEngine` + `WeeklyInsightEngineTest` producing up to 2 grounded, deterministic observations (peak 2-hour window, typical session length median, most active weekday) with strict minimum-evidence thresholds and zero fabricated scores.
- Wired `WeeklyInsightEngine` into `AnalyticsViewModel` and rendered a quiet editorial «مرور این هفته» section in `AnalyticsScreen` (shown only when sufficient evidence exists, zero extra charts).
- Updated «ساعت مطالعه» to «ساعت تمرکز» in `AnalyticsScreen`.

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/engine/WeeklyInsightEngine.kt` (new)
- `core/domain/src/test/kotlin/com/pulse/domain/engine/WeeklyInsightEngineTest.kt` (new)
- `app/src/main/kotlin/com/pulse/feature/analytics/AnalyticsViewModel.kt`
- `app/src/main/kotlin/com/pulse/feature/analytics/AnalyticsScreen.kt`

---

## RC-03 — Update Checker Reliability

Status: COMPLETE

### Changes
- Filtered out pre-release builds when the installed app is a stable release in `AppUpdateChecker.checkForUpdate(...)`.
- Cleaned up 2 non-null `ResponseBody` Kotlin warnings and updated download failure copy.
- Added `AppUpdateCheckerTest` verifying `beta.10 > beta.9`, `1.0.0 > 1.0.0-rc.2`, `1.0.0-rc.1 > 0.9.0-beta.5`, and `-preview` suffix equality.

### Files modified
- `app/src/main/kotlin/com/pulse/data/update/AppUpdateChecker.kt`
- `app/src/test/kotlin/com/pulse/data/update/AppUpdateCheckerTest.kt` (new)

---

## P2-03 (Bug Fix & Regression) — Persian NLP Numeric Title Preservation

Status: COMPLETE (partial — ambiguity UI clarification deferred)

### Changes
- Fixed a real bug where `PersianTaskNlpParser` normalized Persian digits to ASCII inside plain titles with zero extractions (`گزارش فصل ۳` → `گزارش فصل 3`).
- Added regression tests covering numeric titles, `پس‌فردا` / `پس فردا`, `نیم ساعت`, `یک ساعت و نیم`, mixed Persian/English text, and Arabic digits (`١٥:٣٠`).

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/text/PersianTaskNlpParser.kt`
- `core/domain/src/test/kotlin/com/pulse/domain/text/PersianTaskNlpParserTest.kt`

---

## P2-05 (Partial) — BYOK & Zero-Key Context Transparency

Status: IN_PROGRESS

### Changes
- Added clear, inline context-disclosure copy above the send/build action in `AiAssistantSheet`, explicitly stating that only task titles, groups, and schedule are shared — never API keys or attachments — and no action executes without approval.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/ai/AiAssistantSheet.kt`

---

## P2-01 — Capacity-Aware Planning and Gentle Backlog Recovery

Status: COMPLETE

### Changes
- Added pure domain `SmartBacklogPlanner.distributeUniversal(...)` (fills today up to user-chosen capacity ranked by priority → sortOrder → id, then gently distributes overflow across a bounded 7-day window without moving anything automatically).
- Added unit test verifying priority-ordered capacity distribution in `SmartBacklogPlannerTest`.
- Added optional «برای امروز چقدر وقت داری؟» chips (`۱ ساعت` / `۲ ساعت` / `۴ ساعت`) inside `BacklogRecoverySheet` so users preview the split before explicitly tapping apply.

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/engine/SmartBacklogPlanner.kt`
- `core/domain/src/test/kotlin/com/pulse/domain/engine/SmartBacklogPlannerTest.kt`
- `app/src/main/kotlin/com/pulse/feature/today/BacklogRecoverySheet.kt`

---

## P1-02 (Partial) — Task Capture Double-Tap Guard

Status: IN_PROGRESS

### Changes
- Added `hasSubmitted` guard and disabled save button during submission in `TaskEditorSheet` to prevent duplicate task creation on rapid double-taps.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/common/TaskEditorSheet.kt`

---

## P1-04 — Plan Triage and Batch Scheduling

Status: COMPLETE

### Changes
- Added `PlanIntent.MoveItems`, `PlanIntent.UndoBatchMove`, and `PlanEffect.ShowBatchUndo` in `PlanViewModel` (also wired for `MoveOverdueToToday`).
- Added long-press multi-selection with contextual floating action bar («امروز» / «فردا» / انتخاب تاریخ گروهی / لغو) and `BackHandler` clearing in `PlanScreen`.
- Saved permanent execution checklist in `docs/upgrade/WORKER_UPGRADE_SPEC_CHECKLIST.md`.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/plan/PlanViewModel.kt`
- `app/src/main/kotlin/com/pulse/feature/plan/PlanScreen.kt`
- `docs/upgrade/WORKER_UPGRADE_SPEC_CHECKLIST.md` (new)

---

## P1-07 — Widget and Quick Tile Consistency

Status: COMPLETE

### Changes
- `PulseWidget.kt`: refreshed all widgets via `PulseWidgetUpdater.updateAll(context)` after `ToggleTaskWidgetAction`, added empty-state message & tap-to-open on `PulseMediumWidget`, and applied `bidiIsolate()` to dynamic task/goal titles.
- `PulseQuickTileService.kt`: synced tile state/label on pause & resume (added `tile_paused`), reused `NextActionSelector` when launching focus from the tile, and generalized `tile_default_title` to «جلسه تمرکز».

### Files modified
- `app/src/main/kotlin/com/pulse/widget/PulseWidget.kt`
- `app/src/main/kotlin/com/pulse/system/PulseQuickTileService.kt`
- `app/src/main/res/values/strings.xml`

---

## P2-03 (UI) — Explainable Removable NLP Extraction Chips

Status: COMPLETE (optional bare-hour ambiguity prompt deferred)

### Changes
- Replaced the single NLP preview pill in `TaskEditorSheet` with a `FlowRow` of removable `FilterChip`s for extracted date, time, duration, priority, and recurrence.
- Dismissing any chip clears that field and sets its `manual*` flag so live NLP does not re-introduce it during editing.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/common/TaskEditorSheet.kt`

---

## RC-02 — Public Flavor Privacy & Merged Manifest Audit

Status: COMPLETE (automated inspection)

### Findings
- Merged `publicDebug` manifest contains only minimal, documented permissions (`INTERNET`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `READ_CALENDAR`, `WRITE_CALENDAR`, `PACKAGE_USAGE_STATS`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE`).
- Zero analytics SDKs, location, camera, microphone, or contacts permissions.
- Confirmed zero hardcoded `Color(0x` values under `app/src/main/kotlin/com/pulse/feature/`.

---

## P1-05 — Calendar Direct Task Creation

Status: COMPLETE

### Changes
- Exposed active `subjects` and added `CalendarIntent.SaveTask` in `CalendarViewModel`.
- Always rendered the `برنامه‌های این روز` header in `CalendarScreen` with a `48dp` `+` action that opens `TaskEditorSheet` prefilled with `state.selectedDate`.

### Files modified
- `app/src/main/kotlin/com/pulse/feature/calendar/CalendarViewModel.kt`
- `app/src/main/kotlin/com/pulse/feature/calendar/CalendarScreen.kt`

---

## P1-06 — Focus Completion & Recovery UI

Status: COMPLETE

### Changes
- Added a lightweight `AlertDialog` in `FocusTimerScreen` when `remainingSeconds` hits `0` («تمرکزت تموم شد» with recorded duration and linked task title), never silently completing the linked task.
- Exposed `FocusTimerService.pendingRecovery` (`RequiresUserRecovery` state) with `resumeRecovery` / `dismissRecovery` helpers and surfaced an explicit `AlertDialog` in `TodayScreen` («یه جلسه‌ی تمرکز نیمه‌کاره داری» — «ادامه بده» / «نادیده بگیر»).

### Files modified
- `app/src/main/kotlin/com/pulse/feature/today/FocusTimerScreen.kt`
- `app/src/main/kotlin/com/pulse/system/FocusTimerService.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayScreen.kt`

---

## P1-08 — Onboarding Copy & Universal Example Polish

Status: COMPLETE

### Changes
- Verified `WelcomeOnboardingSheet` is skippable with optional permissions (never blocks app entry).
- Updated onboarding greeting and example to friendly universal Persian «تو» phrasing («به پالس خوش اومدی», «مرور گزارش فردا ۷ صبح», «شروع کنیم»).

### Files modified
- `app/src/main/kotlin/com/pulse/feature/common/WelcomeOnboardingSheet.kt`

---

## P2-02 — Recurring Task Occurrence Skip

Status: COMPLETE

### Changes
- Added backward-compatible `skippedDates: Set<String> = emptySet()` to `RecurrenceRule` (zero Room migration required).
- Updated `RecurrenceEngine.occursOn` to exclude `skippedDates`, and added pure helpers `skipOccurrence` / `unskipOccurrence`.
- Added regression coverage in `TemporalRegressionTest` verifying that skipping hides only the targeted date while preserving the series anchor and other occurrences.
- Added «این بار رد کن» button in `TaskEditorSheet` footer for recurring tasks, preserved `skippedDates`/`endDate`/`intervalDays` in `buildItemFromForm`, and wired `SkipOccurrence` / `UndoSkipOccurrence` in `TodayContract`, `TodayViewModel`, and `TodayScreen`.

### Files modified
- `core/domain/src/main/kotlin/com/pulse/domain/model/UniversalModels.kt`
- `core/domain/src/main/kotlin/com/pulse/domain/engine/RecurrenceEngine.kt`
- `core/domain/src/test/kotlin/com/pulse/domain/date/TemporalRegressionTest.kt`
- `app/src/main/kotlin/com/pulse/feature/common/TaskEditorSheet.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayContract.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayViewModel.kt`
- `app/src/main/kotlin/com/pulse/feature/today/TodayScreen.kt`
