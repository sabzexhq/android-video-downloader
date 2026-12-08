package app.videodownloader

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import app.videodownloader.ads.AdsManager
import app.videodownloader.billing.BillingManager
import app.videodownloader.data.datastore.SettingsRepository
import app.videodownloader.data.room.AppDatabase
import app.videodownloader.di.appModule
import app.videodownloader.download.DownloadWorker
import io.sentry.android.core.SentryAndroid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import java.util.concurrent.TimeUnit

/** Holds a link shared into the app (ACTION_SEND) until Home picks it up. */
class SharedLinkStore {
    private val _sharedUrl = MutableStateFlow<String?>(null)
    val sharedUrl: StateFlow<String?> = _sharedUrl.asStateFlow()

    fun post(url: String) { _sharedUrl.value = url }
    fun consume() { _sharedUrl.value = null }
}

class App : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val adsManager: AdsManager by lazy { AdsManager(this) }
    val billingManager: BillingManager by lazy { BillingManager(this) }
    val sharedLinkStore = SharedLinkStore()

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private var lastBackgroundAt = 0L

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidContext(this@App)
            modules(appModule)
        }

        // Crash reporting — off when the DSN is empty (placeholder).
        if (BuildConfig.SENTRY_DSN.isNotBlank()) {
            SentryAndroid.init(this) { options ->
                options.dsn = BuildConfig.SENTRY_DSN
                options.tracesSampleRate = 0.2
            }
        }

        createNotificationChannel()

        // Ads (Adivery, demo IDs). Rewarded grants 24h ad-free.
        adsManager.onRewardEarned = {
            appScope.launch {
                settingsRepository.setAdFreeUntil(
                    System.currentTimeMillis() + TimeUnit.HOURS.toMillis(24)
                )
            }
        }
        adsManager.configure(BuildConfig.ADIVERY_APP_ID)

        // AppOpen on return after >5s away.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                lastBackgroundAt = System.currentTimeMillis()
            }

            override fun onStart(owner: LifecycleOwner) {
                if (lastBackgroundAt > 0 &&
                    System.currentTimeMillis() - lastBackgroundAt > 5_000
                ) {
                    appScope.launch {
                        if (!settingsRepository.isAdFree()) {
                            adsManager.showAppOpenIfLoaded()
                        }
                    }
                }
            }
        })

        // Billing: re-derive the remove_ads entitlement on every cold start.
        appScope.launch {
            billingManager.init()
            billingManager.adsRemoved.collect { removed ->
                settingsRepository.setAdsRemoved(removed)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DownloadWorker.CHANNEL_ID,
                getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}
