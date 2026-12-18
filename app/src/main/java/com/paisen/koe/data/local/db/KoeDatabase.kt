package com.paisen.koe.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DictationEntity::class,
        DictEntryEntity::class,
        SnippetEntity::class,
        StylePresetEntity::class,
        AppStyleMappingEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class KoeDatabase : RoomDatabase() {
    abstract fun dictationDao(): DictationDao
    abstract fun dictEntryDao(): DictEntryDao
    abstract fun snippetDao(): SnippetDao
    abstract fun stylePresetDao(): StylePresetDao
    abstract fun appMappingDao(): AppMappingDao

    companion object {
        fun build(context: Context): KoeDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                KoeDatabase::class.java,
                "koe.db",
            ).build()
        }
    }
}
