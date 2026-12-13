package com.example.data.network

import android.media.MediaMetadataRetriever
import android.net.Uri
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class VideoResolverService(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    suspend fun resolve(rawInput: String): ResolveResult = withContext(Dispatchers.IO) {
        val url = extractHttpUrl(rawInput)
            ?: return@withContext ResolveResult.Error("Enter a valid http:// or https:// video URL.")

        val uri = runCatching { Uri.parse(url) }.getOrNull()
            ?: return@withContext ResolveResult.Error("Could not parse that URL.")
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return@withContext ResolveResult.Error("URL is missing a valid host.")
        }

        val youtubeId = extractYouTubeId(uri)
        if (youtubeId != null) {
            resolveYouTube(url, host, youtubeId)
        } else {
            resolveDirectUrl(url, host, uri)
        }
    }

    private fun resolveYouTube(
        originalUrl: String,
        host: String,
        videoId: String
    ): ResolveResult {
        val oEmbed = fetchYouTubeOEmbed(videoId)
        val fallbackThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val maxResThumb = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"

        var title = oEmbed?.optString("title")?.takeIf { it.isNotBlank() } ?: "YouTube Video ($videoId)"
        var author = oEmbed?.optString("author_name")?.takeIf { it.isNotBlank() } ?: "YouTube Creator"
        var thumbnailUrl = oEmbed?.optString("thumbnail_url")?.takeIf { it.isNotBlank() } ?: fallbackThumb
        var durationSec = 0L
        var playabilityReason: String? = null

        val clients = listOf(
            InnerTubeClient(
                clientName = "ANDROID_VR",
                clientVersion = "1.60.19",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                osName = "Android",
                osVersion = "12L",
                deviceModel = "Quest 3"
            ),
            InnerTubeClient(
                clientName = "IOS",
                clientVersion = "19.29.1",
                userAgent = "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)",
                osName = "iPhone",
                osVersion = "17.5.1.21F90",
                deviceModel = "iPhone16,2"
            ),
            InnerTubeClient(
                clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                clientVersion = "2.0",
                userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                osName = "Linux",
                osVersion = "",
                deviceModel = "Cobalt",
                isEmbedded = true
            )
        )

        var collectedOptions = emptyList<VideoStreamOption>()
        var previewStreamUrl: String? = null

        for (client in clients) {
            val playerJson = fetchInnerTubePlayer(videoId, client) ?: continue
            val details = playerJson.optJSONObject("videoDetails")
            if (details != null) {
                details.optString("title").takeIf { it.isNotBlank() }?.let { title = it }
                details.optString("author").takeIf { it.isNotBlank() }?.let { author = it }
                details.optString("lengthSeconds").toLongOrNull()?.let { durationSec = it }
                val thumbs = details.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                bestThumbnailUrl(thumbs)?.let { thumbnailUrl = it }
            }

            val playability = playerJson.optJSONObject("playabilityStatus")
            val status = playability?.optString("status").orEmpty()
            val reason = playability?.optString("reason").orEmpty()
            if (status.isNotBlank() && status != "OK" && playabilityReason == null) {
                playabilityReason = reason.ifBlank { "Stream status: $status" }
            }

            val streamingData = playerJson.optJSONObject("streamingData") ?: continue
            val parsed = parseStreamingData(streamingData)
            if (parsed.options.isNotEmpty()) {
                collectedOptions = parsed.options
                previewStreamUrl = parsed.previewUrl
                break
            } else if (streamingData.optString("hlsManifestUrl").isNotBlank()) {
                val hlsUrl = streamingData.optString("hlsManifestUrl")
                previewStreamUrl = hlsUrl
            }
        }

        if (thumbnailUrl == fallbackThumb) {
            thumbnailUrl = if (isUrlReachable(maxResThumb)) maxResThumb else fallbackThumb
        }

        val previewInfo = VideoPreviewInfo(
            sourceUrl = originalUrl,
            sourceDomain = host,
            isYouTube = true,
            videoId = videoId,
            title = title,
            author = author,
            durationSec = durationSec,
            thumbnailUrl = thumbnailUrl,
            previewStreamUrl = previewStreamUrl,
            streamOptions = collectedOptions
        )

        return if (collectedOptions.isNotEmpty()) {
            ResolveResult.Success(previewInfo)
        } else {
            val detailReason = buildString {
                append("Direct unencrypted MP4 streams were not returned by YouTube for this video")
                if (!playabilityReason.isNullOrBlank()) {
                    append(" ($playabilityReason)")
                }
                append(". Protected or cipher-restricted YouTube streams cannot be downloaded without platform authorization. You can still paste any direct MP4/WebM/MOV HD video URL to preview and download.")
            }
            ResolveResult.MetadataOnly(previewInfo.copy(noticeMessage = detailReason), detailReason)
        }
    }

    private fun resolveDirectUrl(
        url: String,
        host: String,
        uri: Uri
    ): ResolveResult {
        val probe = probeDirectMedia(url)
            ?: return ResolveResult.Error("Unable to reach that URL. Check the link and your network connection.")

        if (!probe.isSuccess) {
            return ResolveResult.Error("Server responded with HTTP ${probe.httpCode}. Verify that the video URL is publicly accessible.")
        }

        val contentType = probe.contentType.lowercase()
        val pathLower = uri.lastPathSegment?.lowercase().orEmpty()
        val looksLikeVideo = contentType.startsWith("video/") ||
            contentType.contains("mpegurl") ||
            contentType.contains("octet-stream") && hasVideoExtension(pathLower) ||
            hasVideoExtension(pathLower)

        if (!looksLikeVideo) {
            return ResolveResult.Error(
                "This URL returned '${contentType.ifBlank { "text/html" }}' rather than a direct video file. Paste a YouTube link or a direct .mp4/.webm/.mov URL."
            )
        }

        val metadata = extractRemoteVideoMetadata(url)
        val rawFileName = probe.fileName
            ?: uri.lastPathSegment?.takeIf { it.isNotBlank() && it.contains('.') }
            ?: "video_${System.currentTimeMillis()}.mp4"
        val cleanTitle = rawFileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
            .ifBlank { "HD Video Clip" }

        val height = metadata.height
        val qualityLabel = when {
            height >= 2160 -> "2160p 4K"
            height >= 1440 -> "1440p QHD"
            height >= 1080 -> "1080p Full HD"
            height >= 720 -> "720p HD"
            height >= 480 -> "480p SD"
            height > 0 -> "${height}p"
            else -> "Original HD"
        }
        val badge = when {
            height >= 2160 -> "4K"
            height >= 1080 -> "FHD"
            height >= 720 -> "HD"
            else -> "MP4"
        }
        val ext = when {
            contentType.contains("webm") || pathLower.endsWith(".webm") -> "webm"
            contentType.contains("quicktime") || pathLower.endsWith(".mov") -> "mov"
            else -> "mp4"
        }
        val resolvedMime = when (ext) {
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            else -> "video/mp4"
        }

        val option = VideoStreamOption(
            id = "direct_$qualityLabel",
            label = qualityLabel,
            badge = badge,
            resolutionHeight = height,
            mimeType = resolvedMime,
            fileExtension = ext,
            contentLengthBytes = probe.contentLength,
            streamUrl = url,
            streamType = StreamType.DIRECT_VIDEO
        )

        val mp3Option = VideoStreamOption(
            id = "direct_audio_mp3",
            label = "MP3 Audio (320 kbps)",
            badge = "MP3",
            resolutionHeight = 0,
            mimeType = "audio/mpeg",
            fileExtension = "mp3",
            contentLengthBytes = 0L,
            streamUrl = url,
            streamType = StreamType.AUDIO_MP3
        )
        val m4aOption = VideoStreamOption(
            id = "direct_audio_m4a",
            label = "M4A Audio (AAC HQ)",
            badge = "M4A",
            resolutionHeight = 0,
            mimeType = "audio/mp4",
            fileExtension = "m4a",
            contentLengthBytes = 0L,
            streamUrl = url,
            streamType = StreamType.AUDIO_EXTRACT_M4A
        )
        val wavOption = VideoStreamOption(
            id = "direct_audio_wav",
            label = "WAV Audio (Lossless)",
            badge = "WAV",
            resolutionHeight = 0,
            mimeType = "audio/wav",
            fileExtension = "wav",
            contentLengthBytes = 0L,
            streamUrl = url,
            streamType = StreamType.AUDIO_WAV
        )

        val preview = VideoPreviewInfo(
            sourceUrl = url,
            sourceDomain = host,
            isYouTube = false,
            videoId = null,
            title = cleanTitle,
            author = host.removePrefix("www."),
            durationSec = metadata.durationSec,
            thumbnailUrl = null,
            previewStreamUrl = url,
            streamOptions = listOf(option, mp3Option, m4aOption, wavOption)
        )
        return ResolveResult.Success(preview)
    }

    private fun fetchYouTubeOEmbed(videoId: String): JSONObject? {
        val watchUrl = URLEncoder.encode("https://www.youtube.com/watch?v=$videoId", "UTF-8")
        val request = Request.Builder()
            .url("https://www.youtube.com/oembed?url=$watchUrl&format=json")
            .header("User-Agent", DESKTOP_UA)
            .get()
            .build()
        return runCatching {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                JSONObject(body)
            }
        }.getOrNull()
    }

    private fun fetchInnerTubePlayer(videoId: String, client: InnerTubeClient): JSONObject? {
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", client.clientName)
                    put("clientVersion", client.clientVersion)
                    put("hl", "en")
                    put("gl", "US")
                    if (client.osName.isNotBlank()) put("osName", client.osName)
                    if (client.osVersion.isNotBlank()) put("osVersion", client.osVersion)
                    if (client.deviceModel.isNotBlank()) put("deviceModel", client.deviceModel)
                })
                if (client.isEmbedded) {
                    put("thirdParty", JSONObject().apply {
                        put("embedUrl", "https://www.youtube.com/")
                    })
                }
            })
        }

        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", client.userAgent)
            .header("Content-Type", "application/json")
            .header("Origin", "https://www.youtube.com")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return runCatching {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                JSONObject(body)
            }
        }.getOrNull()
    }

    private data class ParsedStreams(
        val options: List<VideoStreamOption>,
        val previewUrl: String?
    )

    private fun parseStreamingData(streamingData: JSONObject): ParsedStreams {
        val muxed = mutableListOf<VideoStreamOption>()
        val adaptiveVideoMp4 = mutableListOf<RawFormat>()
        var bestAudioMp4: RawFormat? = null
        var bestAudioWebm: RawFormat? = null

        val formats = streamingData.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val url = f.optString("url").takeIf { it.isNotBlank() } ?: continue
                val mime = f.optString("mimeType").lowercase()
                val height = f.optInt("height", 0)
                val fps = f.optInt("fps", 30).takeIf { it > 0 }
                val contentLen = f.optString("contentLength").toLongOrNull() ?: 0L
                if (mime.contains("video/mp4") && height > 0) {
                    muxed += VideoStreamOption(
                        id = "muxed_${height}_${f.optInt("itag")}",
                        label = qualityNameForHeight(height),
                        badge = badgeForHeight(height),
                        resolutionHeight = height,
                        mimeType = "video/mp4",
                        fileExtension = "mp4",
                        contentLengthBytes = contentLen,
                        streamUrl = url,
                        streamType = StreamType.MUXED_MP4,
                        fps = fps
                    )
                }
            }
        }

        val adaptive = streamingData.optJSONArray("adaptiveFormats")
        if (adaptive != null) {
            for (i in 0 until adaptive.length()) {
                val f = adaptive.optJSONObject(i) ?: continue
                val url = f.optString("url").takeIf { it.isNotBlank() } ?: continue
                val mime = f.optString("mimeType").lowercase()
                val bitrate = f.optLong("bitrate", 0L)
                val contentLen = f.optString("contentLength").toLongOrNull() ?: 0L
                val height = f.optInt("height", 0)
                val fps = f.optInt("fps", 30).takeIf { it > 0 }

                if (mime.startsWith("audio/mp4") && (bestAudioMp4 == null || bitrate > bestAudioMp4.bitrate)) {
                    bestAudioMp4 = RawFormat(
                        itag = f.optInt("itag"),
                        url = url,
                        mimeType = "audio/mp4",
                        height = 0,
                        fps = null,
                        bitrate = bitrate,
                        contentLength = contentLen
                    )
                } else if (mime.startsWith("audio/webm") && (bestAudioWebm == null || bitrate > bestAudioWebm.bitrate)) {
                    bestAudioWebm = RawFormat(
                        itag = f.optInt("itag"),
                        url = url,
                        mimeType = "audio/webm",
                        height = 0,
                        fps = null,
                        bitrate = bitrate,
                        contentLength = contentLen
                    )
                } else if (mime.startsWith("video/mp4") && mime.contains("avc1") && height >= 360) {
                    adaptiveVideoMp4 += RawFormat(
                        itag = f.optInt("itag"),
                        url = url,
                        mimeType = "video/mp4",
                        height = height,
                        fps = fps,
                        bitrate = bitrate,
                        contentLength = contentLen
                    )
                }
            }
        }

        val byHeight = linkedMapOf<Int, VideoStreamOption>()

        // Prefer adaptive H.264 + AAC audio for HD 1080p/720p/etc.
        if (bestAudioMp4 != null) {
            adaptiveVideoMp4
                .sortedWith(compareByDescending<RawFormat> { it.height }.thenByDescending { it.bitrate })
                .forEach { vf ->
                    if (!byHeight.containsKey(vf.height)) {
                        val totalBytes = if (vf.contentLength > 0 && bestAudioMp4.contentLength > 0) {
                            vf.contentLength + bestAudioMp4.contentLength
                        } else {
                            0L
                        }
                        byHeight[vf.height] = VideoStreamOption(
                            id = "hd_${vf.height}_${vf.itag}",
                            label = qualityNameForHeight(vf.height),
                            badge = badgeForHeight(vf.height),
                            resolutionHeight = vf.height,
                            mimeType = "video/mp4",
                            fileExtension = "mp4",
                            contentLengthBytes = totalBytes,
                            streamUrl = vf.url,
                            audioStreamUrl = bestAudioMp4.url,
                            streamType = StreamType.ADAPTIVE_VIDEO_AUDIO,
                            fps = vf.fps
                        )
                    }
                }
        }

        // Fill in or prefer muxed for lower heights (like 720p/360p muxed)
        muxed.sortedByDescending { it.resolutionHeight }.forEach { m ->
            if (!byHeight.containsKey(m.resolutionHeight)) {
                byHeight[m.resolutionHeight] = m
            }
        }

        val sortedOptions = byHeight.values.sortedByDescending { it.resolutionHeight }.toMutableList()

        val primaryAudioSource = bestAudioMp4?.url
            ?: bestAudioWebm?.url
            ?: muxed.maxByOrNull { it.resolutionHeight }?.streamUrl

        if (!primaryAudioSource.isNullOrBlank()) {
            sortedOptions += VideoStreamOption(
                id = "audio_mp3_320",
                label = "MP3 Audio (320 kbps)",
                badge = "MP3",
                resolutionHeight = 0,
                mimeType = "audio/mpeg",
                fileExtension = "mp3",
                contentLengthBytes = 0L,
                streamUrl = primaryAudioSource,
                streamType = StreamType.AUDIO_MP3
            )
        }

        if (bestAudioMp4 != null) {
            sortedOptions += VideoStreamOption(
                id = "audio_m4a_${bestAudioMp4.itag}",
                label = "M4A Audio (AAC HQ)",
                badge = "M4A",
                resolutionHeight = 0,
                mimeType = "audio/mp4",
                fileExtension = "m4a",
                contentLengthBytes = bestAudioMp4.contentLength,
                streamUrl = bestAudioMp4.url,
                streamType = StreamType.AUDIO_DIRECT
            )
        } else if (!primaryAudioSource.isNullOrBlank()) {
            sortedOptions += VideoStreamOption(
                id = "audio_m4a_extract",
                label = "M4A Audio (AAC HQ)",
                badge = "M4A",
                resolutionHeight = 0,
                mimeType = "audio/mp4",
                fileExtension = "m4a",
                contentLengthBytes = 0L,
                streamUrl = primaryAudioSource,
                streamType = StreamType.AUDIO_EXTRACT_M4A
            )
        }

        if (bestAudioWebm != null) {
            sortedOptions += VideoStreamOption(
                id = "audio_opus_${bestAudioWebm.itag}",
                label = "Opus Audio (WebM HQ)",
                badge = "OPUS",
                resolutionHeight = 0,
                mimeType = "audio/webm",
                fileExtension = "webm",
                contentLengthBytes = bestAudioWebm.contentLength,
                streamUrl = bestAudioWebm.url,
                streamType = StreamType.AUDIO_DIRECT
            )
        }

        if (!primaryAudioSource.isNullOrBlank()) {
            sortedOptions += VideoStreamOption(
                id = "audio_wav_lossless",
                label = "WAV Audio (Lossless)",
                badge = "WAV",
                resolutionHeight = 0,
                mimeType = "audio/wav",
                fileExtension = "wav",
                contentLengthBytes = 0L,
                streamUrl = primaryAudioSource,
                streamType = StreamType.AUDIO_WAV
            )
        }

        val previewUrl = muxed.maxByOrNull { it.resolutionHeight }?.streamUrl
            ?: sortedOptions.firstOrNull { it.resolutionHeight > 0 }?.streamUrl

        return ParsedStreams(options = sortedOptions, previewUrl = previewUrl)
    }

    private fun probeDirectMedia(url: String): ProbeResult? {
        val headReq = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .head()
            .build()
        val headRes = runCatching {
            httpClient.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val disp = resp.header("Content-Disposition")
                    val name = parseDispositionFilename(disp)
                    ProbeResult(
                        isSuccess = true,
                        httpCode = resp.code,
                        contentType = resp.header("Content-Type").orEmpty(),
                        contentLength = resp.header("Content-Length")?.toLongOrNull() ?: 0L,
                        fileName = name
                    )
                } else {
                    ProbeResult(false, resp.code, "", 0L, null)
                }
            }
        }.getOrNull()

        if (headRes != null && headRes.isSuccess) return headRes

        // Fallback to ranged GET if server disallows HEAD
        val rangeReq = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Range", "bytes=0-0")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(rangeReq).execute().use { resp ->
                val contentRange = resp.header("Content-Range")
                val totalFromRange = contentRange?.substringAfterLast('/')?.toLongOrNull() ?: 0L
                val contentLen = if (totalFromRange > 0L) {
                    totalFromRange
                } else {
                    resp.header("Content-Length")?.toLongOrNull() ?: 0L
                }
                ProbeResult(
                    isSuccess = resp.isSuccessful || resp.code == 206,
                    httpCode = resp.code,
                    contentType = resp.header("Content-Type").orEmpty(),
                    contentLength = contentLen,
                    fileName = parseDispositionFilename(resp.header("Content-Disposition"))
                )
            }
        }.getOrNull()
    }

    private fun extractRemoteVideoMetadata(url: String): RemoteVideoMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(url, hashMapOf("User-Agent" to DESKTOP_UA))
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            RemoteVideoMetadata(
                width = width,
                height = height,
                durationSec = durationMs / 1000L
            )
        } catch (_: Exception) {
            RemoteVideoMetadata(0, 0, 0L)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun isUrlReachable(url: String): Boolean {
        val req = Request.Builder().url(url).head().build()
        return runCatching {
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun bestThumbnailUrl(thumbnails: JSONArray?): String? {
        if (thumbnails == null || thumbnails.length() == 0) return null
        var bestUrl: String? = null
        var maxWidth = -1
        for (i in 0 until thumbnails.length()) {
            val obj = thumbnails.optJSONObject(i) ?: continue
            val width = obj.optInt("width", 0)
            val url = obj.optString("url").takeIf { it.isNotBlank() } ?: continue
            if (width >= maxWidth) {
                maxWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun extractHttpUrl(rawInput: String): String? {
        val regex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
        return regex.find(rawInput.trim())?.value?.trimEnd('.', ',', ';', ')', ']')
    }

    private fun extractYouTubeId(uri: Uri): String? {
        val host = uri.host?.lowercase().orEmpty()
        val isYtHost = host == "youtu.be" ||
            host.endsWith(".youtu.be") ||
            host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host.endsWith(".youtube-nocookie.com")
        if (!isYtHost) return null

        val segments = uri.pathSegments
        val candidate = when {
            host.contains("youtu.be") -> segments.firstOrNull()
            uri.getQueryParameter("v") != null -> uri.getQueryParameter("v")
            segments.size >= 2 && segments[0] in setOf("shorts", "embed", "live", "v") -> segments[1]
            else -> null
        }
        return candidate?.takeIf { Regex("^[A-Za-z0-9_-]{11}$").matches(it) }
    }

    private fun hasVideoExtension(pathLower: String): Boolean =
        pathLower.endsWith(".mp4") ||
            pathLower.endsWith(".webm") ||
            pathLower.endsWith(".mov") ||
            pathLower.endsWith(".m4v") ||
            pathLower.endsWith(".mkv") ||
            pathLower.endsWith(".m3u8")

    private fun parseDispositionFilename(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val match = Regex("""filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?""", RegexOption.IGNORE_CASE)
            .find(header)
        return match?.groupValues?.getOrNull(1)?.trim()
    }

    private fun qualityNameForHeight(height: Int): String = when {
        height >= 2160 -> "2160p 4K"
        height >= 1440 -> "1440p QHD"
        height >= 1080 -> "1080p Full HD"
        height >= 720 -> "720p HD"
        height >= 480 -> "480p SD"
        else -> "${height}p"
    }

    private fun badgeForHeight(height: Int): String = when {
        height >= 2160 -> "4K"
        height >= 1440 -> "2K"
        height >= 1080 -> "FHD"
        height >= 720 -> "HD"
        else -> "SD"
    }

    private data class InnerTubeClient(
        val clientName: String,
        val clientVersion: String,
        val userAgent: String,
        val osName: String,
        val osVersion: String,
        val deviceModel: String,
        val isEmbedded: Boolean = false
    )

    private data class RawFormat(
        val itag: Int,
        val url: String,
        val mimeType: String,
        val height: Int,
        val fps: Int?,
        val bitrate: Long,
        val contentLength: Long
    )

    private data class ProbeResult(
        val isSuccess: Boolean,
        val httpCode: Int,
        val contentType: String,
        val contentLength: Long,
        val fileName: String?
    )

    private data class RemoteVideoMetadata(
        val width: Int,
        val height: Int,
        val durationSec: Long
    )

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
