# Adivery Android SDK — Research Notes

**Researched:** 2026-12-08 (all sources fetched/crawled this day)
**Sources:**
- Official Android docs: https://docs.adivery.com/android (crawled 2026-12-08 08:08 UTC)
- Official Unity docs: https://docs.adivery.com/unity (crawled 2026-12-06)
- Adivery homepage: https://adivery.com
- Official Unity plugin repo: https://github.com/adivery/adivery-unity-plugin (master, commit `264a1eae`, 34 releases, Apache-2.0)
- Sample app source: `source/plugin/Assets/Scripts/AdsController.cs` and `source/plugin/Assets/Plugins/Android/launcherTemplate.gradle` in the same repo

## Verdict: USABLE ✅

The native Android SDK is **current and actively maintained** — version **4.10.0** is pinned in the official sample project today, the docs were crawled/updated within the last day, and recent versions added Mintegral mediation (4.8.4+) and OfferWall (4.10.0-alpha.1+). It covers all five formats the app needs (banner, interstitial, rewarded, native, AppOpen) plus a VAST pre-roll API that is a natural fit for a video-downloader app. **minSdk 24 is fully supported** (requirement is minSdk 21). No alternative network is needed; see "Fallback" at the bottom anyway.

One open verification item: the exact custom Maven repository URL in the docs' setup code block could not be extracted (the docs page's code blocks are stripped by the text fetcher, and a direct Maven Central metadata fetch was blocked with HTTP 403 by the fetch service — that 403 proves nothing about the artifact's existence). The dependency below is confirmed verbatim from the official sample's `launcherTemplate.gradle`; if Gradle sync fails to resolve it, copy the repository block from the docs page at https://docs.adivery.com/android (section «افزودن کتاب‌خانه‌ی ادیوری به پروژه»).

## 1. Gradle dependency

```groovy
// app/build.gradle
dependencies {
    implementation 'com.adivery:sdk:4.10.0'

    // Recommended: Google Advertising ID for better targeting (optional).
    // PIN EXACTLY 18.0.1 — see "Known issues" below.
    implementation 'com.google.android.gms:play-services-ads-identifier:18.0.1'
}
```

- **Group/artifact:** `com.adivery:sdk`
- **Current version (verified in official sample):** `4.10.0`
- **Repository:** a custom Maven repository block must be added to the project's `build.gradle` / `settings.gradle` (per the official docs — exact URL not recoverable from the text extraction; see verification note above). The Unity sample resolves the same coordinate with Unity's default repositories, which include Maven Central — treat Maven Central as the first thing to try, and fall back to the docs' repo block if sync fails.

### Requirements (from official docs)

| Requirement | Value |
|---|---|
| Android Studio | 4.2+ |
| Gradle | 4.2.2+ |
| `minSdk` | **21** (Android 5.0) — so **minSdk 24 works** |
| `targetSdk` | Not stated in Adivery docs; use the current Play target (35) |
| Language | Kotlin or Java. SDK migrated to Kotlin in 4.1.0. **From 4.8.4 onward you do NOT need to add the Kotlin prerequisite manually.** |

## 2. Initialization

Call `configure` once, early, with the App ID from the Adivery publisher panel. The docs show it in the `Activity.onCreate`; putting it in `Application.onCreate` is the safer equivalent for an app with several entry points.

```kotlin
// Application.onCreate() (or MainActivity.onCreate())
Adivery.configure("YOUR_APP_ID")   // App ID from the Adivery panel (UUID format, see §5)
```

```java
// Java
Adivery.configure("YOUR_APP_ID");
```

- The App ID is a **UUID string** (e.g. `738c5e66-2e4f-4ff0-8118-ef6c8235a5e9` — that one is the official demo ID, §5).
- Enable SDK logging while debugging (docs troubleshooting section):
  ```kotlin
  Adivery.setLoggingEnabled(true)
  ```
  (Exact native method name to re-confirm from the docs code block; the Unity wrapper exposes it as `Adivery.SetLoggingEnabled(true)`.)

## 3. Ad formats — load/show patterns

All full-screen formats share one pattern: **prepare once → show when `isLoaded` → the SDK auto-prepares the next ad after each show** (do NOT call prepare again after showing, except OfferWall). Never call `show` from inside an `on*Loaded` callback (except OfferWall, where it is required).

### Interstitial

```kotlin
Adivery.prepareInterstitialAd("INTERSTITIAL_PLACEMENT_ID")

// later, at a natural break:
if (Adivery.isLoaded("INTERSTITIAL_PLACEMENT_ID")) {
    Adivery.showAd("INTERSTITIAL_PLACEMENT_ID")
}
```

### Rewarded video

```kotlin
Adivery.prepareRewardedAd("REWARDED_PLACEMENT_ID")

if (Adivery.isLoaded("REWARDED_PLACEMENT_ID")) {
    Adivery.showAd("REWARDED_PLACEMENT_ID")
}
// Grant the reward ONLY in the listener callback onRewardedAdClosed(placementId, isRewarded)
// when isRewarded == true.
```

