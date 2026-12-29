package com.aura.music.ui.navigation

import android.net.Uri

object AuraRoutes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val LIBRARY_TAB = "library?tab={tab}"
    const val PLAYLISTS = "playlists"
    const val SETTINGS = "settings"

    const val SEARCH = "search"
    const val NOW_PLAYING = "now_playing"
    const val EQUALIZER = "equalizer"

    const val ALBUM_DETAIL = "album/{album}"
    const val ARTIST_DETAIL = "artist/{artist}"
    const val GENRE_DETAIL = "genre/{genre}"
    const val FOLDER_DETAIL = "folder/{path}"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val SMART_COLLECTION = "collection/{type}" // favorites, recent, most_played, recently_added

    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_MANAGE_FOLDERS = "settings/manage_folders"
    const val SETTINGS_IGNORED_FOLDERS = "settings/ignored_folders"
    const val SETTINGS_LIBRARY = "settings/library"
    const val SETTINGS_PLAYBACK = "settings/playback"
    const val SETTINGS_NOTIFICATIONS = "settings/notifications"
    const val SETTINGS_STORAGE = "settings/storage"
    const val SETTINGS_ABOUT = "settings/about"

    fun libraryTab(tab: Int): String = "library?tab=$tab"
    fun albumDetail(album: String): String = "album/${Uri.encode(album)}"
    fun artistDetail(artist: String): String = "artist/${Uri.encode(artist)}"
    fun genreDetail(genre: String): String = "genre/${Uri.encode(genre)}"
    fun folderDetail(path: String): String = "folder/${Uri.encode(path)}"
    fun playlistDetail(id: Long): String = "playlist/$id"
    fun smartCollection(type: String): String = "collection/$type"
}
