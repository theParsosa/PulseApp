package com.pulse.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM day_overrides WHERE deletedAt IS NULL")
    fun observeActiveDayOverrides(): Flow<List<DayOverrideEntity>>

    @Query("SELECT * FROM day_overrides")
    suspend fun getAllDayOverrides(): List<DayOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayOverride(item: DayOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllDayOverrides(items: List<DayOverrideEntity>)

    @Query("SELECT * FROM study_sessions WHERE deletedAt IS NULL ORDER BY startedAt DESC")
    fun observeActiveStudySessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions")
    suspend fun getAllStudySessions(): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudySession(item: StudySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllStudySessions(items: List<StudySessionEntity>)

    @Query("SELECT * FROM error_cards WHERE deletedAt IS NULL ORDER BY dueDate ASC, updatedAt DESC")
    fun observeActiveErrorCards(): Flow<List<ErrorCardEntity>>

    @Query("SELECT * FROM error_cards WHERE deletedAt IS NULL AND dueDate <= :todayIso ORDER BY dueDate ASC")
    fun observeDueErrorCards(todayIso: String): Flow<List<ErrorCardEntity>>

    @Query("SELECT * FROM error_cards")
    suspend fun getAllErrorCards(): List<ErrorCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertErrorCard(item: ErrorCardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllErrorCards(items: List<ErrorCardEntity>)

    @Query("SELECT * FROM mock_results WHERE deletedAt IS NULL ORDER BY localDate ASC")
    fun observeActiveMockResults(): Flow<List<MockResultEntity>>

    @Query("SELECT * FROM mock_results")
    suspend fun getAllMockResults(): List<MockResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMockResult(item: MockResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllMockResults(items: List<MockResultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markOutbox(entry: SyncOutboxEntity)

    @Query("SELECT * FROM sync_outbox WHERE key = 'pending_state'")
    suspend fun getOutbox(): SyncOutboxEntity?

    @Query("DELETE FROM sync_outbox WHERE key = 'pending_state'")
    suspend fun clearOutbox()

    @Query("DELETE FROM day_overrides")
    suspend fun clearDayOverrides()

    @Query("DELETE FROM study_sessions")
    suspend fun clearStudySessions()

    @Query("DELETE FROM error_cards")
    suspend fun clearErrorCards()

    @Query("DELETE FROM mock_results")
    suspend fun clearMockResults()

    @Transaction
    suspend fun replaceSyncedState(
        overrides: List<DayOverrideEntity>,
        sessions: List<StudySessionEntity>,
        errors: List<ErrorCardEntity>,
        mocks: List<MockResultEntity>,
        clearExisting: Boolean = false,
    ) {
        if (clearExisting) {
            clearDayOverrides()
            clearStudySessions()
            clearErrorCards()
            clearMockResults()
        }
        upsertAllDayOverrides(overrides)
        upsertAllStudySessions(sessions)
        upsertAllErrorCards(errors)
        upsertAllMockResults(mocks)
    }
}
