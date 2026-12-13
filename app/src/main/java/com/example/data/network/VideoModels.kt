package com.example.data.network

enum class StreamType {
    DIRECT_VIDEO,
    MUXED_MP4,
    ADAPTIVE_VIDEO_AUDIO,
    AUDIO_DIRECT,
    AUDIO_EXTRACT_M4A,
    AUDIO_MP3,
    AUDIO_WAV
}

data class VideoStreamOption(
    val id: String,
    val label: String,
    val badge: String,
    val resolutionHeight: Int,
    val mimeType: String,
    val fileExtension: String,
    val contentLengthBytes: Long,
    val streamUrl: String,
    val audioStreamUrl: String? = null,
    val streamType: StreamType,
    val fps: Int? = null
) {
    val isAudioOnly: Boolean
        get() = streamType == StreamType.AUDIO_DIRECT ||
            streamType == StreamType.AUDIO_EXTRACT_M4A ||
            streamType == StreamType.AUDIO_MP3 ||
            streamType == StreamType.AUDIO_WAV

    val requiredAdCount: Int
        get() = if (!isAudioOnly && resolutionHeight >= 2160) 2 else 1
}

data class VideoPreviewInfo(
    val sourceUrl: String,
    val sourceDomain: String,
    val isYouTube: Boolean,
    val videoId: String?,
    val title: String,
    val author: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val previewStreamUrl: String?,
    val streamOptions: List<VideoStreamOption>,
    val noticeMessage: String? = null
)

sealed class ResolveResult {
    data class Success(val preview: VideoPreviewInfo) : ResolveResult()
    data class MetadataOnly(val preview: VideoPreviewInfo, val reason: String) : ResolveResult()
    data class Error(val message: String) : ResolveResult()
}
