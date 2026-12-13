package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.DownloadDirectoryConfig
import com.example.data.preferences.DownloadDirectoryMode
import com.example.ui.theme.AlabasterText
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

@Composable
fun InfoScreen(
    directoryConfig: DownloadDirectoryConfig,
    onSelectDefaultMedia: () -> Unit,
    onSelectDownloadsFolder: () -> Unit,
    onSelectCustomFolder: (Uri) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val businessEmail = stringResource(R.string.business_email)
    val creatorName = stringResource(R.string.designer_producer_name)

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onSelectCustomFolder(treeUri)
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Studio & Info",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AlabasterText
                    )
                    Text(
                        text = "Credits, business inquiries, and storage details",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateText
                    )
                }

                // App Identity Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.clipvault_icon_fg_1797141607014),
                            contentDescription = "TropoDownloader emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AlabasterText
                                )
                                Surface(
                                    color = ObsidianSurfaceBright,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanPulse,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "HD Video Preview & Background Downloader",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                        }
                    }
                }

                // Designer & Producer Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("info_creator_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "CREDITS",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateDim
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonPulseDark),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Designer and producer",
                                    tint = CrimsonPulse,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Designer & Producer",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateText
                                )
                                Text(
                                    text = creatorName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = AlabasterText
                                )
                            }
                        }
                    }
                }

                // Business Management & Inquiry Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("info_business_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CyanPulseDark),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BusinessCenter,
                                    contentDescription = "Business management",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "BUSINESS MANAGEMENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPulse
                                )
                                Text(
                                    text = "Partnerships, Licensing & Inquiries",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlabasterText
                                )
                            }
                        }

                        Surface(
                            color = ObsidianSurfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "For business inquiry, email at:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateText
                                )
                                Text(
                                    text = businessEmail,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyanPulse
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    openBusinessEmail(
                                        context = context,
                                        email = businessEmail,
                                        onFailure = {
                                            clipboardManager.setText(AnnotatedString(businessEmail))
                                            onShowMessage("No email app found — copied $businessEmail")
                                        }
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonPulse,
                                    contentColor = AlabasterText
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("info_email_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Email Us",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(businessEmail))
                                    onShowMessage("Copied $businessEmail")
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ObsidianSurfaceElevated,
                                    contentColor = AlabasterText
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("info_copy_email_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = CyanPulse,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Copy",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Download Directory Chooser Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("info_directory_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CyanPulseDark),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = "Download directory",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DOWNLOAD DIRECTORY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPulse
                                )
                                Text(
                                    text = "Choose where videos & MP3s are saved",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlabasterText
                                )
                            }
                        }

                        Surface(
                            color = ObsidianSurfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Active Save Folder",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateDim
                                )
                                Text(
                                    text = directoryConfig.displayPath,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldSaved,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("active_directory_label")
                                )
                            }
                        }

                        DirectoryOptionRow(
                            title = "Default Media Library",
                            subtitle = "Movies/TropoDownloader for video • Music/TropoDownloader for MP3 & audio",
                            selected = directoryConfig.mode == DownloadDirectoryMode.DEFAULT_MEDIA,
                            onClick = onSelectDefaultMedia,
                            testTag = "dir_option_default"
                        )

                        DirectoryOptionRow(
                            title = "Downloads Folder",
                            subtitle = "Save all videos & MP3 files inside Download/TropoDownloader",
                            selected = directoryConfig.mode == DownloadDirectoryMode.DOWNLOADS_FOLDER,
                            onClick = onSelectDownloadsFolder,
                            testTag = "dir_option_downloads"
                        )

                        if (directoryConfig.mode == DownloadDirectoryMode.CUSTOM_SAF) {
                            DirectoryOptionRow(
                                title = "Custom Folder: ${directoryConfig.displayPath}",
                                subtitle = "Saving directly to your chosen device or SD folder",
                                selected = true,
                                onClick = { folderPickerLauncher.launch(null) },
                                testTag = "dir_option_custom"
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { folderPickerLauncher.launch(null) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonPulse,
                                    contentColor = AlabasterText
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("choose_custom_folder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreateNewFolder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (directoryConfig.mode == DownloadDirectoryMode.CUSTOM_SAF) {
                                        "Change Folder"
                                    } else {
                                        "Choose Custom Folder"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            if (directoryConfig.mode == DownloadDirectoryMode.CUSTOM_SAF) {
                                OutlinedButton(
                                    onClick = onSelectDefaultMedia,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ObsidianBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = ObsidianSurfaceElevated,
                                        contentColor = AlabasterText
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("reset_custom_folder_button")
                                ) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                // Storage & Download Overview Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "APP DETAILS",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateDim
                        )

                        InfoRowItem(
                            icon = Icons.Rounded.MusicNote,
                            title = "MP3 & High-Quality Audio",
                            subtitle = "Convert full videos into 320 kbps MP3, M4A (AAC HQ), Opus, or lossless WAV with 1 short video ad."
                        )
                        InfoRowItem(
                            icon = Icons.Rounded.Hd,
                            title = "HD & 4K Video Ad Support",
                            subtitle = "1080p, 720p, and 480p downloads unlock after 1 video ad; 4K downloads unlock after 2 video ads."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DirectoryOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor = if (selected) EmeraldContainer.copy(alpha = 0.55f) else ObsidianSurfaceElevated
    val borderColor = if (selected) EmeraldSaved else ObsidianBorder
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Folder,
            contentDescription = if (selected) "Selected folder" else "Folder option",
            tint = if (selected) EmeraldSaved else SlateText,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = AlabasterText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateText
            )
        }
    }
}

@Composable
private fun InfoRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CyanPulse,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = AlabasterText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateText
            )
        }
    }
}

private fun openBusinessEmail(
    context: Context,
    email: String,
    onFailure: () -> Unit
) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$email")
        putExtra(Intent.EXTRA_SUBJECT, "TropoDownloader Business Inquiry")
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Send Business Inquiry"))
    }.onFailure {
        onFailure()
    }
}
