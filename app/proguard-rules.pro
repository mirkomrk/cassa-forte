# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /sdk/tools/proguard/proguard-android-optimize.txt.

-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Moshi KSP-generated JsonAdapters & Kotlin JsonClass models
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.example.data.security.*JsonAdapter { *; }

# Room entities & database classes
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Biometric & Security
-keep class androidx.biometric.** { *; }
