package com.example.data.preferences

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DownloadDirectoryMode {
    DEFAULT_MEDIA,
    DOWNLOADS_FOLDER,
    CUSTOM_SAF
}

data class DownloadDirectoryConfig(
    val mode: DownloadDirectoryMode = DownloadDirectoryMode.DEFAULT_MEDIA,
    val customTreeUri: String? = null,
    val customFolderLabel: String? = null
) {
    val displayPath: String
        get() = when (mode) {
            DownloadDirectoryMode.DEFAULT_MEDIA -> "Movies/TropoDownloader & Music/TropoDownloader"
            DownloadDirectoryMode.DOWNLOADS_FOLDER -> "Download/TropoDownloader"
            DownloadDirectoryMode.CUSTOM_SAF -> customFolderLabel?.takeIf { it.isNotBlank() } ?: "Custom Folder"
        }
}

class DownloadSettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _directoryConfig = MutableStateFlow(readConfig())
    val directoryConfig: StateFlow<DownloadDirectoryConfig> = _directoryConfig.asStateFlow()

    fun currentConfig(): DownloadDirectoryConfig = readConfig()

    fun setDefaultMedia() {
        prefs.edit()
            .putString(KEY_MODE, DownloadDirectoryMode.DEFAULT_MEDIA.name)
            .remove(KEY_CUSTOM_URI)
            .remove(KEY_CUSTOM_LABEL)
            .apply()
        _directoryConfig.value = readConfig()
    }

    fun setDownloadsFolder() {
        prefs.edit()
            .putString(KEY_MODE, DownloadDirectoryMode.DOWNLOADS_FOLDER.name)
            .remove(KEY_CUSTOM_URI)
            .remove(KEY_CUSTOM_LABEL)
            .apply()
        _directoryConfig.value = readConfig()
    }

    fun setCustomDirectory(treeUri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val label = extractReadableFolderName(treeUri)
        prefs.edit()
            .putString(KEY_MODE, DownloadDirectoryMode.CUSTOM_SAF.name)
            .putString(KEY_CUSTOM_URI, treeUri.toString())
            .putString(KEY_CUSTOM_LABEL, label)
            .apply()
        _directoryConfig.value = readConfig()
        return true
    }

    private fun readConfig(): DownloadDirectoryConfig {
        val modeName = prefs.getString(KEY_MODE, DownloadDirectoryMode.DEFAULT_MEDIA.name)
        val mode = runCatching { DownloadDirectoryMode.valueOf(modeName.orEmpty()) }
            .getOrDefault(DownloadDirectoryMode.DEFAULT_MEDIA)
        val uri = prefs.getString(KEY_CUSTOM_URI, null)
        val label = prefs.getString(KEY_CUSTOM_LABEL, null)
        return if (mode == DownloadDirectoryMode.CUSTOM_SAF && uri.isNullOrBlank()) {
            DownloadDirectoryConfig(DownloadDirectoryMode.DEFAULT_MEDIA)
        } else {
            DownloadDirectoryConfig(mode, uri, label)
        }
    }

    private fun extractReadableFolderName(uri: Uri): String {
        val segment = uri.lastPathSegment.orEmpty()
        val afterColon = segment.substringAfter(':', segment).trim('/')
        return if (afterColon.isNotBlank()) afterColon else "Custom Folder"
    }

    companion object {
        private const val PREFS_NAME = "clipvault_download_settings"
        private const val KEY_MODE = "directory_mode"
        private const val KEY_CUSTOM_URI = "custom_tree_uri"
        private const val KEY_CUSTOM_LABEL = "custom_folder_label"
    }
}
