package com.example.player

enum class AspectRatioMode(val label: String) {
    FILL_CROP("Penuh Layar (Rasio Asli)"),
    FIT("Muat Layar (Fit)"),
    RATIO_16_9("16:9 Cinema"),
    RATIO_4_3("4:3 Standar")
}

enum class GestureType {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    ASPECT_RATIO,
    LOCK_INFO,
    SLEEP_TIMER,
    ORIENTATION,
    AUDIO_TRACK,
    AUDIO_EFFECT,
    REPEAT_MODE
}

enum class PlayerRepeatMode(val label: String) {
    OFF("Putar Berurutan"),       // Plays next video in folder, stops when folder reaches end
    REPEAT_ALL("Ulangi Folder"),  // Loops all videos in the folder continuously
    REPEAT_ONE("Ulangi Video Ini")// Loops current video continuously
}

enum class SleepTimerOption(val label: String, val minutes: Int) {
    OFF("Nonaktif", 0),
    MIN_5("5 Menit", 5),
    MIN_10("10 Menit", 10),
    MIN_15("15 Menit", 15),
    MIN_30("30 Menit", 30),
    MIN_45("45 Menit", 45),
    MIN_60("60 Menit", 60),
    MIN_90("90 Menit", 90),
    MIN_120("120 Menit", 120),
    CUSTOM("Kustom", -2),
    END_OF_VIDEO("Akhir Video Ini", -1)
}

data class SleepTimerState(
    val option: SleepTimerOption = SleepTimerOption.OFF,
    val targetTimestampMs: Long = 0L,
    val customMinutes: Int = 15,
    val initialDurationMinutes: Int = 0,
    val isCustom: Boolean = false,
    val fadeOutAudio: Boolean = true,
    val warningShownForTargetMs: Long = 0L,
    val isWarningVisible: Boolean = false
)

data class ScheduledStopState(
    val enabled: Boolean = false,
    val hour: Int = 23,
    val minute: Int = 0,
    val nextTriggerMs: Long = 0L,
    val nextTriggerLabel: String = "Nonaktif",
    val skippedDateKey: String? = null,
    val snoozedUntilMs: Long = 0L,
    val warningShownForTriggerMs: Long = 0L,
    val isWarningVisible: Boolean = false
)

sealed class AutoStopReason {
    data object SleepTimer : AutoStopReason()
    data object EndOfVideo : AutoStopReason()
    data object ScheduledStop : AutoStopReason()
}

data class PlayerGestureHudState(
    val gestureType: GestureType = GestureType.NONE,
    val valuePercent: Float = 0f, // 0f to 1f
    val seekTargetMs: Long = 0L,
    val seekDeltaMs: Long = 0L,
    val message: String = "",
    val isVisible: Boolean = false
)
