package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.network.VideoPreviewInfo
import com.example.data.network.VideoStreamOption
import com.example.worker.VideoDownloadWorker
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao
) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    val allDownloads: Flow<List<DownloadEntity>> = downloadDao.observeAllDownloads()

    suspend fun enqueueDownload(
        preview: VideoPreviewInfo,
        option: VideoStreamOption
    ): String {
        val downloadId = UUID.randomUUID().toString()
        val safeBaseTitle = preview.title
            .replace(Regex("[^A-Za-z0-9._ -]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(48)
            .ifBlank { "TropoDownloader_Video" }
        val qualityTag = option.badge.ifBlank { "HD" }
        val fileName = "${safeBaseTitle}_${qualityTag}.${option.fileExtension}"

        val workRequest = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setInputData(
                Data.Builder()
                    .putString(VideoDownloadWorker.KEY_DOWNLOAD_ID, downloadId)
                    .build()
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(downloadId)
            .build()

        val entity = DownloadEntity(
            id = downloadId,
            title = preview.title,
            author = preview.author,
            sourceUrl = preview.sourceUrl,
            streamUrl = option.streamUrl,
            audioStreamUrl = option.audioStreamUrl,
            thumbnailUrl = preview.thumbnailUrl,
            qualityLabel = option.label,
            mimeType = option.mimeType,
            streamTypeName = option.streamType.name,
            fileName = fileName,
            totalBytes = option.contentLengthBytes,
            downloadedBytes = 0L,
            progressPercent = 0,
            speedBytesPerSec = 0L,
            durationSec = preview.durationSec,
            status = DownloadStatus.QUEUED,
            localUri = null,
            errorMessage = null,
            workId = workRequest.id.toString()
        )

        downloadDao.upsert(entity)
        workManager.enqueue(workRequest)
        return downloadId
    }

    suspend fun cancelDownload(item: DownloadEntity) {
        item.workId?.let { idStr ->
            runCatching { workManager.cancelWorkById(UUID.fromString(idStr)) }
        }
        downloadDao.updateStatus(item.id, DownloadStatus.CANCELLED, null)
    }

    suspend fun retryDownload(item: DownloadEntity) {
        val workRequest = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setInputData(
                Data.Builder()
                    .putString(VideoDownloadWorker.KEY_DOWNLOAD_ID, item.id)
                    .build()
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(item.id)
            .build()

        downloadDao.upsert(
            item.copy(
                status = DownloadStatus.QUEUED,
                progressPercent = 0,
                downloadedBytes = 0L,
                speedBytesPerSec = 0L,
                errorMessage = null,
                workId = workRequest.id.toString()
            )
        )
        workManager.enqueue(workRequest)
    }

    suspend fun deleteDownload(item: DownloadEntity) = withContext(Dispatchers.IO) {
        if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED) {
            item.workId?.let { idStr ->
                runCatching { workManager.cancelWorkById(UUID.fromString(idStr)) }
            }
        }
        item.localUri?.let { uriStr ->
            runCatching {
                val uri = Uri.parse(uriStr)
                if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                } else {
                    context.contentResolver.delete(uri, null, null)
                }
            }
        }
        downloadDao.deleteById(item.id)
    }
}
