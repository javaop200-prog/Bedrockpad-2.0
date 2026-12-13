# Keep Kotlinx Serialization models, Shizuku IPC, and ShizukuInputDaemon
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.bedrockpad.overlay.model.** { *; }
-keep class com.bedrockpad.overlay.input.ShizukuInputDaemon {
    public static void main(java.lang.String[]);
}
-keep class dev.rikka.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }
-keep class rikka.shizuku.Shizuku {
    private static rikka.shizuku.ShizukuRemoteProcess newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}