### AppOpen

```kotlin
Adivery.prepareAppOpenAd("APPOPEN_PLACEMENT_ID")

// show with the dedicated call:
Adivery.showAppOpenAd("APPOPEN_PLACEMENT_ID")
```

Docs' recommended AppOpen pattern: show when the user returns to the app after being away **more than 5 seconds** (observe app foreground/background transitions, e.g. via `ProcessLifecycleOwner`, and show on foregrounding).

### Banner

Two ways — XML layout or code. Banner sizes (match the placement type created in the panel):

| Placement size | Code | XML value |
|---|---|---|
| 320×50 | `BannerSize.BANNER` | `banner` |
| 320×100 | `BannerSize.LARGE_BANNER` | `large_banner` |
| 300×250 | `BannerSize.MEDIUM_RECTANGLE` | `medium_rectangle` |
| 320×50 or 320×90 | `BannerSize.SMART_BANNER` | `smart_banner` |

```xml
<!-- res/layout/...xml -->
<com.adivery.sdk.AdiveryBannerAdView
    android:id="@+id/bannerAdView"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    app:placement_id="BANNER_PLACEMENT_ID"
    app:banner_size="banner" />
```

```kotlin
// or in code:
val bannerAdView = AdiveryBannerAdView(this).apply {
    placementId = "BANNER_PLACEMENT_ID"
    bannerSize = BannerSize.BANNER
}
// attach listener, then:
bannerAdView.setListener(object : AdiveryAdListener { /* onAdLoaded / onError / onAdClicked */ })
bannerAdView.loadAd()
```

(Class/attribute names `AdiveryBannerAdView`, `placement_id`, `banner_size` are from the docs text; the exact XML namespace prefix for the custom attributes must be confirmed from the docs code block / sample when first building.)

### Native

Native ads use `AdiveryNativeAdView` + a custom layout. The layout **must** contain these view IDs (headline + call-to-action are mandatory):

| View | ID | Notes |
|---|---|---|
| wrapper (outermost) | `@+id/adivery_wrapper` | required |
| headline | `@+id/adivery_headline` | required |
| description | `@+id/adivery_description` | |
| advertiser | `@+id/adivery_advertiser` | |
| call-to-action button | `@+id/adivery_call_to_action` | required |
| large image (16:9) | `@+id/adivery_image` | `AdiveryNativeAdMediaView` |
| icon (small square) | `@+id/adivery_icon` | `ImageView` |

```xml
<com.adivery.sdk.AdiveryNativeAdView
    android:id="@+id/nativeAdView"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    app:placement_id="NATIVE_PLACEMENT_ID"
    app:adivery_native_ad_layout="@layout/adivery_native_ad_layout" />
```

```kotlin
nativeAdView.loadAd()   // then show / bind via listener; impression tracking is automatic
```

### OfferWall (bonus format, SDK 4.10.0-alpha.1+)

```kotlin
// Do NOT preload. Call when the user taps to open it, and show immediately in onOfferWallAdLoaded:
Adivery.prepareOfferWallAd("OFFERWALL_PLACEMENT_ID")
// in listener: onOfferWallAdLoaded -> Adivery.showAd(placementId)
// Reward arrives via onOfferWallMissionRewarded(placementId, currency, rewardAmount)
// — implement that callback in a GLOBAL listener so the reward survives Activity destruction.
```

### VAST pre-roll (bonus — relevant for a video app)

The SDK can hand you a VAST URL for a placement, to play as a pre-roll in ExoPlayer/Media3 (with companion banner support):

```kotlin
val vastUrl = Adivery.getVastUrl("PLACEMENT_ID")
if (vastUrl.isNotEmpty()) {
    // build a MediaItem with the VAST URL as ad config (IMA AdsLoader) and play
}
// Note: the URL may arrive with a short delay — poll (e.g. re-check after ~1s)
// until it is non-empty before initialising the player.
```

## 4. Listeners

```kotlin
val listener = object : AdiveryListener {
    override fun onInterstitialAdLoaded(placementId: String) {}
    override fun onInterstitialAdShown(placementId: String) {}
    override fun onInterstitialAdClicked(placementId: String) {}
    override fun onInterstitialAdClosed(placementId: String) {}
    override fun onRewardedAdLoaded(placementId: String) {}
    override fun onRewardedAdShown(placementId: String) {}
    override fun onRewardedAdClicked(placementId: String) {}
    override fun onRewardedAdClosed(placementId: String, isRewarded: Boolean) {}
    override fun onAppOpenAdLoaded(placementId: String) {}
    override fun onAppOpenAdShown(placementId: String) {}
    override fun onAppOpenAdClicked(placementId: String) {}
    override fun onAppOpenAdClosed(placementId: String) {}
    override fun onOfferWallAdLoaded(placementId: String) {}
    override fun onOfferWallAdShown(placementId: String) {}
    override fun onOfferWallAdClosed(placementId: String) {}
    override fun onOfferWallMissionRewarded(placementId: String, currency: String, rewardAmount: Int) {}
    override fun log(placementId: String, message: String) {}   // load/show errors
}
Adivery.addGlobalListener(listener)                       // all full-screen placements
Adivery.addPlacementListener(placementId, listener)       // one placement only
// In onDestroy: Adivery.removePlacementListener(placementId) — placement listeners
// hold a reference to the Activity/Fragment and will leak otherwise.
```

