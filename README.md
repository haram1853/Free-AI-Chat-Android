# AI Hub for Android

Android chat app built with Kotlin + Jetpack Compose. Dark One UI-inspired interface with translucent Liquid Glass-style panels and a multi-model team chat.

## Features
- Live catalogue of up to 20 free text models from the AI Hub gateway.
- Choose multiple models to form a team.
- Sequential collaboration: each model receives the earlier models' answers.
- Availability check through the gateway.
- The Android app does **not** ask users for an OpenRouter API key. It stores only the gateway URL.

## Important
The gateway must be deployed and configured by the project owner. The owner adds their OpenRouter API key as a secret named `OPENROUTER_API_KEY` in the hosting dashboard. The key is never committed to this repository and is never embedded in the APK.

Free model availability, rate limits and provider capacity are controlled by OpenRouter. A free hosting plan may sleep when idle and cold-start. The shared gateway has basic per-IP rate limiting; it is a starter deployment, not intended for unrestricted public traffic.

## Deploy the gateway
1. Open this repository in Render and create a new **Blueprint** from `render.yaml`.
2. Open the created service's Environment settings.
3. Add `OPENROUTER_API_KEY` as a secret (do not put the key in GitHub files or in chat).
4. Deploy and open `https://YOUR-SERVICE.onrender.com/health`.
5. When it returns `configured: true`, copy the service URL.
6. In the Android app, open Settings and paste that URL into **Server URL**.

See [backend/README.md](backend/README.md) for deployment details and API routes.

## Build APK
Open **Actions → Build Android APK**, wait for the workflow to complete, then download the `app-debug` artifact.

## Project
- Package: `com.freeaihub`
- Minimum Android: 8.0 (API 26)
- Target SDK: 35
