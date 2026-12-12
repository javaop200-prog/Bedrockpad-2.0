# Keep Kotlinx Serialization models & Shizuku IPC descriptors
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.bedrockpad.overlay.model.** { *; }
-keep class dev.rikka.shizuku.** { *; }
-keep class rikka.shizuku.Shizuku {
    private static rikka.shizuku.ShizukuRemoteProcess newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}
