package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EventEntity::class,
        SessionEntity::class,
        MediaEntity::class,
        CustomTemplateEntity::class,
        PrintJobEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ArayDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun sessionDao(): SessionDao
    abstract fun mediaDao(): MediaDao
    abstract fun customTemplateDao(): CustomTemplateDao
    abstract fun printJobDao(): PrintJobDao

    companion object {
        @Volatile
        private var INSTANCE: ArayDatabase? = null

        fun getInstance(context: Context): ArayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArayDatabase::class.java,
                    "aray_database.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
