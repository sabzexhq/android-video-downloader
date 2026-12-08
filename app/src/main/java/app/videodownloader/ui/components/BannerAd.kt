package app.videodownloader.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import app.videodownloader.ads.AdConfig
import com.adivery.sdk.AdiveryBannerAdView
import com.adivery.sdk.BannerSize

/**
 * Adivery banner (320×50) rendered in Compose via AndroidView.
 * Only shown when ads are enabled (not ad-free / not purchased).
 */
@Composable
fun AdiveryBanner(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdiveryBannerAdView(context).apply {
                placementId = AdConfig.BANNER_PLACEMENT
                bannerSize = BannerSize.BANNER
                loadAd()
            }
        }
    )
}
