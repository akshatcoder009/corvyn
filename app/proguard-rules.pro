-keepattributes *Annotation*
-keepclassmembers class * extends android.content.BroadcastReceiver {
    public void onReceive(android.content.Context, android.content.Intent);
}
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
