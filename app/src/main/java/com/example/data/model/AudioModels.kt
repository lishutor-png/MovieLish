package com.example.data.model

data class AudioTrackItem(
    val index: Int,
    val title: String,
    val language: String,
    val isSelected: Boolean = false,
    val groupIndex: Int = -1,
    val trackIndexInGroup: Int = -1
)

enum class SimpleEqualizerPreset(val displayName: String) {
    NORMAL("Normal / Datar"),
    CINEMA("Bioskop (Cinema)"),
    BASS_BOOST("Penguat Bass"),
    VOCAL("Vokal Jernih"),
    POP("Pop"),
    ROCK("Rock")
}

data class AudioSettingsState(
    val volumePercent: Int = 100,
    val volumeBoostPercent: Int = 0, // 0% - 100% (boost on top of 100% volume, making total up to 200%)
    val bassBoostPercent: Int = 0,   // 0% - 100%
    val equalizerPreset: SimpleEqualizerPreset = SimpleEqualizerPreset.NORMAL,
    val audioDelayMs: Long = 0L,     // -1000ms to +1000ms
    val isAudioOnlyMode: Boolean = false
)
