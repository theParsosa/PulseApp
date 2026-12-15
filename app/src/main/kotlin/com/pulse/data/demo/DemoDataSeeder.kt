package com.pulse.data.demo

import com.pulse.data.database.PulseDatabase
import com.pulse.data.database.toEntity
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.GoalKind
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

object DemoDataSeeder {
    suspend fun seedIfEmpty(db: PulseDatabase, today: LocalDate = LocalDate.now()) {
        val universal = db.universalDao()
        if (universal.getAllSubjects().isNotEmpty() || universal.getAllStudyItems().isNotEmpty()) return

        val now = System.currentTimeMillis()
        val subjects = listOf(
            Subject("demo_s_eng", "زبان انگلیسی", colorTokenIndex = 0, iconKey = "language", sortOrder = 0, createdAt = now, updatedAt = now),
            Subject("demo_s_math", "ریاضیات", colorTokenIndex = 2, iconKey = "math", sortOrder = 1, createdAt = now, updatedAt = now),
            Subject("demo_s_code", "برنامه‌نویسی", colorTokenIndex = 4, iconKey = "code", sortOrder = 2, createdAt = now, updatedAt = now),
            Subject("demo_s_free", "مطالعه آزاد", colorTokenIndex = 6, iconKey = "book", sortOrder = 3, createdAt = now, updatedAt = now),
        )
        universal.upsertSubjects(subjects.map { it.toEntity() })

        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)

        val items = listOf(
            // 2 Recurring habits
            StudyItem(
                id = "demo_habit_1",
                subjectId = "demo_s_eng",
                title = "مرور ۲۰ لغت جدید (فلش‌کارت)",
                estimatedMinutes = 20,
                priority = TaskPriority.ESSENTIAL,
                scheduledDate = today.minusDays(7).toString(),
                recurrence = RecurrenceRule(type = RecurrenceType.DAILY),
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
            ),
            StudyItem(
                id = "demo_habit_2",
                subjectId = "demo_s_code",
                title = "تمرین الگوریتم",
                estimatedMinutes = 45,
                priority = TaskPriority.NORMAL,
                scheduledDate = today.minusDays(10).toString(),
                recurrence = RecurrenceRule(
                    type = RecurrenceType.SPECIFIC_DAYS,
                    daysOfWeek = setOf(DayOfWeek.SATURDAY.value, DayOfWeek.MONDAY.value, DayOfWeek.WEDNESDAY.value),
                ),
                sortOrder = 1,
                createdAt = now,
                updatedAt = now,
            ),
            // 1 overdue task
            StudyItem(
                id = "demo_task_overdue",
                subjectId = "demo_s_math",
                title = "حل تمرین انتگرال و دیفرانسیل فصل ۳",
                estimatedMinutes = 40,
                priority = TaskPriority.NORMAL,
                scheduledDate = yesterday.toString(),
                sortOrder = 2,
                createdAt = now,
                updatedAt = now,
            ),
            // 3 tasks today
            StudyItem(
                id = "demo_task_today_1",
                subjectId = "demo_s_eng",
                title = "تست ریدینگ آیلتس (پاساژ ۱ تا ۳)",
                estimatedMinutes = 45,
                priority = TaskPriority.ESSENTIAL,
                scheduledDate = today.toString(),
                sortOrder = 3,
                createdAt = now,
                updatedAt = now,
            ),
            StudyItem(
                id = "demo_task_today_2",
                subjectId = "demo_s_math",
                title = "مرور فرمول‌های احتمال و آمار",
                estimatedMinutes = 30,
                priority = TaskPriority.NORMAL,
                scheduledDate = today.toString(),
                sortOrder = 4,
                createdAt = now,
                updatedAt = now,
            ),
            StudyItem(
                id = "demo_task_today_3",
                subjectId = "demo_s_free",
                title = "مطالعه ۲۰ صفحه کتاب عادت‌های اتمی",
                estimatedMinutes = 25,
                priority = TaskPriority.BONUS,
                scheduledDate = today.toString(),
                sortOrder = 5,
                createdAt = now,
                updatedAt = now,
            ),
            // 1 task tomorrow
            StudyItem(
                id = "demo_task_tomorrow",
                subjectId = "demo_s_code",
                title = "پیاده‌سازی پروژه تمرینی کاتلین",
                estimatedMinutes = 60,
                priority = TaskPriority.NORMAL,
                scheduledDate = tomorrow.toString(),
                sortOrder = 6,
                createdAt = now,
                updatedAt = now,
            ),
            // 2 inbox tasks
            StudyItem(
                id = "demo_inbox_1",
                subjectId = "demo_s_free",
                title = "چیدن برنامه هفتگی مطالعه",
                estimatedMinutes = 15,
                priority = TaskPriority.NORMAL,
                scheduledDate = null,
                sortOrder = 7,
                createdAt = now,
                updatedAt = now,
            ),
            StudyItem(
                id = "demo_inbox_2",
                subjectId = "demo_s_eng",
                title = "گوش دادن به پادکست انگلیسی",
                estimatedMinutes = 25,
                priority = TaskPriority.BONUS,
                scheduledDate = null,
                sortOrder = 8,
                createdAt = now,
                updatedAt = now,
            ),
        )
        universal.upsertStudyItems(items.map { it.toEntity() })

