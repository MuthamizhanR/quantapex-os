# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.quantapex.os.**$$serializer { *; }
-keepclassmembers class com.quantapex.os.** {
    *** Companion;
}
-keepclasseswithmembers class com.quantapex.os.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Chaquopy Python JNI bridge intact
-keep class com.chaquo.python.** { *; }

# OkHttp / Coil warnings
-dontwarn okhttp3.**
-dontwarn okio.**
