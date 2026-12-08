package app.videodownloader.di

import app.videodownloader.App
import app.videodownloader.ads.AdsManager
import app.videodownloader.billing.BillingManager
import app.videodownloader.data.datastore.SettingsRepository
import app.videodownloader.data.room.AppDatabase
import app.videodownloader.download.DownloadRepository
import app.videodownloader.resolver.AllDlResolver
import app.videodownloader.resolver.BtchResolver
import app.videodownloader.resolver.CobaltResolver
import app.videodownloader.resolver.ResolverChain
import app.videodownloader.ui.downloads.DownloadsViewModel
import app.videodownloader.ui.home.HomeViewModel
import app.videodownloader.ui.settings.SettingsViewModel
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidApplication
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { (androidApplication() as App).okHttpClient }
    single { AppDatabase.get(get()) }
    single { SettingsRepository(get()) }
    single { (androidApplication() as App).adsManager }
    single { (androidApplication() as App).billingManager }
    single { (androidApplication() as App).sharedLinkStore }
    single { DownloadRepository(get(), get()) }

    // Resolver chain — sequential: AllDL → btch → Cobalt (skipped if unconfigured).
    single {
        val client: OkHttpClient = get()
        val settings: SettingsRepository = get()
        ResolverChain(
            listOf(
                AllDlResolver(client),
                BtchResolver(client),
                CobaltResolver(client) { runBlocking { settings.getCobaltBaseUrl() } }
            )
        )
    }

    viewModel { HomeViewModel(get(), get(), get(), get(), get()) }
    viewModel { DownloadsViewModel(get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get()) }
}
