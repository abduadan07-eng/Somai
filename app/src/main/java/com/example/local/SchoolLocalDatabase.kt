package com.example.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalRecordEntity::class],
    version = 2,
    exportSchema = false
)
abstract class SchoolLocalDatabase : RoomDatabase() {
    abstract fun localRecordDao(): LocalRecordDao

    companion object {
        private val instances = mutableMapOf<String, SchoolLocalDatabase>()

        fun getInstance(context: Context, schoolId: String): SchoolLocalDatabase {
            val safeSchoolId = schoolId.replace(Regex("[^a-zA-Z0-9_]"), "_")
            return synchronized(this) {
                instances[safeSchoolId] ?: Room.databaseBuilder(
                    context.applicationContext,
                    SchoolLocalDatabase::class.java,
                    "iftin_saas_${safeSchoolId}.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instances[safeSchoolId] = it }
            }
        }
    }
}
