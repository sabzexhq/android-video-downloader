package app.videodownloader.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** App settings + ad-free flags (Preferences DataStore). */
class SettingsRepository(private val context: Context) {

    companion object {
        val THEME = stringPreferencesKey("theme") // system | light | dark
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE = stringPreferencesKey("language") // fa | en
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality") // best | 1080p | 720p | audio
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val QUICK_DOWNLOAD = booleanPreferencesKey("quick_download")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ADS_REMOVED = booleanPreferencesKey("ads_removed")
        val AD_FREE_UNTIL = longPreferencesKey("ad_free_until")
        val COBALT_BASE_URL = stringPreferencesKey("cobalt_base_url")
        val DOWNLOADS_SINCE_INTERSTITIAL = longPreferencesKey("downloads_since_interstitial")
    }

    val theme: Flow<String> = context.dataStore.data.map { it[THEME] ?: "system" }
    val dynamicColor: Flow<Boolean> = context.dataStore.data.map { it[DYNAMIC_COLOR] ?: false }
    val language: Flow<String> = context.dataStore.data.map { it[LANGUAGE] ?: "fa" }
    val defaultQuality: Flow<String> = context.dataStore.data.map { it[DEFAULT_QUALITY] ?: "best" }
    val wifiOnly: Flow<Boolean> = context.dataStore.data.map { it[WIFI_ONLY] ?: false }
    val quickDownload: Flow<Boolean> = context.dataStore.data.map { it[QUICK_DOWNLOAD] ?: false }
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[ONBOARDING_DONE] ?: false }
    val adsRemoved: Flow<Boolean> = context.dataStore.data.map { it[ADS_REMOVED] ?: false }
    val adFreeUntil: Flow<Long> = context.dataStore.data.map { it[AD_FREE_UNTIL] ?: 0L }
    val cobaltBaseUrl: Flow<String> = context.dataStore.data.map { it[COBALT_BASE_URL] ?: "" }

    suspend fun setTheme(value: String) = context.dataStore.edit { it[THEME] = value }
    suspend fun setDynamicColor(value: Boolean) = context.dataStore.edit { it[DYNAMIC_COLOR] = value }
    suspend fun setLanguage(value: String) = context.dataStore.edit { it[LANGUAGE] = value }
    suspend fun setDefaultQuality(value: String) = context.dataStore.edit { it[DEFAULT_QUALITY] = value }
    suspend fun setWifiOnly(value: Boolean) = context.dataStore.edit { it[WIFI_ONLY] = value }
    suspend fun setQuickDownload(value: Boolean) = context.dataStore.edit { it[QUICK_DOWNLOAD] = value }
    suspend fun setOnboardingDone(value: Boolean) = context.dataStore.edit { it[ONBOARDING_DONE] = value }
    suspend fun setAdsRemoved(value: Boolean) = context.dataStore.edit { it[ADS_REMOVED] = value }
    suspend fun setAdFreeUntil(value: Long) = context.dataStore.edit { it[AD_FREE_UNTIL] = value }
    suspend fun setCobaltBaseUrl(value: String) = context.dataStore.edit { it[COBALT_BASE_URL] = value }

    suspend fun getCobaltBaseUrl(): String = context.dataStore.data.first()[COBALT_BASE_URL] ?: ""
    suspend fun getWifiOnly(): Boolean = context.dataStore.data.first()[WIFI_ONLY] ?: false
    suspend fun getDefaultQuality(): String = context.dataStore.data.first()[DEFAULT_QUALITY] ?: "best"
    suspend fun getQuickDownload(): Boolean = context.dataStore.data.first()[QUICK_DOWNLOAD] ?: false

    /** True when ads must be hidden: purchased remove_ads OR a rewarded 24h grant still active. */
    suspend fun isAdFree(): Boolean {
        val prefs = context.dataStore.data.first()
        if (prefs[ADS_REMOVED] == true) return true
        return (prefs[AD_FREE_UNTIL] ?: 0L) > System.currentTimeMillis()
    }

    /** Increments the completed-download counter used to cap interstitials (max 1 per 3). */
    suspend fun incrementDownloadsSinceInterstitial(): Long {
        var next = 0L
        context.dataStore.edit {
            next = (it[DOWNLOADS_SINCE_INTERSTITIAL] ?: 0L) + 1
            it[DOWNLOADS_SINCE_INTERSTITIAL] = next
        }
        return next
    }

    suspend fun resetDownloadsSinceInterstitial() =
        context.dataStore.edit { it[DOWNLOADS_SINCE_INTERSTITIAL] = 0L }
}
