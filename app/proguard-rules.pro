# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep DAO methods
-keepclassmembers class * {
    @androidx.room.* <methods>;
}

# Compose
-keep class androidx.compose.** { *; }
-keep class kotlin.Metadata { *; }

# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep model classes for Room + serialization
-keep class com.hugo.habitracker.model.** { *; }
-keep class com.hugo.habitracker.data.db.** { *; }

# WorkManager
-keep class * extends androidx.work.Worker {
    public <init>(...);
}

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.internal.MainDispatcherFactory
-dontwarn kotlinx.coroutines.CoroutineExceptionHandler
