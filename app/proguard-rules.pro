# Add project specific Proguard rules here.
# By default, the flags in this file are appended to flags specified in
# getDefaultProguardFile('proguard-android-optimize.txt').

# Keep SplashActivity and launcher alias entry points
-keep class com.avalibeyaz.notlar.SplashActivity** { *; }
-keep class com.avalibeyaz.notlar.worker.** { *; }
-keep class com.avalibeyaz.notlar.data.BackupManager { *; }

# Keep Zip4j
-keep class net.lingala.zip4j.** { *; }

# Obfuscation and Security Hardening
-repackageclasses 'com.avalibeyaz.notlar.obscured'
-allowaccessmodification

# Keep model and database classes with strong obfuscation protection
-keepclassmembers class com.avalibeyaz.notlar.model.Note {
    *;
}

-keepclassmembers class com.avalibeyaz.notlar.db.NotesDatabaseHelper {
    *;
}

# Retain annotations and serialization if any
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Optimize logging and remove debug outputs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
