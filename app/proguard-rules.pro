# Preserve line numbers for Crashlytics / readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Moshi KSP-generated adapters (LOOPA-077)
# KSP emits exact per-adapter rules (including Type[] constructors for generic adapters)
# in mergeReleaseGeneratedProguardFiles/proguard.txt. Do NOT keep com.squareup.moshi.**
# broadly, which drags in moshi-kotlin / kotlin-reflect.
-keep class com.loopa.**JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}

# Kotlinx Serialization (Supabase / Remote DTOs)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.loopa.model.**$$serializer { *; }
-keepclassmembers class com.loopa.model.** {
    *** Companion;
}

# Retrofit generic signatures & annotations
-keepattributes Signature, Exceptions
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Room entities & DAOs
-keep class com.loopa.db.**Entity { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Suppress harmless OkHttp/Conscrypt optional dependency warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
