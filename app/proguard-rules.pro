# Keep kotlinx.serialization models and serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.paisen.koe.**$$serializer { *; }
-keepclassmembers class com.paisen.koe.** {
    *** Companion;
}
-keepclasseswithmembers class com.paisen.koe.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Compile-only ErrorProne annotations referenced by Google Tink inside security-crypto
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
