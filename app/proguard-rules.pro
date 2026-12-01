-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlinx.serialization.json.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,includedescriptorclasses class com.devpulse.data.remote.dto.** { *; }
-dontwarn okhttp3.**
-dontwarn retrofit2.**
