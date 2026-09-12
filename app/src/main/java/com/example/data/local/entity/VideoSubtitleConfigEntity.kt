package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_subtitle_configs")
data class VideoSubtitleConfigEntity(
    @PrimaryKey val mediaId: String,
    val fontSizeSp: Int = 18,
    val verticalPosition: String = "BOTTOM",
    val verticalOffsetDp: Int = 36,
    val textColorHex: Long = 0xFFFFFFFF,
    val backgroundStyle: String = "TRANSLUCENT_BLACK",
    val fontFamily: String = "DEFAULT"
)
