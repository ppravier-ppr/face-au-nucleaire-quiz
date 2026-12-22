# Keep Kotlinx Serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class org.voixdunucleaire.faceaunucleaire.quiz.**$$serializer { *; }
-keepclassmembers class org.voixdunucleaire.faceaunucleaire.quiz.** {
    *** Companion;
}
-keepclasseswithmembers class org.voixdunucleaire.faceaunucleaire.quiz.** {
    kotlinx.serialization.KSerializer serializer(...);
}
