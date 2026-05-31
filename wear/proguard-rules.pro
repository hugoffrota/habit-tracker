# Keep Room generated implementation names stable in minified builds
-keep class com.hugo.habitracker.wear.data.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep class com.hugo.habitracker.wear.data.**_Impl { *; }
-dontwarn androidx.room.paging.**
