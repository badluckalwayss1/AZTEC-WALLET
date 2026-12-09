# AZKTEK Browser (Android)

A standalone Android browser starter using the Chromium engine provided by Android System WebView. It is kept in its own directory so it does not overwrite the AZKTEK crypto app.

## Current source features
- Kotlin + Jetpack Compose interface with AZKTEK black-and-gold styling.
- Chromium-based Android WebView for real web pages.
- Address bar: opens HTTP(S) URLs or searches the selected provider.
- Search provider selector: Google, Bing and DuckDuckGo.
- Back, forward and reload controls.
- Basic WebView hardening: Safe Browsing, file/content access disabled, mixed content blocked, and only HTTP(S) navigation allowed by the app's URL handler.
- AI assistant UI backed by a server endpoint; no provider secret is embedded in the APK.

## Build
Open this `azktek-browser` directory in Android Studio (Hedgehog or newer), use JDK 17, and let Gradle sync. Build the debug APK from the Android Studio Build menu or run `gradle :app:assembleDebug` where Gradle is installed.

Application ID: `com.azktek.browser`  
Minimum Android: API 24  
Target SDK: 35

## Important engine note
This is a Chromium-based browser using Android System WebView. It is not a separately maintained Chromium fork. WebView updates are delivered by the Android system/browser provider. Shipping a full custom Chromium fork would require a much larger build, security-update and maintenance pipeline.

## AI setup
The app calls the backend endpoint configured by `AI_API_BASE_URL` at build time. Leave it empty to keep the assistant safely unavailable rather than pretending it is connected. Never put an AI provider API key in the Android app.

Backend example is in `server/`. Set `OPENAI_API_KEY` and `AI_MODEL` in the server environment, configure a public HTTPS URL, then set the Android Gradle property `AI_API_BASE_URL` to that URL (for example `https://api.example.com`). Add authentication, rate limiting, abuse controls, privacy disclosures and monitoring before public deployment.

## Current limitations
This is an initial source-code foundation, not a release-ready browser. It does not yet include multi-tab management, bookmarks/history persistence, password autofill, extension support, cross-device sync, built-in ad/tracker filtering, downloads UI, parental controls or production AI backend hosting. These should be added and security-tested before release.
