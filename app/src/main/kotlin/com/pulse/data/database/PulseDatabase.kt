package com.pulse.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SubjectEntity::class,
        StudyPlanEntity::class,
        StudyItemEntity::class,
        ItemCompletionEntity::class,
        GoalEventEntity::class,
        DayOverrideEntity::class,
        StudySessionEntity::class,
        ErrorCardEntity::class,
        MockResultEntity::class,
        SyncOutboxEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun universalDao(): UniversalDao
    abstract fun userDao(): UserDao
}
