# Keep Kotlinx Serialization models & Shizuku IPC descriptors
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.bedrockpad.overlay.model.** { *; }
-keep class dev.rikka.shizuku.** { *; }
