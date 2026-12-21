# OBSIDIAN AI

Android-native personal assistant for Android 15, built with Kotlin and Jetpack Compose.

## Project status

Active development. This is an early functional build, not yet a complete personal AI assistant.

## Intended architecture

- Offline-first command handling and local storage.
- Optional cloud reasoning when a provider endpoint and credentials are configured.
- Explicit, user-controlled voice input and spoken responses.
- Screen understanding only after clear user consent.
- Assistive interaction through Android's user-enabled accessibility service, within Android platform and distribution policies.
- Screen capture only through the system MediaProjection consent flow and required foreground service.
- Confirmation gates for consequential actions such as sending, purchasing, deleting, or changing security settings.

## Implemented

- Kotlin and Jetpack Compose dark interface.
- Speech input through Android's recognition interface, with offline recognition requested where supported (not guaranteed).
- Text-to-speech responses using the device's installed voice.
- Offline commands to open Android Settings, Wi-Fi, Bluetooth, Sound, and Accessibility settings.
- Offline launch commands for WhatsApp, YouTube, Chrome, Gmail, Maps, Play Store, and Calculator when installed.
- User-triggered Back, Home, Notifications, and Quick Settings navigation through the accessibility service after the user enables it in Android settings.
- Local user-controlled memory stored in app-private SharedPreferences, with a two-step confirmation before clearing all entries.
- GitHub Actions debug APK build and artifact upload.

## Not implemented or verified yet

A production local language model, cloud model provider integration, robust offline speech model, screen reading/understanding, MediaProjection capture pipeline, task planner, full interaction engine, automated unit/instrumentation coverage, and physical-device testing are not complete.

## Build

Pushes to `main` trigger the Android CI workflow. A successful run publishes an `obsidian-ai-debug-apk` artifact.

## Security and privacy

Local memory is stored in the app's private storage and is not uploaded by the memory component. It is not encrypted independently of Android's app sandbox. Do not commit API keys, passwords, access tokens, personal data, or private screenshots. Accessibility must be enabled manually by the user. Never treat a successful compilation as proof that a feature works on a physical device.
