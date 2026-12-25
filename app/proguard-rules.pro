# Add project specific Proguard rules here.

# Keep application packages and components
-keep class com.avalibeyaz.notlar.** { *; }
-keep class com.avalibeyaz.notlar.model.** { *; }
-keep class com.avalibeyaz.notlar.db.** { *; }
-keep class com.avalibeyaz.notlar.data.** { *; }
-keep class com.avalibeyaz.notlar.worker.** { *; }
-keep class com.avalibeyaz.notlar.ui.** { *; }

# Keep XML Pull Parser (used in BackupManager restorePreferencesFromFile)
-keep class org.xmlpull.v1.** { *; }

# Keep Google Play Core / Review API
-keep class com.google.android.play.core.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.common.annotation.**
-dontwarn com.google.android.play.core.ktx.**

# Keep Zip4j
-keep class net.lingala.zip4j.** { *; }

# Retain annotations and serialization if any
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Obfuscation and Security Hardening
-allowaccessmodification

# Optimize logging and remove debug outputs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
