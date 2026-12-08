package com.pulse.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlanMetaEntity::class,
        PlanPhaseEntity::class,
        PlanDayEntity::class,
        PlanTaskEntity::class,
        PlanExamEntity::class,
        TaskProgressEntity::class,
        DayOverrideEntity::class,
        StudySessionEntity::class,
        ErrorCardEntity::class,
        MockResultEntity::class,
        SyncOutboxEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao
    abstract fun userDao(): UserDao
}
