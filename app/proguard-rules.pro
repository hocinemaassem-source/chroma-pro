# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.chromapro.studio.model.**$$serializer { *; }
-keepclassmembers class com.chromapro.studio.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.chromapro.studio.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.chromapro.studio.ai.**$$serializer { *; }
-keepclassmembers class com.chromapro.studio.ai.** {
    *** Companion;
}
-keepclasseswithmembers class com.chromapro.studio.ai.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes Signature, Exceptions, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Media3
-keep class androidx.media3.effect.** { *; }
-keep class androidx.media3.transformer.** { *; }
