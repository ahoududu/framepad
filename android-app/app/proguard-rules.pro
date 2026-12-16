# 1. Kotlin Serialization runtime, companion $serializer, and all com.framepad models/enums
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keepclasseswithmembers,includedescriptorclasses class com.framepad.** {
    public *;
    synthetic *;
}
-keep,includedescriptorclasses @kotlinx.serialization.Serializable class com.framepad.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.framepad.** { *; }
-keepclassmembers enum com.framepad.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 2. Keep Manifest-registered Android components
-keep public class * extends android.app.Application
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.appwidget.AppWidgetProvider

# 3. OkHttp / Conscrypt optional platform reflection warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
-dontwarn com.google.zxing.**
