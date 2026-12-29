package com.aura.music.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.aura.music.core.model.FolderStatus

class AuraTypeConverters {
    @TypeConverter
    fun fromFolderStatus(value: FolderStatus): String = value.name

    @TypeConverter
    fun toFolderStatus(value: String): FolderStatus =
        FolderStatus.entries.firstOrNull { it.name == value } ?: FolderStatus.INCLUDED
}

@Database(
    entities = [
        TrackEntity::class,
        FolderRuleEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        QueueItemEntity::class,
        ImportedLyricsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(AuraTypeConverters::class)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun folderRuleDao(): FolderRuleDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun lyricsDao(): LyricsDao

    companion object {
        const val DB_NAME = "aura_music.db"

        fun create(context: Context): AuraDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AuraDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
