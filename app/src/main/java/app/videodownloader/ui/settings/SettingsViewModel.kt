package app.videodownloader.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.videodownloader.ads.AdsManager
import app.videodownloader.billing.BillingManager
import app.videodownloader.data.datastore.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val theme: String = "system",
    val dynamicColor: Boolean = false,
    val language: String = "fa",
    val defaultQuality: String = "best",
    val wifiOnly: Boolean = false,
    val quickDownload: Boolean = false,
    val cobaltBaseUrl: String = "",
    val adsRemoved: Boolean = false,
    val adFreeUntil: Long = 0L,
    val productAvailable: Boolean = false,
    val productPrice: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val billingManager: BillingManager,
    private val adsManager: AdsManager
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.theme,
        settingsRepository.dynamicColor,
        settingsRepository.language,
        settingsRepository.defaultQuality,
        settingsRepository.wifiOnly,
        settingsRepository.quickDownload,
        settingsRepository.cobaltBaseUrl,
        settingsRepository.adsRemoved,
        settingsRepository.adFreeUntil,
        billingManager.productDetails,
        billingManager.adsRemoved
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val list = values as Array<Any?>
        SettingsUiState(
            theme = list[0] as String,
            dynamicColor = list[1] as Boolean,
            language = list[2] as String,
            defaultQuality = list[3] as String,
            wifiOnly = list[4] as Boolean,
            quickDownload = list[5] as Boolean,
            cobaltBaseUrl = list[6] as String,
            adsRemoved = (list[7] as Boolean) || (list[10] as Boolean),
            adFreeUntil = list[8] as Long,
            productAvailable = list[9] != null,
            productPrice = (list[9] as? com.android.billingclient.api.ProductDetails)
                ?.oneTimePurchaseOfferDetails?.formattedPrice
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setTheme(value: String) = viewModelScope.launch { settingsRepository.setTheme(value) }
    fun setDynamicColor(value: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(value) }

    fun setLanguage(value: String) {
        viewModelScope.launch { settingsRepository.setLanguage(value) }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(value))
    }

    fun setDefaultQuality(value: String) = viewModelScope.launch { settingsRepository.setDefaultQuality(value) }
    fun setWifiOnly(value: Boolean) = viewModelScope.launch { settingsRepository.setWifiOnly(value) }
    fun setQuickDownload(value: Boolean) = viewModelScope.launch { settingsRepository.setQuickDownload(value) }
    fun setCobaltBaseUrl(value: String) = viewModelScope.launch { settingsRepository.setCobaltBaseUrl(value) }

    fun watchRewardedAd() {
        adsManager.showRewardedIfLoaded()
    }

    fun launchRemoveAds(activity: android.app.Activity) {
        billingManager.launchRemoveAdsFlow(activity)
    }

    fun adsAvailable(): Boolean = adsManager.isConfigured()
}
