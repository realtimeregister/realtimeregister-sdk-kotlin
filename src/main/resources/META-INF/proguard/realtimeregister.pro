# R8 and ProGuard rules for com.realtimeregister:realtimeregister-kotlin, applied to a consumer's build from the
# jar (META-INF/proguard). The client reads and writes its models by reflection - moshi over
# kotlin-reflect - so a shrinker must keep the models whole: their classes, constructors and
# fields under the names the json uses, the enums' constants, and the kotlin metadata
# kotlin-reflect reads them through.
-keep class com.realtimeregister.kotlin.models.** { *; }
-keepclassmembers enum com.realtimeregister.kotlin.models.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class kotlin.Metadata { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
