# Protobuf
-shrinkunusedprotofields

# Commons-compress
-dontwarn com.github.luben.zstd.**

# WebView reflects into @JavascriptInterface methods.
-keepclassmembers class com.sukisu.nova.ui.component.background.DynamicWallpaperBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Shizuku user services are created reflectively by the Shizuku server in a
# separate app_process (classLoader.loadClass(name).getConstructor().newInstance()),
# so R8 sees no reference and strips the constructor and every method. Without
# the rule below the service process cannot instantiate, no binder is delivered,
# and bindUserService times out with an empty log.
-keep class com.sukisu.nova.data.shizuku.GhostlockUserService { *; }
-keep class com.sukisu.nova.shizuku.** { *; }
-keep interface com.sukisu.nova.shizuku.** { *; }
