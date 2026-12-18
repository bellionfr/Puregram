# Puregram ProGuard / R8 rules

# Keep TDLib JNI bindings and TdApi classes intact
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**
