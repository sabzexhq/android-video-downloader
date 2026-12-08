package app.videodownloader.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.videodownloader.R
import app.videodownloader.data.model.MediaKind
import app.videodownloader.data.model.Platform
import app.videodownloader.data.model.QualityOption
import app.videodownloader.data.model.ResolvedMedia
import app.videodownloader.resolver.PlatformDetector
import coil.compose.AsyncImage
import org.koin.androidx.compose.koinViewModel

private val SUPPORTED_PLATFORMS = listOf(
    "YouTube", "Instagram", "TikTok", "X", "Facebook", "Pinterest", "Reddit", "SoundCloud"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToDownloads: () -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Clipboard auto-detect: on resume, offer a one-tap paste chip.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val clip = clipboardManager.getClip()
                val text = clip?.getItemAt(0)?.text?.toString().orEmpty()
                PlatformDetector.extractUrl(text)?.let { url ->
                    if (PlatformDetector.isSupported(url)) viewModel.onClipboardUrlFound(url)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.justDownloaded) {
        if (state.justDownloaded) {
            snackbarHostState.showSnackbar(context.getString(R.string.download_started))
            viewModel.consumeDownloadedFlag()
            onNavigateToDownloads()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Hero card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.paste_link_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(R.string.hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Clipboard chip
            state.clipboardUrl?.let { found ->
                SuggestionChip(
                    onClick = { viewModel.pasteClipboardUrl() },
                    label = { Text(stringResource(R.string.link_found_paste)) },
                    icon = { Icon(Icons.Default.ContentPaste, contentDescription = null) }
                )
            }

            // URL field
            OutlinedTextField(
                value = state.url,
                onValueChange = { viewModel.onUrlChanged(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.url_hint)) },
                leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                trailingIcon = {
                    Row {
                        if (state.url.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onUrlChanged("") }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear))
                            }
                        }
                        IconButton(onClick = {
                            val clip = clipboardManager.getClip()
                            clip?.getItemAt(0)?.text?.toString()?.let {
                                viewModel.onUrlChanged(it.trim())
                            }
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.paste))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.fetch() }),
                isError = state.resolveState is ResolveState.Error,
                supportingText = {
                    when {
                        state.url.isNotBlank() && !PlatformDetector.isValidUrl(state.url) ->
                            Text(stringResource(R.string.link_invalid))
                        state.url.isNotBlank() && state.platform == Platform.UNKNOWN ->
                            Text(stringResource(R.string.link_not_supported))
                        state.platform != Platform.UNKNOWN ->
                            Text(state.platform.displayName)
                    }
                },
                shape = RoundedCornerShape(16.dp)
            )

            // Fetch CTA
            Button(
                onClick = { viewModel.fetch() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = PlatformDetector.isValidUrl(state.url) &&
                    state.resolveState != ResolveState.Loading
            ) {
                if (state.resolveState is ResolveState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.checking))
                } else {
                    Text(stringResource(R.string.fetch_link))
                }
            }

            // Supported platforms
            Text(
                text = stringResource(R.string.supported_platforms),
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SUPPORTED_PLATFORMS) { platform ->
                    AssistChip(onClick = {}, label = { Text(platform) })
                }
            }

            // Resolve states
            when (val rs = state.resolveState) {
                is ResolveState.Loading -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(stringResource(R.string.fetching_info))
                        }
                    }
                }
                is ResolveState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.fetch_error),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = rs.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { viewModel.fetch() }) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
                is ResolveState.Success -> {
                    PreviewCard(
                        media = rs.media,
                        onDownload = { viewModel.quickDownload() },
                        onQuality = { viewModel.openQualitySheet() },
                        onCopyLink = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("url", rs.media.sourceUrl))
                        },
                        onOpenInBrowser = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(rs.media.sourceUrl))
                            )
                        }
                    )
                }
                is ResolveState.Idle -> {
                    // Empty state (first launch / nothing resolved yet)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(R.drawable.empty_state),
                            contentDescription = null,
                            modifier = Modifier.size(120.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.empty_title),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(onClick = {
                            val clip = clipboardManager.getClip()
                            clip?.getItemAt(0)?.text?.toString()?.let {
                                viewModel.onUrlChanged(it.trim())
                                viewModel.fetch(it.trim())
                            }
                        }) {
                            Text(stringResource(R.string.paste_link_cta))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (state.showQualitySheet) {
        val media = (state.resolveState as? ResolveState.Success)?.media
        if (media != null) {
            QualityPickerSheet(
                media = media,
                selected = state.selectedOption,
                onSelect = { viewModel.selectOption(it) },
                onDismiss = { viewModel.dismissQualitySheet() },
                onDownload = { viewModel.download() }
            )
        }
    }
}

@Composable
private fun PreviewCard(
    media: ResolvedMedia,
    onDownload: () -> Unit,
    onQuality: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box {
                AsyncImage(
                    model = media.thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (media.isPhoto) 1f else 16f / 9f),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = media.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(media.platform.displayName)
                    media.author?.let { append(" • $it") }
                    media.durationSeconds?.let { append(" • ${it / 60}:${"%02d".format(it % 60)}") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.download))
                }
                OutlinedButton(onClick = onQuality) {
                    Text(stringResource(R.string.quality))
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.copy_link)) },
                            onClick = { menuExpanded = false; onCopyLink() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_in_browser)) },
                            onClick = { menuExpanded = false; onOpenInBrowser() }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QualityPickerSheet(
    media: ResolvedMedia,
    selected: QualityOption?,
    onSelect: (QualityOption) -> Unit,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 48.dp, topEnd = 48.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.choose_quality),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = media.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))

            val videos = media.qualities.filter { it.kind == MediaKind.VIDEO }
            val audios = media.qualities.filter { it.kind == MediaKind.AUDIO }
            val photos = media.qualities.filter { it.kind == MediaKind.PHOTO }

            if (videos.isNotEmpty()) {
                Text(stringResource(R.string.section_video), style = MaterialTheme.typography.titleSmall)
                videos.forEach { option ->
                    QualityRow(option, selected == option, onSelect, isAudio = false)
                }
            }
            if (audios.isNotEmpty()) {
                Text(stringResource(R.string.section_audio_only), style = MaterialTheme.typography.titleSmall)
                audios.forEach { option ->
                    QualityRow(option, selected == option, onSelect, isAudio = true)
                }
            }
            if (photos.isNotEmpty()) {
                Text(stringResource(R.string.section_photo), style = MaterialTheme.typography.titleSmall)
                photos.forEach { option ->
                    QualityRow(option, selected == option, onSelect, isAudio = false)
                }
            }
            if (media.qualities.isEmpty()) {
                Text(stringResource(R.string.no_qualities))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = selected != null
            ) {
                Text(stringResource(R.string.download))
            }
        }
    }
}

@Composable
private fun QualityRow(
    option: QualityOption,
    isSelected: Boolean,
    onSelect: (QualityOption) -> Unit,
    isAudio: Boolean
) {
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(option.label)
                if (option.isRecommended) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SuggestionChip(
                        onClick = {},
                        label = { Text(stringResource(R.string.recommended)) }
                    )
                }
            }
        },
        leadingContent = {
            Icon(
                imageVector = when (option.kind) {
                    MediaKind.AUDIO -> Icons.Default.MusicNote
                    MediaKind.PHOTO -> Icons.Default.Photo
                    MediaKind.VIDEO -> Icons.Default.Download
                },
                contentDescription = null
            )
        },
        trailingContent = { RadioButton(selected = isSelected, onClick = { onSelect(option) }) },
        modifier = Modifier.fillMaxWidth()
    )
}
