# Room entities & Kotlinx Serialization
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class androidx.room.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class com.studytracker.app.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.studytracker.app.data.backup.** {
    *** Companion;
}
-keep @kotlinx.serialization.Serializable class com.studytracker.app.data.backup.** { *; }
-keep class com.studytracker.app.data.backup.**$$serializer { *; }

# Keep Services, Receivers, Workers, Activities
-keep public class com.studytracker.app.service.StudyTimerService { public <init>(); }
-keep public class com.studytracker.app.receiver.BootAndTimeReceiver { public <init>(); }
-keep public class com.studytracker.app.receiver.SessionAlarmReceiver { public <init>(); }
-keep public class com.studytracker.app.worker.UsageSyncWorker { public <init>(...); }

# Suppress harmless warnings from coroutines / annotations
-dontwarn java.lang.instrument.ClassFileTransformer
-dontwarn sun.misc.Signal
