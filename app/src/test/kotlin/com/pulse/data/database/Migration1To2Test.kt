package com.pulse.data.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class Migration1To2Test {

    @Test
    fun `migration 1 to 2 converts v1 plan tasks and progress into universal schema`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration_test_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // Create and populate v1 SQLite database manually
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS plan_meta (id INTEGER NOT NULL PRIMARY KEY, version INTEGER NOT NULL, checksum TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS plan_phases (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, startDay INTEGER NOT NULL, endDay INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS plan_days (dayNumber INTEGER NOT NULL PRIMARY KEY, localDate TEXT NOT NULL, capMinutes INTEGER NOT NULL, phaseId TEXT NOT NULL, isExamDay INTEGER NOT NULL, examTitle TEXT)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS plan_tasks (id INTEGER NOT NULL PRIMARY KEY, dayNumber INTEGER NOT NULL, subject TEXT NOT NULL, title TEXT NOT NULL, minutes INTEGER NOT NULL, tier TEXT NOT NULL, difficulty INTEGER NOT NULL, depsJson TEXT NOT NULL, tagsJson TEXT NOT NULL, sourceNote TEXT)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS plan_exams (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, localDate TEXT NOT NULL, dayNumber INTEGER NOT NULL, subject TEXT)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS task_progress (taskId INTEGER NOT NULL PRIMARY KEY, completed INTEGER NOT NULL, completedAt INTEGER, actualMinutes INTEGER, updatedAt INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS day_overrides (localDate TEXT NOT NULL PRIMARY KEY, capMinutes INTEGER, movedTasksJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS study_sessions (id TEXT NOT NULL PRIMARY KEY, taskId INTEGER, subject TEXT NOT NULL, localDate TEXT NOT NULL, durationMinutes INTEGER NOT NULL, startedAt INTEGER NOT NULL, endedAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS error_cards (id TEXT NOT NULL PRIMARY KEY, subject TEXT NOT NULL, question TEXT NOT NULL, note TEXT NOT NULL, attachmentName TEXT, easeFactor REAL NOT NULL, intervalDays INTEGER NOT NULL, reps INTEGER NOT NULL, dueDate TEXT NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS mock_results (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, localDate TEXT NOT NULL, scorePercent REAL NOT NULL, rank INTEGER, source TEXT NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS sync_outbox (key TEXT NOT NULL PRIMARY KEY, enqueuedAt INTEGER NOT NULL)")

                            db.execSQL("INSERT INTO plan_meta VALUES (1, 2, 'abc123', 1000)")
                            db.execSQL("INSERT INTO plan_phases VALUES ('p1', 'Phase 1', 1, 14)")
                            db.execSQL("INSERT INTO plan_days VALUES (1, '2026-12-14', 120, 'p1', 0, NULL)")
                            db.execSQL("INSERT INTO plan_tasks VALUES (76, 1, 'Neurology', 'Stroke Video', 20, 'FLOOR', 2, '[]', '[\"HY\"]', NULL)")
                            db.execSQL("INSERT INTO plan_exams VALUES ('ex1', 'Psych Exam', '2026-12-27', 14, 'Psychiatry')")
                            db.execSQL("INSERT INTO task_progress VALUES (76, 1, 5000, 22, 5000)")
                            db.execSQL("INSERT INTO study_sessions VALUES ('s1', 76, 'Neurology', '2026-12-14', 22, 4000, 5000, 5000, NULL)")
                            db.execSQL("INSERT INTO error_cards VALUES ('e1', 'Neurology', 'Q1', 'Note', NULL, 2.5, 1, 1, '2026-12-15', 5000, NULL)")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )
        helper.writableDatabase.close()

        // Open with Room v3 + MIGRATION_1_2 + MIGRATION_2_3
        val v2Db = Room.databaseBuilder(context, PulseDatabase::class.java, dbName)
            .addMigrations(PulseMigrations.MIGRATION_1_2, PulseMigrations.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val items = v2Db.universalDao().observeStudyItems().first()
            val completions = v2Db.universalDao().observeCompletions().first()
            val subjects = v2Db.universalDao().observeSubjects().first()
            val goals = v2Db.universalDao().observeGoalEvents().first()
            val errors = v2Db.userDao().observeActiveErrorCards().first()
            val sessions = v2Db.userDao().observeActiveStudySessions().first()

            assertEquals(1, items.size)
            assertEquals("plan_76", items.first().id)
            assertEquals("2026-12-14", items.first().scheduledDate)
            assertTrue(completions.any { it.itemId == "plan_76" && it.done })
            assertTrue(subjects.any { it.name == "Neurology" })
            assertTrue(goals.any { it.title == "Psych Exam" })
            assertEquals(1, errors.size)
            assertEquals(1, sessions.size)
        } finally {
            v2Db.close()
            context.deleteDatabase(dbName)
        }
    }
}
