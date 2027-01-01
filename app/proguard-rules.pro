# VoiceInteractionService & Session components
-keep class com.deeptanil.textgrabber.assistant.AssistantInteractionService { *; }
-keep class com.deeptanil.textgrabber.assistant.AssistantSessionService { *; }
-keep class com.deeptanil.textgrabber.assistant.AssistantSession { *; }

# WorkManager Worker
-keep class com.deeptanil.textgrabber.updater.UpdateCheckWorker { *; }

# ML Kit Text Recognition
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-keepclassmembers class * {
    @com.google.android.gms.common.annotation.KeepName *;
}
