package app.videodownloader.ui.settings

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.videodownloader.BuildConfig
import app.videodownloader.R
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var themeDialog by remember { mutableStateOf(false) }
    var qualityDialog by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SectionHeader(stringResource(R.string.appearance))
            ListItem(
                headlineContent = { Text(stringResource(R.string.theme)) },
                supportingContent = {
                    Text(
                        when (state.theme) {
                            "light" -> stringResource(R.string.theme_light)
                            "dark" -> stringResource(R.string.theme_dark)
                            else -> stringResource(R.string.theme_system)
                        }
                    )
                },
                leadingContent = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { themeDialog = true }) {
                        Text(
                            when (state.theme) {
                                "light" -> stringResource(R.string.theme_light)
                                "dark" -> stringResource(R.string.theme_dark)
                                else -> stringResource(R.string.theme_system)
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.dynamic_color)) },
                supportingContent = { Text(stringResource(R.string.dynamic_color_summary)) },
                leadingContent = { Icon(Icons.Default.Palette, contentDescription = null) },
                trailingContent = {
                    Switch(
                        checked = state.dynamicColor,
                        onCheckedChange = { viewModel.setDynamicColor(it) }
                    )
                }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.language)) },
                supportingContent = { Text(if (state.language == "fa") "فارسی" else "English") },
                leadingContent = { Icon(Icons.Default.Language, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { languageDialog = true }) {
                        Text(if (state.language == "fa") "فارسی" else "English")
                    }
                }
            )

            SectionHeader(stringResource(R.string.downloads_section))
            ListItem(
                headlineContent = { Text(stringResource(R.string.save_folder)) },
                supportingContent = { Text("Downloads") },
                leadingContent = { Icon(Icons.Default.Storage, contentDescription = null) }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.default_quality)) },
                supportingContent = {
                    Text(
                        when (state.defaultQuality) {
                            "1080p" -> "1080p"
                            "720p" -> "720p"
                            "audio" -> stringResource(R.string.section_audio_only)
                            else -> stringResource(R.string.best)
                        }
                    )
                },
                leadingContent = { Icon(Icons.Default.Star, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { qualityDialog = true }) {
                        Text(stringResource(R.string.choose_quality))
                    }
                }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.wifi_only)) },
                leadingContent = { Icon(Icons.Default.Wifi, contentDescription = null) },
                trailingContent = {
                    Switch(checked = state.wifiOnly, onCheckedChange = { viewModel.setWifiOnly(it) })
                }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.quick_download_setting)) },
                leadingContent = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                trailingContent = {
                    Switch(
                        checked = state.quickDownload,
                        onCheckedChange = { viewModel.setQuickDownload(it) }
                    )
                }
            )
            OutlinedTextField(
                value = state.cobaltBaseUrl,
                onValueChange = { viewModel.setCobaltBaseUrl(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                label = { Text(stringResource(R.string.cobalt_url)) },
                supportingText = { Text(stringResource(R.string.cobalt_url_summary)) },
                singleLine = true
            )

            SectionHeader(stringResource(R.string.about))
            if (state.adsRemoved) {
                ListItem(headlineContent = { Text(stringResource(R.string.ads_removed)) })
            } else {
                if (state.productAvailable) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.remove_ads)) },
                        supportingContent = { state.productPrice?.let { Text(it) } },
                        trailingContent = {
                            TextButton(onClick = {
                                (context as? Activity)?.let { viewModel.launchRemoveAds(it) }
                            }) { Text(stringResource(R.string.remove_ads)) }
                        }
                    )
                }
                if (viewModel.adsAvailable()) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.watch_ad_free)) },
                        trailingContent = {
                            TextButton(onClick = { viewModel.watchRewardedAd() }) {
                                Text(stringResource(R.string.watch_ad_free))
                            }
                        }
                    )
                }
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.privacy)) },
                supportingContent = { Text(stringResource(R.string.privacy_text)) },
                leadingContent = { Icon(Icons.Default.PrivacyTip, contentDescription = null) }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.version)) },
                supportingContent = { Text(BuildConfig.VERSION_NAME) }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.feedback)) },
                leadingContent = { Icon(Icons.Default.Feedback, contentDescription = null) }
            )
        }
    }

    if (themeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.theme),
            options = listOf(
                "system" to stringResource(R.string.theme_system),
                "light" to stringResource(R.string.theme_light),
                "dark" to stringResource(R.string.theme_dark)
            ),
            selected = state.theme,
            onSelect = { viewModel.setTheme(it); themeDialog = false },
            onDismiss = { themeDialog = false }
        )
    }
    if (qualityDialog) {
        ChoiceDialog(
            title = stringResource(R.string.default_quality),
            options = listOf(
                "best" to stringResource(R.string.best),
                "1080p" to "1080p",
                "720p" to "720p",
                "audio" to stringResource(R.string.section_audio_only)
            ),
            selected = state.defaultQuality,
            onSelect = { viewModel.setDefaultQuality(it); qualityDialog = false },
            onDismiss = { qualityDialog = false }
        )
    }
    if (languageDialog) {
        ChoiceDialog(
            title = stringResource(R.string.language),
            options = listOf("fa" to "فارسی", "en" to "English"),
            selected = state.language,
            onSelect = {
                viewModel.setLanguage(it)
                languageDialog = false
                (context as? Activity)?.recreate()
            },
            onDismiss = { languageDialog = false }
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
        color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    ListItem(
                        headlineContent = { Text(label) },
                        trailingContent = {
                            RadioButton(
                                selected = selected == value,
                                onClick = { onSelect(value) }
                            )
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
