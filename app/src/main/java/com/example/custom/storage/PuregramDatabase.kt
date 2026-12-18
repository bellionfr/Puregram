package com.example.custom.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MessageHistoryEntity::class,
        HiddenChatEntity::class,
        CustomThemeEntity::class,
        PerChatThemeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PuregramDatabase : RoomDatabase() {
    abstract fun messageHistoryDao(): MessageHistoryDao
    abstract fun hiddenChatDao(): HiddenChatDao
    abstract fun customThemeDao(): CustomThemeDao
    abstract fun perChatThemeDao(): PerChatThemeDao

    companion object {
        @Volatile
        private var INSTANCE: PuregramDatabase? = null

        fun getInstance(context: Context): PuregramDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PuregramDatabase::class.java,
                    "puregram_local.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
