# AI Signal Pro

A futuristic dark-themed Android trading analysis application built with **Kotlin**, **Jetpack Compose**, **Firebase Authentication (Google Sign-In)**, **Cloud Firestore**, and **Firebase AI Logic (Gemini)**.

> **Important Disclaimer**: AI Signal Pro provides technical telemetry and probabilistic next-candle analysis only. It never guarantees 90% or 100% accuracy, never fabricates live market candles or prediction results, and does not execute live trades.

## Architecture Overview

- **UI Layer (`app/src/main/java/com/example/ui/`)**:
  - `MainActivity.kt` initializes Firebase App Check (`configureAppCheck(this, intent)`) before `setContent`.
  - `AppNavigation.kt` gates all screens behind Google Sign-In (`CredentialManager` + `GetSignInWithGoogleOption`), scopes `TradingViewModel` per user UID, and adapts between `NavigationBar` (phones) and `NavigationRail` (tablets/foldables).
  - `MarketDashboardScreen.kt`: Live quotes & interactive Canvas candlestick chart (EMA 9/21/50, Bollinger Bands, Support/Resistance, RSI-14, MACD) + AI Next-Candle Prediction (`UP` / `DOWN` / `WAIT`).
  - `ScreenAnalyzerScreen.kt`: Photo Picker screenshot upload (`PickVisualMedia`) and explicit-consent Android `MediaProjection` single-frame screen capture (`ScreenCaptureService`) analyzed with Gemini Vision.
  - `AccuracyScreen.kt`: Measures real historical accuracy strictly from `COMPLETED` predictions verified against closed candles, segmented by market pair and timeframe.
  - `AdminPanelScreen.kt`: Owner-only Super Admin dashboard (`usareelusareel@gmail.com`) for app branding, colors, feature flags, timeframes, market/AI config, user block/tier management, announcements, and platform-wide accuracy audit.
- **Data & AI Layer**:
  - `MarketDataRepository.kt`: Fetches live OHLCV candles from Binance/Kraken/Coinbase (Crypto) and Yahoo Finance (Forex), or routes through an admin-configured secure backend proxy (`backend/server.js`).
  - `TechnicalAnalyzer.kt`: Computes RSI(14), MACD(12,26,9), EMA 9/21/50, Bollinger Bands(20,2), ATR(14), Support/Resistance pivots, and candlestick patterns.
  - `AiSignalService.kt`: Calls `Firebase.ai.generativeModel` (`gemini-4-hydrogen` with `ThinkingLevel.LOW` and automatic `gemini-3.5-flash-lite` fallback) with strict `Schema.obj` JSON output.
  - `FirestoreRepository.kt`: Uses the provisioned named database (`R.string.firestore_database_id`) and enforces 1:1 parity with `firestore.rules`.

## Database Schema (`firestore.rules` & `firebase-blueprint.json`)

- `/users/{userId}`: User profile, role (`user` | `owner`), tier (`FREE` | `PREMIUM`), `blocked` status, daily signal quota counters.
- `/app_config/global`: Owner-writable global configuration (branding, accent color, feature flags, enabled timeframes, market provider, AI model settings, free tier limits).
- `/announcements/{announcementId}`: Owner-managed announcements shown in the dashboard.
- `/predictions/{predictionId}`: Saved predictions with `status` (`PENDING` | `COMPLETED` | `VISION_ONLY`), `actualOutcome`, `actualClosePrice`, and `outcomeCorrect`.

## Optional Secure Backend Proxy (`/backend`)

To use commercial Forex/Crypto APIs (e.g., Twelve Data) without embedding any secret API keys in the Android APK:

1. `cd backend && npm install`
2. Copy `backend/.env.example` to `backend/.env` and set `TWELVE_DATA_API_KEY`.
3. Deploy `backend/server.js` to Cloud Run or a Node.js host (`npm start`).
4. In the app's **Super Admin Panel -> Features & AI**, set `Backend Proxy URL` and switch providers to `CUSTOM_PROXY`.

## Android APK Build Instructions

```bash
# Debug APK
./gradlew :app:assembleDebug

# Release APK (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
./gradlew :app:assembleRelease
```
