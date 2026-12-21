# Pulse (`PulseApp`) — Upgrade Baseline Audit (P0-01)

- **Baseline SHA:** `cdf82d6de9e31c5091cbae7f69350ad6ee908903` (`v0.9.0-beta.5`, branch `main`)
- **Working tree:** Clean at baseline capture
- **Primary flavor:** `public` (`com.pulse.study`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 37`)
- **Gradle version:** `9.7.0`

## 1. Build & Verification Health

Command executed:
```bash
./gradlew :core:domain:test :app:testPublicDebugUnitTest :app:lintPublicDebug :app:assemblePublicDebug --no-configuration-cache
```

Result: **BUILD SUCCESSFUL** in `3m 2s` (63 actionable tasks: 42 executed, 21 up-to-date).

### Observed Warnings (Non-blocking)
- `app/build.gradle.kts:97,100`: Deprecated `srcDirs(...)` (use `directories` mutable set).
- `AppUpdateChecker.kt:71,118`: Unnecessary safe call / Elvis operator on non-null `ResponseBody`.
- `SettingsScreen.kt:166`: Deprecated `userMessageFa` (use `AppErrorLocalization` in `:app`).

## 2. Database & Migration Inventory
- `PulseDatabase` (`app/src/main/kotlin/com/pulse/data/database/PulseDatabase.kt`):
  - Room `version = 3`, `exportSchema = true`.
  - 10 entities: `SubjectEntity`, `StudyPlanEntity`, `StudyItemEntity`, `ItemCompletionEntity`, `GoalEventEntity`, `DayOverrideEntity`, `StudySessionEntity`, `ErrorCardEntity`, `MockResultEntity`, `SyncOutboxEntity`.
- `PulseDatabaseHolder`:
  - Maintains `realDb` (`pulse.db`) and `demoDb` (`pulse_demo.db`) with `MIGRATION_1_2` and `MIGRATION_2_3`.

## 3. Focus Timer Ownership Audit (P0-02 Targets)
- `FocusTimerService` (`app/src/main/kotlin/com/pulse/system/FocusTimerService.kt`):
  - `foregroundServiceType="specialUse"` (`study_focus_timer`).
  - **Gap confirmed:** Active timer state (`_timerState`, `startedAtMs`, `targetEndElapsedMs`) is purely in-memory; no durable persistence exists to reconstruct a running/paused session after process death.
  - **Gap confirmed:** `FocusAlarmReceiver` checks in-memory `FocusTimerService.timerState.value.isRunning` and drops alarms after process death; also calls `context.startService(...)`.
  - **Gap confirmed:** Notification PendingIntents lack a `sessionId` guard against stale actions.
  - **Gap confirmed:** `finishAndLog()` generates a random `UUID.randomUUID()` for `StudySession.id`, so completion logging is not idempotent per session/phase.
  - **Note for P1-06:** Non-Pomodoro `finishAndLog()` currently auto-completes the linked task (`toggleItemCompletion(..., completed = true)`).

## 4. Reminders & Notifications Audit (P0-03 Targets)
- `StudyReminderScheduler` schedules a single daily `AlarmManager` broadcast (`REMINDER_REQ_CODE = 2002`) with exact-alarm check (`canScheduleExactAlarms()` on API 31+).
- `StudyReminderReceiver` handles `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIMEZONE_CHANGED`, `TIME_SET`.
  - **Copy observation:** Daily reminder title/body still uses study-specific phrasing («وقت شروع مطالعه امروزه») instead of universal planner phrasing.
- `ReminderWorker` schedules periodic 6-hour WorkManager check for due review/error cards (`ExistingPeriodicWorkPolicy.KEEP`).

## 5. Backup & Data Ownership Audit (P0-04 Targets)
- `BackupManager` exports/imports `UniversalBackupSnapshot` (`schemaVersion = 2`) covering Room tables.
  - **Gap confirmed:** Export does **not** include review card image attachments (`ErrorAttachmentStore`) or `PulsePreferences`.
  - **Gap confirmed:** `importJson` does not trigger widget refresh or reminder reconciliation after restore.
  - **Gap confirmed:** No pre-restore recovery snapshot or staged attachment validation exists yet.
- `AndroidManifest.xml` has `android:allowBackup="true"`.

## 6. Flavor Isolation Notes (RC-02 Targets)
- `public` flavor sets `ENABLE_PRIVATE_SYNC = false`, `ENABLE_MEDOFAST = false`, `SEED_PERSONAL_PLAN = false`, `DEFAULT_WORKER_URL = ""`.
- `app/build.gradle.kts` reads signing credentials from environment variables with local fallback paths; ensure no secrets appear in logs, exports, or docs.
