# libVLC is reached through JNI, so its classes must keep their names
-keep class org.videolan.** { *; }
-dontwarn org.videolan.**

# Prefs is read by name in a few places
-keep class com.flint.player.data.Prefs { *; }

-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
-allowaccessmodification
-repackageclasses

# OkHttp (WebDAV listing) looks for these optional TLS providers and copes without them
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Kotlin's null checks on every function parameter cost a little on each call: drop them
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
}
