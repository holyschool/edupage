# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---------------------------------------------------------------------------
# Gson / reflection-based (de)serialization
# ---------------------------------------------------------------------------
# Gson reads/writes fields reflectively by their declared name, so model classes
# and their fields must not be renamed or removed.
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# App + library models that are read/written with Gson.
-keep class com.wiffles.edupage.data.** { *; }
-keep class com.edupage.api.model.** { *; }
-keep class com.wiffles.edupage.network.** { *; }
-keep class com.wiffles.edupage.ui.widgets.** { *; }

# ---------------------------------------------------------------------------
# TLS
# ---------------------------------------------------------------------------
# OkHttp discovers this three-argument overload reflectively (via
# android.net.http.X509TrustManagerExtensions), so R8 must not rename or remove it.
-keepclassmembers class com.edupage.api.tls.RevocationLenientTrustManager {
    public <methods>;
}

# Keep enum values (Gson stores/reads them by name).
-keepclassmembers enum * { *; }

# ---------------------------------------------------------------------------
# Room / WorkManager
# ---------------------------------------------------------------------------
# Room instantiates the generated `*_Impl` database class through reflection by
# name. Room 2.6 ships a rule that keeps the class itself, but R8 still strips
# the no-arg constructor, so the first WorkManager access dies with
# `NoSuchMethodException: androidx.work.impl.WorkDatabase_Impl.<init> []`.
-keep class * extends androidx.room.RoomDatabase { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }

# Kotlin metadata used by reflection / coroutines.
-keep class kotlin.Metadata { *; }
-keepclassmembers class **$WhenMappings { <fields>; }

# ---------------------------------------------------------------------------
# Networking
# ---------------------------------------------------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.crypto.tink.**

# ---------------------------------------------------------------------------
# Firebase / Google Play services (their libraries ship their own rules, but
# keep these informational warnings quiet for optional components).
# ---------------------------------------------------------------------------
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**