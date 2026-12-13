package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DownloadEntity)

    @Query(
        "UPDATE downloads SET status = :status, downloadedBytes = :downloadedBytes, " +
            "totalBytes = :totalBytes, progressPercent = :progressPercent, " +
            "speedBytesPerSec = :speedBytesPerSec WHERE id = :id"
    )
    suspend fun updateProgress(
        id: String,
        status: DownloadStatus,
        downloadedBytes: Long,
        totalBytes: Long,
        progressPercent: Int,
        speedBytesPerSec: Long
    )

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, speedBytesPerSec = 0 WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: DownloadStatus,
        errorMessage: String? = null
    )

    @Query(
        "UPDATE downloads SET status = :status, localUri = :localUri, totalBytes = :totalBytes, " +
            "downloadedBytes = :totalBytes, progressPercent = 100, speedBytesPerSec = 0, " +
            "errorMessage = NULL WHERE id = :id"
    )
    suspend fun markCompleted(
        id: String,
        status: DownloadStatus,
        localUri: String,
        totalBytes: Long
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)
}
