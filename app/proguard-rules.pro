# --- kotlinx.serialization / Retrofit (R8) ---
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault

# Retrofit: keep suspend-function return types resolvable through Continuation.
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>

# kotlinx.serialization: keep generated serializers of our DTOs.
-keepclassmembers @kotlinx.serialization.Serializable class com.exercisetracker.app.data.remote.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.exercisetracker.app.data.remote.**$$serializer {
    *** INSTANCE;
}
-if @kotlinx.serialization.Serializable class com.exercisetracker.app.data.remote.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Optional dependencies referenced by OkHttp that are not on Android.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
