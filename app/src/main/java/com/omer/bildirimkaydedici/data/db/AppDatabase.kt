package com.omer.bildirimkaydedici.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NotificationRecordEntity::class,
        ChatMessageEntity::class,
        AppRuleEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notificationRecordDao(): NotificationRecordDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun appRuleDao(): AppRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notification_records ADD COLUMN mediaPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE notification_records ADD COLUMN isViewOnce INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notification_records ADD COLUMN recalledSummary TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN mediaPath TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN isViewOnce INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notification_recorder_v2_db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
