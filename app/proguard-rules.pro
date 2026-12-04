-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-repackageclasses ''
-allowaccessmodification

-dontwarn androidx.media3.**

-keep class * extends androidx.room3.RoomDatabase
-keep @androidx.room3.Entity class *
-dontwarn androidx.room3.paging.**

-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context,androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context,androidx.work.WorkerParameters);
}

-keep class com.frameout.codecpack.FfmpegBridge { *; }
-keepclassmembers class com.frameout.codecpack.FfmpegBridge {
    native <methods>;
}

-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

-dontwarn kotlinx.serialization.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNull(...);
    public static void checkNotNullParameter(...);
    public static void checkNotNullExpressionValue(...);
    public static void checkParameterIsNotNull(...);
    public static void checkExpressionValueIsNotNull(...);
}

-keepclasseswithmembers,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.google.** { *; }
-keep interface com.google.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.common.internal.** { *; }
-keep class com.google.mlkit.vision.pose.** { *; }
-keep class com.google.mlkit.vision.objects.** { *; }
-keep class com.google.android.libraries.vision.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_pose.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_object_detection.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.mlkit.vision.common.** { *; }
-keep class com.google.android.odml.image.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class com.google.firebase.components.** { *; }
-keep class com.google.android.libraries.** { *; }
-keep class com.google.android.apps.** { *; }
-keep class com.google.mediapipe.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.vision.** { *; }
-keep class com.google.android.gms.tflite.** { *; }
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.libraries.**
-dontwarn com.google.android.apps.**
-keep class com.googlecode.tesseract.android.** { *; }
-dontwarn com.googlecode.tesseract.android.**

-keep class com.frameout.app.security.NativeGuard {
    native <methods>;
}
