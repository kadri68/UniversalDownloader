# Proguard rules for UniversalDownloader
-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
