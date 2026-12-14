# Pulse Android ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Preserve kotlinx.serialization generated serializers and Companions across :app and :core:domain
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
    static <fields>;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class <1>$$serializer {
    *;
}
-keep,includedescriptorclasses class com.pulse.domain.**$$serializer { *; }
-keep,includedescriptorclasses class com.pulse.data.network.**$$serializer { *; }

# Keep Ktor / OkHttp service loaders and ContentNegotiation
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn kotlinx.atomicfu.**
-dontwarn org.slf4j.**
