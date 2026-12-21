# OBSIDIAN AI

Android-native personal assistant for Android 15, built with Kotlin and Jetpack Compose.

## Project status

This repository currently contains an early application scaffold, not a complete assistant.

## Intended architecture

- Offline-first command handling and local storage.
- Optional cloud reasoning when connectivity is available.
- Explicit, user-controlled voice input and spoken responses.
- Screen understanding only after clear user consent.
- Assistive interaction through Android's user-enabled accessibility service, within Android platform and distribution policies.
- Screen capture only through the system MediaProjection consent flow and required foreground service.
- Confirmation gates for consequential actions such as sending, purchasing, deleting, or changing security settings.

## Current implementation

- Compose starter interface.
- Android manifest and accessibility-service declaration.
- Local command router scaffold.
- GitHub Actions debug APK workflow.

## Not implemented or verified yet

A production local language model, cloud model provider, robust offline speech model, persistent memory, MediaProjection capture pipeline, task planner, full interaction engine, end-to-end tests, and device testing are not yet complete.

## Build

Pushes to `main` are configured to run the Android CI workflow. A successful run should publish an `obsidian-ai-debug-apk` artifact.

## Security

Do not commit API keys, passwords, access tokens, personal data, or private screenshots. Use runtime user consent for microphone, accessibility, and screen-capture capabilities. Never treat a successful compilation as proof that a feature works.
