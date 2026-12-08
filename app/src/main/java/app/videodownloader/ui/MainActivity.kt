package app.videodownloader.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.videodownloader.App
import app.videodownloader.R
import app.videodownloader.resolver.PlatformDetector
import app.videodownloader.ui.components.AdiveryBanner
import app.videodownloader.ui.downloads.DownloadsScreen
import app.videodownloader.ui.home.HomeScreen
import app.videodownloader.ui.onboarding.OnboardingScreen
import app.videodownloader.ui.settings.SettingsScreen
import app.videodownloader.ui.theme.VideoDownloaderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* best-effort; downloads still work without it */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShareIntent(intent)
        requestNotificationPermission()
        setContent { MainScreen() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = PlatformDetector.extractUrl(text) ?: return
        (application as App).sharedLinkStore.post(url)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val DESTINATIONS = listOf(
    NavDestination("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination("downloads", R.string.nav_downloads, Icons.Filled.Download, Icons.Outlined.Download),
    NavDestination("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
private fun MainScreen() {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as App
    val settingsRepository = app.settingsRepository
    val theme by settingsRepository.theme.collectAsState(initial = "system")
    val dynamicColor by settingsRepository.dynamicColor.collectAsState(initial = false)
    val onboardingDone by settingsRepository.onboardingDone.collectAsState(initial = false)
    val adsFree by combine(
        settingsRepository.adsRemoved,
        settingsRepository.adFreeUntil
    ) { removed, until -> removed || until > System.currentTimeMillis() }
        .collectAsState(initial = false)

    var showOnboarding by remember { mutableStateOf(false) }
    // Show onboarding once, after the first settings read.
    androidx.compose.runtime.LaunchedEffect(onboardingDone) {
        showOnboarding = !onboardingDone
    }

    VideoDownloaderTheme(themeSetting = theme, dynamicColor = dynamicColor) {
        if (showOnboarding) {
            OnboardingScreen(onFinished = {
                showOnboarding = false
                CoroutineScope(Dispatchers.IO).launch {
                    settingsRepository.setOnboardingDone(true)
                }
            })
            return@VideoDownloaderTheme
        }

        val navController = rememberNavController()
        Scaffold(
            bottomBar = {
                Column {
                    if (!adsFree) AdiveryBanner()
                    NavigationBar {
                        val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
                        DESTINATIONS.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == dest.route) dest.selectedIcon
                                        else dest.unselectedIcon,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                composable("home") {
                    HomeScreen(onNavigateToDownloads = {
                        navController.navigate("downloads") { launchSingleTop = true }
                    })
                }
                composable("downloads") {
                    DownloadsScreen(onNavigateHome = {
                        navController.navigate("home") { launchSingleTop = true }
                    })
                }
                composable("settings") { SettingsScreen() }
            }
        }
    }
}
