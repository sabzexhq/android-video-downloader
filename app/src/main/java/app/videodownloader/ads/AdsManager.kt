package app.videodownloader.ads

import android.content.Context
import android.util.Log
import com.adivery.sdk.Adivery
import com.adivery.sdk.AdiveryListener

/**
 * Thin wrapper around the Adivery SDK (NOT AdMob).
 * Every call is guarded so a missing/failing ads SDK can never crash the app
 * or block the download flow — ads are best-effort only.
 *
 * Rules implemented here:
 * - Banner: loaded on demand by the UI (AdiveryBannerAdView in Home/Downloads).
 * - Interstitial: after a completed download, at most 1 per 3 downloads.
 * - Rewarded: grants 24h ad-free when the reward callback fires.
 * - AppOpen: prepared at start; shown on cold start / return after >5s away.
 */
class AdsManager(private val context: Context) {

    private var configured = false
    private var interstitialPrepared = false
    private var rewardedPrepared = false
    private var appOpenPrepared = false

    /** Called once from Application.onCreate. `appId` comes from BuildConfig. */
    fun configure(appId: String) {
        if (appId.isBlank()) {
            Log.i(TAG, "Adivery App ID empty — ads disabled")
            return
        }
        try {
            Adivery.configure(appId)
            Adivery.addGlobalListener(object : AdiveryListener {
                override fun onInterstitialAdLoaded(placementId: String) {}
                override fun onInterstitialAdShown(placementId: String) {}
                override fun onInterstitialAdClicked(placementId: String) {}
                override fun onInterstitialAdClosed(placementId: String) {}
                override fun onRewardedAdLoaded(placementId: String) {}
                override fun onRewardedAdShown(placementId: String) {}
                override fun onRewardedAdClicked(placementId: String) {}
                override fun onRewardedAdClosed(placementId: String, isRewarded: Boolean) {
                    if (isRewarded) onRewardEarned?.invoke()
                }
                override fun onAppOpenAdLoaded(placementId: String) {}
                override fun onAppOpenAdShown(placementId: String) {}
                override fun onAppOpenAdClicked(placementId: String) {}
                override fun onAppOpenAdClosed(placementId: String) {}
                override fun onOfferWallAdLoaded(placementId: String) {}
                override fun onOfferWallAdShown(placementId: String) {}
                override fun onOfferWallAdClosed(placementId: String) {}
                override fun onOfferWallMissionRewarded(
                    placementId: String, currency: String, rewardAmount: Int
                ) {}

                override fun log(placementId: String, message: String) {
                    Log.i(TAG, "Adivery [$placementId] $message")
                }
            })
            configured = true
            prepareAll()
        } catch (e: Exception) {
            Log.w(TAG, "Adivery configure failed, ads disabled", e)
        } catch (e: NoClassDefFoundError) {
            Log.w(TAG, "Adivery SDK classes missing, ads disabled", e)
        }
    }

    /** Invoked when a rewarded ad actually grants its reward. Set by the app. */
    var onRewardEarned: (() -> Unit)? = null

    private fun prepareAll() {
        prepareInterstitial()
        prepareRewarded()
        prepareAppOpen()
    }

    fun prepareInterstitial() {
        if (!configured) return
        try {
            Adivery.prepareInterstitialAd(AdConfig.INTERSTITIAL_PLACEMENT)
            interstitialPrepared = true
        } catch (e: Exception) {
            Log.w(TAG, "prepare interstitial failed", e)
        }
    }

    fun prepareRewarded() {
        if (!configured) return
        try {
            Adivery.prepareRewardedAd(AdConfig.REWARDED_PLACEMENT)
            rewardedPrepared = true
        } catch (e: Exception) {
            Log.w(TAG, "prepare rewarded failed", e)
        }
    }

    fun prepareAppOpen() {
        if (!configured) return
        try {
            Adivery.prepareAppOpenAd(AdConfig.APP_OPEN_PLACEMENT)
            appOpenPrepared = true
        } catch (e: Exception) {
            Log.w(TAG, "prepare app open failed", e)
        }
    }

    /** Show interstitial if loaded. SDK auto-prepares the next one after a show. */
    fun showInterstitialIfLoaded(): Boolean {
        if (!configured) return false
        return try {
            if (Adivery.isLoaded(AdConfig.INTERSTITIAL_PLACEMENT)) {
                Adivery.showAd(AdConfig.INTERSTITIAL_PLACEMENT)
                true
            } else {
                prepareInterstitial()
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "show interstitial failed", e)
            false
        }
    }

    fun showRewardedIfLoaded(): Boolean {
        if (!configured) return false
        return try {
            if (Adivery.isLoaded(AdConfig.REWARDED_PLACEMENT)) {
                Adivery.showAd(AdConfig.REWARDED_PLACEMENT)
                true
            } else {
                prepareRewarded()
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "show rewarded failed", e)
            false
        }
    }

    /** AppOpen: only call on cold start / foregrounding after >5s away. */
    fun showAppOpenIfLoaded() {
        if (!configured) return
        try {
            if (Adivery.isLoaded(AdConfig.APP_OPEN_PLACEMENT)) {
                Adivery.showAppOpenAd(AdConfig.APP_OPEN_PLACEMENT)
            } else {
                prepareAppOpen()
            }
        } catch (e: Exception) {
            Log.w(TAG, "show app open failed", e)
        }
    }

    fun isConfigured(): Boolean = configured

    companion object {
        private const val TAG = "AdsManager"
    }
}
