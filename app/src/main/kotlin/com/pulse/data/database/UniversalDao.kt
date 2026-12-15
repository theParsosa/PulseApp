package com.pulse.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface UniversalDao {
    @Query("SELECT * FROM subjects WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects")
    suspend fun getAllSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubjectById(id: String): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(subject: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubjects(subjects: List<SubjectEntity>)

    @Query("UPDATE subjects SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteSubject(id: String, now: Long)

    @Query("SELECT * FROM study_items WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeStudyItems(): Flow<List<StudyItemEntity>>

    @Query("SELECT * FROM study_items")
    suspend fun getAllStudyItems(): List<StudyItemEntity>

    @Query("SELECT * FROM study_items WHERE id = :id")
    suspend fun getStudyItemById(id: String): StudyItemEntity?

    @Query("SELECT * FROM study_items WHERE legacyTaskId = :legacyId LIMIT 1")
    suspend fun getStudyItemByLegacyId(legacyId: Int): StudyItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyItem(item: StudyItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyItems(items: List<StudyItemEntity>)

    @Query("UPDATE study_items SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteStudyItem(id: String, now: Long)

    @Query("SELECT * FROM item_completions WHERE deletedAt IS NULL")
    fun observeCompletions(): Flow<List<ItemCompletionEntity>>

    @Query("SELECT * FROM item_completions")
    suspend fun getAllCompletions(): List<ItemCompletionEntity>

    @Query("SELECT * FROM item_completions WHERE itemId = :itemId AND occurrenceDate = :occurrenceDate")
    suspend fun getCompletion(itemId: String, occurrenceDate: String): ItemCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompletion(completion: ItemCompletionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompletions(completions: List<ItemCompletionEntity>)

    @Query("SELECT * FROM goal_events WHERE deletedAt IS NULL ORDER BY targetDate ASC")
    fun observeGoalEvents(): Flow<List<GoalEventEntity>>

    @Query("SELECT * FROM goal_events")
    suspend fun getAllGoalEvents(): List<GoalEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoalEvent(goal: GoalEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoalEvents(goals: List<GoalEventEntity>)

    @Query("UPDATE goal_events SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteGoalEvent(id: String, now: Long)

    @Query("SELECT * FROM study_plans WHERE deletedAt IS NULL AND isActive = 1 LIMIT 1")
    fun observeActivePlan(): Flow<StudyPlanEntity?>

    @Query("SELECT * FROM study_plans")
    suspend fun getAllStudyPlans(): List<StudyPlanEntity>

    @Query("SELECT * FROM study_plans WHERE id = :id")
    suspend fun getPlanById(id: String): StudyPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyPlan(plan: StudyPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyPlans(plans: List<StudyPlanEntity>)

    @Query("DELETE FROM subjects")
    suspend fun clearSubjects()

    @Query("DELETE FROM study_plans")
    suspend fun clearStudyPlans()

    @Query("DELETE FROM study_items")
    suspend fun clearStudyItems()

    @Query("DELETE FROM item_completions")
    suspend fun clearCompletions()

    @Query("DELETE FROM goal_events")
    suspend fun clearGoalEvents()

    @Query("DELETE FROM study_items WHERE planId = :planId")
    suspend fun deleteItemsForPlan(planId: String)

    @Query("DELETE FROM goal_events WHERE planId = :planId")
    suspend fun deleteGoalsForPlan(planId: String)

    @Transaction
    suspend fun replacePlanAtomically(
        plan: StudyPlanEntity,
        subjects: List<SubjectEntity>,
        items: List<StudyItemEntity>,
        goals: List<GoalEventEntity>,
    ) {
        deleteGoalsForPlan(plan.id)
        deleteItemsForPlan(plan.id)
        upsertSubjects(subjects)
        upsertStudyPlan(plan)
        upsertStudyItems(items)
        upsertGoalEvents(goals)
    }

    @Transaction
    suspend fun replaceAllForRestore(
        subjects: List<SubjectEntity>,
        plans: List<StudyPlanEntity>,
        items: List<StudyItemEntity>,
        completions: List<ItemCompletionEntity>,
        goals: List<GoalEventEntity>,
        clearExisting: Boolean,
    ) {
        if (clearExisting) {
            clearCompletions()
            clearGoalEvents()
            clearStudyItems()
            clearStudyPlans()
            clearSubjects()
        }
        upsertSubjects(subjects)
        upsertStudyPlans(plans)
        upsertStudyItems(items)
        upsertCompletions(completions)
        upsertGoalEvents(goals)
    }
}
