package com.pulse.data.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.PlanPhase
import kotlinx.serialization.json.Json
import java.security.MessageDigest

object PulseMigrations {
    private val json = Json { ignoreUnknownKeys = true }

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 1. Create universal tables & indices matching UniversalEntities.kt
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `subjects` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `colorTokenIndex` INTEGER NOT NULL,
                    `iconKey` TEXT NOT NULL,
                    `dailyTargetMinutes` INTEGER,
                    `weeklyTargetMinutes` INTEGER,
                    `sortOrder` INTEGER NOT NULL,
                    `isArchived` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `deletedAt` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `study_plans` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `version` INTEGER NOT NULL,
                    `checksum` TEXT NOT NULL,
                    `startDate` TEXT NOT NULL,
                    `endDate` TEXT NOT NULL,
                    `dailyCapMinutes` INTEGER NOT NULL,
                    `phasesJson` TEXT NOT NULL,
                    `isActive` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `deletedAt` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `study_items` (
                    `id` TEXT NOT NULL,
                    `legacyTaskId` INTEGER,
                    `planId` TEXT,
                    `phaseId` TEXT,
                    `subjectId` TEXT,
                    `title` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `estimatedMinutes` INTEGER NOT NULL,
                    `priority` TEXT NOT NULL,
                    `difficulty` INTEGER NOT NULL,
                    `scheduledDate` TEXT,
                    `originalDate` TEXT,
                    `recurrenceJson` TEXT,
                    `depsJson` TEXT NOT NULL,
                    `tagsJson` TEXT NOT NULL,
                    `sourceNote` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `sortOrder` INTEGER NOT NULL,
                    `isArchived` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `deletedAt` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_items_subjectId` ON `study_items` (`subjectId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_items_scheduledDate` ON `study_items` (`scheduledDate`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_items_planId` ON `study_items` (`planId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_items_legacyTaskId` ON `study_items` (`legacyTaskId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `item_completions` (
                    `itemId` TEXT NOT NULL,
                    `occurrenceDate` TEXT NOT NULL,
                    `done` INTEGER NOT NULL,
                    `actualMinutes` INTEGER,
                    `completedAt` INTEGER,
                    `updatedAt` INTEGER NOT NULL,
                    `deletedAt` INTEGER,
                    PRIMARY KEY(`itemId`, `occurrenceDate`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_completions_itemId` ON `item_completions` (`itemId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `goal_events` (
                    `id` TEXT NOT NULL,
                    `planId` TEXT,
                    `subjectId` TEXT,
                    `title` TEXT NOT NULL,
                    `targetDate` TEXT NOT NULL,
                    `kind` TEXT NOT NULL,
                    `isPrimaryCountdown` INTEGER NOT NULL,
                    `notes` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `deletedAt` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_events_targetDate` ON `goal_events` (`targetDate`)")

            // 2. Alter/rebuild preserved tables to match v2 entities
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `itemId` TEXT")
            db.execSQL("ALTER TABLE `error_cards` ADD COLUMN `subjectId` TEXT")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `day_overrides_new` (
                    `localDate` TEXT NOT NULL,
                    `customCapMinutes` INTEGER,
                    `movedTasksJson` TEXT NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `deletedAt` INTEGER,
                    PRIMARY KEY(`localDate`)
                )
                """.trimIndent()
            )
            db.execSQL(
                "INSERT INTO `day_overrides_new` (`localDate`, `customCapMinutes`, `movedTasksJson`, `updatedAt`, `deletedAt`) " +
                    "SELECT `localDate`, `capMinutes`, `movedTasksJson`, `updatedAt`, NULL FROM `day_overrides`"
            )
            db.execSQL("DROP TABLE `day_overrides`")
            db.execSQL("ALTER TABLE `day_overrides_new` RENAME TO `day_overrides`")

            val now = System.currentTimeMillis()
            val planId = "personal_plan_main"

            // 3. Migrate plan_meta + plan_phases + plan_days bounds -> study_plans
            var planVersion = 1
            var planChecksum = ""
            var planUpdatedAt = now
            var hasPlanMeta = false
            db.query("SELECT version, checksum, updatedAt FROM plan_meta LIMIT 1").use { c ->
                if (c.moveToFirst()) {
                    hasPlanMeta = true
                    planVersion = c.getInt(0)
                    planChecksum = c.getString(1)
                    planUpdatedAt = c.getLong(2)
                }
            }

            val dayDates = mutableMapOf<Int, String>()
            val dayPhases = mutableMapOf<Int, String>()
            db.query("SELECT dayNumber, localDate, phaseId FROM plan_days ORDER BY dayNumber ASC").use { c ->
                while (c.moveToNext()) {
                    dayDates[c.getInt(0)] = c.getString(1)
                    dayPhases[c.getInt(0)] = c.getString(2)
                }
            }

            if (hasPlanMeta || dayDates.isNotEmpty()) {
                val phases = mutableListOf<PlanPhase>()
                db.query("SELECT id, title, startDay, endDay FROM plan_phases ORDER BY startDay ASC").use { c ->
                    while (c.moveToNext()) {
                        phases.add(PlanPhase(c.getString(0), c.getString(1), c.getInt(2), c.getInt(3)))
                    }
                }
                val startDate = dayDates.values.minOrNull() ?: ""
                val endDate = dayDates.values.maxOrNull() ?: ""
                val cv = ContentValues().apply {
                    put("id", planId)
                    put("title", "برنامه مطالعه")
                    put("version", planVersion)
                    put("checksum", planChecksum)
                    put("startDate", startDate)
                    put("endDate", endDate)
                    put("dailyCapMinutes", 360)
                    put("phasesJson", json.encodeToString(phases))
                    put("isActive", 1)
                    put("createdAt", planUpdatedAt)
                    put("updatedAt", planUpdatedAt)
                }
                db.insert("study_plans", SQLiteDatabase.CONFLICT_REPLACE, cv)
            }

            // 4. Collect movedTasks overrides & task_progress completion flags
            val movedTaskDates = mutableMapOf<Int, String>()
            db.query("SELECT movedTasksJson FROM day_overrides").use { c ->
                while (c.moveToNext()) {
                    val raw = c.getString(0)
                    val map = runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
                    for ((tid, targetDate) in map) {
                        movedTaskDates[tid] = targetDate
                    }
                }
            }

            val completedTaskIds = mutableSetOf<Int>()
            db.query("SELECT taskId, completed, completedAt, actualMinutes, updatedAt FROM task_progress").use { c ->
                while (c.moveToNext()) {
                    val tid = c.getInt(0)
                    val completed = c.getInt(1) != 0
                    val completedAt = if (c.isNull(2)) null else c.getLong(2)
                    val actualMin = c.getInt(3)
                    val updatedAt = c.getLong(4)
                    if (completed) completedTaskIds.add(tid)

                    val cv = ContentValues().apply {
                        put("itemId", "plan_$tid")
                        put("occurrenceDate", ItemCompletion.ONCE)
                        put("done", if (completed) 1 else 0)
                        put("actualMinutes", actualMin)
                        if (completedAt != null) put("completedAt", completedAt) else putNull("completedAt")
                        put("updatedAt", updatedAt)
                    }
                    db.insert("item_completions", SQLiteDatabase.CONFLICT_REPLACE, cv)
                }
            }

            // 5. Migrate distinct subjects from plan_tasks and error_cards -> subjects
            val subjectNames = linkedSetOf<String>()
            db.query("SELECT DISTINCT subject FROM plan_tasks WHERE subject IS NOT NULL AND subject != ''").use { c ->
                while (c.moveToNext()) subjectNames.add(c.getString(0))
            }
            db.query("SELECT DISTINCT subject FROM error_cards WHERE subject IS NOT NULL AND subject != ''").use { c ->
                while (c.moveToNext()) subjectNames.add(c.getString(0))
            }
            val subjectIdByName = mutableMapOf<String, String>()
            subjectNames.forEachIndexed { idx, name ->
                val sid = deterministicSubjectId(name)
                subjectIdByName[name] = sid
                val cv = ContentValues().apply {
                    put("id", sid)
                    put("name", name)
                    put("colorTokenIndex", idx % 8)
                    put("iconKey", "book")
                    put("sortOrder", idx)
                    put("isArchived", 0)
                    put("createdAt", now)
                    put("updatedAt", now)
                }
                db.insert("subjects", SQLiteDatabase.CONFLICT_REPLACE, cv)
            }

            // 6. Migrate plan_tasks -> study_items
            db.query(
                "SELECT id, dayNumber, subject, title, minutes, tier, difficulty, depsJson, tagsJson, sourceNote FROM plan_tasks"
            ).use { c ->
                var order = 0
                while (c.moveToNext()) {
                    val tid = c.getInt(0)
                    val dayNum = c.getInt(1)
                    val subj = c.getString(2)
                    val title = c.getString(3)
                    val minutes = c.getInt(4)
                    val tier = c.getString(5)
                    val difficulty = c.getInt(6)
                    val depsRaw = c.getString(7)
                    val tagsRaw = c.getString(8)
                    val sourceNote = if (c.isNull(9)) "" else c.getString(9)

                    val origDate = dayDates[dayNum]
                    val effDate = movedTaskDates[tid] ?: origDate
                    val priority = when (tier) {
                        "FLOOR" -> "ESSENTIAL"
                        "STRETCH" -> "BONUS"
                        else -> "NORMAL"
                    }
                    val mappedDeps = runCatching {
                        json.decodeFromString<List<Int>>(depsRaw).map { "plan_$it" }
                    }.getOrDefault(emptyList())

                    val cv = ContentValues().apply {
                        put("id", "plan_$tid")
                        put("legacyTaskId", tid)
                        put("planId", planId)
                        dayPhases[dayNum]?.let { put("phaseId", it) }
                        subjectIdByName[subj]?.let { put("subjectId", it) }
                        put("title", title)
                        put("notes", "")
                        put("estimatedMinutes", minutes)
                        put("priority", priority)
                        put("difficulty", difficulty)
                        if (effDate != null) put("scheduledDate", effDate) else putNull("scheduledDate")
                        if (origDate != null) put("originalDate", origDate) else putNull("originalDate")
                        putNull("recurrenceJson")
                        put("depsJson", json.encodeToString(mappedDeps))
                        put("tagsJson", tagsRaw)
                        put("sourceNote", sourceNote)
                        put("status", if (tid in completedTaskIds) "DONE" else "TODO")
                        put("sortOrder", order++)
                        put("isArchived", 0)
                        put("createdAt", planUpdatedAt)
                        put("updatedAt", planUpdatedAt)
                    }
                    db.insert("study_items", SQLiteDatabase.CONFLICT_REPLACE, cv)
                }
            }

            // 7. Backfill study_sessions.itemId & error_cards.subjectId
            db.execSQL("UPDATE `study_sessions` SET `itemId` = 'plan_' || `taskId` WHERE `taskId` IS NOT NULL")
            for ((name, sid) in subjectIdByName) {
                db.execSQL("UPDATE `error_cards` SET `subjectId` = ? WHERE `subject` = ?", arrayOf(sid, name))
            }

            // 8. Migrate plan_exams -> goal_events
            data class RawExam(val id: String, val title: String, val localDate: String, val subject: String?)
            val rawExams = mutableListOf<RawExam>()
            db.query("SELECT id, title, localDate, subject FROM plan_exams ORDER BY localDate ASC").use { c ->
                while (c.moveToNext()) {
                    rawExams.add(
                        RawExam(
                            id = c.getString(0),
                            title = c.getString(1),
                            localDate = c.getString(2),
                            subject = if (c.isNull(3)) null else c.getString(3),
                        )
                    )
                }
            }
            rawExams.forEachIndexed { idx, ex ->
                val cv = ContentValues().apply {
                    put("id", "exam_${ex.id}")
                    put("planId", planId)
                    ex.subject?.let { subjectIdByName[it] }?.let { put("subjectId", it) }
                    put("title", ex.title)
                    put("targetDate", ex.localDate)
                    put("kind", "EXAM")
                    put("isPrimaryCountdown", if (idx == rawExams.lastIndex) 1 else 0)
                    put("notes", "")
                    put("createdAt", planUpdatedAt)
                    put("updatedAt", planUpdatedAt)
                }
                db.insert("goal_events", SQLiteDatabase.CONFLICT_REPLACE, cv)
            }

            // 9. Drop legacy v1 tables
            db.execSQL("DROP TABLE IF EXISTS `plan_tasks`")
            db.execSQL("DROP TABLE IF EXISTS `plan_days`")
            db.execSQL("DROP TABLE IF EXISTS `plan_phases`")
            db.execSQL("DROP TABLE IF EXISTS `plan_exams`")
            db.execSQL("DROP TABLE IF EXISTS `plan_meta`")
            db.execSQL("DROP TABLE IF EXISTS `task_progress`")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `study_items` ADD COLUMN `scheduledTime` TEXT")
            db.execSQL("ALTER TABLE `study_items` ADD COLUMN `isReviewItem` INTEGER NOT NULL DEFAULT 0")
        }
    }

    fun deterministicSubjectId(name: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(name.trim().lowercase().toByteArray())
        val hex = digest.take(6).joinToString("") { "%02x".format(it) }
        return "subj_$hex"
    }
}