        // Mark 1 task today done so progress bar looks alive
        universal.upsertCompletion(
            ItemCompletion(
                itemId = "demo_habit_1",
                occurrenceDate = today.toString(),
                done = true,
                actualMinutes = 20,
                completedAt = now,
                updatedAt = now,
            ).toEntity()
        )

        universal.upsertGoalEvent(
            GoalEvent(
                id = "demo_goal_1",
                subjectId = "demo_s_eng",
                title = "آزمون آیلتس آزمایشی",
                targetDate = today.plusDays(24).toString(),
                kind = GoalKind.EXAM,
                isPrimaryCountdown = true,
                createdAt = now,
                updatedAt = now,
            ).toEntity()
        )

        val userDao = db.userDao()
        val zone = ZoneId.systemDefault()
        val sessions = (0 until 12).map { i ->
            val d = today.minusDays(i.toLong())
            val dur = listOf(45, 70, 30, 90, 50, 110, 40, 65, 85, 25, 60, 55)[i]
            val subj = subjects[i % subjects.size]
            val startMs = d.atTime(17 - (i % 4), 0).atZone(zone).toInstant().toEpochMilli()
            StudySession(
                id = "demo_sess_$i",
                taskId = null,
                subject = subj.name,
                localDate = d.toString(),
                durationMinutes = dur,
                startedAt = startMs,
                endedAt = startMs + dur * 60_000L,
                updatedAt = now,
            ).toEntity()
        }
        userDao.upsertAllStudySessions(sessions)

        val cards = listOf(
            ErrorCard("demo_err_1", "زبان انگلیسی", "تفاوت Affect و Effect چیست؟", "Affect معمولاً فعل است (تأثیر گذاشتن) و Effect اسم (تأثیر/نتیجه).", dueDate = today.toString(), updatedAt = now, subjectId = "demo_s_eng"),
            ErrorCard("demo_err_2", "ریاضیات", "انتگرال 1/x برابر با چیست؟", "ln|x| + C (قدر مطلق یادت نرود!)", dueDate = today.toString(), updatedAt = now, subjectId = "demo_s_math"),
            ErrorCard("demo_err_3", "برنامه‌نویسی", "تفاوت remember و rememberSaveable در Compose؟", "rememberSaveable در تغییر پیکربندی (چرخش صفحه) هم مقدار را حفظ می‌کند.", dueDate = tomorrow.toString(), updatedAt = now, subjectId = "demo_s_code"),
            ErrorCard("demo_err_4", "مطالعه آزاد", "قانون ۲ دقیقه‌ای چیست؟", "هر عادت جدیدی را به نسخه‌ای زیر ۲ دقیقه بشکن تا شروعش بی‌اصطکاک شود.", dueDate = today.plusDays(3).toString(), updatedAt = now, subjectId = "demo_s_free"),
        )
        userDao.upsertAllErrorCards(cards.map { it.toEntity() })

        val mocks = listOf(
            MockResult("demo_mock_1", "آزمون اول", today.minusDays(18).toString(), 64.0, updatedAt = now),
            MockResult("demo_mock_2", "آزمون دوم", today.minusDays(10).toString(), 71.5, updatedAt = now),
            MockResult("demo_mock_3", "آزمون سوم", today.minusDays(3).toString(), 78.0, updatedAt = now),
        )
        userDao.upsertAllMockResults(mocks.map { it.toEntity() })
    }
}
