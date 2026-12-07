# Free AI Hub for Android

Android chat app built with Kotlin + Jetpack Compose. The interface uses a dark One UI-inspired layout with translucent, rounded Liquid Glass-style panels.

## Features
- Model picker: DeepSeek, Qwen, Llama, Gemma and **Auto Free**.
- OpenRouter-compatible chat completions API.
- API key stored locally using AndroidX Security Crypto encrypted preferences.
- Model label on each assistant response.
- GitHub Actions workflow builds a debug APK.

## Important: free model availability
The **Auto Free** option uses OpenRouter's `openrouter/free` router and chooses a currently available free model. Free models have rate limits and availability can change.

The DeepSeek, Qwen and Llama entries are presets, not a promise that those providers currently offer a free route. If a selected route is no longer free or has been removed, the provider may reject the request. Check the current catalogue before relying on a specific model.

OpenRouter's free-tier limits and model catalogue are controlled by OpenRouter, not by this app. A provider may change limits, require verification, or temporarily have no capacity.

## Setup
1. Create an OpenRouter account and an API key in its dashboard.
2. Install the app and open Settings.
3. Paste your key and save it.
4. Choose **Auto Free** for automatic selection from the currently available free models, or try a specific model preset.

Do not share your API key or commit it to GitHub. The app does not contain a bundled key.

## Build
Open this repository in Android Studio and run the app, or use GitHub Actions:
1. Open **Actions**.
2. Run **Build Android APK**.
3. Download the `app-debug` artifact after the workflow completes.

## Project
- Package: `com.freeaihub`
- Minimum Android: 8.0 (API 26)
- Target SDK: 35
