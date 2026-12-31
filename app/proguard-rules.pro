# Keep source file and line numbers for deobfuscated crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room database & entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.sema.app.data.local.** { *; }
-dontwarn androidx.room.paging.**

# Domain enums persisted by name in DataStore / Room
-keepclassmembers enum com.sema.app.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public java.lang.String name();
}

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Sema Android entry points (also kept by AAPT manifest rules)
-keep class com.sema.app.SemaApplication { *; }
-keep class com.sema.app.service.SmsBroadcastReceiver { *; }
-keep class com.sema.app.service.AnnouncementForegroundService { *; }
