# Aura Music Player ProGuard / R8 rules

# Room database, entities, DAOs, and generated implementations
-keep class com.aura.music.core.database.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Domain models & enums serialized/referenced by Room or Compose state
-keep class com.aura.music.core.model.** { *; }

# Media3 / ExoPlayer & custom AIFF extractor
-keep class com.aura.music.core.media.AuraPlaybackService { *; }
-keep class com.aura.music.core.media.AiffExtractor { *; }
-dontwarn androidx.media3.**

# Keep DataStore protobuf / preferences runtime safe
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
