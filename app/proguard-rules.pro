# WebView JS bridge used by HiddenSectionHost / SectionBridge
-keepattributes JavascriptInterface,Annotation
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class dev.vtoppp.vtop.ui.section.HiddenSectionHost$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Strip verbose and debug android.util.Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Compile-only ErrorProne annotations referenced by Tink / androidx.security.crypto
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
