package com.acadtrack.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ClassEntity::class,
        StudentEntity::class,
        AttendanceSessionEntity::class,
        AttendanceRecordEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AcadTrackDatabase : RoomDatabase() {
    abstract fun dao(): AcadTrackDao

    companion object {
        @Volatile
        private var INSTANCE: AcadTrackDatabase? = null

        fun getDatabase(context: Context): AcadTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AcadTrackDatabase::class.java,
                    "acadtrack_db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