(Listener interface/method names are from the docs; the exact Kotlin signatures — e.g. whether callbacks are `override fun` on an interface or an abstract class — should be confirmed against the sample when first compiling.)

## 5. Placeholder IDs — works WITHOUT a panel account

Adivery's official Unity sample app ships with a **demo App ID and demo placement IDs**. These are the vendor's own test credentials, suitable for building and testing the integration with zero signup:

| What | Demo ID |
|---|---|
| App ID | `738c5e66-2e4f-4ff0-8118-ef6c8235a5e9` |
| Banner placement | `06f0c520-3cc8-45c0-bbf1-f866f7eac525` |
| Interstitial placement | `5788d25b-b7d6-442c-a562-b4bef582c18c` |
| Rewarded placement | `29f509a9-3826-4ada-8404-4735aa14b510` |
| Native placement | `9bc87b9f-3aef-4988-b1d2-2f4e5b67b2c5` |
| OfferWall placement | `9cad440a-8271-49d2-8f81-0819268a5ce4` |

- **Format:** all IDs are UUIDs. Real App IDs / placement IDs (called `zoneId` in older docs and the Cordova plugin, `placementId` in current docs) come from the Adivery publisher panel — same UUID format.
- **Caveat:** demo IDs only prove the integration works and serve test ads. **Real revenue requires a free panel account** (signup at `accounts.yektanet.com`, linked from adivery.com) and replacing the demo IDs with the app's own IDs. No money can be earned on demo IDs.
- The SDK itself compiles and runs with placeholder IDs; nothing in the integration requires a panel account to build or test.

## 6. Known issues & gotchas

- **Permissions:** the SDK adds **only `INTERNET`** to the manifest automatically. No other permission is required.
- **ProGuard/R8:** no manual rules needed — the library adds its `AndroidManifest.xml` and `proguard-rules.pro` settings itself (per official docs).
- **GAID dependency pin (important):** add `play-services-ads-identifier:18.0.1` **exactly**. Version 18.1.0+ pulls `play-services-basement` 18.4.0, which **crashes on Android 7 with `NoClassDefFoundError`**; 18.3.0 needs minSdk 23. (Stated in the official Unity docs; applies to the same native SDK.)
- **Auto re-prepare:** after an interstitial/rewarded/AppOpen ad is shown, the SDK automatically prepares the next one — do not call `prepare*` again. OfferWall is the exception: prepare again before every open.
- **Don't show from `on*Loaded`:** showing inside a load callback is discouraged (it can loop with the auto re-prepare). Exception: OfferWall, which must be shown from `onOfferWallAdLoaded`.
- **Listener leaks:** per-placement listeners must be removed in `onDestroy` (`Adivery.removePlacementListener(placementId)`).
- **Freshness evidence:** SDK 4.10.0 in the current official sample; docs mention 4.8.4+ (Mintegral mediation, Kotlin-prereq removal) and 4.10.0-alpha.1+ (OfferWall); docs pages crawled 2026-12-06/08; Unity plugin repo has 34 releases and a current master commit. No sign of abandonment. (The old Cordova plugin is stale — v4.5.11, published ~2022 — but it is a community wrapper, not the native SDK; ignore it.)
- **Mediation note:** Adivery mediates AdMob demand itself (per adivery.com: «نمایش تبلیغات از … ادموب»), so AdMob inventory is reachable through Adivery without a separate AdMob account. Optional Mintegral mediation is available from SDK 4.8.4 (separate Maven repo + dependency, per docs).
- **Unverified details (confirm at first build):** exact Maven repository URL (see top note); exact import package for `Adivery`/`AdiveryBannerAdView`/`AdiveryNativeAdView` (most likely `com.adivery.sdk.*`); exact Kotlin listener signatures; exact XML attribute namespace for banner/native views; exact native name of the logging call.

## 7. Fallback (not needed)

No alternative is required — the Adivery native SDK is current and usable. If it ever becomes unusable, the nearest like-for-like Iranian-network alternative would need its own research round; do not fall back to AdMob by default, per the brief.

## Quick-start checklist for the app build

1. `minSdk 24` ✅ (requirement is 21).
2. Add `implementation 'com.adivery:sdk:4.10.0'` (+ pinned `play-services-ads-identifier:18.0.1`); resolve the Maven repo from the docs page if sync fails.
3. `Adivery.configure("738c5e66-2e4f-4ff0-8118-ef6c8235a5e9")` in `Application.onCreate` for testing.
4. Banner at the bottom of the download list screen; interstitial after a download completes; rewarded to unlock a "fast download"/premium action; AppOpen on cold start / return after 5 s away; native inside the download-history list; optional VAST pre-roll before in-app video preview playback.
5. Swap demo IDs for panel IDs before any release build.
