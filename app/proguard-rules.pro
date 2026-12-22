# Keep kotlinx.serialization generated serializers for content-pack and app persistence models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class tech.meguustudio.odyssey.**$$serializer { *; }
-keepclassmembers class tech.meguustudio.odyssey.** {
    *** Companion;
}
-keepclasseswithmembers class tech.meguustudio.odyssey.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum tech.meguustudio.odyssey.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
