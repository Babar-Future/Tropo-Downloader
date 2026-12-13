package com.example.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadStatus
import com.example.data.network.StreamType
import com.example.data.preferences.DownloadDirectoryMode
import com.example.data.preferences.DownloadSettingsRepository
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class VideoDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val dao = AppDatabase.getInstance(appContext).downloadDao()
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return@withContext Result.failure()
        val entity = dao.getById(downloadId) ?: return@withContext Result.failure()
        val notifId = downloadId.hashCode()

        ensureNotificationChannel()
        setForeground(createForegroundInfo(notifId, entity.title, "Preparing HD download…", 0, true))

        val tempDir = File(applicationContext.cacheDir, "downloads/$downloadId").apply { mkdirs() }
        val videoTemp = File(tempDir, "video_stream.tmp")
        val audioTemp = File(tempDir, "audio_stream.tmp")
        val muxedTemp = File(tempDir, "muxed_output.mp4")
        val wavTemp = File(tempDir, "decoded_audio.wav")
        val m4aTemp = File(tempDir, "extracted_audio.m4a")
        val mp3Temp = File(tempDir, "encoded_audio.mp3")

        val streamType = runCatching { StreamType.valueOf(entity.streamTypeName) }
            .getOrDefault(StreamType.DIRECT_VIDEO)

        try {
            dao.updateStatus(downloadId, DownloadStatus.DOWNLOADING, null)

            val hasSeparateAudio = !entity.audioStreamUrl.isNullOrBlank() &&
                streamType == StreamType.ADAPTIVE_VIDEO_AUDIO
            val primaryShareWeight = when {
                hasSeparateAudio -> 0.80f
                streamType == StreamType.AUDIO_MP3 -> 0.72f
                streamType == StreamType.AUDIO_WAV -> 0.80f
                streamType == StreamType.AUDIO_EXTRACT_M4A -> 0.85f
                else -> 1.0f
            }

            val primaryBytes = downloadToFile(
                url = entity.streamUrl,
                destFile = videoTemp,
                knownTotalBytes = entity.totalBytes,
                onProgress = { downloaded, total, speed ->
                    val rawRatio = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    val weightedPct = (rawRatio * primaryShareWeight * 100f).toInt().coerceIn(0, 99)
                    dao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.DOWNLOADING,
                        downloadedBytes = downloaded,
                        totalBytes = maxOf(total, entity.totalBytes),
                        progressPercent = weightedPct,
                        speedBytesPerSec = speed
                    )
                    val text = if (total > 0L) {
                        "${formatBytes(downloaded)} / ${formatBytes(total)} • ${formatBytes(speed)}/s"
                    } else {
                        "${formatBytes(downloaded)} • ${formatBytes(speed)}/s"
                    }
                    setForeground(createForegroundInfo(notifId, entity.title, text, weightedPct, total <= 0L))
                }
            )

            val checkNotStopped: () -> Unit = {
                if (isStopped) throw CancellationException("Download cancelled")
            }

            val finalFile: File = when {
                hasSeparateAudio -> {
                    val audioBytes = downloadToFile(
                        url = entity.audioStreamUrl!!,
                        destFile = audioTemp,
                        knownTotalBytes = 0L,
                        onProgress = { downloaded, total, speed ->
                            val ratio = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                            val weightedPct = (80 + (ratio * 15f)).toInt().coerceIn(80, 95)
                            dao.updateProgress(
                                id = downloadId,
                                status = DownloadStatus.DOWNLOADING,
                                downloadedBytes = primaryBytes + downloaded,
                                totalBytes = maxOf(entity.totalBytes, primaryBytes + total),
                                progressPercent = weightedPct,
                                speedBytesPerSec = speed
                            )
                            setForeground(
                                createForegroundInfo(
                                    notifId,
                                    entity.title,
                                    "Downloading audio track…",
                                    weightedPct,
                                    false
                                )
                            )
                        }
                    )

                    dao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.MUXING,
                        downloadedBytes = primaryBytes + audioBytes,
                        totalBytes = primaryBytes + audioBytes,
                        progressPercent = 96,
                        speedBytesPerSec = 0L
                    )
                    setForeground(
                        createForegroundInfo(
                            notifId,
                            entity.title,
                            "Merging HD video & audio…",
                            96,
                            true
                        )
                    )

                    muxVideoAndAudio(videoTemp, audioTemp, muxedTemp)
                    muxedTemp
                }

                streamType == StreamType.AUDIO_MP3 -> {
                    dao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.MUXING,
                        downloadedBytes = primaryBytes,
                        totalBytes = primaryBytes,
                        progressPercent = 78,
                        speedBytesPerSec = 0L
                    )
                    setForeground(
                        createForegroundInfo(
                            notifId,
                            entity.title,
                            "Converting to 320 kbps MP3…",
                            78,
                            true
                        )
                    )
                    AudioTranscoder.convertToHighQualityMp3(videoTemp, wavTemp, mp3Temp, checkNotStopped)
                    mp3Temp
                }

                streamType == StreamType.AUDIO_EXTRACT_M4A -> {
                    dao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.MUXING,
                        downloadedBytes = primaryBytes,
                        totalBytes = primaryBytes,
                        progressPercent = 90,
                        speedBytesPerSec = 0L
                    )
                    setForeground(
                        createForegroundInfo(
                            notifId,
                            entity.title,
                            "Extracting HQ M4A audio…",
                            90,
                            true
                        )
                    )
                    AudioTranscoder.extractAudioTrackToM4a(videoTemp, m4aTemp, checkNotStopped)
                    m4aTemp
                }

                streamType == StreamType.AUDIO_WAV -> {
                    dao.updateProgress(
                        id = downloadId,
                        status = DownloadStatus.MUXING,
                        downloadedBytes = primaryBytes,
                        totalBytes = primaryBytes,
                        progressPercent = 88,
                        speedBytesPerSec = 0L
                    )
                    setForeground(
                        createForegroundInfo(
                            notifId,
                            entity.title,
                            "Decoding lossless WAV audio…",
                            88,
                            true
                        )
                    )
                    AudioTranscoder.decodeToWav(videoTemp, wavTemp, checkNotStopped)
                    wavTemp
                }

                else -> videoTemp
            }

            val finalSize = finalFile.length()
            val savedUri = saveToDeviceStorage(
                sourceFile = finalFile,
                fileName = entity.fileName,
                mimeType = entity.mimeType
            )

            dao.markCompleted(
                id = downloadId,
                status = DownloadStatus.COMPLETED,
                localUri = savedUri.toString(),
                totalBytes = finalSize
            )
            postCompletionNotification(notifId + 1, entity.title, finalSize)
            Result.success()
        } catch (e: CancellationException) {
            dao.updateStatus(downloadId, DownloadStatus.CANCELLED, null)
            throw e
        } catch (e: Exception) {
            if (isStopped) {
                dao.updateStatus(downloadId, DownloadStatus.CANCELLED, null)
            } else {
                dao.updateStatus(
                    downloadId,
                    DownloadStatus.FAILED,
                    e.localizedMessage ?: "Download failed unexpectedly."
                )
            }
            Result.failure()
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }

    private suspend fun downloadToFile(
        url: String,
        destFile: File,
        knownTotalBytes: Long,
        onProgress: suspend (downloaded: Long, total: Long, speedBytesPerSec: Long) -> Unit
    ): Long {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} while downloading stream")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val contentLength = body.contentLength().takeIf { it > 0L } ?: knownTotalBytes

            body.byteStream().use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_BYTES)
                    var totalRead = 0L
                    var lastTickBytes = 0L
                    var lastTickTime = System.currentTimeMillis()

                    while (true) {
                        if (isStopped) throw CancellationException("Download cancelled")
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        totalRead += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTickTime
                        if (elapsed >= 350L) {
                            val deltaBytes = totalRead - lastTickBytes
                            val speed = (deltaBytes * 1000L) / elapsed.coerceAtLeast(1L)
                            onProgress(totalRead, contentLength, speed)
                            lastTickBytes = totalRead
                            lastTickTime = now
                        }
                    }
                    output.flush()
                    onProgress(totalRead, maxOf(contentLength, totalRead), 0L)
                    return totalRead
                }
            }
        }
    }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outputFile: File) {
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIdx = findTrackIndex(videoExtractor, "video/")
            val audioTrackIdx = findTrackIndex(audioExtractor, "audio/")
            if (videoTrackIdx < 0 || audioTrackIdx < 0) {
                throw IllegalStateException("Missing video or audio track for HD muxing")
            }

            videoExtractor.selectTrack(videoTrackIdx)
            audioExtractor.selectTrack(audioTrackIdx)

            val videoFormat = videoExtractor.getTrackFormat(videoTrackIdx)
            val audioFormat = audioExtractor.getTrackFormat(audioTrackIdx)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer.addTrack(videoFormat)
            val muxAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val bufferSize = maxOf(
                videoFormat.safeMaxInputSize(1024 * 1024),
                audioFormat.safeMaxInputSize(256 * 1024)
            )
            val buffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            copySamples(videoExtractor, muxer, muxVideoTrack, buffer, bufferInfo)
            copySamples(audioExtractor, muxer, muxAudioTrack, buffer, bufferInfo)
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return -1
    }

    private fun MediaFormat.safeMaxInputSize(defaultSize: Int): Int {
        return if (containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(defaultSize)
        } else {
            defaultSize
        }
    }

    private fun copySamples(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        muxTrackIndex: Int,
        buffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo
    ) {
        while (true) {
            if (isStopped) throw CancellationException("Muxing cancelled")
            bufferInfo.offset = 0
            bufferInfo.size = extractor.readSampleData(buffer, 0)
            if (bufferInfo.size < 0) {
                bufferInfo.size = 0
                break
            }
            bufferInfo.presentationTimeUs = extractor.sampleTime
            bufferInfo.flags = extractor.sampleFlags
            muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }
    }

    private fun saveToDeviceStorage(
        sourceFile: File,
        fileName: String,
        mimeType: String
    ): Uri {
        val dirConfig = DownloadSettingsRepository(applicationContext).currentConfig()
        if (dirConfig.mode == DownloadDirectoryMode.CUSTOM_SAF && !dirConfig.customTreeUri.isNullOrBlank()) {
            val safSaved = runCatching {
                saveToCustomSafTree(
                    treeUri = Uri.parse(dirConfig.customTreeUri),
                    sourceFile = sourceFile,
                    fileName = fileName,
                    mimeType = mimeType
                )
            }.getOrNull()
            if (safSaved != null) {
                return safSaved
            }
        }

        val useDownloadsFolder = dirConfig.mode == DownloadDirectoryMode.DOWNLOADS_FOLDER
        return saveViaMediaStoreOrAppStorage(
            sourceFile = sourceFile,
            fileName = fileName,
            mimeType = mimeType,
            useDownloadsFolder = useDownloadsFolder
        )
    }

    private fun saveToCustomSafTree(
        treeUri: Uri,
        sourceFile: File,
        fileName: String,
        mimeType: String
    ): Uri {
        val resolver = applicationContext.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val createdUri = DocumentsContract.createDocument(resolver, parentDocUri, mimeType, fileName)
            ?: throw IllegalStateException("Unable to create file in selected folder")

        try {
            resolver.openOutputStream(createdUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = DEFAULT_BUFFER_BYTES)
                }
            } ?: throw IllegalStateException("Unable to write to selected folder")
            return createdUri
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
            throw e
        }
    }

    private fun saveViaMediaStoreOrAppStorage(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        useDownloadsFolder: Boolean
    ): Uri {
        val isAudio = mimeType.startsWith("audio/")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = applicationContext.contentResolver
            val collection = when {
                useDownloadsFolder -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
                isAudio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                else -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val relativeDir = when {
                useDownloadsFolder -> "${Environment.DIRECTORY_DOWNLOADS}/TropoDownloader"
                isAudio -> "${Environment.DIRECTORY_MUSIC}/TropoDownloader"
                else -> "${Environment.DIRECTORY_MOVIES}/TropoDownloader"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val itemUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Unable to create MediaStore entry")

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = DEFAULT_BUFFER_BYTES)
                    }
                } ?: throw IllegalStateException("Unable to open MediaStore output stream")

                val publishValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, publishValues, null, null)
                return itemUri
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }
        } else {
            val dirType = when {
                useDownloadsFolder -> Environment.DIRECTORY_DOWNLOADS
                isAudio -> Environment.DIRECTORY_MUSIC
                else -> Environment.DIRECTORY_MOVIES
            }
            val targetDir = File(applicationContext.getExternalFilesDir(dirType), "TropoDownloader").apply {
                mkdirs()
            }
            val destFile = File(targetDir, fileName)
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = DEFAULT_BUFFER_BYTES)
                }
            }
            return FileProvider.getUriForFile(
                applicationContext,
                "${applicationContext.packageName}.fileprovider",
                destFile
            )
        }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        title: String,
        statusText: String,
        progress: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        val channelId = applicationContext.getString(R.string.download_channel_id)
        val cancelLabel = applicationContext.getString(R.string.cancel_download)
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)

        val openAppIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle(title)
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .setProgress(100, progress, indeterminate)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, cancelLabel, cancelIntent)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun postCompletionNotification(notificationId: Int, title: String, bytes: Long) {
        val channelId = applicationContext.getString(R.string.download_channel_id)
        val openAppIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("Saved to Device")
            .setContentText("$title (${formatBytes(bytes)})")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        runCatching { notificationManager.notify(notificationId, notification) }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = applicationContext.getString(R.string.download_channel_id)
            val channelName = applicationContext.getString(R.string.download_channel_name)
            val channelDesc = applicationContext.getString(R.string.download_channel_desc)
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = channelDesc
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "key_download_id"
        private const val DEFAULT_BUFFER_BYTES = 32 * 1024
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
