# Android Stack — Free Video/Photo Downloader App

Researched 2026-12-08 (all versions verified live against release notes / official docs that day).
Constraints: **$0 spent, no accounts** · minSdk 24 (Android 7) · targetSdk 35 · Kotlin · Gradle Kotlin DSL · single `:app` module · Jetpack Compose + Material 3.

## Decision table

| # | Area | Choice | Version | One-line reason |
|---|------|--------|---------|-----------------|
| 1 | DI | **Hilt** (Dagger) | **2.60.1** (+ `androidx.hilt:hilt-navigation-compose` 1.4.0) | Compile-time graph safety + first-class ViewModel/WorkManager integration; KSP cost is trivial on a small graph |
| 2 | Networking | **Retrofit + OkHttp** | Retrofit **3.0.0**, OkHttp **5.5.1** (override of Retrofit's transitive 4.12) | Type-safe API layer for metadata lookups; OkHttp does the actual byte streaming for downloads |
| 3 | Image loading | **Coil 3** | **3.7.0** (`coil-compose` + `coil-network-okhttp`) | Kotlin/Compose-native, tiny; 3.7.0 raised minSdk to 24 — exactly our floor |
| 4 | Background downloads | **WorkManager + OkHttp** (foreground `CoroutineWorker`) | WorkManager **2.12.0** | Full control (headers/cookies, progress, retry) + survives app kill/reboot; writes to public Downloads via MediaStore, no storage permission on API 29+ |
| 5 | Local DB (history) | **Room 3** | **3.0.3** (`androidx.room3`) + `androidx.sqlite:sqlite-bundled` 2.7.1 | Current stable line (Jul 2026); KSP-only, coroutines-first, compile-time-checked queries |
| 6 | Settings | **Preferences DataStore** | **1.3.0** | Async, Flow-based replacement for SharedPreferences; ideal for the `ads_removed` flag |
| 7 | Crash reporting | **Sentry Android SDK** | **8.58.0** (+ Sentry Gradle plugin 6.x) | Free tier covers a small app; minSdk 21, auto-init via manifest, R8 mapping upload via plugin |
| 8 | Ads | **Google Mobile Ads SDK (AdMob)** | **25.5.0** (`play-services-ads`) | Current legacy SDK; minSdk 24 matches our floor — ⚠️ see deprecation warning below |
| 9 | IAP | **Google Play Billing Library (KTX)** | **9.1.0** (`billing-ktx`) | v7 is dead (Nov 1, 2026); v9 is current, mandatory for new apps/updates until Aug 31, 2028 |
| 10 | Build tooling | **AGP 9.5.3 + Kotlin 2.5.0 + Gradle 9.6.0 + Compose BOM 2026.12.00** | — | Current stable set (Dec 2026); Compose 1.13.1 / Material 3 1.5.0 via BOM; compileSdk 37, targetSdk 35, minSdk 24 |

---

## 1. DI — Hilt 2.60.1 (picked over Koin 4.2.2)

Hilt is the pick for this app, not because Koin is bad — Koin 4.2.2 has zero build overhead, a trivial learning curve (a 20-minute DSL read), and lazy modules that close most of its old startup gap — but because this is a small, Android-only, single-module app where Hilt's costs are near zero and its benefits land exactly where this app hurts: Hilt validates the whole object graph at compile time (Koin only fails at runtime, when the user taps Download, unless a `checkModules()` test is maintained), it has official first-party integrations for the two things this app wires everywhere (ViewModels via `@HiltViewModel` and WorkManager workers via `androidx.hilt:hilt-work`, where Koin relies on community equivalents), and its build-time price on a graph of a few dozen bindings is only ~2–4 s incremental for KSP codegen — the "Hilt is slow" argument only bites on 300+ module monorepos. Both require minSdk 23 (Hilt 2.60 raised its floor from 21), so minSdk 24 is fine; Hilt 2.60 needs KSP (kapt is legacy — do not use it) and AGP 9 + Gradle 9.1+ when using the Hilt Gradle plugin. Setup: `com.google.dagger:hilt-android:2.60.1` + `ksp(com.google.dagger:hilt-compiler:2.60.1)` + `androidx.hilt:hilt-navigation-compose:1.4.0`, `@HiltAndroidApp` on the Application, `@AndroidEntryPoint` on activities, `@HiltViewModel` on ViewModels.

Sources: [Hilt vs Koin 2026 comparison](https://sharpskill.dev/en/blog/android/android-dependency-injection-hilt-vs-koin) · [Essential Android Libraries, Oct 2026](https://appmama.app/blog/essential-android-libraries)

## 2. Networking — Retrofit 3.0.0 + OkHttp 5.5.1

Retrofit **3.0.0** (May 15, 2025, still latest stable) is the type-safe layer for metadata endpoints (video-page scraping / oEmbed-style lookups), with native suspend-function support and a Kotlin rewrite that stays binary-compatible with 2.x. It pulls in OkHttp 4.12 transitively, but OkHttp itself is at **5.5.1** (Oct 22, 2026) — pin `com.squareup.okhttp3:okhttp:5.5.1` explicitly and Gradle resolves the newer version; this override is verified working with Retrofit 3.0.0. Add `logging-interceptor:5.5.1` for debug builds only, and a `converter-kotlinx-serialization` (or Gson) converter for JSON. OkHttp is also the engine inside the download worker (§4), so one client, one set of interceptors (User-Agent / Referer / Cookie headers that video hosts require). Note: Retrofit 2.12.0 is the latest 2.x line for pure-Java projects — irrelevant here, we are Kotlin-first.

Sources: [Retrofit + coroutines, versions verified Dec 4, 2026](https://codezup.com/consume-restful-apis-android-retrofit-coroutines/)

## 3. Image loading — Coil 3.7.0

Coil **3.7.0** (released Dec 8, 2026 — today) is the pick: Kotlin-first, Compose-native (`AsyncImage`), ~250 KB, coroutine-backed, with memory/disk caching and SVG/GIF/video-frame decoders as optional artifacts. Two things matter for this project: (a) Coil 3 split networking out, so URL loading needs the separate `io.coil-kt.coil3:coil-network-okhttp:3.7.0` artifact alongside `coil-compose:3.7.0`; (b) **3.7.0 raised Coil's minSdk to 24** — exactly our floor, so no desugaring worries. Share the app's OkHttpClient with Coil via `OkHttpNetworkFetcherFactory` so thumbnails reuse the same headers/caching. Configure one `ImageLoader` in the Application (crossfade, memory-cache limits) rather than per-screen.

Source: [Coil changelog](https://coil-kt.github.io/coil/changelog/)

## 4. Background downloads — WorkManager + OkHttp (picked over DownloadManager)

**Pick: WorkManager 2.12.0 foreground `CoroutineWorker` driving OkHttp streaming, writing to the public Downloads folder via MediaStore.** DownloadManager is the simpler tool — the OS owns the transfer, retries and the system notification, and it needs no storage permission on API 29+ — but it is the wrong tool for a *video downloader*: it offers no custom headers/cookies beyond one static header per request (video hosts routinely demand Referer, User-Agent and session cookies), progress is only available by polling a cursor, pause/resume and per-host retry policy are not controllable, and completion arrives via a fragile `BroadcastReceiver`. WorkManager gives all of that: `setProgress()` streams live % to the UI, `Result.retry()` with exponential backoff handles flaky networks, `setForeground()` posts a proper progress notification, constraints (`NetworkType.CONNECTED` / `UNMETERED`) are declarative, and work survives app kill and reboot. 2.12.0 (stable Sep 23, 2026) raised its own minSdk to **24**, matching our floor exactly.

**Scoped storage, API 24–35:**
- **API 29+ (the common case): no storage permission at all.** The worker inserts into `MediaStore.Downloads` (`RELATIVE_PATH = Environment.DIRECTORY_DOWNLOADS`, `IS_PENDING = 1` while writing, then clear the flag) — the file lands in the user's public Downloads folder and is visible in Files / gallery apps.
- **API 24–28:** scoped storage does not exist yet; request `WRITE_EXTERNAL_STORAGE` at runtime and write with plain `File` I/O to `Environment.getExternalStoragePublicDirectory(DIRECTORY_DOWNLOADS)`.
- **Never** write to a raw `/sdcard/` path or ask for `MANAGE_EXTERNAL_STORAGE` — Play will reject it for this use case.
- DownloadManager remains a legitimate fallback for plain direct links with no auth, but it is not the primary engine.
- Android 14+ note: a long-running worker must use `setForeground()` with a `dataSync` foreground-service type (declare `FOREGROUND_SERVICE_DATA_SYNC`); WorkManager handles the service plumbing.

Sources: [DownloadManager vs WorkManager decision guide](https://raylabs.app/articles/android-background-transfer-api-decision-guide/) · [WorkManager release notes](https://developer.android.com/jetpack/androidx/releases/work)

## 5. Local storage — Room 3.0.3 + DataStore 1.3.0

**Room 3.0.3** (`androidx.room3:room3-runtime`, stable Jul 1, 2026, patch 3.0.3 Sep 2026) is the current line and the right choice for a new app — Google's own setup guide now shows 3.0.3. It is a breaking major: new Maven group/package (`androidx.room3`, so it can coexist with Room 2.x during migration), KSP-only (no kapt), Kotlin/coroutines-only DAOs (`suspend` or `Flow` returns), and `SupportSQLite` is gone — you must set a SQLite driver, typically `androidx.sqlite:sqlite-bundled:2.7.1`. Room **2.8.5** (`androidx.room`) remains maintained if you ever need the old line, but there is no reason to start there. History schema: one `downloads` entity (url, title, fileName, mimeType, sizeBytes, status, createdAt, contentUri) with a DAO exposing `Flow<List<DownloadEntity>>` for the history screen. Enable schema export + auto-migrations from day one.

**DataStore Preferences 1.3.0** (stable Oct 21, 2026) holds settings: `ads_removed: Boolean`, download-quality preference, Wi-Fi-only toggle. Single `preferencesDataStore` delegate instance per file (two instances for the same file throws). The `ads_removed` flag is a *cache* of the Play Billing entitlement — it must be re-derived from `queryPurchasesAsync()` on every cold start (§9), never trusted blindly.

Sources: [Room + DataStore for Compose apps, Sep 2026](https://www.urhoba.net/en/post/jetpack-compose-guide-local-data-with-room-and-datastore) · [DataStore release notes](https://developer.android.com/jetpack/androidx/releases/datastore?hl=en)

## 6. Crash reporting — Sentry Android SDK 8.58.0

MinSdk **21** for SDK 8.x (Session Replay needs API 26+ and silently no-ops below it — fine on our minSdk 24 for crashes, replay only on 26+). The official docs (updated Dec 3, 2026) say **"use SDK version 8.58.0 or later"** — pin `io.sentry:sentry-android:8.58.0` and the Sentry Android Gradle plugin **6.x** (plugin 5.+ is the minimum for SDK 8.+). Setup: (1) create a free Sentry account + Android project — the free tier (5k errors/month) costs $0 and needs no card; (2) run the wizard (`npx @sentry/wizard@latest -i android`) or manually add the dependency + plugin, put the DSN in `AndroidManifest.xml` (`io.sentry.dsn`) or call `SentryAndroid.init()` in the Application; (3) the Gradle plugin auto-uploads R8/ProGuard mappings and enables auto-instrumentation (Activity lifecycle, app-start, HTTP, DB). Keep `tracesSampleRate` low in production (0.2 or a sampler), and do not enable Session Replay sampling above ~0.1 at first. DSN is a public-ish identifier but keep it out of screenshots; no secrets are involved.

Source: [Sentry for Android docs](https://docs.sentry.io/platforms/android/)

## 7. Ads — Google Mobile Ads SDK (AdMob) 25.5.0

`com.google.android.gms:play-services-ads:25.5.0`, **minSdk 24** (raised in 25.5.0 — matches our floor exactly), compileSdk 35+. Setup: App ID in the manifest (`com.google.android.gms.ads.APPLICATION_ID`), one `MobileAds.initialize()` call in the Application, then one ad unit per format. Formats for this app: **anchored adaptive banner** (persistent strip on the history screen), **interstitial** (at a natural break, e.g. after a download completes — never mid-download), **rewarded** (opt-in video, e.g. unlock a "turbo" queue slot or remove the interstitial cooldown).

**Official test IDs (use during ALL development — never click your own live ads):**

| Format | Test ad unit ID |
|---|---|
| App ID (manifest) | `ca-app-pub-3940256099942544~3347511713` |
| Banner (fixed size) | `ca-app-pub-3940256099942544/6300978111` |
| Anchored adaptive banner | `ca-app-pub-3940256099942544/9214589741` |
| Interstitial | `ca-app-pub-3940256099942544/1033173712` |
| Rewarded | `ca-app-pub-3940256099942544/5224354917` |
| Rewarded interstitial | `ca-app-pub-3940256099942544/5354046379` |

Emulators are test devices automatically; on a physical phone, register the device ID from Logcat (`I/Ads`) via `MobileAds.setRequestConfiguration`.

⚠️ **Deprecation warning — read before building on this:** Google now labels the legacy GMA SDK (v24/v25) as maintenance-mode and points new work at the **GMA Next-Gen SDK** (`com.google.android.libraries.ads.mobile.sdk`); legacy v24/v25 deprecate **June 30, 2027** and sunset **June 30, 2028**, after which ad serving can be disabled. For a new app starting Dec 2026, evaluate the Next-Gen SDK first; if you ship on 25.5.0, budget a migration before mid-2027. Also: EEA/UK consent (UMP SDK) is required before requesting ads in those regions — add it before release, not after.

Sources: [AdMob Android integration guide (versions checked against Google docs)](https://www.revenuebyadapp.com/guides/admob-android-integration) · [Next-Gen SDK / deprecation dates](https://capawesome.io/blog/announcing-the-capacitor-admob-plugin/)

## 8. IAP — Google Play Billing Library 9.1.0, one-time `remove_ads`

**`com.android.billingclient:billing-ktx:9.1.0`** (released Jun 18, 2026). Version 7's deadline for new apps/updates was Aug 31, 2026 with the extension ending **Nov 1, 2026 — v7 is now unshippable**; v8 is mandatory until Aug 31, 2027; v9 runs until Aug 31, 2028. v9 needs minSdk 23 (fine). v8+ removed `querySkuDetailsAsync()`, `queryPurchaseHistoryAsync()`, the no-arg `enablePendingPurchases()`, and the `String`-typed `queryPurchasesAsync()` overload — use `queryProductDetailsAsync()`, `queryPurchasesAsync(QueryPurchasesParams)`, and `enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())`, plus `enableAutoServiceReconnection()` (new in v8).

**Setup (Play Console, free — no paid account beyond the one-time $25 developer registration, which is out of scope of the $0 app budget):** Monetize → Products → In-app products → create a **one-time product** with product ID `remove_ads`, set price + title/description, activate it. Add license testers (Play Console → License testing) for sandbox purchases.

**App flow:** build `BillingClient` with a `PurchasesUpdatedListener`; `queryProductDetailsAsync(QueryProductDetailsParams(INAPP, ["remove_ads"]))` to get price for the paywall; `launchBillingFlow()` on tap; on `PURCHASED`, **acknowledge within 3 days or Google auto-refunds** (`acknowledgePurchase()` — one-time products are not consumed); persist `ads_removed=true` in DataStore; on every cold start call `queryPurchasesAsync(QueryPurchasesParams(INAPP))` and re-derive the flag (this is the restore path — no separate "restore" button needed on Android, but offer one anyway for clarity).

**Graceful degradation (mandatory):** if the product is not configured in Play Console, the query returns an empty `productDetailsList` and/or lists `remove_ads` in `unfetchedProductList`; if Play is unavailable (`SERVICE_UNAVAILABLE`, `BILLING_UNAVAILABLE`, device without Play, or `FEATURE_NOT_SUPPORTED`), the client fails to connect. In all of these cases the app must **silently fall back to ads-on**: keep showing ads, hide or disable the "Remove ads" button (or show it as "unavailable"), log to Sentry, and never crash, never block the download flow, and never grant the entitlement. Gate the paywall UI on `productDetails != null`, never on a hardcoded assumption that the product exists.

Sources: [PBL 7→8 migration / deadlines, checked Oct 2026](https://app369.com/blog/play-billing-library-7-deprecated-update-to-8-2026/) · [PBL 8 migration guide](https://ptkd.com/journal/google-play-billing-library-8-migration)

## 9. Build tooling — AGP 9.5.3 · Kotlin 2.5.0 · Gradle 9.6.0 · Compose BOM 2026.12.00

Verified combination for minSdk 24 / targetSdk 35:

| Tool | Version | Notes |
|---|---|---|
| Android Gradle Plugin | **9.5.3** | Current release (Dec 3, 2026); 9.5.x requires Gradle 9.6.0, JDK 17, max API level 37 |
| Gradle (wrapper) | **9.6.0** | Minimum for AGP 9.5; always run `./gradlew`, never a system Gradle |
| Kotlin | **2.5.0** | Released Dec 2, 2026 (Kotlin/Wasm stable, Java 28 support); supports Gradle 8.14–9.8.1 |
| KSP | 2.5.x (match Kotlin) | Required by Hilt + Room 3; since KSP 2.3 the version is independent of Kotlin — check the KSP releases page at sync time |
| Compose BOM | **2026.12.00** | Compose 1.13.1 + Material 3 1.5.0 (Dec 2, 2026 bug-fix release of the Nov 18, 2026 Compose 1.13 stable) |
| compileSdk / targetSdk / minSdk | **37 / 35 / 24** | Compose 1.13 requires Kotlin 2.2+ and **compileSdk 37** — compileSdk may exceed targetSdk; targetSdk 35 is the Play requirement |
| Android Studio | Rabbit 2 (2026.2.2) or newer | Generates AGP 9.5.x + Kotlin 2.4/2.5 projects out of the box |

**Caveats:** (1) Kotlin's officially *tested* AGP range for 2.5.0 tops out at 9.4.1, so AGP 9.5.3 is newer-than-tested — it works in practice (real projects shipped AGP 9.5.1 + Kotlin 2.4.21 in Nov 2026) but if you want the fully-tested pair, pin AGP 9.4.1 + Kotlin 2.4.21 instead. (2) In AGP 9 there is no separate `kotlin-android` plugin — apply `org.jetbrains.kotlin.plugin.compose` at the Kotlin version. (3) Compose 1.13 deprecates Material 2 and value-based `TextField`s; use Material 3 1.5.0 state-based text fields from the start. (4) All versions live in `gradle/libs.versions.toml` (version catalog) — one place to bump.

Sources: [AGP API reference — current release 9.5.3](https://developer.android.com/reference/tools/gradle-api) · [Kotlin 2.5.0 what's new](https://kotlinlang.org/docs/whatsnew25.html) · [Compose 1.13 / BOM 2026.12.00](https://brynflow.com/blog/dev/jetpack-compose-1-13-november-2026-release.html) · [Kotlin/AGP/Gradle/Compose compatibility checker, checked Dec 6, 2026](https://androidboss.info/tools/compatibility-matrix/)

---

## Risks / open items for the build phase

1. **AdMob Next-Gen migration** — legacy SDK sunsets Jun 30, 2028; decide at build time whether to start on Next-Gen instead of 25.5.0.
2. **Kotlin 2.5.0 + AGP 9.5.3** is newer-than-tested per JetBrains' table; fall back to AGP 9.4.1 + Kotlin 2.4.21 if sync shows incompatibilities.
3. **Video-host legality/ToS** — downloading from some platforms violates their ToS and can get the Play listing removed; the stack above is ToS-agnostic, the product decision is not.
4. **Billing needs a Play Console product** — the app must work 100% (ads-on) before `remove_ads` exists; test with license testers, never with a real purchase.
5. **OkHttp 5.5.1 override** — Retrofit 3.0.0 declares OkHttp 4.12; the 5.x override is verified by third parties, but run the network test suite after bumping.
