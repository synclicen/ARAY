package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        EventEntity::class,
        SessionEntity::class,
        MediaEntity::class,
        CustomTemplateEntity::class,
        PrintJobEntity::class
    ],
    version = 2,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN local_saf_tree_uri TEXT")
                db.execSQL("ALTER TABLE events ADD COLUMN local_saf_label TEXT")
                db.execSQL("ALTER TABLE events ADD COLUMN drive_saf_tree_uri TEXT")
                db.execSQL("ALTER TABLE events ADD COLUMN drive_saf_label TEXT")
            }
        }

        fun getInstance(context: Context): ArayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArayDatabase::class.java,
                    "aray_database.db"
                ).setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
