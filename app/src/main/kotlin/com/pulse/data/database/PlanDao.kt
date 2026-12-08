package com.pulse.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plan_meta WHERE id = 1")
    fun observeMeta(): Flow<PlanMetaEntity?>

    @Query("SELECT * FROM plan_meta WHERE id = 1")
    suspend fun getMeta(): PlanMetaEntity?

    @Query("SELECT * FROM plan_phases ORDER BY startDay ASC")
    fun observePhases(): Flow<List<PlanPhaseEntity>>

    @Query("SELECT * FROM plan_days ORDER BY dayNumber ASC")
    fun observeDays(): Flow<List<PlanDayEntity>>

    @Query("SELECT * FROM plan_tasks ORDER BY id ASC")
    fun observeTasks(): Flow<List<PlanTaskEntity>>

    @Query("SELECT * FROM plan_exams ORDER BY dayNumber ASC")
    fun observeExams(): Flow<List<PlanExamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeta(meta: PlanMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhases(phases: List<PlanPhaseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<PlanDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<PlanTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(exams: List<PlanExamEntity>)

    @Query("DELETE FROM plan_phases")
    suspend fun clearPhases()

    @Query("DELETE FROM plan_days")
    suspend fun clearDays()

    @Query("DELETE FROM plan_tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM plan_exams")
    suspend fun clearExams()

    @Transaction
    suspend fun replacePlanAtomically(
        meta: PlanMetaEntity,
        phases: List<PlanPhaseEntity>,
        days: List<PlanDayEntity>,
        tasks: List<PlanTaskEntity>,
        exams: List<PlanExamEntity>,
    ) {
        clearExams()
        clearTasks()
        clearDays()
        clearPhases()
        insertMeta(meta)
        insertPhases(phases)
        insertDays(days)
        insertTasks(tasks)
        insertExams(exams)
    }
}
