# Keep kotlinx.serialization generated serializers & annotations
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.recoup.app.**$$serializer { *; }
-keepclassmembers class com.recoup.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.recoup.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Ktor / SLF4J quiet warnings out
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
