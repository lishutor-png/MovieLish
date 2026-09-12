package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.VideoSubtitleConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoSubtitleConfigDao {
    @Query("SELECT * FROM video_subtitle_configs WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getConfigForVideo(mediaId: String): VideoSubtitleConfigEntity?

    @Query("SELECT * FROM video_subtitle_configs WHERE mediaId = :mediaId LIMIT 1")
    fun observeConfigForVideo(mediaId: String): Flow<VideoSubtitleConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: VideoSubtitleConfigEntity)

    @Query("DELETE FROM video_subtitle_configs WHERE mediaId = :mediaId")
    suspend fun resetConfigForVideo(mediaId: String)
}
