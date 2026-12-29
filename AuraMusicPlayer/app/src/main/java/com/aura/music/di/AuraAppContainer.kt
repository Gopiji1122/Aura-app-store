package com.aura.music.di

import android.content.Context
import com.aura.music.core.database.AuraDatabase
import com.aura.music.core.datastore.AppPreferencesRepository
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.media.AudioEffectsManager
import com.aura.music.core.media.LibraryScanner
import com.aura.music.core.media.MetadataExtractor
import com.aura.music.core.media.PlaybackController

/**
 * Lightweight manual dependency container keeping cold startup fast and APK overhead minimal.
 */
class AuraAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AuraDatabase by lazy { AuraDatabase.create(appContext) }
    val preferencesRepository: AppPreferencesRepository by lazy { AppPreferencesRepository(appContext) }
    val metadataExtractor: MetadataExtractor by lazy { MetadataExtractor(appContext) }
    val artworkLoader: ArtworkLoader by lazy { ArtworkLoader(appContext, metadataExtractor) }
    val audioEffectsManager: AudioEffectsManager by lazy { AudioEffectsManager() }

    val libraryScanner: LibraryScanner by lazy {
        LibraryScanner(
            context = appContext,
            trackDao = database.trackDao(),
            folderRuleDao = database.folderRuleDao(),
            metadataExtractor = metadataExtractor
        )
    }

    val playbackController: PlaybackController by lazy {
        PlaybackController(
            context = appContext,
            trackDao = database.trackDao(),
            queueDao = database.queueDao(),
            artworkLoader = artworkLoader,
            preferencesRepository = preferencesRepository,
            audioEffectsManager = audioEffectsManager
        )
    }
}
