package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.ui.VaultFilter
import com.example.ui.components.formatBytes
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralErrorContainer
import com.example.ui.theme.CrimsonPulse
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

@Composable
fun VaultScreen(
    downloads: List<DownloadEntity>,
    allCount: Int,
    selectedFilter: VaultFilter,
    saveLocationLabel: String,
    onFilterSelected: (VaultFilter) -> Unit,
    onCancelDownload: (DownloadEntity) -> Unit,
    onRetryDownload: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onPlaySavedVideo: (DownloadEntity) -> Unit,
    onNavigateToGrab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val completedBytes = downloads
        .filter { it.status == DownloadStatus.COMPLETED }
        .sumOf { it.totalBytes }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF141B2D), ObsidianVoid),
                    radius = 950f
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Device Vault",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AlabasterText
                    )
                    Text(
                        text = "Saving to $saveLocationLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (completedBytes > 0L) {
                    Surface(
                        color = ObsidianSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Text(
                            text = formatBytes(completedBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPulse,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                VaultFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterSelected(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianSurface,
                            labelColor = SlateText,
                            selectedContainerColor = CrimsonPulse,
                            selectedLabelColor = AlabasterText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ObsidianBorder,
                            selectedBorderColor = CrimsonPulse
                        ),
                        modifier = Modifier.testTag("vault_filter_${filter.name.lowercase()}")
                    )
                }
            }

            if (downloads.isEmpty()) {
                EmptyVaultState(
                    hasAnyItems = allCount > 0,
                    onNavigateToGrab = onNavigateToGrab,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(downloads, key = { it.id }) { item ->
                        VaultDownloadCard(
                            item = item,
                            onCancel = { onCancelDownload(item) },
                            onRetry = { onRetryDownload(item) },
                            onDelete = { onDeleteDownload(item) },
                            onPlay = { onPlaySavedVideo(item) },
                            onShare = { shareSavedMedia(context, item) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultState(
    hasAnyItems: Boolean,
    onNavigateToGrab: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_vault_1797141606669),
                    contentDescription = "Empty vault illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Text(
                    text = if (hasAnyItems) "No matching downloads" else stringResource(R.string.empty_vault_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = AlabasterText,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (hasAnyItems) {
                        "Switch filters above to view active or completed videos."
                    } else {
                        stringResource(R.string.empty_vault_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText,
                    textAlign = TextAlign.Center
                )
                if (!hasAnyItems) {
                    Button(
                        onClick = onNavigateToGrab,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonPulse,
                            contentColor = AlabasterText
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_vault_grab_button")
                    ) {
                        Text(
                            text = "Paste a Video URL",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultDownloadCard(
    item: DownloadEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("vault_item_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (!item.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val isAudio = item.mimeType.startsWith("audio/")
                        Icon(
                            imageVector = if (isAudio) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = if (isAudio) EmeraldSaved else CyanPulse,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AlabasterText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(status = item.status)
                        Surface(
                            color = ObsidianSurfaceBright,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.qualityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            when (item.status) {
                DownloadStatus.QUEUED,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.MUXING -> {
                    val progressFraction = (item.progressPercent / 100f).coerceIn(0f, 1f)
                    if (item.totalBytes > 0L || item.status == DownloadStatus.MUXING) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = CyanPulse,
                            trackColor = ObsidianSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(
                            color = CyanPulse,
                            trackColor = ObsidianSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isAudio = item.mimeType.startsWith("audio/")
                        val statusMetrics = when (item.status) {
                            DownloadStatus.QUEUED -> "Waiting for network…"
                            DownloadStatus.MUXING -> if (isAudio) "Converting high-quality audio…" else "Merging HD video & audio…"
                            else -> buildString {
                                append("${item.progressPercent}%")
                                if (item.downloadedBytes > 0L) {
                                    append(" • ${formatBytes(item.downloadedBytes)}")
                                    if (item.totalBytes > 0L) append(" / ${formatBytes(item.totalBytes)}")
                                }
                                if (item.speedBytesPerSec > 0L) {
                                    append(" • ${formatBytes(item.speedBytesPerSec)}/s")
                                }
                            }
                        }
                        Text(
                            text = statusMetrics,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanPulse,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("cancel_download_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = CoralError,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlabasterText
                            )
                        }
                    }
                }

                DownloadStatus.COMPLETED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatBytes(item.totalBytes)} • ${item.fileName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onPlay,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonPulse,
                                    contentColor = AlabasterText
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("play_saved_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Play",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            IconButton(
                                onClick = onShare,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("share_saved_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share saved video",
                                    tint = CyanPulse
                                )
                            }

                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_saved_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete saved video",
                                    tint = SlateText
                                )
                            }
                        }
                    }
                }

                DownloadStatus.FAILED,
                DownloadStatus.CANCELLED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.errorMessage ?: if (item.status == DownloadStatus.CANCELLED) "Download cancelled" else "Download failed",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralError,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = CyanPulse,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AlabasterText
                                )
                            }

                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove entry",
                                    tint = SlateText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(status: DownloadStatus) {
    val (bg, fg, label, icon) = when (status) {
        DownloadStatus.QUEUED -> Quad(ObsidianSurfaceBright, SlateText, "QUEUED", null)
        DownloadStatus.DOWNLOADING -> Quad(CyanPulseDark, CyanPulse, "DOWNLOADING", null)
        DownloadStatus.MUXING -> Quad(CyanPulseDark, CyanPulse, "PROCESSING", null)
        DownloadStatus.COMPLETED -> Quad(EmeraldContainer, EmeraldSaved, "SAVED", Icons.Rounded.CheckCircle)
        DownloadStatus.FAILED -> Quad(CoralErrorContainer, CoralError, "FAILED", Icons.Rounded.ErrorOutline)
        DownloadStatus.CANCELLED -> Quad(ObsidianSurfaceBright, SlateText, "CANCELLED", null)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun shareSavedMedia(context: Context, item: DownloadEntity) {
    val uriStr = item.localUri ?: return
    val uri = Uri.parse(uriStr)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = item.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, item.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share ${item.title}"))
}
