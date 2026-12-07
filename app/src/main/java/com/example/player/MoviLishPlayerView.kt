package com.example.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaDanger
import com.example.ui.theme.CobaltBrand
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltSoft
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOnSurface
import com.example.ui.theme.DarkOnSurfaceVariant
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.AudioSettingsState
import com.example.data.model.AudioTrackItem
import com.example.data.model.SimpleEqualizerPreset
import com.example.data.model.SubtitleCue
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrack
import com.example.ui.components.AudioOnlyOverlay
import com.example.ui.components.AudioSettingsSheet
import com.example.ui.components.GestureHudOverlay
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SubtitleOverlay
import com.example.ui.components.SubtitleSettingsSheet
import com.example.ui.components.formatTime
import com.example.player.PlayerAudioEffects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoviLishPlayerView(
    media: MediaItemEntity,
    initialPositionMs: Long,
    subtitleTracks: List<SubtitleTrack>,
    subtitleStyleConfig: SubtitleStyleConfig,
    onSavePosition: (positionMs: Long, durationMs: Long, isCompleted: Boolean) -> Unit,
    onUpdateSubtitleConfig: (SubtitleStyleConfig) -> Unit,
    onResetSubtitleConfig: (() -> Unit)? = null,
    onPickExternalSubtitle: () -> Unit,
    onBack: () -> Unit,
    isPrivateSession: Boolean = false,
    isInPipMode: Boolean = false,
    onRequestPip: (() -> Unit)? = null,
    folderPlaylist: List<MediaItemEntity> = emptyList(),
    onPlayMedia: ((MediaItemEntity) -> Unit)? = null,
    initialRepeatMode: PlayerRepeatMode = PlayerRepeatMode.OFF,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackErrorMessage by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(initialPositionMs) }
    var totalDurationMs by remember { mutableLongStateOf(media.durationMs) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectRatioMode by remember { mutableStateOf(AspectRatioMode.FIT) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    // Repeat Mode State
    var repeatMode by remember { mutableStateOf(initialRepeatMode) }

    // Folder playlist position tracking
    val currentIndex = remember(folderPlaylist, media.id) {
        val idx = folderPlaylist.indexOfFirst { it.id == media.id }
        if (idx >= 0) idx else 0
    }
    val totalInFolder = folderPlaylist.size

    val nextVideo: MediaItemEntity? = remember(folderPlaylist, currentIndex, repeatMode) {
        if (folderPlaylist.isEmpty()) null
        else if (currentIndex in 0 until folderPlaylist.size - 1) {
            folderPlaylist[currentIndex + 1]
        } else if (repeatMode == PlayerRepeatMode.REPEAT_ALL && folderPlaylist.isNotEmpty()) {
            folderPlaylist.first()
        } else null
    }

    val prevVideo: MediaItemEntity? = remember(folderPlaylist, currentIndex, repeatMode) {
        if (folderPlaylist.isEmpty()) null
        else if (currentIndex in 1 until folderPlaylist.size) {
            folderPlaylist[currentIndex - 1]
        } else if (repeatMode == PlayerRepeatMode.REPEAT_ALL && folderPlaylist.isNotEmpty()) {
            folderPlaylist.last()
        } else null
    }

    // Audio Effects & Advanced Controls
    val audioEffects = remember { PlayerAudioEffects() }
    var showAudioSheet by remember { mutableStateOf(false) }
    var availableAudioTracks by remember { mutableStateOf<List<AudioTrackItem>>(emptyList()) }
    var selectedAudioTrackIndex by remember { mutableStateOf<Int?>(null) }
    val initialVolPercent = remember {
        ((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume) * 100).toInt().coerceIn(0, 100)
    }
    var audioState by remember { mutableStateOf(AudioSettingsState(volumePercent = initialVolPercent)) }

    // Audio Mute State
    var isMuted by remember { mutableStateOf(false) }
    var savedVolumeBeforeMute by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }

    // Controls visibility & screen lock
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var sleepTimerState by remember { mutableStateOf(SleepTimerState()) }
    var sleepTimerRemainingSeconds by remember { mutableLongStateOf(0L) }

    // Active Subtitle
    var selectedSubtitleTrackId by remember {
        mutableStateOf<String?>(subtitleTracks.firstOrNull()?.id)
    }
    var activeCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var currentSubtitleText by remember { mutableStateOf<String?>(null) }

    // Gesture State
    var gestureHudState by remember { mutableStateOf(PlayerGestureHudState()) }
    var isGestureDragging by remember { mutableStateOf(false) }
    var doubleTapSeekDelta by remember { mutableStateOf<Long?>(null) }

    val coroutineScope = rememberCoroutineScope()
    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var lastTapTimestamp by remember { mutableLongStateOf(0L) }
    var lastTapPositionX by remember { mutableFloatStateOf(0f) }

    // Screen Orientation Management (Auto-detects video orientation, can be overridden manually)
    val activity = remember(context) { context.findActivity() }
    var orientationMode by remember { mutableStateOf(ScreenOrientationMode.LANDSCAPE) }
    var hasManuallyChangedOrientation by remember { mutableStateOf(false) }

    // Status Bar visibility management (user-selectable option)
    var showStatusBar by remember { mutableStateOf(false) }

    // Apply status bar show/hide
    LaunchedEffect(showStatusBar, activity) {
        activity?.window?.let { window ->
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (showStatusBar) {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            } else {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            // Restore original orientation and status bar when player exits
            activity?.requestedOrientation = originalOrientation
            activity?.window?.let { window ->
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // Proactive Auto-detection of video aspect ratio/orientation from file metadata
    LaunchedEffect(media.fileUri) {
        withContext(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()
                val uri = Uri.parse(media.fileUri)
                if (media.fileUri.startsWith("content://")) {
                    try {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                            retriever.setDataSource(pfd.fileDescriptor)
                        } ?: retriever.setDataSource(context, uri)
                    } catch (_: Exception) {
                        retriever.setDataSource(context, uri)
                    }
                } else if (media.fileUri.startsWith("file://") && uri.path != null) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(media.fileUri, HashMap())
                }
                val widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                val heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                retriever.release()

                val rawW = widthStr?.toIntOrNull() ?: 0
                val rawH = heightStr?.toIntOrNull() ?: 0
                val rot = rotationStr?.toIntOrNull() ?: 0
                val effectiveW = if (rot == 90 || rot == 270) rawH else rawW
                val effectiveH = if (rot == 90 || rot == 270) rawW else rawH

                if (effectiveW > 0 && effectiveH > 0) {
                    withContext(Dispatchers.Main) {
                        if (!hasManuallyChangedOrientation) {
                            if (effectiveH > effectiveW) {
                                orientationMode = ScreenOrientationMode.PORTRAIT
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            } else {
                                orientationMode = ScreenOrientationMode.LANDSCAPE
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Handled gracefully in onPrepared and onVideoSizeChanged
            }
        }
    }

    fun toggleOrientation() {
        hasManuallyChangedOrientation = true
        val nextMode = when (orientationMode) {
            ScreenOrientationMode.LANDSCAPE -> ScreenOrientationMode.PORTRAIT
            ScreenOrientationMode.PORTRAIT -> ScreenOrientationMode.SENSOR
            ScreenOrientationMode.SENSOR -> ScreenOrientationMode.LANDSCAPE
        }
        orientationMode = nextMode
        when (nextMode) {
            ScreenOrientationMode.LANDSCAPE -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                gestureHudState = PlayerGestureHudState(
                    gestureType = GestureType.ORIENTATION,
                    message = "Orientasi: Landscape",
                    isVisible = true
                )
            }
            ScreenOrientationMode.PORTRAIT -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                gestureHudState = PlayerGestureHudState(
                    gestureType = GestureType.ORIENTATION,
                    message = "Orientasi: Potret (Portrait)",
                    isVisible = true
                )
            }
            ScreenOrientationMode.SENSOR -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                gestureHudState = PlayerGestureHudState(
                    gestureType = GestureType.ORIENTATION,
                    message = "Orientasi: Otomatis (Sensor)",
                    isVisible = true
                )
            }
        }
    }

    // Handle Back Press
    BackHandler {
        mediaPlayer?.let { player ->
            val pos = player.currentPosition.toLong()
            val dur = player.duration.toLong().coerceAtLeast(1L)
            onSavePosition(pos, dur, pos >= dur - 5000L)
        }
        onBack()
    }

    // Keep screen on while player is active
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            audioEffects.release()
        }
    }

    fun updateAudioSettings(newState: AudioSettingsState) {
        if (newState.volumePercent != audioState.volumePercent) {
            val targetVol = ((newState.volumePercent.toFloat() / 100f) * maxVolume).toInt().coerceIn(0, maxVolume)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
        }
        if (newState.volumeBoostPercent != audioState.volumeBoostPercent) {
            audioEffects.setVolumeBoost(newState.volumeBoostPercent)
            gestureHudState = PlayerGestureHudState(
                gestureType = GestureType.AUDIO_EFFECT,
                message = if (newState.volumeBoostPercent > 0) "Volume Boost: +${newState.volumeBoostPercent}%" else "Boost Mati",
                isVisible = true
            )
        }
        if (newState.bassBoostPercent != audioState.bassBoostPercent) {
            audioEffects.setBassBoost(newState.bassBoostPercent)
        }
        if (newState.equalizerPreset != audioState.equalizerPreset) {
            audioEffects.setPreset(newState.equalizerPreset)
            gestureHudState = PlayerGestureHudState(
                gestureType = GestureType.AUDIO_EFFECT,
                message = "EQ: ${newState.equalizerPreset.displayName}",
                isVisible = true
            )
        }
        if (newState.audioDelayMs != audioState.audioDelayMs) {
            val delta = newState.audioDelayMs - audioState.audioDelayMs
            mediaPlayer?.let { player ->
                val target = (player.currentPosition - delta).toInt().coerceAtLeast(0)
                player.seekTo(target)
            }
        }
        audioState = newState
    }

    fun selectAudioTrack(trackIndex: Int) {
        try {
            mediaPlayer?.selectTrack(trackIndex)
            selectedAudioTrackIndex = trackIndex
            availableAudioTracks = availableAudioTracks.map { it.copy(isSelected = it.index == trackIndex) }
            gestureHudState = PlayerGestureHudState(
                gestureType = GestureType.AUDIO_TRACK,
                message = "Trek Audio Diubah",
                isVisible = true
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Load active subtitle cues (AI subtitles removed, only real parsed subtitles)
    LaunchedEffect(selectedSubtitleTrackId, subtitleTracks, totalDurationMs) {
        val track = subtitleTracks.find { it.id == selectedSubtitleTrackId }
        activeCues = if (track != null) {
            SubtitleParser.parse(track.uriOrContent, track.format)
        } else {
            emptyList()
        }
    }

    // Playback ticker: updates position, saves progress, and syncs subtitles
    LaunchedEffect(isPlaying, isPrepared) {
        while (isPlaying && isPrepared) {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    val pos = player.currentPosition.toLong()
                    val dur = player.duration.toLong().coerceAtLeast(1L)
                    currentPositionMs = pos
                    totalDurationMs = dur

                    // Update Subtitle
                    currentSubtitleText = SubtitleParser.findCueAt(
                        activeCues,
                        pos,
                        subtitleStyleConfig.timingOffsetMs
                    )?.text

                    // Periodic save (every 4 seconds)
                    if (pos % 4000L < 300L) {
                        onSavePosition(pos, dur, pos >= dur - 5000L)
                    }
                }
            }
            delay(250)
        }
    }

    // Auto-hide controls timer (4.5s)
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(4500)
            showControls = false
        }
    }

    // Dismiss HUD smoothly after user stops interacting
    LaunchedEffect(
        gestureHudState.isVisible,
        gestureHudState.gestureType,
        gestureHudState.valuePercent,
        gestureHudState.seekTargetMs,
        gestureHudState.message,
        isGestureDragging
    ) {
        if (gestureHudState.isVisible && !isGestureDragging) {
            delay(1000)
            gestureHudState = gestureHudState.copy(isVisible = false)
        }
    }

    // Dismiss Double Tap Ripple
    LaunchedEffect(doubleTapSeekDelta) {
        if (doubleTapSeekDelta != null) {
            delay(650)
            doubleTapSeekDelta = null
        }
    }

    // Sleep Timer countdown & auto-pause engine
    LaunchedEffect(sleepTimerState, isPlaying) {
        while (sleepTimerState.option != SleepTimerOption.OFF && isPlaying) {
            if (sleepTimerState.option == SleepTimerOption.END_OF_VIDEO) {
                if (currentPositionMs >= totalDurationMs - 1500L && totalDurationMs > 0) {
                    mediaPlayer?.pause()
                    isPlaying = false
                    sleepTimerState = SleepTimerState()
                    gestureHudState = PlayerGestureHudState(
                        gestureType = GestureType.SLEEP_TIMER,
                        message = "🌙 Waktu Tidur • Video Selesai",
                        isVisible = true
                    )
                    break
                }
            } else {
                val remaining = (sleepTimerState.targetTimestampMs - System.currentTimeMillis()) / 1000
                sleepTimerRemainingSeconds = remaining.coerceAtLeast(0)
                if (remaining <= 0) {
                    mediaPlayer?.pause()
                    isPlaying = false
                    val wasFaded = sleepTimerState.fadeOutAudio
                    sleepTimerState = SleepTimerState()
                    gestureHudState = PlayerGestureHudState(
                        gestureType = GestureType.SLEEP_TIMER,
                        message = "🌙 Waktu Tidur Tiba • Pemutaran Dijeda",
                        isVisible = true
                    )
                    if (wasFaded && savedVolumeBeforeMute > 0) {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, savedVolumeBeforeMute, 0)
                    }
                    break
                } else if (sleepTimerState.fadeOutAudio && remaining in 1..60) {
                    val factor = remaining.toFloat() / 60f
                    val targetVol = (savedVolumeBeforeMute * factor).toInt().coerceAtLeast(0)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                }
            }
            delay(1000)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("player_screen_root")
    ) {
        // Surface / TextureView for Video with Aspect Ratio Mode
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    val textureView = TextureView(ctx)
                    textureViewRef = textureView
                    textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                            val surface = Surface(surfaceTexture)
                            val player = MediaPlayer().apply {
                                setSurface(surface)
                                try {
                                    playbackErrorMessage = null
                                    val uri = Uri.parse(media.fileUri)
                                    if (media.fileUri.startsWith("content://")) {
                                        var setSuccess = false
                                        try {
                                            ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                                                if (afd.length >= 0L) {
                                                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                                } else {
                                                    setDataSource(afd.fileDescriptor)
                                                }
                                                setSuccess = true
                                            }
                                        } catch (_: Exception) {}
                                        if (!setSuccess) {
                                            setDataSource(ctx, uri)
                                        }
                                    } else if (media.fileUri.startsWith("file://") && uri.path != null) {
                                        setDataSource(uri.path!!)
                                    } else {
                                        setDataSource(ctx, uri)
                                    }
                                    prepareAsync()
                                } catch (e: SecurityException) {
                                    e.printStackTrace()
                                    isBuffering = false
                                    isPlaying = false
                                    playbackErrorMessage = "Izin membaca berkas video ditolak atau kedaluwarsa."
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    isBuffering = false
                                    isPlaying = false
                                    playbackErrorMessage = "Format video tidak didukung atau berkas tidak dapat diputar."
                                }
                                setOnErrorListener { _, what, extra ->
                                    isBuffering = false
                                    isPlaying = false
                                    isPrepared = false
                                    playbackErrorMessage = when {
                                        extra == MediaPlayer.MEDIA_ERROR_UNSUPPORTED ||
                                            extra == MediaPlayer.MEDIA_ERROR_MALFORMED ->
                                            "Format atau codec video tidak didukung oleh perangkat ini."
                                        extra == MediaPlayer.MEDIA_ERROR_IO ->
                                            "Berkas video tidak dapat dibaca dari penyimpanan."
                                        what == MediaPlayer.MEDIA_ERROR_SERVER_DIED ->
                                            "Layanan pemutar sistem terhenti. Silakan buka kembali video."
                                        else ->
                                            "Format video tidak didukung atau berkas rusak."
                                    }
                                    true
                                }
                                setOnVideoSizeChangedListener { _, w, h ->
                                    if (w > 0 && h > 0) {
                                        videoWidth = w
                                        videoHeight = h
                                        if (!hasManuallyChangedOrientation) {
                                            if (h > w) {
                                                orientationMode = ScreenOrientationMode.PORTRAIT
                                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            } else {
                                                orientationMode = ScreenOrientationMode.LANDSCAPE
                                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            }
                                        }
                                        textureView.post {
                                            applyVideoTransform(textureView, w, h, aspectRatioMode)
                                        }
                                    }
                                }
                                setOnPreparedListener { mp ->
                                    isPrepared = true
                                    isBuffering = false
                                    totalDurationMs = mp.duration.toLong()
                                    val vw = mp.videoWidth
                                    val vh = mp.videoHeight
                                    if (vw > 0 && vh > 0) {
                                        videoWidth = vw
                                        videoHeight = vh
                                        if (!hasManuallyChangedOrientation) {
                                            if (vh > vw) {
                                                orientationMode = ScreenOrientationMode.PORTRAIT
                                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            } else {
                                                orientationMode = ScreenOrientationMode.LANDSCAPE
                                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            }
                                        }
                                    }
                                    textureView.post {
                                        applyVideoTransform(textureView, videoWidth, videoHeight, aspectRatioMode)
                                    }
                                    if (initialPositionMs in 1000 until totalDurationMs - 5000L) {
                                        mp.seekTo(initialPositionMs.toInt())
                                    }

                                    // Initialize Audio Processing (Volume Boost > 100%, EQ, Bass Boost)
                                    try {
                                        audioEffects.attachToSession(mp.audioSessionId)
                                        audioEffects.setVolumeBoost(audioState.volumeBoostPercent)
                                        audioEffects.setBassBoost(audioState.bassBoostPercent)
                                        audioEffects.setPreset(audioState.equalizerPreset)
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }

                                    // Detect Available Audio Tracks
                                    try {
                                        val tracks = mutableListOf<AudioTrackItem>()
                                        mp.trackInfo?.forEachIndexed { index, info ->
                                            if (info.trackType == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) {
                                                val lang = if (!info.language.isNullOrBlank() && info.language != "und") info.language else "Audio #${tracks.size + 1}"
                                                tracks.add(AudioTrackItem(index, "Track ${tracks.size + 1}", lang, isSelected = tracks.isEmpty()))
                                            }
                                        }
                                        availableAudioTracks = tracks
                                        selectedAudioTrackIndex = tracks.firstOrNull()?.index
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }

                                    mp.start()
                                    isPlaying = true
                                }
                                setOnBufferingUpdateListener { _, _ -> }
                                setOnInfoListener { _, what, _ ->
                                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                                        isBuffering = true
                                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                                        isBuffering = false
                                    }
                                    true
                                }
                                setOnCompletionListener { completedMp ->
                                    isPlaying = false
                                    onSavePosition(totalDurationMs, totalDurationMs, true)

                                    // Check Sleep Timer rules: "kecuali sudah di set di timer"
                                    if (sleepTimerState.option == SleepTimerOption.END_OF_VIDEO) {
                                        sleepTimerState = SleepTimerState()
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.SLEEP_TIMER,
                                            message = "🌙 Waktu Tidur • Selesai di Akhir Video",
                                            isVisible = true
                                        )
                                        return@setOnCompletionListener
                                    }

                                    if (sleepTimerState.option != SleepTimerOption.OFF) {
                                        val remaining = (sleepTimerState.targetTimestampMs - System.currentTimeMillis()) / 1000
                                        if (remaining <= 0) {
                                            sleepTimerState = SleepTimerState()
                                            gestureHudState = PlayerGestureHudState(
                                                gestureType = GestureType.SLEEP_TIMER,
                                                message = "🌙 Waktu Tidur Tiba • Pemutaran Berakhir",
                                                isVisible = true
                                            )
                                            return@setOnCompletionListener
                                        }
                                    }

                                    // Check Repeat One
                                    if (repeatMode == PlayerRepeatMode.REPEAT_ONE) {
                                        completedMp.seekTo(0)
                                        completedMp.start()
                                        isPlaying = true
                                        currentPositionMs = 0L
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.REPEAT_MODE,
                                            message = "🔂 Mengulang Video Ini",
                                            isVisible = true
                                        )
                                        return@setOnCompletionListener
                                    }

                                    // Next video in the same folder
                                    val idx = folderPlaylist.indexOfFirst { it.id == media.id }
                                    val targetNext = if (folderPlaylist.isNotEmpty()) {
                                        if (idx in 0 until folderPlaylist.size - 1) {
                                            folderPlaylist[idx + 1]
                                        } else if (repeatMode == PlayerRepeatMode.REPEAT_ALL) {
                                            folderPlaylist.first()
                                        } else null
                                    } else null

                                    if (targetNext != null && onPlayMedia != null) {
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.REPEAT_MODE,
                                            message = "▶ Memutar: ${targetNext.title}",
                                            isVisible = true
                                        )
                                        onPlayMedia(targetNext)
                                    } else {
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.REPEAT_MODE,
                                            message = "Semua video dalam folder selesai",
                                            isVisible = true
                                        )
                                    }
                                }
                            }
                            mediaPlayer = player
                            textureView.post {
                                applyVideoTransform(textureView, videoWidth, videoHeight, aspectRatioMode)
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                            textureView.post {
                                applyVideoTransform(textureView, videoWidth, videoHeight, aspectRatioMode)
                            }
                        }
                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            audioEffects.release()
                            mediaPlayer?.let { player ->
                                val pos = player.currentPosition.toLong()
                                val dur = player.duration.toLong().coerceAtLeast(1L)
                                onSavePosition(pos, dur, pos >= dur - 5000L)
                                player.stop()
                                player.release()
                            }
                            mediaPlayer = null
                            textureViewRef = null
                            return true
                        }
                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {}
                    }
                    textureView
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtitle Overlay (renders on top of video, below HUD/controls)
        if (!audioState.isAudioOnlyMode) {
            SubtitleOverlay(
                text = currentSubtitleText,
                config = subtitleStyleConfig
            )
        }

        // Audio-Only Mode Fullscreen View
        if (audioState.isAudioOnlyMode) {
            AudioOnlyOverlay(
                videoTitle = media.title,
                isPlaying = isPlaying,
                currentTimeStr = formatTime(currentPositionMs),
                totalDurationStr = formatTime(totalDurationMs),
                onPlayPauseToggle = {
                    mediaPlayer?.let { player ->
                        if (player.isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else {
                            player.start()
                            isPlaying = true
                        }
                    }
                },
                onSeekDelta = { deltaMs ->
                    mediaPlayer?.let { player ->
                        val target = (player.currentPosition + deltaMs).coerceIn(0, totalDurationMs).toInt()
                        player.seekTo(target)
                        currentPositionMs = target.toLong()
                    }
                },
                onExitAudioOnlyMode = {
                    audioState = audioState.copy(isAudioOnlyMode = false)
                }
            )
        }

        // Unified High-Responsiveness Gesture Touch Handler Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked) {
                    if (isLocked) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUp()) {
                                    change.consume()
                                    // Tapping when locked shows the lock hint
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.LOCK_INFO,
                                        message = "Layar Terkunci • Ketuk buka kunci",
                                        isVisible = true
                                    )
                                    break
                                }
                            }
                        }
                        return@pointerInput
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val startY = down.position.y
                        val startTime = down.uptimeMillis
                        var totalDragX = 0f
                        var totalDragY = 0f
                        var activeGesture = GestureType.NONE
                        var gestureCommitted = false
                        val startPositionMs = mediaPlayer?.currentPosition?.toLong() ?: 0L

                        val window = (context as? Activity)?.window
                        val curBright = window?.attributes?.screenBrightness ?: -1f
                        val initBrightness = if (curBright < 0f) 0.5f else curBright
                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val initVolume = curVol.toFloat() / maxVolume

                        val pointerId = down.id

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                            if (change.changedToUp()) {
                                change.consume()
                                isGestureDragging = false
                                if (gestureCommitted) {
                                    if (activeGesture == GestureType.SEEK) {
                                        mediaPlayer?.seekTo(gestureHudState.seekTargetMs.toInt())
                                        currentPositionMs = gestureHudState.seekTargetMs
                                    }
                                } else {
                                    // Touch released before dragging -> Tap Detection
                                    val elapsed = change.uptimeMillis - startTime
                                    if (elapsed < 320L) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastTapTimestamp < 350L && abs(startX - lastTapPositionX) < 140f) {
                                            // DOUBLE TAP DETECTED
                                            singleTapJob?.cancel()
                                            singleTapJob = null
                                            lastTapTimestamp = 0L

                                            val isRightSide = startX > size.width / 2
                                            val delta = if (isRightSide) 10000L else -10000L
                                            doubleTapSeekDelta = delta

                                            mediaPlayer?.let { player ->
                                                val target = (player.currentPosition + delta).coerceIn(0L, totalDurationMs)
                                                player.seekTo(target.toInt())
                                                currentPositionMs = target
                                            }
                                        } else {
                                            // FIRST TAP (wait briefly to distinguish single tap vs double tap)
                                            lastTapTimestamp = now
                                            lastTapPositionX = startX
                                            singleTapJob?.cancel()
                                            singleTapJob = coroutineScope.launch {
                                                delay(300)
                                                showControls = !showControls
                                            }
                                        }
                                    }
                                }
                                break
                            }

                            val dragX = change.position.x - startX
                            val dragY = change.position.y - startY
                            totalDragX = dragX
                            totalDragY = dragY

                            if (!gestureCommitted) {
                                val distSq = dragX * dragX + dragY * dragY
                                if (distSq > 400f) { // 20px threshold
                                    singleTapJob?.cancel()
                                    gestureCommitted = true
                                    isGestureDragging = true
                                    activeGesture = if (abs(dragX) > abs(dragY) * 1.15f) {
                                        GestureType.SEEK
                                    } else if (startX < size.width / 2) {
                                        GestureType.BRIGHTNESS
                                    } else {
                                        GestureType.VOLUME
                                    }
                                }
                            }

                            if (gestureCommitted) {
                                change.consume()
                                when (activeGesture) {
                                    GestureType.SEEK -> {
                                        val seekRatio = totalDragX / size.width
                                        val seekDelta = (seekRatio * 90000L).toLong()
                                        val target = (startPositionMs + seekDelta).coerceIn(0L, totalDurationMs)
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.SEEK,
                                            seekTargetMs = target,
                                            seekDeltaMs = seekDelta,
                                            isVisible = true
                                        )
                                    }
                                    GestureType.BRIGHTNESS -> {
                                        val delta = -totalDragY / size.height
                                        val newBright = (initBrightness + delta).coerceIn(0.05f, 1f)
                                        (context as? Activity)?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = newBright
                                            win.attributes = lp
                                        }
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.BRIGHTNESS,
                                            valuePercent = newBright,
                                            isVisible = true
                                        )
                                    }
                                    GestureType.VOLUME -> {
                                        val delta = -totalDragY / size.height
                                        val newVolPercent = (initVolume + delta).coerceIn(0f, 1f)
                                        val targetVol = (newVolPercent * maxVolume).toInt()
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.VOLUME,
                                            valuePercent = newVolPercent,
                                            isVisible = true
                                        )
                                    }
                                    else -> {}
                                }
                            }
                        }
                    }
                }
        )

        // Gesture HUD Overlay (Brightness / Volume / Seek / Double-Tap / Aspect Ratio / Lock Info)
        if (!isInPipMode) {
            GestureHudOverlay(
                hudState = gestureHudState,
                doubleTapSeekDelta = doubleTapSeekDelta
            )
        }

        // Playback Error Overlay (e.g. Unsupported format or inaccessible URI)
        if (playbackErrorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9090B10))
                    .padding(24.dp)
                    .testTag("player_error_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(DarkSurface)
                        .border(1.dp, CinemaDanger.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = CinemaDanger,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Tidak Dapat Memutar Video",
                        color = DarkOnSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playbackErrorMessage!!,
                        color = DarkOnSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    androidx.compose.material3.Button(
                        onClick = onBack,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = CobaltBrand),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_error_close_player")
                    ) {
                        Text(
                            text = "Tutup Pemutar",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else if (isBuffering && !isPrepared) {
            // Buffering Indicator
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(DarkBackground.copy(alpha = 0.88f))
                        .border(1.dp, DarkOutline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    CircularProgressIndicator(
                        color = CobaltBright,
                        modifier = Modifier.size(44.dp),
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Memuat pemutaran video...",
                        color = DarkOnSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Floating Lock Status / Unlock Button (Visible when locked)
        AnimatedVisibility(
            visible = isLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 28.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkSurface.copy(alpha = 0.92f))
                    .border(1.dp, CobaltBright.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .clickable {
                        isLocked = false
                        showControls = true
                        gestureHudState = PlayerGestureHudState(
                            gestureType = GestureType.LOCK_INFO,
                            message = "Kunci Layar Terbuka",
                            isVisible = true
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("btn_unlock_banner"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Buka Kunci Layar",
                    tint = CobaltBright,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Layar Terkunci • Ketuk untuk membuka",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Full Controls Overlay (Hidden when locked or in PiP)
        AnimatedVisibility(
            visible = showControls && !isLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val ctrlBtnShape = RoundedCornerShape(11.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xCC090B10),
                                0.30f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1.0f to Color(0xE6090B10)
                            )
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        showControls = false
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Control Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            mediaPlayer?.let { player ->
                                val pos = player.currentPosition.toLong()
                                val dur = player.duration.toLong().coerceAtLeast(1L)
                                onSavePosition(pos, dur, pos >= dur - 5000L)
                            }
                            onBack()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(ctrlBtnShape)
                            .background(DarkSurface.copy(alpha = 0.78f))
                            .border(1.dp, Color(0x22FFFFFF), ctrlBtnShape)
                            .testTag("btn_player_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = media.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        val subInfo = buildString {
                            if (!media.seriesName.isNullOrBlank()) {
                                append(media.seriesName)
                                if (media.seasonNumber != null && media.episodeNumber != null) {
                                    append(" • S${media.seasonNumber}E${media.episodeNumber}")
                                }
                                append(" • ")
                            }
                            append(media.format)
                            if (totalInFolder > 1 && currentIndex >= 0) {
                                append(" • Video ${currentIndex + 1}/$totalInFolder")
                            }
                            if (media.cloudProvider != null) {
                                append(" • ${media.cloudProvider}")
                            }
                        }
                        Text(
                            text = subInfo,
                            color = DarkOnSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Mute / Unmute Quick Audio Button
                        IconButton(
                            onClick = {
                                if (isMuted) {
                                    val restoreVol = if (savedVolumeBeforeMute > 0) savedVolumeBeforeMute else (maxVolume / 2)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restoreVol, 0)
                                    isMuted = false
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.VOLUME,
                                        valuePercent = restoreVol.toFloat() / maxVolume,
                                        isVisible = true
                                    )
                                } else {
                                    savedVolumeBeforeMute = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                                    isMuted = true
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.VOLUME,
                                        valuePercent = 0f,
                                        isVisible = true
                                    )
                                }
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(if (isMuted) CinemaDanger.copy(alpha = 0.25f) else DarkSurface.copy(alpha = 0.72f))
                                .testTag("btn_quick_mute")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = if (isMuted) "Nyalakan Suara" else "Bisukan Suara",
                                tint = if (isMuted) CinemaDanger else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Complete Audio Controls Button
                        val hasAudioFx = audioState.volumeBoostPercent > 0 || audioState.bassBoostPercent > 0 || audioState.isAudioOnlyMode
                        IconButton(
                            onClick = { showAudioSheet = true },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(if (hasAudioFx) CobaltBrand.copy(alpha = 0.85f) else DarkSurface.copy(alpha = 0.72f))
                                .testTag("btn_audio_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Pengaturan Audio Lengkap",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Screen Orientation Toggle Button
                        IconButton(
                            onClick = { toggleOrientation() },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(if (orientationMode == ScreenOrientationMode.PORTRAIT) CobaltBrand.copy(alpha = 0.85f) else DarkSurface.copy(alpha = 0.72f))
                                .testTag("btn_orientation_toggle")
                        ) {
                            Icon(
                                imageVector = when (orientationMode) {
                                    ScreenOrientationMode.PORTRAIT -> Icons.Default.StayCurrentPortrait
                                    ScreenOrientationMode.LANDSCAPE -> Icons.Default.ScreenRotation
                                    ScreenOrientationMode.SENSOR -> Icons.Default.ScreenRotation
                                },
                                contentDescription = "Ganti Orientasi Layar (${orientationMode.label})",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Picture-in-Picture Button
                        if (onRequestPip != null) {
                            IconButton(
                                onClick = { onRequestPip() },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(ctrlBtnShape)
                                    .background(DarkSurface.copy(alpha = 0.72f))
                                    .testTag("btn_pip_mode")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPictureAlt,
                                    contentDescription = "Picture-in-Picture (Layar Mengambang)",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Aspect Ratio Button
                        IconButton(
                            onClick = {
                                aspectRatioMode = when (aspectRatioMode) {
                                    AspectRatioMode.FILL_CROP -> AspectRatioMode.FIT
                                    AspectRatioMode.FIT -> AspectRatioMode.RATIO_16_9
                                    AspectRatioMode.RATIO_16_9 -> AspectRatioMode.RATIO_4_3
                                    AspectRatioMode.RATIO_4_3 -> AspectRatioMode.FILL_CROP
                                }
                                textureViewRef?.let { tv ->
                                    tv.post {
                                        applyVideoTransform(tv, videoWidth, videoHeight, aspectRatioMode)
                                    }
                                }
                                gestureHudState = PlayerGestureHudState(
                                    gestureType = GestureType.ASPECT_RATIO,
                                    message = "Rasio: ${aspectRatioMode.label}",
                                    isVisible = true
                                )
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(DarkSurface.copy(alpha = 0.72f))
                                .testTag("btn_aspect_ratio")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AspectRatio,
                                contentDescription = "Rasio Layar",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Status Bar Toggle Button
                        IconButton(
                            onClick = {
                                showStatusBar = !showStatusBar
                                gestureHudState = PlayerGestureHudState(
                                    gestureType = GestureType.ASPECT_RATIO,
                                    message = if (showStatusBar) "Bilah Status: Tampil" else "Bilah Status: Disembunyikan",
                                    isVisible = true
                                )
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(if (showStatusBar) CobaltBrand.copy(alpha = 0.85f) else DarkSurface.copy(alpha = 0.72f))
                                .testTag("btn_toggle_status_bar")
                        ) {
                            Icon(
                                imageVector = if (showStatusBar) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (showStatusBar) "Sembunyikan Bilah Status" else "Tampilkan Bilah Status",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Lock Screen Button
                        IconButton(
                            onClick = {
                                isLocked = true
                                showControls = false
                                gestureHudState = PlayerGestureHudState(
                                    gestureType = GestureType.LOCK_INFO,
                                    message = "Layar Dikunci",
                                    isVisible = true
                                )
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(DarkSurface.copy(alpha = 0.72f))
                                .testTag("btn_lock_screen")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Kunci Layar",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Sleep Timer Button
                        IconButton(
                            onClick = { showSleepTimerSheet = true },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(
                                    if (sleepTimerState.option != SleepTimerOption.OFF) CobaltBrand.copy(alpha = 0.85f)
                                    else DarkSurface.copy(alpha = 0.72f)
                                )
                                .testTag("btn_sleep_timer")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Timer Tidur",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Repeat Mode Button
                        IconButton(
                            onClick = {
                                repeatMode = when (repeatMode) {
                                    PlayerRepeatMode.OFF -> PlayerRepeatMode.REPEAT_ALL
                                    PlayerRepeatMode.REPEAT_ALL -> PlayerRepeatMode.REPEAT_ONE
                                    PlayerRepeatMode.REPEAT_ONE -> PlayerRepeatMode.OFF
                                }
                                val msg = when (repeatMode) {
                                    PlayerRepeatMode.REPEAT_ALL -> "Ulangi Folder: Berulang memutar video dalam folder"
                                    PlayerRepeatMode.REPEAT_ONE -> "Ulangi Video: Memutar video ini berulang-ulang"
                                    PlayerRepeatMode.OFF -> "Putar Berurutan: Lanjut video selanjutnya"
                                }
                                gestureHudState = PlayerGestureHudState(
                                    gestureType = GestureType.REPEAT_MODE,
                                    message = msg,
                                    isVisible = true
                                )
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(
                                    if (repeatMode != PlayerRepeatMode.OFF) CobaltBrand.copy(alpha = 0.85f)
                                    else DarkSurface.copy(alpha = 0.72f)
                                )
                                .testTag("btn_repeat_mode")
                        ) {
                            Icon(
                                imageVector = when (repeatMode) {
                                    PlayerRepeatMode.REPEAT_ONE -> Icons.Default.RepeatOne
                                    PlayerRepeatMode.REPEAT_ALL -> Icons.Default.Repeat
                                    PlayerRepeatMode.OFF -> Icons.Default.Repeat
                                },
                                contentDescription = "Mode Pengulangan (${repeatMode.label})",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Subtitle Button
                        IconButton(
                            onClick = { showSubtitleSheet = true },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(
                                    if (selectedSubtitleTrackId != null) CobaltBrand.copy(alpha = 0.85f)
                                    else DarkSurface.copy(alpha = 0.72f)
                                )
                                .testTag("btn_open_subtitles")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Subtitles,
                                contentDescription = "Subtitle",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Playback Speed Button & Menu
                        Box {
                            IconButton(
                                onClick = { showSpeedMenu = true },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(ctrlBtnShape)
                                    .background(
                                        if (playbackSpeed != 1.0f) CobaltBrand.copy(alpha = 0.85f)
                                        else DarkSurface.copy(alpha = 0.72f)
                                    )
                                    .testTag("btn_speed")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = "Kecepatan Putar",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false },
                                modifier = Modifier.background(DarkSurface)
                            ) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${speed}x",
                                                color = if (playbackSpeed == speed) CobaltBright else Color.White,
                                                fontWeight = if (playbackSpeed == speed) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            playbackSpeed = speed
                                            showSpeedMenu = false
                                            try {
                                                mediaPlayer?.playbackParams = PlaybackParams().setSpeed(speed)
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Middle Center Play/Pause & 10s Skips
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val centerActionShape = RoundedCornerShape(14.dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Previous Video in Folder Button
                        IconButton(
                            onClick = {
                                if (prevVideo != null && onPlayMedia != null) {
                                    onPlayMedia(prevVideo)
                                }
                            },
                            enabled = prevVideo != null && onPlayMedia != null,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(centerActionShape)
                                .background(DarkSurface.copy(alpha = 0.76f))
                                .border(1.dp, Color(0x22FFFFFF), centerActionShape)
                                .testTag("btn_skip_previous")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Video Sebelumnya dalam Folder",
                                tint = if (prevVideo != null && onPlayMedia != null) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        // Rewind 10s Button
                        IconButton(
                            onClick = {
                                doubleTapSeekDelta = -10000L
                                mediaPlayer?.let { player ->
                                    val target = (player.currentPosition - 10000L).coerceAtLeast(0L)
                                    player.seekTo(target.toInt())
                                    currentPositionMs = target
                                }
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(centerActionShape)
                                .background(DarkSurface.copy(alpha = 0.76f))
                                .border(1.dp, Color(0x22FFFFFF), centerActionShape)
                                .testTag("btn_rewind_10s")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FastRewind,
                                contentDescription = "Mundur 10 Detik",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        // Play / Pause / Replay Button (Solid Electric Blue Rounded Rectangle)
                        val isVideoEnded = !isPlaying && currentPositionMs >= totalDurationMs - 1500L && totalDurationMs > 0
                        IconButton(
                            onClick = {
                                mediaPlayer?.let { player ->
                                    if (isVideoEnded) {
                                        player.seekTo(0)
                                        player.start()
                                        isPlaying = true
                                        currentPositionMs = 0L
                                    } else if (player.isPlaying) {
                                        player.pause()
                                        isPlaying = false
                                        onSavePosition(player.currentPosition.toLong(), totalDurationMs, false)
                                    } else {
                                        player.start()
                                        isPlaying = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(CobaltBrand)
                                .testTag("btn_play_pause")
                        ) {
                            Icon(
                                imageVector = when {
                                    isVideoEnded -> Icons.Default.Replay
                                    isPlaying -> Icons.Default.Pause
                                    else -> Icons.Default.PlayArrow
                                },
                                contentDescription = if (isPlaying) "Jeda" else "Putar",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        // Forward 10s Button
                        IconButton(
                            onClick = {
                                doubleTapSeekDelta = 10000L
                                mediaPlayer?.let { player ->
                                    val target = (player.currentPosition + 10000L).coerceIn(0L, totalDurationMs)
                                    player.seekTo(target.toInt())
                                    currentPositionMs = target
                                }
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(centerActionShape)
                                .background(DarkSurface.copy(alpha = 0.76f))
                                .border(1.dp, Color(0x22FFFFFF), centerActionShape)
                                .testTag("btn_forward_10s")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FastForward,
                                contentDescription = "Maju 10 Detik",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        // Next Video in Folder Button
                        IconButton(
                            onClick = {
                                if (nextVideo != null && onPlayMedia != null) {
                                    onPlayMedia(nextVideo)
                                }
                            },
                            enabled = nextVideo != null && onPlayMedia != null,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(centerActionShape)
                                .background(DarkSurface.copy(alpha = 0.76f))
                                .border(1.dp, Color(0x22FFFFFF), centerActionShape)
                                .testTag("btn_skip_next")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Video Selanjutnya dalam Folder",
                                tint = if (nextVideo != null && onPlayMedia != null) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // Bottom Timeline & Quick Action Controls Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Slider(
                        value = currentPositionMs.toFloat().coerceIn(0f, totalDurationMs.toFloat().coerceAtLeast(1f)),
                        onValueChange = { newPos ->
                            currentPositionMs = newPos.toLong()
                        },
                        onValueChangeFinished = {
                            mediaPlayer?.seekTo(currentPositionMs.toInt())
                        },
                        valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(1f),
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White)
                                    .border(2.dp, CobaltBright, RoundedCornerShape(4.dp))
                            )
                        },
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                modifier = Modifier.height(4.dp),
                                colors = SliderDefaults.colors(
                                    activeTrackColor = CobaltBright,
                                    inactiveTrackColor = Color(0x38FFFFFF)
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .testTag("player_progress_slider")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Timestamps & Quick Status Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatTime(currentPositionMs),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = " / ${formatTime(totalDurationMs)}",
                                color = DarkOnSurfaceVariant,
                                fontSize = 12.sp
                            )
                            val remainingMs = (totalDurationMs - currentPositionMs).coerceAtLeast(0L)
                            if (remainingMs > 0) {
                                Text(
                                    text = " (-${formatTime(remainingMs)})",
                                    color = DarkOnSurfaceVariant.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Subtitle chip
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selectedSubtitleTrackId != null) CobaltBrand.copy(alpha = 0.85f)
                                        else DarkSurface.copy(alpha = 0.82f)
                                    )
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                    .clickable { showSubtitleSheet = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (selectedSubtitleTrackId != null) "CC AKTIF" else "CC MATI",
                                    color = if (selectedSubtitleTrackId != null) Color.White else DarkOnSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Speed chip
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (playbackSpeed != 1.0f) CobaltBrand.copy(alpha = 0.85f)
                                        else DarkSurface.copy(alpha = 0.82f)
                                    )
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                    .clickable { showSpeedMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${playbackSpeed}x",
                                    color = if (playbackSpeed != 1.0f) Color.White else DarkOnSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Repeat Mode chip
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (repeatMode != PlayerRepeatMode.OFF) CobaltBrand.copy(alpha = 0.85f)
                                        else DarkSurface.copy(alpha = 0.82f)
                                    )
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                    .clickable {
                                        repeatMode = when (repeatMode) {
                                            PlayerRepeatMode.OFF -> PlayerRepeatMode.REPEAT_ALL
                                            PlayerRepeatMode.REPEAT_ALL -> PlayerRepeatMode.REPEAT_ONE
                                            PlayerRepeatMode.REPEAT_ONE -> PlayerRepeatMode.OFF
                                        }
                                        val msg = when (repeatMode) {
                                            PlayerRepeatMode.REPEAT_ALL -> "Ulangi Folder: Berulang memutar video dalam folder"
                                            PlayerRepeatMode.REPEAT_ONE -> "Ulangi Video: Memutar video ini berulang-ulang"
                                            PlayerRepeatMode.OFF -> "Putar Berurutan: Lanjut video selanjutnya"
                                        }
                                        gestureHudState = PlayerGestureHudState(
                                            gestureType = GestureType.REPEAT_MODE,
                                            message = msg,
                                            isVisible = true
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("pill_repeat_mode")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when (repeatMode) {
                                            PlayerRepeatMode.REPEAT_ONE -> Icons.Default.RepeatOne
                                            PlayerRepeatMode.REPEAT_ALL -> Icons.Default.Repeat
                                            PlayerRepeatMode.OFF -> Icons.Default.Repeat
                                        },
                                        contentDescription = null,
                                        tint = if (repeatMode != PlayerRepeatMode.OFF) Color.White else DarkOnSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = when (repeatMode) {
                                            PlayerRepeatMode.REPEAT_ALL -> "ULANG: FOLDER"
                                            PlayerRepeatMode.REPEAT_ONE -> "ULANG: 1 VIDEO"
                                            PlayerRepeatMode.OFF -> "LANJUT: AUTO"
                                        },
                                        color = if (repeatMode != PlayerRepeatMode.OFF) Color.White else DarkOnSurfaceVariant,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Sleep Timer Active chip
                            if (sleepTimerState.option != SleepTimerOption.OFF) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CobaltBrand.copy(alpha = 0.85f))
                                        .border(1.dp, CobaltBright, RoundedCornerShape(8.dp))
                                        .clickable { showSleepTimerSheet = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("pill_sleep_timer")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Bedtime,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (sleepTimerState.option == SleepTimerOption.END_OF_VIDEO) {
                                                "TIDUR: SELESAI"
                                            } else {
                                                val mins = (sleepTimerRemainingSeconds / 60).coerceAtLeast(0)
                                                val secs = (sleepTimerRemainingSeconds % 60).coerceAtLeast(0)
                                                "TIDUR: ${mins}m ${secs}s"
                                            },
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Audio Effect chip
                            if (audioState.volumeBoostPercent > 0 || audioState.bassBoostPercent > 0 || audioState.equalizerPreset != SimpleEqualizerPreset.NORMAL || audioState.audioDelayMs != 0L) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CobaltBrand.copy(alpha = 0.85f))
                                        .border(1.dp, CobaltBright, RoundedCornerShape(8.dp))
                                        .clickable { showAudioSheet = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("pill_audio_effect")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.GraphicEq,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (audioState.volumeBoostPercent > 0) "+${audioState.volumeBoostPercent}% BOOST" else "AUDIO FX",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtitle Settings Bottom Sheet
        if (showSubtitleSheet && !isInPipMode) {
            SubtitleSettingsSheet(
                tracks = subtitleTracks,
                selectedTrackId = selectedSubtitleTrackId,
                config = subtitleStyleConfig,
                onSelectTrack = { trackId ->
                    selectedSubtitleTrackId = trackId
                },
                onUpdateConfig = onUpdateSubtitleConfig,
                onResetToGlobal = {
                    onResetSubtitleConfig?.invoke()
                },
                onPickExternalFile = {
                    onPickExternalSubtitle()
                    showSubtitleSheet = false
                },
                onDismiss = { showSubtitleSheet = false }
            )
        }

        // Complete Audio Settings Bottom Sheet
        if (showAudioSheet && !isInPipMode) {
            AudioSettingsSheet(
                audioState = audioState,
                availableAudioTracks = availableAudioTracks,
                selectedAudioTrackIndex = selectedAudioTrackIndex,
                onUpdateAudioState = { newState ->
                    updateAudioSettings(newState)
                },
                onSelectAudioTrack = { trackIndex ->
                    selectAudioTrack(trackIndex)
                },
                onToggleAudioOnlyMode = { enabled ->
                    audioState = audioState.copy(isAudioOnlyMode = enabled)
                },
                onDismiss = { showAudioSheet = false }
            )
        }

        // Sleep Timer Bottom Sheet
        if (showSleepTimerSheet && !isInPipMode) {
            SleepTimerSheet(
                state = sleepTimerState,
                onSetTimer = { newState ->
                    sleepTimerState = newState
                    showSleepTimerSheet = false
                    if (newState.option != SleepTimerOption.OFF) {
                        val msg = if (newState.option == SleepTimerOption.END_OF_VIDEO) {
                            "Timer: Berhenti di akhir video"
                        } else {
                            val mins = ((newState.targetTimestampMs - System.currentTimeMillis()) / 60000L).coerceAtLeast(1)
                            "Timer tidur: $mins menit"
                        }
                        gestureHudState = PlayerGestureHudState(
                            gestureType = GestureType.SLEEP_TIMER,
                            message = msg,
                            isVisible = true
                        )
                    } else {
                        gestureHudState = PlayerGestureHudState(
                            gestureType = GestureType.SLEEP_TIMER,
                            message = "Timer tidur dinonaktifkan",
                            isVisible = true
                        )
                    }
                },
                onDismiss = { showSleepTimerSheet = false }
            )
        }
    }
}

enum class ScreenOrientationMode(val label: String) {
    LANDSCAPE("Landscape"),
    PORTRAIT("Potret (Portrait)"),
    SENSOR("Otomatis (Sensor)")
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun applyVideoTransform(
    view: TextureView,
    vWidth: Int,
    vHeight: Int,
    mode: AspectRatioMode
) {
    val viewWidth = view.width
    val viewHeight = view.height
    if (vWidth <= 0 || vHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) return

    val matrix = android.graphics.Matrix()
    val videoAspect = vWidth.toFloat() / vHeight.toFloat()
    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()

    val scaleX: Float
    val scaleY: Float

    when (mode) {
        AspectRatioMode.FILL_CROP -> {
            // Rasio ukuran asli video digunakan dan otomatis dibesarkan sampai penuh di layar
            // tanpa distorsi (rasio tetap)
            if (videoAspect > viewAspect) {
                // Video lebih lebar: perbesar dimensi X proporsional terhadap tinggi layar
                scaleX = videoAspect / viewAspect
                scaleY = 1.0f
            } else {
                // Video lebih tinggi: perbesar dimensi Y proporsional terhadap lebar layar
                scaleX = 1.0f
                scaleY = viewAspect / videoAspect
            }
        }
        AspectRatioMode.FIT -> {
            // Muat seluruh frame video di dalam layar dengan rasio asli utuh
            if (videoAspect > viewAspect) {
                scaleX = 1.0f
                scaleY = viewAspect / videoAspect
            } else {
                scaleX = videoAspect / viewAspect
                scaleY = 1.0f
            }
        }
        AspectRatioMode.RATIO_16_9 -> {
            val targetAspect = 16f / 9f
            if (targetAspect > viewAspect) {
                scaleX = 1.0f
                scaleY = viewAspect / targetAspect
            } else {
                scaleX = targetAspect / viewAspect
                scaleY = 1.0f
            }
        }
        AspectRatioMode.RATIO_4_3 -> {
            val targetAspect = 4f / 3f
            if (targetAspect > viewAspect) {
                scaleX = 1.0f
                scaleY = viewAspect / targetAspect
            } else {
                scaleX = targetAspect / viewAspect
                scaleY = 1.0f
            }
        }
    }

    val pivotX = viewWidth / 2f
    val pivotY = viewHeight / 2f
    matrix.setScale(scaleX, scaleY, pivotX, pivotY)
    view.setTransform(matrix)
}

