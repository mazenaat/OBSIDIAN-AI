# OBSIDIAN AI

An Android-native hybrid assistant project scaffold.

## Included in this first commit
- Kotlin + Jetpack Compose application shell.
- Accessibility service declaration and a deliberately non-acting service scaffold.
- Basic local command classification scaffold.
- GitHub Actions workflow to build and upload a debug APK.

## Not implemented yet
Voice input/output, screen capture (MediaProjection), cloud model integration, secure credential handling, persistent memory, multi-step planning, and the permission-aware action execution engine are not implemented in this starter.

## Build
GitHub Actions runs on pushes to `main`. Open the Actions tab and download the `obsidian-ai-debug-apk` artifact from a successful run.

## Safety
Never commit API keys, passwords, tokens, or private user data. Accessibility and screen-capture features must be opt-in and clearly controlled by the device owner.
