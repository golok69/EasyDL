package com.golok.easydownload.database

import androidx.room.*
import com.golok.easydownload.models.Download
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY timestamp DESC")
    fun getAllDownloads(): Flow<List<Download>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: Download)

    @Delete
    suspend fun deleteDownload(download: Download)

    @Query("DELETE FROM downloads")
    suspend fun deleteAllDownloads()
}