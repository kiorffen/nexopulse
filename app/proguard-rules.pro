# Shizuku 反射与 Binder 保留规则（防止 R8 混淆导致 Shizuku.newProcess 失效）
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keepclassmembers class rikka.shizuku.Shizuku {
    private static rikka.shizuku.ShizukuRemoteProcess newProcess(...);
}
