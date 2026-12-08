package app.videodownloader.ads

/**
 * Adivery placement IDs.
 * These are the vendor's official DEMO IDs (from the Adivery sample app) —
 * they serve test ads and earn nothing. Replace with the app's own IDs from
 * the Adivery publisher panel (accounts.yektanet.com) before any release:
 *   App ID in app/build.gradle.kts → ADIVERY_APP_ID buildConfigField.
 */
object AdConfig {
    const val BANNER_PLACEMENT = "06f0c520-3cc8-45c0-bbf1-f866f7eac525"
    const val INTERSTITIAL_PLACEMENT = "5788d25b-b7d6-442c-a562-b4bef582c18c"
    const val REWARDED_PLACEMENT = "29f509a9-3826-4ada-8404-4735aa14b510"
    const val APP_OPEN_PLACEMENT = "5788d25b-b7d6-442c-a562-b4bef582c18c"
}
