# Zyntro Android ProGuard / R8 release keep rules
-keepattributes *Annotation*
-keepattributes Signature
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class com.it_nomads.fluttersecurestorage.** { *; }
-dontwarn javax.annotation.**
