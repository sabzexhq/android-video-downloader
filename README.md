# دانلودر ویدیو — Video Downloader (Android)

Free video/photo downloader for Android 7+ (minSdk 24, targetSdk 35).
Paste a link → resolve → pick quality → download to the public Downloads folder.

## Build

Prerequisites: JDK 17, Android SDK with platform 35 + build-tools 35.0.0.

```bash
export JAVA_HOME=$HOME/opt/jdk17
export PATH=$JAVA_HOME/bin:$PATH
# First run only: generate the wrapper (or use the installed Gradle 8.11.1)
gradle wrapper --gradle-version 8.11.1
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` must point at the SDK (`sdk.dir=/home/hatch/android-sdk`).
`~/.gradle/gradle.properties` holds the egress proxy settings (never committed).

> **Build environment note (2026-12-08):** on the current VM the Gradle build
> cannot run yet — the sandbox blocks outgoing TCP from Java processes
> (`other_tcp: Deny`), which breaks Gradle's daemon protocol
> (`Could not receive a message from the daemon`). The fix is a one-click
> setting: Muse settings → Permissions → Direct network protocols → switch
> `other_tcp` from Deny to Ask, then re-run `./gradlew assembleDebug`.
> Everything else (SDK, JDK, Gradle, proxy, project code) is verified ready.
> Do not work around this by renaming/copying the JDK — use the setting.

## Stack (one-line reasons)

| Area | Choice | Why |
|---|---|---|
| UI | Jetpack Compose + Material 3, BOM 2024.09.00 | Declarative UI, M3 Expressive tokens from the design spec |
| DI | Koin 3.5.6 | No annotation processing; simplest graph for a small app |
| Networking | Retrofit 2.11.0 + OkHttp 4.12.0 + kotlinx-serialization | Type-safe API layer; OkHttp streams the download bytes |
| Images | Coil 2.7.0 | Compose-native, tiny |
| Downloads | WorkManager 2.9.0 foreground CoroutineWorker + OkHttp | Survives app kill, progress + retry, Wi-Fi-only constraint |
| History | Room 2.6.1 | Compile-time-checked queries, Flow-driven UI |
| Settings | DataStore Preferences 1.1.1 | Async, Flow-based; holds ad-free flags |
| Crash reporting | Sentry Android 7.20.0 | Free tier; off until a DSN is set |
| Ads | **Adivery SDK 4.10.0** (NOT AdMob) | Iranian ad network, per the brief |
| IAP | Play Billing Library 7.0.0 (billing-ktx) | One-time `remove_ads` product |

Versions pinned in `gradle/libs.versions.toml` (AGP 8.7.3, Gradle 8.11.1,
Kotlin 2.0.21, Compose BOM 2024.09.00).

## Resolvers (tried SEQUENTIALLY, never in parallel)

1. **AllDL — PRIMARY.** `GET https://freeapi.pro/api/alldl?url=<encoded>`, no key.
   One-line reason: it is the only candidate that is simultaneously keyless,
   account-free, publicly documented, live, covers YouTube plus all the major
   social platforms, and returns quality variants plus a separate MP3 audio
   link in a single GET.
2. **btch-downloader — fallback 1.** `GET https://backend1.tioo.eu.org/{endpoint}?url=<encoded>`
   (endpoints reverse-engineered from the official SDK source, PyPI
   btch-downloader 6.0.38: `ttdl`, `igdl`, `twitter`, `youtube`, `fbdown`, …;
   generic `aio` is unmaintained in the SDK and used only as a last resort
   inside this resolver). Response shapes are parsed leniently — the backend
   is undocumented, so if it changes shape this resolver degrades gracefully
   and the chain falls through.
3. **Cobalt (self-hosted) — fallback 2.** `POST {baseUrl}/` with
   `{url, videoQuality, audioFormat}`. Skipped when no base URL is configured
   (set it in Settings → Cobalt server URL). The public api.cobalt.tools
   instance is NOT used (forbidden by its docs; YouTube disabled there).

## Going live — what the user must fill in

- **Adivery App ID + placement IDs:** demo IDs are in the app now
  (`ads/AdConfig.kt`, App ID in `app/build.gradle.kts` → `ADIVERY_APP_ID`).
  Create a free publisher account at accounts.yektanet.com, create the app +
  banner / interstitial / rewarded / AppOpen placements, and replace the demo
  UUIDs with the real ones. Demo IDs serve test ads and earn nothing.
- **Sentry DSN:** empty = crash reporting off. Set `SENTRY_DSN` in
  `app/build.gradle.kts` (`buildConfigField`) to enable it.
- **IAP product `remove_ads`:** create a one-time in-app product with product
  ID `remove_ads` in Play Console, activate it, add license testers. Until
  then the paywall stays hidden and the app runs ads-on; everything degrades
  gracefully (no crash, downloads never blocked).
- **Cobalt (optional):** self-host an instance and paste its URL in Settings
  to enable fallback 2.

## Design

Green Material 3 palette (light + dark, exact hex in `ui/theme/Color.kt`),
Vazirmatn variable font bundled in `res/font/`, full Persian strings in
`res/values-fa/strings.xml` (English in `res/values/`), RTL, 3 bottom-nav
screens (Home / Downloads / Settings), quality-picker bottom sheet, history
with swipe actions + undo, 3-page onboarding. Full spec:
`research/ui-ux.md`.

## Known limits

- Resolved CDN links are short-lived: resume re-resolves the source link and
  picks the same quality label; if the resolver returns different qualities,
  resume falls back to the best video.
- Download pause keeps the partial `.part` file in the app cache; a resume
  uses HTTP Range when the host supports it, otherwise restarts.
- AllDL / btch are free third-party services with no SLA; if either adds a
  key or disappears, the chain falls through to the next resolver and the
  user sees a plain error message.
- Downloading from some platforms may violate their ToS; that is a product /
  listing risk, not a code one.
- Adivery SDK 4.10.0 is resolved from Maven Central; if it ever stops
  resolving there, add the custom Maven repository block from
  https://docs.adivery.com/android («افزودن کتاب‌خانه‌ی ادیوری به پروژه»)
  to `settings.gradle.kts`.
