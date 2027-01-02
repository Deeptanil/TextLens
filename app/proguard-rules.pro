# VoiceInteractionService & Session components
-keep class com.deeptanil.textgrabber.assistant.AssistantInteractionService { *; }
-keep class com.deeptanil.textgrabber.assistant.AssistantSessionService { *; }
-keep class com.deeptanil.textgrabber.assistant.AssistantSession { *; }
-keep class com.deeptanil.textgrabber.assistant.AssistantRecognitionService { *; }
-keep class com.deeptanil.textgrabber.capture.TextGrabTileService { *; }
-keep class com.deeptanil.textgrabber.capture.ScreenCaptureService { *; }
-keep class com.deeptanil.textgrabber.capture.TextLensWidgetProvider { *; }
-keep class com.deeptanil.textgrabber.capture.TextLensMiniWidgetProvider { *; }

# WorkManager Worker
-keep class com.deeptanil.textgrabber.updater.UpdateCheckWorker { *; }

# ML Kit Text Recognition
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-keepclassmembers class * {
    @com.google.android.gms.common.annotation.KeepName *;
}
