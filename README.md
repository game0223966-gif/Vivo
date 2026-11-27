# Vivo Android AI Assistant

Kotlin Android app using Gemini 2.5 Flash REST API, Android SpeechRecognizer, TextToSpeech and an opt-in AccessibilityService.

## Requirements
- JDK 17
- Android SDK Platform 35 and Build Tools 35.0.0
- Gradle 8.9

## Build
From the project root:

```bash
gradle --no-daemon assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Setup
1. Install the APK and open Vivo.
2. Open Settings and paste a Google AI Studio Gemini API key.
3. Grant microphone permission. Grant Contacts and Phone only if you need those features.
4. Enable Vivo Accessibility in Android Accessibility settings if you want screen reading, click, scroll, Back and Home actions.
5. Tap the orb and speak, or type a request.

## Safety and limitations
- The app asks for confirmation before call, WhatsApp draft, app launch, YouTube search and accessibility actions.
- WhatsApp opens a prefilled chat/draft. The user must review and press Send; the app does not auto-send messages.
- Direct calls use ACTION_CALL only after Android permission is granted; otherwise the dialer opens.
- Speech recognition requests `hi-IN`; English recognition availability depends on the installed speech recognition provider. Typed English works and Gemini is instructed to mirror the user's language.
- TTS requests the Hindi (India) voice. The actual voice depends on installed Android TTS engines and voice packs; Android does not guarantee a particular female voice.
- Overlay permission is exposed in Settings but this starter does not draw a floating overlay.
- API keys stored in SharedPreferences are not secure against a rooted/compromised device or APK reverse engineering. Do not publish an APK containing a personal key. For public release, move Gemini calls to a server-side proxy and apply quotas.
- Accessibility access is powerful. Enable it only if you trust the app and review Android's disclosure screen.
