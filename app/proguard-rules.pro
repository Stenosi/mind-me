# Keep file names and line numbers, so an error in the fast build can still be read.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Jsoup mentions annotation classes that are not shipped with it.
-dontwarn org.jspecify.annotations.**
-dontwarn javax.annotation.**

# Room, Media3, Coil and Google sign-in bring their own rules.

# The 3D viewer page calls these by name.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
