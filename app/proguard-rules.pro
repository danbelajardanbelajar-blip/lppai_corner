# Pertahankan metode JavascriptInterface untuk komunikasi WebView Portal
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Pertahankan model kotlinx.serialization
-keepattributes Signature, InnerClasses, EnclosingMethod
-keep,includedescriptorclasses class id.my.lppai.corner.**$$serializer { *; }
-keepclassmembers class id.my.lppai.corner.** {
    *** Companion;
}
