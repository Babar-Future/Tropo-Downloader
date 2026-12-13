package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.network.VideoPreviewInfo
import com.example.data.network.VideoStreamOption
import com.example.ui.ResolveUiState
import com.example.ui.SampleClip
import com.example.ui.components.InlineVideoPreviewPlayer
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDuration
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralErrorContainer
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.CrimsonPulseDark
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.CyanPulseDark
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSaved
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceBright
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateDim
import com.example.ui.theme.SlateText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrabScreen(
    urlInput: String,
    resolveState: ResolveUiState,
    sampleClips: List<SampleClip>,
    activeDownloadCount: Int,
    isPreparingAd: Boolean,
    adProgressLabel: String?,
    onUrlChanged: (String) -> Unit,
    onClearInput: () -> Unit,
    onInspectUrl: (String?) -> Unit,
    onSelectOption: (VideoStreamOption) -> Unit,
    onStartDownload: (requiredAdCount: Int) -> Unit,
    onOpenFullscreenPreview: (title: String, subtitle: String, uri: String) -> Unit,
    onNavigateToVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    var pendingAdCount by remember { mutableIntStateOf(1) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Proceed with background download regardless; notification shows if granted
        onStartDownload(pendingAdCount)
    }

    val triggerDownloadWithPermissionCheck: (Int) -> Unit = { adCount ->
        pendingAdCount = adCount
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onStartDownload(adCount)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onStartDownload(adCount)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF171E31), ObsidianVoid),
                    radius = 950f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(listOf(CrimsonPulse, Color(0xFFFF6B81)))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hd,
                                    contentDescription = null,
                                    tint = AlabasterText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = AlabasterText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Preview in HD & save videos in the background",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                    }

                    if (activeDownloadCount > 0) {
                        Surface(
                            onClick = onNavigateToVault,
                            color = CyanPulseDark,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("active_downloads_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = CyanPulse,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "$activeDownloadCount Active",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPulse
                                )
                            }
                        }
                    }
                }

                // URL Input Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = onUrlChanged,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.paste_url_hint),
                                    color = SlateDim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = "Video URL",
                                    tint = CyanPulse
                                )
                            },
                            trailingIcon = {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClearInput,
                                        modifier = Modifier.testTag("clear_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Clear URL",
                                            tint = SlateText
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    onInspectUrl(null)
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CrimsonPulse,
                                unfocusedBorderColor = ObsidianBorder,
                                focusedContainerColor = ObsidianSurfaceElevated,
                                unfocusedContainerColor = ObsidianSurfaceElevated,
                                cursorColor = CrimsonPulse,
                                focusedTextColor = AlabasterText,
                                unfocusedTextColor = AlabasterText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clipText = clipboardManager.getText()?.text?.toString().orEmpty()
                                    if (clipText.isNotBlank()) {
                                        keyboardController?.hide()
                                        onInspectUrl(clipText)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = AlabasterText,
                                    containerColor = ObsidianSurfaceElevated
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("paste_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = CyanPulse
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.paste_from_clipboard),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            Button(
                                onClick = {
                                    keyboardController?.hide()
                                    onInspectUrl(null)
                                },
                                enabled = resolveState !is ResolveUiState.Resolving,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonPulse,
                                    contentColor = AlabasterText,
                                    disabledContainerColor = CrimsonPulseDark
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("inspect_video_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.inspect_video),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Sample Quick-Try HD Clips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "QUICK PREVIEW SAMPLES",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateDim
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(sampleClips) { clip ->
                            Surface(
                                onClick = {
                                    keyboardController?.hide()
                                    onInspectUrl(clip.url)
                                },
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier.testTag("sample_clip_${clip.title}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        tint = CyanPulse,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = clip.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AlabasterText
                                    )
                                    Surface(
                                        color = ObsidianSurfaceBright,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = clip.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanPulse,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Dynamic Resolve / Preview Result Area
                AnimatedContent(
                    targetState = resolveState,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "resolve_state_transition"
                ) { state ->
                    when (state) {
                        is ResolveUiState.Idle -> IdleHintCard()

                        is ResolveUiState.Resolving -> ResolvingCard()

                        is ResolveUiState.PreviewReady -> {
                            VideoPreviewAndQualityCard(
                                preview = state.preview,
                                selectedOption = state.selectedOption,
                                isPreparingAd = isPreparingAd,
                                adProgressLabel = adProgressLabel,
                                onSelectOption = onSelectOption,
                                onStartDownload = {
                                    triggerDownloadWithPermissionCheck(state.selectedOption.requiredAdCount)
                                },
                                onOpenFullscreenPreview = onOpenFullscreenPreview
                            )
                        }

                        is ResolveUiState.MetadataOnly -> {
                            MetadataOnlyCard(
                                preview = state.preview,
                                reason = state.reason
                            )
                        }

                        is ResolveUiState.Error -> {
                            ErrorCard(message = state.message)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun IdleHintCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(CyanPulseDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = CyanPulse,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Watch before you save",
                    style = MaterialTheme.typography.titleMedium,
                    color = AlabasterText
                )
                Text(
                    text = "Paste a video link or tap Share → TropoDownloader from any app to preview playback, pick HD quality, and download in the background.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText
                )
            }
        }
    }
}

@Composable
private fun ResolvingCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = CrimsonPulse,
                trackColor = ObsidianSurfaceBright,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Inspecting HD video streams…",
                style = MaterialTheme.typography.titleMedium,
                color = AlabasterText
            )
            LinearProgressIndicator(
                color = CyanPulse,
                trackColor = ObsidianSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoPreviewAndQualityCard(
    preview: VideoPreviewInfo,
    selectedOption: VideoStreamOption,
    isPreparingAd: Boolean,
    adProgressLabel: String?,
    onSelectOption: (VideoStreamOption) -> Unit,
    onStartDownload: () -> Unit,
    onOpenFullscreenPreview: (title: String, subtitle: String, uri: String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            InlineVideoPreviewPlayer(
                streamUrl = preview.previewStreamUrl ?: selectedOption.streamUrl,
                thumbnailUrl = preview.thumbnailUrl,
                qualityBadge = selectedOption.badge,
                autoPlay = false,
                onExpandFullscreen = { uri ->
                    onOpenFullscreenPreview(preview.title, "${preview.author} • ${selectedOption.label}", uri)
                }
            )

            // Title & Author metadata
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = preview.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AlabasterText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = preview.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (preview.durationSec > 0L) {
                        Surface(
                            color = ObsidianSurfaceElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = formatDuration(preview.durationSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPulse,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Surface(
                        color = ObsidianSurfaceElevated,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = preview.sourceDomain,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Quality & MP3/Audio selector
            val videoOptions = preview.streamOptions.filter { !it.isAudioOnly }
            val audioOptions = preview.streamOptions.filter { it.isAudioOnly }

            if (videoOptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "SELECT VIDEO QUALITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateDim
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        videoOptions.forEach { option ->
                            StreamOptionChip(
                                option = option,
                                isSelected = option.id == selectedOption.id,
                                onClick = { onSelectOption(option) }
                            )
                        }
                    }
                }
            }

            if (audioOptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = EmeraldSaved,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "MP3 & HIGH-QUALITY AUDIO (1 AD ONLY)",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSaved
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        audioOptions.forEach { option ->
                            StreamOptionChip(
                                option = option,
                                isSelected = option.id == selectedOption.id,
                                onClick = { onSelectOption(option) }
                            )
                        }
                    }
                }
            }

            // Download CTA (triggers 2 rewarded video ads for 4K, 1 video ad for 1080p/720p/480p & MP3/audio)
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onStartDownload,
                    enabled = !isPreparingAd,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedOption.isAudioOnly) EmeraldSaved else CrimsonPulse,
                        contentColor = if (selectedOption.isAudioOnly) ObsidianVoid else AlabasterText,
                        disabledContainerColor = CrimsonPulseDark
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("download_to_device_button")
                ) {
                    if (isPreparingAd) {
                        CircularProgressIndicator(
                            color = AlabasterText,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = adProgressLabel ?: "Loading Video Ad…",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = if (selectedOption.isAudioOnly) Icons.Rounded.MusicNote else Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val sizeSuffix = if (selectedOption.contentLengthBytes > 0L) {
                            " (${formatBytes(selectedOption.contentLengthBytes)})"
                        } else {
                            ""
                        }
                        val ctaText = if (selectedOption.isAudioOnly) {
                            "Save ${selectedOption.badge} Audio$sizeSuffix"
                        } else {
                            "${stringResource(R.string.download_hd)} • ${selectedOption.badge}$sizeSuffix"
                        }
                        Text(
                            text = ctaText,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                if (!isPreparingAd) {
                    val adCount = selectedOption.requiredAdCount
                    val adCaption = when {
                        selectedOption.isAudioOnly -> "Watch 1 short video ad to save ${selectedOption.badge} audio"
                        adCount > 1 -> "Watch $adCount short video ads to unlock 4K download"
                        else -> "Watch 1 short video ad to start your download"
                    }
                    Text(
                        text = adCaption,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            selectedOption.isAudioOnly -> EmeraldSaved
                            adCount > 1 -> AmberGold
                            else -> SlateText
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamOptionChip(
    option: VideoStreamOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val activeAccent = if (option.isAudioOnly) EmeraldSaved else CrimsonPulse
    val borderColor = if (isSelected) activeAccent else ObsidianBorder
    val bgColor = when {
        isSelected && option.isAudioOnly -> EmeraldContainer.copy(alpha = 0.7f)
        isSelected -> CrimsonPulseDark.copy(alpha = 0.7f)
        else -> ObsidianSurfaceElevated
    }
    val badgeColor = when {
        option.isAudioOnly -> EmeraldSaved
        option.resolutionHeight >= 1440 -> AmberGold
        option.resolutionHeight >= 720 -> CyanPulse
        else -> SlateText
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("quality_option_${option.badge}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (isSelected) activeAccent else ObsidianSurfaceBright,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = option.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isSelected && option.isAudioOnly -> ObsidianVoid
                        isSelected -> AlabasterText
                        else -> badgeColor
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Column {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = AlabasterText
                )
                val adTag = if (option.requiredAdCount > 1) "${option.requiredAdCount} Ads" else "1 Ad"
                val sizeLabel = if (option.contentLengthBytes > 0L) {
                    "${formatBytes(option.contentLengthBytes)} • ${option.fileExtension.uppercase()} • $adTag"
                } else {
                    "${option.fileExtension.uppercase()} • $adTag"
                }
                Text(
                    text = sizeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (option.requiredAdCount > 1) AmberGold else SlateText
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = activeAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MetadataOnlyCard(
    preview: VideoPreviewInfo,
    reason: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            InlineVideoPreviewPlayer(
                streamUrl = preview.previewStreamUrl,
                thumbnailUrl = preview.thumbnailUrl,
                qualityBadge = "YT",
                autoPlay = false
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = preview.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AlabasterText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preview.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText
                )
            }
            Surface(
                color = AmberContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = AlabasterText
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CoralErrorContainer),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resolve_error_card")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                tint = CoralError,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = AlabasterText
            )
        }
    }
}
