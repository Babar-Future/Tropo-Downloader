package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val sourceUrl: String,
    val streamUrl: String,
    val audioStreamUrl: String?,
    val thumbnailUrl: String?,
    val qualityLabel: String,
    val mimeType: String,
    val streamTypeName: String = "DIRECT_VIDEO",
    val fileName: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val progressPercent: Int,
    val speedBytesPerSec: Long,
    val durationSec: Long,
    val status: DownloadStatus,
    val localUri: String?,
    val errorMessage: String?,
    val workId: String?,
    val createdAt: Long = System.currentTimeMillis()
)
