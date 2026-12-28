package com.example.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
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
import com.example.ui.components.StopWarningOverlay
import com.example.ui.components.SubtitleOverlay
import com.example.ui.components.SubtitleSettingsSheet
import com.example.ui.components.formatTime
import com.example.util.VideoSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.example.ui.theme.CinemaDanger
import com.example.ui.theme.CobaltBrand
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltSoft
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOnSurface
import com.example.ui.theme.DarkOnSurfaceVariant
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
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
    showExternalFolderAccessAction: Boolean = false,
    onRequestExternalFolderAccess: (() -> Unit)? = null,
    screenSleepWhenPaused: Boolean = true,
    sleepTimerState: SleepTimerState = SleepTimerState(),
    sleepTimerRemainingSeconds: Long = 0L,
    onSetSleepTimer: ((SleepTimerState) -> Unit)? = null,
    onExtendSleepTimer: ((Int) -> Unit)? = null,
    onCancelSleepTimer: (() -> Unit)? = null,
    scheduledStopState: ScheduledStopState = ScheduledStopState(),
    scheduledStopRemainingSeconds: Long = 0L,
    onSnoozeScheduledStop: ((Int) -> Unit)? = null,
    onSkipScheduledStopToday: (() -> Unit)? = null,
    autoStopEvents: Flow<AutoStopReason> = emptyFlow(),
    onDeleteCurrentVideo: ((MediaItemEntity, List<MediaItemEntity>) -> Unit)? = null,
    onRenameCurrentVideo: ((MediaItemEntity, String) -> Unit)? = null,
    playlistSortOrder: VideoSortOrder = VideoSortOrder.NAME_ASC,
    onChangePlaylistSortOrder: ((VideoSortOrder) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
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

    // Folder playlist position tracking (match by id or fileUri for active File Manager video)
    val currentIndex = remember(folderPlaylist, media.id, media.fileUri) {
        val idxById = folderPlaylist.indexOfFirst { it.id == media.id }
        if (idxById >= 0) idxById
        else folderPlaylist.indexOfFirst { it.fileUri == media.fileUri }.coerceAtLeast(0)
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
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteCurrentDialog by remember { mutableStateOf(false) }
    var showRenameCurrentDialog by remember { mutableStateOf(false) }
    var renameInputText by remember { mutableStateOf(media.title) }
    var showSortPlaylistDialog by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var localSleepTimerState by remember { mutableStateOf(sleepTimerState) }
    var localSleepTimerRemainingSeconds by remember { mutableLongStateOf(sleepTimerRemainingSeconds) }

    val effectiveSleepTimer = if (onSetSleepTimer != null) sleepTimerState else localSleepTimerState
    val effectiveSleepRemaining = if (onSetSleepTimer != null) sleepTimerRemainingSeconds else localSleepTimerRemainingSeconds

    fun updateSleepTimer(newState: SleepTimerState) {
        if (onSetSleepTimer != null) {
            onSetSleepTimer(newState)
        } else {
            localSleepTimerState = newState
        }
    }

    // Embedded MKV + External Subtitles
    var embeddedSubtitleTracks by remember { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    val allSubtitleTracks = remember(embeddedSubtitleTracks, subtitleTracks) {
        embeddedSubtitleTracks + subtitleTracks
    }
    var hasUserChangedSubtitle by remember { mutableStateOf(false) }
    var selectedSubtitleTrackId by remember {
        mutableStateOf<String?>(subtitleTracks.firstOrNull()?.id)
    }
    var activeCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var currentExternalSubtitleText by remember { mutableStateOf<String?>(null) }
    var currentEmbeddedSubtitleText by remember { mutableStateOf<String?>(null) }
    var currentEmbeddedBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    // Auto-select newly added external track when user picks one manually
    LaunchedEffect(subtitleTracks) {
        if (subtitleTracks.isNotEmpty() && selectedSubtitleTrackId == null && !hasUserChangedSubtitle) {
            selectedSubtitleTrackId = subtitleTracks.first().id
        } else if (subtitleTracks.any { it.isExternal && it.id.startsWith("ext_") }) {
            val latestCustom = subtitleTracks.lastOrNull { it.id.startsWith("ext_") }
            if (latestCustom != null) {
                selectedSubtitleTrackId = latestCustom.id
            }
        }
    }

    // Gesture State
    var gestureHudState by remember { mutableStateOf(PlayerGestureHudState()) }
    var isGestureDragging by remember { mutableStateOf(false) }
    var doubleTapSeekDelta by remember { mutableStateOf<Long?>(null) }

    val coroutineScope = rememberCoroutineScope()
    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var lastTapTimestamp by remember { mutableLongStateOf(0L) }
    var lastTapPositionX by remember { mutableFloatStateOf(0f) }

    // Latest callbacks for ExoPlayer Listener across state changes
    val latestFolderPlaylist by rememberUpdatedState(folderPlaylist)
    val latestRepeatMode by rememberUpdatedState(repeatMode)
    val latestSleepTimer by rememberUpdatedState(effectiveSleepTimer)
    val latestOnPlayMedia by rememberUpdatedState(onPlayMedia)
    val latestNeedsFolderAccess by rememberUpdatedState(showExternalFolderAccessAction)
    val latestOnSavePosition by rememberUpdatedState(onSavePosition)
    val latestOnBack by rememberUpdatedState(onBack)
    val latestAudioState by rememberUpdatedState(audioState)
    val latestExternalSubtitles by rememberUpdatedState(subtitleTracks)

    // Screen Orientation Management
    val activity = remember(context) { context.findActivity() }
    var orientationMode by remember { mutableStateOf(ScreenOrientationMode.LANDSCAPE) }
    var hasManuallyChangedOrientation by remember { mutableStateOf(false) }
    var showStatusBar by remember { mutableStateOf(false) }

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
            activity?.requestedOrientation = originalOrientation
            activity?.window?.let { window ->
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // Proactive Auto-detection of video orientation from metadata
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
            } catch (_: Exception) {
                // Handled gracefully in onVideoSizeChanged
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

    // Initialize and manage Media3 ExoPlayer lifecycle
    DisposableEffect(media.fileUri) {
        val createdPlayer: ExoPlayer? = try {
            ExoPlayer.Builder(context).build().apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                isBuffering = true
                            }
                            Player.STATE_READY -> {
                                isPrepared = true
                                isBuffering = false
                                playbackErrorMessage = null
                                val dur = duration
                                if (dur != C.TIME_UNSET && dur > 0L) {
                                    totalDurationMs = dur
                                }
                            }
                            Player.STATE_ENDED -> {
                                isPlaying = false
                                val dur = duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: totalDurationMs
                                latestOnSavePosition(dur, dur, true)

                                val currentSleep = latestSleepTimer
                                if (currentSleep.option == SleepTimerOption.END_OF_VIDEO) {
                                    updateSleepTimer(SleepTimerState())
                                    stop()
                                    clearVideoTextureView(textureViewRef)
                                    activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    latestOnBack()
                                    return
                                }

                                if (currentSleep.option != SleepTimerOption.OFF) {
                                    val remaining = (currentSleep.targetTimestampMs - System.currentTimeMillis()) / 1000
                                    if (remaining <= 0) {
                                        updateSleepTimer(SleepTimerState())
                                        stop()
                                        clearVideoTextureView(textureViewRef)
                                        activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                        latestOnBack()
                                        return
                                    }
                                }

                                val currentRepeat = latestRepeatMode
                                if (currentRepeat == PlayerRepeatMode.REPEAT_ONE) {
                                    seekTo(0L)
                                    playWhenReady = true
                                    play()
                                    isPlaying = true
                                    currentPositionMs = 0L
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.REPEAT_MODE,
                                        message = "🔂 Mengulang Video Ini",
                                        isVisible = true
                                    )
                                    return
                                }

                                val playlist = latestFolderPlaylist
                                val idx = playlist.indexOfFirst { it.id == media.id || it.fileUri == media.fileUri }
                                val targetNext = if (playlist.isNotEmpty()) {
                                    if (idx in 0 until playlist.size - 1) {
                                        playlist[idx + 1]
                                    } else if (currentRepeat == PlayerRepeatMode.REPEAT_ALL) {
                                        playlist.first()
                                    } else null
                                } else null

                                val playCallback = latestOnPlayMedia
                                if (targetNext != null && playCallback != null) {
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.REPEAT_MODE,
                                        message = "▶ Memutar: ${targetNext.title}",
                                        isVisible = true
                                    )
                                    playCallback(targetNext)
                                } else if (latestNeedsFolderAccess) {
                                    showControls = true
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.REPEAT_MODE,
                                        message = "Ketuk AKSES FOLDER untuk lanjut video berikutnya",
                                        isVisible = true
                                    )
                                } else {
                                    gestureHudState = PlayerGestureHudState(
                                        gestureType = GestureType.REPEAT_MODE,
                                        message = "Semua video dalam folder selesai",
                                        isVisible = true
                                    )
                                }
                            }
                            Player.STATE_IDLE -> Unit
                        }
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            val effectiveW = (videoSize.width * videoSize.pixelWidthHeightRatio)
                                .toInt()
                                .coerceAtLeast(1)
                            val effectiveH = videoSize.height
                            videoWidth = effectiveW
                            videoHeight = effectiveH
                            if (!hasManuallyChangedOrientation) {
                                if (effectiveH > effectiveW) {
                                    orientationMode = ScreenOrientationMode.PORTRAIT
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    orientationMode = ScreenOrientationMode.LANDSCAPE
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            }
                            textureViewRef?.let { tv ->
                                tv.post {
                                    applyVideoTransform(tv, effectiveW, effectiveH, aspectRatioMode)
                                }
                            }
                        }
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                            try {
                                val st = latestAudioState
                                audioEffects.attachToSession(audioSessionId)
                                audioEffects.setVolumeBoost(st.volumeBoostPercent)
                                audioEffects.setBassBoost(st.bassBoostPercent)
                                audioEffects.setPreset(st.equalizerPreset)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        val extracted = Media3TrackHelper.extractTracks(tracks)
                        embeddedSubtitleTracks = extracted.embeddedSubtitles
                        availableAudioTracks = extracted.audioTracks
                        selectedAudioTrackIndex = extracted.selectedAudioTrackIndex

                        // Auto-enable first embedded MKV subtitle when no external subtitle is overriding it
                        if (!hasUserChangedSubtitle && selectedSubtitleTrackId == null) {
                            val extFirst = latestExternalSubtitles.firstOrNull()?.id
                            val autoId = extFirst
                                ?: extracted.selectedEmbeddedSubtitleId
                                ?: extracted.embeddedSubtitles.firstOrNull()?.id
                            if (autoId != null) {
                                selectedSubtitleTrackId = autoId
                            }
                        }
                    }

                    override fun onCues(cueGroup: CueGroup) {
                        currentEmbeddedSubtitleText = Media3TrackHelper.extractCueText(cueGroup.cues)
                        currentEmbeddedBitmaps = Media3TrackHelper.extractCueBitmaps(cueGroup.cues)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        isBuffering = false
                        isPlaying = false
                        isPrepared = false
                        playbackErrorMessage = Media3TrackHelper.mapPlaybackError(error)
                    }
                })

                val uri = if (media.fileUri.startsWith("/")) {
                    Uri.fromFile(File(media.fileUri))
                } else {
                    Uri.parse(media.fileUri)
                }
                setMediaItem(MediaItem.fromUri(uri))
                if (initialPositionMs > 1000L && (media.durationMs <= 0L || initialPositionMs < media.durationMs - 5000L)) {
                    seekTo(initialPositionMs)
                }
                playWhenReady = true
                prepare()
            }
        } catch (se: SecurityException) {
            se.printStackTrace()
            isBuffering = false
            isPlaying = false
            playbackErrorMessage = "Izin membaca berkas video ditolak atau kedaluwarsa."
            null
        } catch (t: Throwable) {
            t.printStackTrace()
            isBuffering = false
            isPlaying = false
            playbackErrorMessage = "Format video tidak didukung atau berkas tidak dapat diputar."
            null
        }

        exoPlayer = createdPlayer

        onDispose {
            createdPlayer?.let { player ->
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: totalDurationMs.coerceAtLeast(1L)
                latestOnSavePosition(pos, dur, pos >= dur - 5000L)
                player.clearVideoTextureView(textureViewRef)
                player.release()
            }
            audioEffects.release()
            exoPlayer = null
        }
    }

    // Bind TextureView to ExoPlayer whenever either becomes available
    LaunchedEffect(exoPlayer, textureViewRef) {
        val player = exoPlayer
        val tv = textureViewRef
        if (player != null && tv != null) {
            player.setVideoTextureView(tv)
            tv.post {
                applyVideoTransform(tv, videoWidth, videoHeight, aspectRatioMode)
            }
        }
    }

    // Handle Back Press
    BackHandler {
        exoPlayer?.let { player ->
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: totalDurationMs.coerceAtLeast(1L)
            onSavePosition(pos, dur, pos >= dur - 5000L)
        }
        onBack()
    }

    // Dynamic Screen Sleep control:
    // Keep FLAG_KEEP_SCREEN_ON ONLY while video is actively playing (or when Screen Sleep When Paused is OFF).
    // When paused with screenSleepWhenPaused=true, normal Android screen timeout works automatically.
    DisposableEffect(isPlaying, screenSleepWhenPaused, activity) {
        val window = activity?.window ?: (context as? Activity)?.window
        val shouldKeepScreenOn = isPlaying || !screenSleepWhenPaused
        if (shouldKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Stop playback completely, save position, release wake flag, restore faded audio, and close player
    fun performAutoStopAndClose() {
        val player = exoPlayer
        val pos = player?.currentPosition?.coerceAtLeast(0L) ?: currentPositionMs.coerceAtLeast(0L)
        val dur = player?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: totalDurationMs.coerceAtLeast(1L)
        latestOnSavePosition(pos, dur, pos >= dur - 5000L)
        player?.playWhenReady = false
        player?.pause()
        player?.stop()
        isPlaying = false
        if (effectiveSleepTimer.fadeOutAudio && savedVolumeBeforeMute > 0) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, savedVolumeBeforeMute, 0)
        }
        val window = activity?.window ?: (context as? Activity)?.window
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        latestOnBack()
    }

    // React to Sleep Timer / Daily Scheduled Stop automatic stop events
    LaunchedEffect(autoStopEvents) {
        autoStopEvents.collect {
            performAutoStopAndClose()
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
            exoPlayer?.let { player ->
                val target = (player.currentPosition - delta).coerceAtLeast(0L)
                player.seekTo(target)
            }
        }
        audioState = newState
    }

    fun selectAudioTrack(trackIndex: Int) {
        try {
            val targetItem = availableAudioTracks.find { it.index == trackIndex } ?: return
            exoPlayer?.let { player ->
                Media3TrackHelper.applyAudioTrackSelection(player, targetItem)
            }
            selectedAudioTrackIndex = trackIndex
            availableAudioTracks = availableAudioTracks.map { it.copy(isSelected = it.index == trackIndex) }
            gestureHudState = PlayerGestureHudState(
                gestureType = GestureType.AUDIO_TRACK,
                message = "Trek Audio: ${targetItem.language}",
                isVisible = true
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Apply selected subtitle track (either Embedded MKV via Media3 TrackSelectionOverride or External via SubtitleParser)
    LaunchedEffect(selectedSubtitleTrackId, allSubtitleTracks, exoPlayer) {
        val track = allSubtitleTracks.find { it.id == selectedSubtitleTrackId }
        exoPlayer?.let { player ->
            Media3TrackHelper.applyTextTrackSelection(player, track)
        }
        if (track == null || track.isEmbedded) {
            activeCues = emptyList()
            currentExternalSubtitleText = null
            if (track == null) {
                currentEmbeddedSubtitleText = null
                currentEmbeddedBitmaps = emptyList()
            }
        } else {
            currentEmbeddedSubtitleText = null
            currentEmbeddedBitmaps = emptyList()
            activeCues = withContext(Dispatchers.Default) {
                SubtitleParser.parse(track.uriOrContent, track.format)
            }
        }
    }

    // Playback ticker: updates timeline position, saves progress, and updates external cues
    LaunchedEffect(isPlaying, isPrepared, exoPlayer, activeCues, subtitleStyleConfig.timingOffsetMs) {
        while (isPlaying && isPrepared) {
            exoPlayer?.let { player ->
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: totalDurationMs.coerceAtLeast(1L)
                currentPositionMs = pos
                totalDurationMs = dur

                if (activeCues.isNotEmpty()) {
                    currentExternalSubtitleText = SubtitleParser.findCueAt(
                        activeCues,
                        pos,
                        subtitleStyleConfig.timingOffsetMs
                    )?.text
                } else {
                    currentExternalSubtitleText = null
                }

                if (pos % 4000L < 300L) {
                    onSavePosition(pos, dur, pos >= dur - 5000L)
                }
            }
            delay(200)
        }
    }

    // Also update external cue right after seeking while paused
    LaunchedEffect(currentPositionMs, activeCues, subtitleStyleConfig.timingOffsetMs) {
        if (!isPlaying && activeCues.isNotEmpty()) {
            currentExternalSubtitleText = SubtitleParser.findCueAt(
                activeCues,
                currentPositionMs,
                subtitleStyleConfig.timingOffsetMs
            )?.text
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

    // Sleep Timer audio fade-out & local fallback ticker (when no shared ViewModel timer is bound)
    LaunchedEffect(effectiveSleepTimer, isPlaying, onSetSleepTimer) {
        while (effectiveSleepTimer.option != SleepTimerOption.OFF) {
            if (effectiveSleepTimer.option == SleepTimerOption.END_OF_VIDEO) {
                if (isPlaying && currentPositionMs >= totalDurationMs - 1500L && totalDurationMs > 0) {
                    updateSleepTimer(SleepTimerState())
                    performAutoStopAndClose()
                    break
                }
            } else {
                val remaining = (effectiveSleepTimer.targetTimestampMs - System.currentTimeMillis()) / 1000L
                if (onSetSleepTimer == null) {
                    localSleepTimerRemainingSeconds = remaining.coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        updateSleepTimer(SleepTimerState())
                        performAutoStopAndClose()
                        break
                    }
                }
                if (effectiveSleepTimer.fadeOutAudio && isPlaying && remaining in 1..60 && savedVolumeBeforeMute > 0) {
                    val factor = remaining.toFloat() / 60f
                    val targetVol = (savedVolumeBeforeMute * factor).toInt().coerceAtLeast(0)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                }
            }
            delay(1000)
        }
    }

    val selectedTrackObj = remember(selectedSubtitleTrackId, allSubtitleTracks) {
        allSubtitleTracks.find { it.id == selectedSubtitleTrackId }
    }
    val displayedSubtitleText = if (selectedTrackObj == null) {
        null
    } else if (selectedTrackObj.isEmbedded) {
        currentEmbeddedSubtitleText
    } else {
        currentExternalSubtitleText
    }
    val displayedSubtitleBitmaps = if (selectedTrackObj?.isEmbedded == true) {
        currentEmbeddedBitmaps
    } else {
        emptyList()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("player_screen_root")
    ) {
        // Video Rendering Surface (TextureView driven by Media3 ExoPlayer)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                            if (view is TextureView) {
                                view.post {
                                    applyVideoTransform(view, videoWidth, videoHeight, aspectRatioMode)
                                }
                            }
                        }
                        textureViewRef = this
                    }
                },
                update = { tv ->
                    textureViewRef = tv
                    tv.post {
                        applyVideoTransform(tv, videoWidth, videoHeight, aspectRatioMode)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtitle Overlay (renders Unicode text cues and MKV PGS/VobSub bitmap cues)
        if (!audioState.isAudioOnlyMode) {
            SubtitleOverlay(
                text = displayedSubtitleText,
                config = subtitleStyleConfig,
                bitmapCues = displayedSubtitleBitmaps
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
                    exoPlayer?.let { player ->
                        if (player.isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else {
                            player.play()
                            isPlaying = true
                        }
                    }
                },
                onSeekDelta = { deltaMs ->
                    exoPlayer?.let { player ->
                        val target = (player.currentPosition + deltaMs).coerceIn(0L, totalDurationMs)
                        player.seekTo(target)
                        currentPositionMs = target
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
                        val startPositionMs = exoPlayer?.currentPosition ?: currentPositionMs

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
                                        exoPlayer?.seekTo(gestureHudState.seekTargetMs)
                                        currentPositionMs = gestureHudState.seekTargetMs
                                    }
                                } else {
                                    val elapsed = change.uptimeMillis - startTime
                                    if (elapsed < 320L) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastTapTimestamp < 350L && abs(startX - lastTapPositionX) < 140f) {
                                            singleTapJob?.cancel()
                                            singleTapJob = null
                                            lastTapTimestamp = 0L

                                            val isRightSide = startX > size.width / 2
                                            val delta = if (isRightSide) 10000L else -10000L
                                            doubleTapSeekDelta = delta

                                            exoPlayer?.let { player ->
                                                val target = (player.currentPosition + delta).coerceIn(0L, totalDurationMs)
                                                player.seekTo(target)
                                                currentPositionMs = target
                                            }
                                        } else {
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
                                if (distSq > 400f) {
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

        // Gesture HUD Overlay
        if (!isInPipMode) {
            GestureHudOverlay(
                hudState = gestureHudState,
                doubleTapSeekDelta = doubleTapSeekDelta
            )
        }

        // Playback Error Overlay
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
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    if (showExternalFolderAccessAction && onRequestExternalFolderAccess != null) {
                        Button(
                            onClick = onRequestExternalFolderAccess,
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltBrand),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_error_grant_folder")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Izinkan Akses Folder",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (showExternalFolderAccessAction && onRequestExternalFolderAccess != null) {
                                DarkOutline
                            } else {
                                CobaltBrand
                            }
                        ),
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

        // Floating Lock Status / Unlock Button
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

        // Full Controls Overlay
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
                            exoPlayer?.let { player ->
                                val pos = player.currentPosition.coerceAtLeast(0L)
                                val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: totalDurationMs.coerceAtLeast(1L)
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
                            overflow = TextOverflow.Ellipsis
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
                            overflow = TextOverflow.Ellipsis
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
                                    ScreenOrientationMode.LANDSCAPE,
                                    ScreenOrientationMode.SENSOR -> Icons.Default.ScreenRotation
                                },
                                contentDescription = "Ganti Orientasi Layar (${orientationMode.label})",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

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

                        IconButton(
                            onClick = { showSleepTimerSheet = true },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(ctrlBtnShape)
                                .background(
                                    if (effectiveSleepTimer.option != SleepTimerOption.OFF) CobaltBrand.copy(alpha = 0.85f)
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
                                    PlayerRepeatMode.REPEAT_ALL,
                                    PlayerRepeatMode.OFF -> Icons.Default.Repeat
                                },
                                contentDescription = "Mode Pengulangan (${repeatMode.label})",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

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
                                                exoPlayer?.setPlaybackSpeed(speed)
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Pinned 3-dot overflow menu on top-right edge for secondary actions & Delete Video
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(ctrlBtnShape)
                                .background(DarkSurface.copy(alpha = 0.78f))
                                .border(1.dp, Color(0x22FFFFFF), ctrlBtnShape)
                                .testTag("btn_player_overflow_menu")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu Lainnya",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            modifier = Modifier.background(DarkSurface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Timer Tidur", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Default.Bedtime, contentDescription = null, tint = CobaltBright)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showSleepTimerSheet = true
                                },
                                modifier = Modifier.testTag("menu_player_sleep_timer")
                            )
                            DropdownMenuItem(
                                text = { Text("Rasio Layar: ${aspectRatioMode.label}", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    aspectRatioMode = when (aspectRatioMode) {
                                        AspectRatioMode.FILL_CROP -> AspectRatioMode.FIT
                                        AspectRatioMode.FIT -> AspectRatioMode.RATIO_16_9
                                        AspectRatioMode.RATIO_16_9 -> AspectRatioMode.RATIO_4_3
                                        AspectRatioMode.RATIO_4_3 -> AspectRatioMode.FILL_CROP
                                    }
                                    textureViewRef?.let { tv ->
                                        tv.post { applyVideoTransform(tv, videoWidth, videoHeight, aspectRatioMode) }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Kunci Layar", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    isLocked = true
                                    showControls = false
                                }
                            )
                            if (onChangePlaylistSortOrder != null) {
                                DropdownMenuItem(
                                    text = { Text("Urutkan: ${playlistSortOrder.label}", color = Color.White) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Sort, contentDescription = null, tint = CobaltBright)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showSortPlaylistDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_player_sort_playlist")
                                )
                            }
                            if (onRenameCurrentVideo != null) {
                                DropdownMenuItem(
                                    text = { Text("Ubah Nama Video", color = Color.White) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        renameInputText = media.title
                                        showRenameCurrentDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_player_rename_video")
                                )
                            }
                            if (onDeleteCurrentVideo != null) {
                                HorizontalDivider(color = DarkOutline)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Hapus Video",
                                            color = CinemaDanger,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = CinemaDanger)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteCurrentDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_player_delete_video")
                                )
                            }
                        }
                    }
                }

                // Middle Center Play/Pause & 10s Skips & Folder Next/Prev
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

                        IconButton(
                            onClick = {
                                doubleTapSeekDelta = -10000L
                                exoPlayer?.let { player ->
                                    val target = (player.currentPosition - 10000L).coerceAtLeast(0L)
                                    player.seekTo(target)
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

                        val isVideoEnded = !isPlaying && currentPositionMs >= totalDurationMs - 1500L && totalDurationMs > 0
                        IconButton(
                            onClick = {
                                exoPlayer?.let { player ->
                                    if (isVideoEnded || player.playbackState == Player.STATE_ENDED) {
                                        player.seekTo(0L)
                                        player.playWhenReady = true
                                        player.play()
                                        isPlaying = true
                                        currentPositionMs = 0L
                                    } else if (player.isPlaying) {
                                        player.pause()
                                        isPlaying = false
                                        onSavePosition(player.currentPosition.coerceAtLeast(0L), totalDurationMs, false)
                                    } else {
                                        player.playWhenReady = true
                                        player.play()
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

                        IconButton(
                            onClick = {
                                doubleTapSeekDelta = 10000L
                                exoPlayer?.let { player ->
                                    val target = (player.currentPosition + 10000L).coerceIn(0L, totalDurationMs)
                                    player.seekTo(target)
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
                            exoPlayer?.seekTo(currentPositionMs)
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
                            // External Folder Playlist SAF grant chip (non-blocking when File Manager only shares 1 URI)
                            if (showExternalFolderAccessAction && onRequestExternalFolderAccess != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CobaltBrand.copy(alpha = 0.90f))
                                        .border(1.dp, CobaltBright, RoundedCornerShape(8.dp))
                                        .clickable { onRequestExternalFolderAccess() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("btn_grant_folder_playlist")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CreateNewFolder,
                                            contentDescription = "Akses Folder Playlist",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "AKSES FOLDER",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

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
                                    .testTag("pill_subtitle_toggle")
                            ) {
                                Text(
                                    text = if (selectedSubtitleTrackId != null) "CC AKTIF" else "CC MATI",
                                    color = if (selectedSubtitleTrackId != null) Color.White else DarkOnSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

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
                                            PlayerRepeatMode.REPEAT_ALL,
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

                            if (effectiveSleepTimer.option != SleepTimerOption.OFF) {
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
                                            text = if (effectiveSleepTimer.option == SleepTimerOption.END_OF_VIDEO) {
                                                "TIDUR: SELESAI"
                                            } else {
                                                val mins = (effectiveSleepRemaining / 60).coerceAtLeast(0)
                                                val secs = (effectiveSleepRemaining % 60).coerceAtLeast(0)
                                                "TIDUR: ${mins}m ${secs}s"
                                            },
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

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
                tracks = allSubtitleTracks,
                selectedTrackId = selectedSubtitleTrackId,
                config = subtitleStyleConfig,
                onSelectTrack = { trackId ->
                    hasUserChangedSubtitle = true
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

        // Audio Settings Bottom Sheet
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

        // Sleep Timer 5-minute Warning Overlay (non-repeating per deadline)
        AnimatedVisibility(
            visible = effectiveSleepTimer.isWarningVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            val warnMessage = if (effectiveSleepTimer.initialDurationMinutes in 1..5 && effectiveSleepRemaining <= 60L) {
                "Movie Lish akan berhenti dalam 1 menit."
            } else {
                "Movie Lish akan berhenti dalam 5 menit."
            }
            StopWarningOverlay(
                isScheduledStop = false,
                message = warnMessage,
                remainingSeconds = effectiveSleepRemaining,
                onAddMinutes = { mins ->
                    if (onExtendSleepTimer != null) {
                        onExtendSleepTimer(mins)
                    } else {
                        val base = maxOf(effectiveSleepTimer.targetTimestampMs, System.currentTimeMillis())
                        val newTarget = base + mins * 60_000L
                        val totalMins = ((newTarget - System.currentTimeMillis()) / 60_000L).toInt().coerceAtLeast(1)
                        updateSleepTimer(
                            effectiveSleepTimer.copy(
                                option = SleepTimerOption.CUSTOM,
                                isCustom = true,
                                customMinutes = totalMins.coerceIn(1, 180),
                                initialDurationMinutes = totalMins,
                                targetTimestampMs = newTarget,
                                warningShownForTargetMs = 0L,
                                isWarningVisible = false
                            )
                        )
                    }
                },
                onCancelOrSkip = {
                    if (onCancelSleepTimer != null) {
                        onCancelSleepTimer()
                    } else {
                        updateSleepTimer(SleepTimerState(option = SleepTimerOption.OFF))
                    }
                }
            )
        }

        // Daily Scheduled Stop 5-minute Warning Overlay (shown independently if no sleep warning visible)
        AnimatedVisibility(
            visible = scheduledStopState.isWarningVisible && !effectiveSleepTimer.isWarningVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            StopWarningOverlay(
                isScheduledStop = true,
                message = "Movie Lish akan berhenti sesuai jadwal dalam 5 menit.",
                remainingSeconds = scheduledStopRemainingSeconds,
                onAddMinutes = { mins ->
                    onSnoozeScheduledStop?.invoke(mins)
                },
                onCancelOrSkip = {
                    onSkipScheduledStopToday?.invoke()
                }
            )
        }

        // Sleep Timer Bottom Sheet
        if (showSleepTimerSheet && !isInPipMode) {
            SleepTimerSheet(
                state = effectiveSleepTimer,
                onSetTimer = { newState ->
                    updateSleepTimer(newState)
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

        // Mandatory Confirmation Dialog for Deleting Current Video from Player
        if (showDeleteCurrentDialog && !isInPipMode) {
            AlertDialog(
                onDismissRequest = { showDeleteCurrentDialog = false },
                shape = RoundedCornerShape(18.dp),
                containerColor = DarkSurface,
                title = {
                    Text(
                        text = "Hapus video ini?",
                        color = DarkOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Berkas '${media.title}' akan dihapus permanen dari penyimpanan dan daftar putar.",
                        color = DarkOnSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteCurrentDialog = false
                            exoPlayer?.playWhenReady = false
                            exoPlayer?.pause()
                            isPlaying = false
                            onDeleteCurrentVideo?.invoke(media, folderPlaylist)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaDanger),
                        modifier = Modifier.testTag("btn_confirm_player_delete")
                    ) {
                        Text("Hapus", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteCurrentDialog = false },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_cancel_player_delete")
                    ) {
                        Text("Batal", color = DarkOnSurfaceVariant)
                    }
                }
            )
        }

        // Rename Current Video Dialog inside Player
        if (showRenameCurrentDialog) {
            AlertDialog(
                onDismissRequest = { showRenameCurrentDialog = false },
                containerColor = DarkSurface,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Text(
                        text = "Ubah Nama Video",
                        color = DarkOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Berkas fisik (.${media.format.lowercase()}) akan ikut diganti namanya.",
                            color = DarkOnSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = renameInputText,
                            onValueChange = { renameInputText = it },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = DarkBackground,
                                unfocusedContainerColor = DarkBackground,
                                focusedTextColor = DarkOnSurface,
                                unfocusedTextColor = DarkOnSurface,
                                focusedBorderColor = CobaltBright,
                                unfocusedBorderColor = DarkOutline,
                                cursorColor = CobaltBright
                            ),
                            trailingIcon = {
                                if (renameInputText.isNotEmpty()) {
                                    IconButton(onClick = { renameInputText = "" }) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Hapus teks",
                                            tint = DarkOnSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_player_rename_video")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val newName = renameInputText.trim()
                            if (newName.isNotEmpty()) {
                                onRenameCurrentVideo?.invoke(media, newName)
                            }
                            showRenameCurrentDialog = false
                        },
                        enabled = renameInputText.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBrand),
                        modifier = Modifier.testTag("btn_confirm_player_rename")
                    ) {
                        Text("Simpan", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showRenameCurrentDialog = false },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_cancel_player_rename")
                    ) {
                        Text("Batal", color = DarkOnSurfaceVariant)
                    }
                }
            )
        }

        // Sort Playlist Dialog inside Player
        if (showSortPlaylistDialog) {
            AlertDialog(
                onDismissRequest = { showSortPlaylistDialog = false },
                containerColor = DarkSurface,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Text(
                        text = "Urutkan Daftar Putar",
                        color = DarkOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        VideoSortOrder.entries.forEach { option ->
                            val selected = option == playlistSortOrder
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) CobaltBrand.copy(alpha = 0.2f) else Color.Transparent)
                                    .clickable {
                                        showSortPlaylistDialog = false
                                        onChangePlaylistSortOrder?.invoke(option)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("player_sort_opt_${option.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.label,
                                    color = if (selected) CobaltBright else DarkOnSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = CobaltBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSortPlaylistDialog = false }) {
                        Text("Tutup", color = DarkOnSurfaceVariant)
                    }
                }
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
            if (videoAspect > viewAspect) {
                scaleX = videoAspect / viewAspect
                scaleY = 1.0f
            } else {
                scaleX = 1.0f
                scaleY = viewAspect / videoAspect
            }
        }
        AspectRatioMode.FIT -> {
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
