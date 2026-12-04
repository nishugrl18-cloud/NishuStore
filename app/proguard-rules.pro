-optimizationpasses 5
-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses
-verbose
-keepattributes *Annotation*
-keepclassmembers class com.nishustore.app.MainActivity$AndroidBridge {
    @android.webkit.JavascriptInterface <methods>;
}
