-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.n64.NativeCore { *; }
-keep class ru.stormgames.n64.RomInfo { *; }
-keep class ru.stormgames.n64.** { *; }

# Keep app models, preferences, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormn64.emulator.model.** { *; }
-keep class com.stormn64.emulator.data.** { *; }
-keep class com.stormn64.emulator.update.** { *; }
-keep class com.stormn64.emulator.vulkandriver.** { *; }
-keep class com.stormn64.emulator.sgw.** { *; }

# Keep Parcelables & standard JSON/Coil integrations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class org.json.** { *; }
-keep class coil.** { *; }
-keep class * implements coil.fetch.Fetcher { *; }
-keep class * implements coil.fetch.Fetcher$Factory { *; }
