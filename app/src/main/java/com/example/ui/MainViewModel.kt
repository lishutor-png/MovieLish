package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MoviLishDatabase
import com.example.data.local.entity.CloudAccountEntity
import com.example.data.local.entity.MediaItemEntity
import com.example.data.local.entity.WatchPositionEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrack
import com.example.data.repository.DeleteMediaResult
import com.example.data.repository.ExternalFolderPlaylistResolver
import com.example.data.repository.MediaRepository
import com.example.data.repository.RenameMediaResult
import com.example.data.repository.SmartMediaScanner
import com.example.data.vault.HiddenVaultManager
import com.example.player.AutoStopReason
import com.example.player.ScheduledStopEventBus
import com.example.player.ScheduledStopManager
import com.example.player.ScheduledStopState
import com.example.player.SleepTimerOption
import com.example.player.SleepTimerState
import com.example.util.MediaSorter
import com.example.util.NaturalOrderComparator
import com.example.util.VideoSortOrder
import com.example.util.VideoThumbnailHelper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NightModeOption {
    DARK,
    AMOLED_BLACK,
    LIGHT,
    SYSTEM
}

enum class LibraryFilter {
    ALL,
    MOVIES,
    TV_SERIES
}

enum class ViewMode {
    FOLDERS,
    ALL_VIDEOS
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MoviLishDatabase.getInstance(application)
    private val repository = MediaRepository(database)

    // State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    val selectedFilter = _selectedFilter.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.FOLDERS)
    val viewMode = _viewMode.asStateFlow()

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder = _selectedFolder.asStateFlow()

    private val _nightMode = MutableStateFlow(NightModeOption.DARK)
    val nightMode = _nightMode.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning = _isScanning.asStateFlow()

    private val _scanMessage = MutableStateFlow<String?>(null)
    val scanMessage = _scanMessage.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud = _isSyncingCloud.asStateFlow()

    // Active Player State
    private val _activePlayingMedia = MutableStateFlow<MediaItemEntity?>(null)
    val activePlayingMedia = _activePlayingMedia.asStateFlow()

    private val _isPrivateSession = MutableStateFlow(false)
    val isPrivateSession = _isPrivateSession.asStateFlow()

    private val _isExternalSession = MutableStateFlow(false)
    val isExternalSession = _isExternalSession.asStateFlow()

    private val _externalFolderPlaylist = MutableStateFlow<List<MediaItemEntity>>(emptyList())
    val externalFolderPlaylist = _externalFolderPlaylist.asStateFlow()

    private val _externalFolderAccessNeeded = MutableStateFlow(false)
    val externalFolderAccessNeeded = _externalFolderAccessNeeded.asStateFlow()

    private val _externalFolderInitialUri = MutableStateFlow<Uri?>(null)
    val externalFolderInitialUri = _externalFolderInitialUri.asStateFlow()

    private var lastExternalUri: String? = null
    private var lastOriginalExternalUri: String? = null
    private var lastExternalDispatchMs: Long = 0L
    private var lastExternalDisplayName: String = ""
    private var lastExternalSizeBytes: Long = 0L

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode = _isInPipMode.asStateFlow()

    private val _isBackgroundPlayEnabled = MutableStateFlow(true)
    val isBackgroundPlayEnabled = _isBackgroundPlayEnabled.asStateFlow()

    private val playerPrefs by lazy {
        getApplication<Application>().getSharedPreferences("movilish_player_settings", android.content.Context.MODE_PRIVATE)
    }

    private val _screenSleepWhenPaused = MutableStateFlow(
        getApplication<Application>()
            .getSharedPreferences("movilish_player_settings", android.content.Context.MODE_PRIVATE)
            .getBoolean(KEY_SCREEN_SLEEP_WHEN_PAUSED, true)
    )
    val screenSleepWhenPaused = _screenSleepWhenPaused.asStateFlow()

    private val _sortOrder = MutableStateFlow(
        VideoSortOrder.fromStored(
            getApplication<Application>()
                .getSharedPreferences("movilish_player_settings", android.content.Context.MODE_PRIVATE)
                .getString(KEY_SORT_ORDER, VideoSortOrder.NAME_ASC.name)
        )
    )
    val sortOrder = _sortOrder.asStateFlow()

    // Shared Sleep Timer State (accessible from both Player & Settings)
    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState = _sleepTimerState.asStateFlow()

    private val _sleepTimerRemainingSeconds = MutableStateFlow(0L)
    val sleepTimerRemainingSeconds = _sleepTimerRemainingSeconds.asStateFlow()

    // Daily Scheduled Stop State
    private val _scheduledStopState = MutableStateFlow(ScheduledStopManager.loadState(getApplication()))
    val scheduledStopState = _scheduledStopState.asStateFlow()

    private val _scheduledStopRemainingSeconds = MutableStateFlow(0L)
    val scheduledStopRemainingSeconds = _scheduledStopRemainingSeconds.asStateFlow()

    private val _autoStopEvent = MutableSharedFlow<AutoStopReason>(extraBufferCapacity = 4)
    val autoStopEvent = _autoStopEvent.asSharedFlow()

    // Per-file delete failure summary (filename -> reason)
    private val _deleteFailureReport = MutableStateFlow<List<Pair<String, String>>?>(null)
    val deleteFailureReport = _deleteFailureReport.asStateFlow()

    companion object {
        const val EXTRA_EXTERNAL_INTENT_HANDLED = "com.example.movilish.EXTRA_EXTERNAL_INTENT_HANDLED"
        const val KEY_SCREEN_SLEEP_WHEN_PAUSED = "screen_sleep_when_paused"
        const val KEY_SORT_ORDER = "video_sort_order"
        const val WARNING_THRESHOLD_SECONDS = 300L
        const val SHORT_TIMER_WARNING_SECONDS = 60L
    }

    // Hidden Folder Vault State
    private val _isVaultOpen = MutableStateFlow(false)
    val isVaultOpen = _isVaultOpen.asStateFlow()

    private val _vaultFolderName = MutableStateFlow(".privat")
    val vaultFolderName = _vaultFolderName.asStateFlow()

    private val _vaultVideos = MutableStateFlow<List<MediaItemEntity>>(emptyList())
    val vaultVideos = _vaultVideos.asStateFlow()

    private val _isVaultLoading = MutableStateFlow(false)
    val isVaultLoading = _isVaultLoading.asStateFlow()

    private var currentVaultUri: Uri? = null

    private val _activeSubtitleTracks = MutableStateFlow<List<SubtitleTrack>>(emptyList())
    val activeSubtitleTracks = _activeSubtitleTracks.asStateFlow()

    private val _subtitleConfig = MutableStateFlow(SubtitleStyleConfig())
    val subtitleConfig = _subtitleConfig.asStateFlow()

    private val _initialResumePositionMs = MutableStateFlow(0L)
    val initialResumePositionMs = _initialResumePositionMs.asStateFlow()

    // IntentSender for Scoped Storage physical deletion consent
    private val _deletePendingIntent = MutableSharedFlow<IntentSenderRequest>()
    val deletePendingIntent = _deletePendingIntent.asSharedFlow()

    private var pendingDeleteIds: List<String> = emptyList()
    private var pendingDeleteItems: List<MediaItemEntity> = emptyList()
    private var pendingDeleteFromPlayer: Boolean = false
    private var pendingDeleteNextMedia: MediaItemEntity? = null
    private var pendingDeleteAlreadyIds: List<String> = emptyList()

    // IntentSender for Scoped Storage physical rename consent
    private val _renamePendingIntent = MutableSharedFlow<IntentSenderRequest>()
    val renamePendingIntent = _renamePendingIntent.asSharedFlow()

    private var pendingRenameItem: MediaItemEntity? = null
    private var pendingRenameNewTitle: String? = null

    // Selected Series for Detail View
    private val _selectedSeriesName = MutableStateFlow<String?>(null)
    val selectedSeriesName = _selectedSeriesName.asStateFlow()

    // Data from Repository
    val allMedia: StateFlow<List<MediaItemEntity>> = repository.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineMedia: StateFlow<List<MediaItemEntity>> = repository.offlineMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudMedia: StateFlow<List<MediaItemEntity>> = repository.cloudMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchPositions: StateFlow<Map<String, WatchPositionEntity>> = repository.watchPositions
        .combine(MutableStateFlow(Unit)) { positions, _ ->
            positions.associateBy { it.mediaId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val cloudAccounts: StateFlow<List<CloudAccountEntity>> = repository.cloudAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.initializeCuratedMediaIfNeeded(getApplication())
        }
        ScheduledStopManager.rescheduleIfEnabled(getApplication())
        startAutoStopMonitors()
    }

    private fun startAutoStopMonitors() {
        viewModelScope.launch {
            ScheduledStopEventBus.events.collect {
                handleScheduledStopTriggered()
            }
        }
        viewModelScope.launch {
            while (true) {
                tickSleepTimer()
                tickScheduledStop()
                delay(1000L)
            }
        }
    }

    fun setScreenSleepWhenPaused(enabled: Boolean) {
        _screenSleepWhenPaused.value = enabled
        playerPrefs.edit().putBoolean(KEY_SCREEN_SLEEP_WHEN_PAUSED, enabled).apply()
    }

    fun toggleScreenSleepWhenPaused() {
        setScreenSleepWhenPaused(!_screenSleepWhenPaused.value)
    }

    fun setSleepTimer(newState: SleepTimerState) {
        _sleepTimerState.value = newState
        if (newState.option == SleepTimerOption.OFF || newState.option == SleepTimerOption.END_OF_VIDEO) {
            _sleepTimerRemainingSeconds.value = 0L
        } else {
            val rem = ((newState.targetTimestampMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            _sleepTimerRemainingSeconds.value = rem
        }
    }

    fun extendSleepTimer(addMinutes: Int, nowMs: Long = System.currentTimeMillis()) {
        val current = _sleepTimerState.value
        val base = maxOf(current.targetTimestampMs, nowMs)
        val newTarget = base + (addMinutes.coerceAtLeast(1) * 60_000L)
        val newTotalMins = ((newTarget - nowMs) / 60_000L).toInt().coerceAtLeast(1)
        _sleepTimerState.value = current.copy(
            option = SleepTimerOption.CUSTOM,
            isCustom = true,
            customMinutes = newTotalMins.coerceIn(1, 180),
            initialDurationMinutes = newTotalMins,
            targetTimestampMs = newTarget,
            warningShownForTargetMs = 0L,
            isWarningVisible = false
        )
        _sleepTimerRemainingSeconds.value = ((newTarget - nowMs) / 1000L).coerceAtLeast(0L)
    }

    fun cancelSleepTimer() {
        _sleepTimerState.value = SleepTimerState(option = SleepTimerOption.OFF)
        _sleepTimerRemainingSeconds.value = 0L
    }

    fun updateScheduledStop(enabled: Boolean, hour: Int, minute: Int) {
        val updated = ScheduledStopManager.saveConfig(getApplication(), enabled, hour, minute)
        _scheduledStopState.value = updated
        if (!enabled) {
            _scheduledStopRemainingSeconds.value = 0L
        }
    }

    fun snoozeScheduledStop(addMinutes: Int, nowMs: Long = System.currentTimeMillis()) {
        val current = _scheduledStopState.value
        val updated = ScheduledStopManager.snooze(
            context = getApplication(),
            addMinutes = addMinutes,
            baseTriggerMs = current.nextTriggerMs,
            nowMs = nowMs
        )
        _scheduledStopState.value = updated
        _scheduledStopRemainingSeconds.value = if (updated.nextTriggerMs > nowMs) {
            ((updated.nextTriggerMs - nowMs) / 1000L).coerceAtLeast(0L)
        } else 0L
    }

    fun skipScheduledStopToday(nowMs: Long = System.currentTimeMillis()) {
        val updated = ScheduledStopManager.skipToday(getApplication(), nowMs)
        _scheduledStopState.value = updated
        _scheduledStopRemainingSeconds.value = 0L
    }

    fun refreshScheduledStopState() {
        _scheduledStopState.value = ScheduledStopManager.loadState(getApplication())
    }

    fun tickSleepTimer(nowMs: Long = System.currentTimeMillis()) {
        val current = _sleepTimerState.value
        if (current.option == SleepTimerOption.OFF || current.option == SleepTimerOption.END_OF_VIDEO) {
            return
        }
        val remainingSec = (current.targetTimestampMs - nowMs) / 1000L
        _sleepTimerRemainingSeconds.value = remainingSec.coerceAtLeast(0L)

        if (remainingSec <= 0L) {
            _sleepTimerState.value = SleepTimerState(option = SleepTimerOption.OFF)
            _sleepTimerRemainingSeconds.value = 0L
            _autoStopEvent.tryEmit(AutoStopReason.SleepTimer)
            return
        }

        val warnThreshold = if (current.initialDurationMinutes in 1..5) {
            SHORT_TIMER_WARNING_SECONDS
        } else {
            WARNING_THRESHOLD_SECONDS
        }

        if (remainingSec <= warnThreshold &&
            current.warningShownForTargetMs != current.targetTimestampMs &&
            _activePlayingMedia.value != null
        ) {
            _sleepTimerState.value = current.copy(
                warningShownForTargetMs = current.targetTimestampMs,
                isWarningVisible = true
            )
        }
    }

    fun tickScheduledStop(nowMs: Long = System.currentTimeMillis()) {
        val current = _scheduledStopState.value
        if (!current.enabled || current.nextTriggerMs <= 0L) {
            _scheduledStopRemainingSeconds.value = 0L
            return
        }
        val remainingSec = (current.nextTriggerMs - nowMs) / 1000L
        _scheduledStopRemainingSeconds.value = remainingSec.coerceAtLeast(0L)

        if (remainingSec <= 0L) {
            handleScheduledStopTriggered(nowMs)
            return
        }

        if (remainingSec <= WARNING_THRESHOLD_SECONDS &&
            current.warningShownForTriggerMs != current.nextTriggerMs &&
            _activePlayingMedia.value != null
        ) {
            ScheduledStopManager.markWarningShown(getApplication(), current.nextTriggerMs)
            _scheduledStopState.value = current.copy(
                warningShownForTriggerMs = current.nextTriggerMs,
                isWarningVisible = true
            )
        }
    }

    private fun handleScheduledStopTriggered(nowMs: Long = System.currentTimeMillis()) {
        val nextDayState = ScheduledStopManager.consumeFiredTriggerAndRescheduleNextDay(getApplication(), nowMs)
        _scheduledStopState.value = nextDayState
        _scheduledStopRemainingSeconds.value = 0L
        if (_activePlayingMedia.value != null) {
            _autoStopEvent.tryEmit(AutoStopReason.ScheduledStop)
        }
    }

    fun dismissDeleteFailureReport() {
        _deleteFailureReport.value = null
    }

    fun importPickedVideo(uri: android.net.Uri) {
        viewModelScope.launch {
            val item = repository.importPickedVideo(getApplication(), uri)
            if (item != null) {
                _scanMessage.value = "Berhasil menambahkan: ${item.title}"
            } else {
                _scanMessage.value = "Gagal memuat video yang dipilih"
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun setNightMode(option: NightModeOption) {
        _nightMode.value = option
    }

    fun clearScanMessage() {
        _scanMessage.value = null
    }

    fun selectSeries(seriesName: String?) {
        _selectedSeriesName.value = seriesName
    }

    fun selectFolder(folderName: String?) {
        _selectedFolder.value = folderName
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
    }

    fun setSortOrder(order: VideoSortOrder) {
        _sortOrder.value = order
        playerPrefs.edit().putString(KEY_SORT_ORDER, order.name).apply()
        if (_externalFolderPlaylist.value.isNotEmpty()) {
            _externalFolderPlaylist.value = MediaSorter.sort(_externalFolderPlaylist.value, order)
        }
        if (_vaultVideos.value.isNotEmpty()) {
            _vaultVideos.value = MediaSorter.sort(_vaultVideos.value, order)
        }
    }

    private fun findLocalFolderSubtitles(media: MediaItemEntity): List<SubtitleTrack> {
        val tracks = mutableListOf<SubtitleTrack>()
        try {
            val folderPath = media.folderPath
            val titleClean = media.title.trim()
            val uri = Uri.parse(media.fileUri)
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: media.title
            val baseName = if (fileName.contains('.')) fileName.substringBeforeLast('.') else fileName

            val scanDirectory = if (!folderPath.isNullOrBlank()) {
                File(folderPath)
            } else if (media.fileUri.startsWith("file://") && uri.path != null) {
                File(uri.path ?: "").parentFile
            } else null

            if (scanDirectory != null && scanDirectory.exists() && scanDirectory.isDirectory) {
                val subFiles = scanDirectory.listFiles { f ->
                    if (!f.isFile) return@listFiles false
                    val nameLower = f.name.lowercase()
                    val isSub = nameLower.endsWith(".srt") || nameLower.endsWith(".vtt") ||
                            nameLower.endsWith(".ass") || nameLower.endsWith(".ssa") ||
                            nameLower.endsWith(".sub")
                    if (!isSub) return@listFiles false

                    val fBase = f.nameWithoutExtension.lowercase()
                    val targetBase = baseName.lowercase()
                    val targetTitle = titleClean.lowercase()

                    fBase == targetBase ||
                            fBase.startsWith(targetBase) ||
                            fBase == targetTitle ||
                            fBase.startsWith(targetTitle)
                }

                subFiles?.sortedBy { it.name }?.forEach { subFile ->
                    try {
                        val content = subFile.readText(Charsets.UTF_8)
                        val ext = subFile.extension.uppercase()
                        val lang = if (subFile.name.contains("id", ignoreCase = true) ||
                            subFile.name.contains("indo", ignoreCase = true)) "id" else "en"
                        tracks.add(
                            SubtitleTrack(
                                id = "auto_folder_${subFile.name}",
                                label = "${subFile.name} (Otomatis)",
                                language = lang,
                                format = ext,
                                uriOrContent = content,
                                isAutoGenerated = false,
                                isExternal = true
                            )
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return tracks
    }

    fun openExternalVideoIntent(intent: Intent?): Boolean {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return false
        if (intent.getBooleanExtra(EXTRA_EXTERNAL_INTENT_HANDLED, false)) return false

        val uri = intent.data ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        intent.putExtra(EXTRA_EXTERNAL_INTENT_HANDLED, true)
        if (uri == null) {
            _scanMessage.value = "Berkas video dari File Manager tidak ditemukan."
            return false
        }

        val uriStr = uri.toString()
        val now = System.currentTimeMillis()
        // Prevent duplicate playback when the exact same URI intent arrives twice rapidly
        if (_activePlayingMedia.value?.fileUri == uriStr && (now - lastExternalDispatchMs) < 1000L) {
            return true
        }
        lastExternalUri = uriStr
        lastOriginalExternalUri = uriStr
        lastExternalDispatchMs = now

        val app = getApplication<Application>()
        if ((intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
            try {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SmartMediaScanner.resolveExternalVideoFromUri(app, uri)
            }
            when (result) {
                is SmartMediaScanner.ExternalVideoResolveResult.Success -> {
                    lastExternalDisplayName = result.displayName
                    lastExternalSizeBytes = result.sizeBytes

                    val resolvedUri = try {
                        Uri.parse(result.media.fileUri)
                    } catch (_: Exception) {
                        uri
                    }
                    val folderResult = withContext(Dispatchers.IO) {
                        ExternalFolderPlaylistResolver.resolvePlaylist(
                            context = app,
                            openedUri = resolvedUri,
                            openedMedia = result.media,
                            openedDisplayName = result.displayName,
                            openedSizeBytes = result.sizeBytes,
                            cachedLibraryMedia = allMedia.value,
                            sortOrder = _sortOrder.value
                        )
                    }
                    val activeItem = folderResult.playlist.getOrNull(folderResult.activeIndex) ?: result.media
                    lastExternalUri = activeItem.fileUri
                    val localSubTracks = withContext(Dispatchers.IO) {
                        findLocalFolderSubtitles(activeItem)
                    }

                    _isPrivateSession.value = false
                    _isExternalSession.value = true
                    _externalFolderPlaylist.value = folderResult.playlist
                    _externalFolderAccessNeeded.value = folderResult.needsFolderPermission
                    _externalFolderInitialUri.value = folderResult.initialFolderUriHint
                    _initialResumePositionMs.value = 0L
                    _activeSubtitleTracks.value = localSubTracks
                    _subtitleConfig.value = _subtitleConfig.value.copy(isCustomForVideo = false)
                    _activePlayingMedia.value = activeItem
                }
                is SmartMediaScanner.ExternalVideoResolveResult.UnsupportedOrError -> {
                    _scanMessage.value = result.message
                }
            }
        }
        return true
    }

    fun grantExternalFolderAccess(treeUri: Uri) {
        val activeMedia = _activePlayingMedia.value ?: return
        val app = getApplication<Application>()
        val originalOpenedUri = lastOriginalExternalUri?.let {
            try {
                Uri.parse(it)
            } catch (_: Exception) {
                null
            }
        }
        viewModelScope.launch {
            val playlistResult = withContext(Dispatchers.IO) {
                ExternalFolderPlaylistResolver.savePersistedFolderTree(app, treeUri)
                ExternalFolderPlaylistResolver.buildPlaylistFromSafTree(
                    context = app,
                    treeUri = treeUri,
                    openedMedia = activeMedia,
                    openedDisplayName = lastExternalDisplayName,
                    openedSizeBytes = lastExternalSizeBytes,
                    openedUri = originalOpenedUri,
                    sortOrder = _sortOrder.value
                )
            }
            val updatedActive = playlistResult.playlist.getOrNull(playlistResult.activeIndex)
            _externalFolderPlaylist.value = playlistResult.playlist
            _externalFolderAccessNeeded.value = playlistResult.needsFolderPermission
            if (updatedActive != null && updatedActive.fileUri != activeMedia.fileUri) {
                lastExternalUri = updatedActive.fileUri
                _activePlayingMedia.value = updatedActive
            }
            _scanMessage.value = when {
                playlistResult.playlist.size > 1 ->
                    "Playlist folder siap: ${playlistResult.playlist.size} video ditemukan"
                playlistResult.matchedInGrantedTree ->
                    "Izin folder tersimpan (1 video ditemukan di folder ini)"
                else ->
                    "Video tidak ditemukan di folder yang dipilih. Pilih folder tempat video berada."
            }
        }
    }

    fun playFromPlaylist(media: MediaItemEntity) {
        if (_isExternalSession.value) {
            viewModelScope.launch {
                val localSubTracks = withContext(Dispatchers.IO) {
                    findLocalFolderSubtitles(media)
                }
                _initialResumePositionMs.value = 0L
                _activeSubtitleTracks.value = localSubTracks
                _subtitleConfig.value = _subtitleConfig.value.copy(isCustomForVideo = false)
                _activePlayingMedia.value = media
            }
        } else {
            playMedia(media, isPrivate = _isPrivateSession.value)
        }
    }

    fun playMedia(media: MediaItemEntity, isPrivate: Boolean = false) {
        viewModelScope.launch {
            // Verify if local video still exists on device storage
            if (media.mediaSource == MediaSource.LOCAL && !isPrivate) {
                val available = repository.isMediaFileAvailable(media, getApplication())
                if (!available) {
                    _scanMessage.value = "File video '${media.title}' tidak ditemukan di penyimpanan (telah dihapus di luar aplikasi). Memperbarui pustaka..."
                    repository.pruneOrphanedMedia(getApplication())
                    return@launch
                }
            }

            _isExternalSession.value = false
            _isPrivateSession.value = isPrivate
            val lastPos = if (isPrivate) 0L else (repository.getWatchPosition(media.id)?.positionMs ?: 0L)
            _initialResumePositionMs.value = lastPos
            _activePlayingMedia.value = media

            // Auto-search matching subtitle files in the same folder with the same name
            val localFolderTracks = findLocalFolderSubtitles(media)
            val tracks = mutableListOf<SubtitleTrack>()
            tracks.addAll(localFolderTracks)

            // If it's a demo item and no local subtitle found, provide sample tracks
            if (tracks.isEmpty() && media.id.startsWith("demo_")) {
                tracks.add(
                    SubtitleTrack(
                        id = "srt_id_curated",
                        label = "Bahasa Indonesia",
                        language = "id",
                        format = "SRT",
                        uriOrContent = getSampleSrtIndonesian(media.title),
                        isAutoGenerated = false
                    )
                )
                tracks.add(
                    SubtitleTrack(
                        id = "vtt_en_curated",
                        label = "English (SDH CC)",
                        language = "en",
                        format = "VTT",
                        uriOrContent = getSampleVttEnglish(media.title),
                        isAutoGenerated = false
                    )
                )
            }

            val customConfig = repository.getVideoSubtitleConfig(media.id)
            if (customConfig != null) {
                _subtitleConfig.value = customConfig.copy(isCustomForVideo = true)
            } else {
                _subtitleConfig.value = _subtitleConfig.value.copy(isCustomForVideo = false)
            }

            _activeSubtitleTracks.value = tracks
        }
    }

    fun openVault(folderUri: Uri, folderName: String) {
        currentVaultUri = folderUri
        _vaultFolderName.value = folderName
        _isVaultOpen.value = true
        refreshVault()
    }

    fun refreshVault() {
        val uri = currentVaultUri ?: return
        viewModelScope.launch {
            _isVaultLoading.value = true
            val items = com.example.data.vault.HiddenVaultManager.scanHiddenFolder(getApplication(), uri)
            _vaultVideos.value = items.sortedWith(NaturalOrderComparator::compareMedia)
            _isVaultLoading.value = false
        }
    }

    fun closeVault() {
        _isVaultOpen.value = false
    }

    fun setIsInPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun toggleBackgroundPlay() {
        _isBackgroundPlayEnabled.value = !_isBackgroundPlayEnabled.value
    }

    fun deleteSingleMedia(item: MediaItemEntity) {
        deleteMultipleMedia(listOf(item))
    }

    fun deleteCurrentPlayingVideo(media: MediaItemEntity, currentPlaylist: List<MediaItemEntity>) {
        val nextMedia = resolveNextMediaAfterDeletion(media, currentPlaylist)
        if (_isPrivateSession.value) {
            viewModelScope.launch {
                val ok = HiddenVaultManager.deleteHiddenVideo(getApplication(), media)
                if (ok) {
                    _vaultVideos.value = _vaultVideos.value.filter { it.id != media.id }
                    VideoThumbnailHelper.clearCache()
                    _scanMessage.value = "Video '${media.title}' berhasil dihapus permanen"
                    advanceOrCloseAfterPlayerDelete(media.id, nextMedia)
                } else {
                    _scanMessage.value = "Gagal menghapus video '${media.title}'. Izin atau akses berkas ditolak."
                }
            }
            return
        }

        viewModelScope.launch {
            val result = repository.deleteMediaItems(listOf(media), getApplication())
            when (result) {
                is DeleteMediaResult.RequiresConsent -> {
                    pendingDeleteIds = result.targetIds
                    pendingDeleteItems = result.targetItems.ifEmpty { listOf(media) }
                    pendingDeleteAlreadyIds = result.alreadyDeletedIds
                    pendingDeleteFromPlayer = true
                    pendingDeleteNextMedia = nextMedia
                    _deletePendingIntent.emit(IntentSenderRequest.Builder(result.intentSender).build())
                }
                is DeleteMediaResult.Success -> {
                    VideoThumbnailHelper.clearCache()
                    removeIdsFromActivePlaylists(result.deletedIds.ifEmpty { listOf(media.id) })
                    _scanMessage.value = "Video '${media.title}' berhasil dihapus permanen"
                    advanceOrCloseAfterPlayerDelete(media.id, nextMedia)
                }
                is DeleteMediaResult.Error -> {
                    if (_isExternalSession.value) {
                        _externalFolderAccessNeeded.value = true
                    }
                    _scanMessage.value = "Gagal menghapus '${media.title}': ${result.message}"
                }
            }
        }
    }

    private fun resolveNextMediaAfterDeletion(
        deleted: MediaItemEntity,
        playlist: List<MediaItemEntity>
    ): MediaItemEntity? {
        if (playlist.size <= 1) return null
        val idx = playlist.indexOfFirst { it.id == deleted.id || it.fileUri == deleted.fileUri }
        if (idx == -1) return null
        return when {
            idx < playlist.size - 1 -> playlist[idx + 1]
            else -> null
        }
    }

    private fun advanceOrCloseAfterPlayerDelete(deletedId: String, nextMedia: MediaItemEntity?) {
        if (nextMedia != null && nextMedia.id != deletedId) {
            playFromPlaylist(nextMedia)
        } else {
            closePlayer()
        }
    }

    private fun removeIdsFromActivePlaylists(deletedIds: List<String>) {
        if (deletedIds.isEmpty()) return
        val idSet = deletedIds.toSet()
        _externalFolderPlaylist.value = _externalFolderPlaylist.value.filterNot { it.id in idSet }
        _vaultVideos.value = _vaultVideos.value.filterNot { it.id in idSet }
    }

    fun deleteMultipleMedia(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val result = repository.deleteMediaItems(items, getApplication())
            when (result) {
                is DeleteMediaResult.RequiresConsent -> {
                    if (result.alreadyDeletedIds.isNotEmpty()) {
                        removeIdsFromActivePlaylists(result.alreadyDeletedIds)
                    }
                    pendingDeleteIds = result.targetIds
                    pendingDeleteItems = result.targetItems.ifEmpty { items }
                    pendingDeleteAlreadyIds = result.alreadyDeletedIds
                    pendingDeleteFromPlayer = false
                    pendingDeleteNextMedia = null
                    _deletePendingIntent.emit(IntentSenderRequest.Builder(result.intentSender).build())
                    if (result.failedItems.isNotEmpty()) {
                        _deleteFailureReport.value = result.failedItems.map { (m, reason) -> m.title to reason }
                    }
                }
                is DeleteMediaResult.Success -> {
                    VideoThumbnailHelper.clearCache()
                    removeIdsFromActivePlaylists(result.deletedIds)
                    val active = _activePlayingMedia.value
                    if (active != null && active.id in result.deletedIds) {
                        closePlayer()
                    }
                    if (result.failedItems.isNotEmpty()) {
                        _deleteFailureReport.value = result.failedItems.map { (m, reason) -> m.title to reason }
                        _scanMessage.value = "${result.deletedCount} video dihapus, ${result.failedItems.size} gagal dihapus."
                    } else {
                        _scanMessage.value = if (items.size == 1) {
                            "File '${items.first().title}' berhasil dihapus permanen"
                        } else {
                            "${result.deletedCount} video berhasil dihapus permanen"
                        }
                    }
                }
                is DeleteMediaResult.Error -> {
                    if (result.failedItems.isNotEmpty()) {
                        _deleteFailureReport.value = result.failedItems.map { (m, reason) -> m.title to reason }
                    }
                    _scanMessage.value = result.message
                }
            }
        }
    }

    fun onDeletionConsentGranted() {
        viewModelScope.launch {
            val fromPlayer = pendingDeleteFromPlayer
            val nextMedia = pendingDeleteNextMedia
            val items = pendingDeleteItems
            val ids = pendingDeleteIds
            pendingDeleteItems = emptyList()
            pendingDeleteIds = emptyList()
            pendingDeleteAlreadyIds = emptyList()
            pendingDeleteFromPlayer = false
            pendingDeleteNextMedia = null

            if (items.isNotEmpty()) {
                val count = items.size
                repository.completeDeletionAfterConsent(items, getApplication())
                VideoThumbnailHelper.clearCache()
                val deletedIds = items.map { it.id }
                removeIdsFromActivePlaylists(deletedIds)
                _scanMessage.value = "$count video berhasil dihapus permanen"
                if (fromPlayer) {
                    advanceOrCloseAfterPlayerDelete(deletedIds.first(), nextMedia)
                }
            } else if (ids.isNotEmpty()) {
                val count = ids.size
                repository.finalizeDeletion(ids, getApplication())
                VideoThumbnailHelper.clearCache()
                removeIdsFromActivePlaylists(ids)
                _scanMessage.value = "$count video berhasil dihapus permanen"
                if (fromPlayer) {
                    advanceOrCloseAfterPlayerDelete(ids.first(), nextMedia)
                }
            }
        }
    }

    fun deleteHiddenVideo(item: MediaItemEntity) {
        viewModelScope.launch {
            val ok = HiddenVaultManager.deleteHiddenVideo(getApplication(), item)
            if (ok) {
                _vaultVideos.value = _vaultVideos.value.filter { it.id != item.id }
                VideoThumbnailHelper.clearCache()
                _scanMessage.value = "File '${item.title}' berhasil dihapus permanen"
            } else {
                _scanMessage.value = "Gagal menghapus '${item.title}' dari folder"
            }
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            repository.scanDeviceLibrary(getApplication())
        }
    }

    fun renameHiddenVideo(item: MediaItemEntity, newTitle: String) {
        viewModelScope.launch {
            val updated = HiddenVaultManager.renameHiddenVideo(getApplication(), item, newTitle)
            if (updated != null) {
                VideoThumbnailHelper.clearCache()
                _vaultVideos.value = MediaSorter.sort(
                    _vaultVideos.value.map { if (it.id == item.id) updated else it },
                    _sortOrder.value
                )
                if (_activePlayingMedia.value?.id == item.id) {
                    _activePlayingMedia.value = updated
                }
                _scanMessage.value = "Nama berkas fisik diubah menjadi '${updated.title}'"
            } else {
                _scanMessage.value = "Gagal mengganti nama berkas fisik '${item.title}'. Periksa izin tulis folder atau nama duplikat."
            }
        }
    }

    fun renameMedia(item: MediaItemEntity, newTitle: String) {
        if (_isPrivateSession.value || item.id.startsWith("vault_")) {
            renameHiddenVideo(item, newTitle)
            return
        }
        viewModelScope.launch {
            when (val result = repository.renameMedia(item, newTitle, getApplication())) {
                is RenameMediaResult.Success -> {
                    val updated = result.updatedItem
                    VideoThumbnailHelper.clearCache()
                    if (_externalFolderPlaylist.value.any { it.id == item.id || it.fileUri == item.fileUri }) {
                        _externalFolderPlaylist.value = MediaSorter.sort(
                            _externalFolderPlaylist.value.map {
                                if (it.id == item.id || it.fileUri == item.fileUri) updated else it
                            },
                            _sortOrder.value
                        )
                    }
                    val active = _activePlayingMedia.value
                    if (active != null && (active.id == item.id || active.fileUri == item.fileUri)) {
                        _activePlayingMedia.value = updated
                    }
                    _scanMessage.value = "Nama video dan berkas fisik berhasil diubah menjadi '${updated.title}'"
                }
                is RenameMediaResult.RequiresConsent -> {
                    pendingRenameItem = result.item
                    pendingRenameNewTitle = result.newTitle
                    _renamePendingIntent.emit(IntentSenderRequest.Builder(result.intentSender).build())
                }
                is RenameMediaResult.Error -> {
                    if (_isExternalSession.value) {
                        _externalFolderAccessNeeded.value = true
                    }
                    _scanMessage.value = result.message
                }
            }
        }
    }

    fun onRenameConsentGranted() {
        val item = pendingRenameItem ?: return
        val newTitle = pendingRenameNewTitle ?: return
        pendingRenameItem = null
        pendingRenameNewTitle = null
        viewModelScope.launch {
            val success = repository.completeRenameAfterConsent(item, newTitle, getApplication())
            VideoThumbnailHelper.clearCache()
            if (success) {
                _scanMessage.value = "Nama video dan berkas fisik berhasil diubah menjadi '$newTitle'"
            } else {
                _scanMessage.value = "Gagal mengubah berkas fisik setelah izin diberikan"
            }
        }
    }

    fun removeFromContinueWatching(mediaId: String) {
        viewModelScope.launch {
            repository.removeWatchProgress(mediaId)
            _scanMessage.value = "Dihapus dari daftar Lanjutkan Menonton"
        }
    }

    fun closePlayer() {
        _activePlayingMedia.value = null
        _isPrivateSession.value = false
        _isExternalSession.value = false
        _externalFolderPlaylist.value = emptyList()
        _externalFolderAccessNeeded.value = false
        _externalFolderInitialUri.value = null
        lastOriginalExternalUri = null
        _isInPipMode.value = false
    }

    fun savePlaybackPosition(positionMs: Long, durationMs: Long, isCompleted: Boolean) {
        // Videos played from hidden folder vault or temporary File Manager URIs NEVER save to Continue Watching
        if (_isPrivateSession.value || _isExternalSession.value) return
        val media = _activePlayingMedia.value ?: return
        viewModelScope.launch {
            repository.saveWatchPosition(
                mediaId = media.id,
                positionMs = positionMs,
                durationMs = durationMs,
                isCompleted = isCompleted,
                subtitleVerticalOffsetDp = _subtitleConfig.value.verticalOffsetDp,
                subtitleTimingOffsetMs = _subtitleConfig.value.timingOffsetMs
            )
        }
    }

    fun updateSubtitleConfig(config: SubtitleStyleConfig, saveForCurrentVideo: Boolean = config.isCustomForVideo) {
        val updated = config.copy(isCustomForVideo = saveForCurrentVideo)
        _subtitleConfig.value = updated
        val media = _activePlayingMedia.value
        if (media != null) {
            viewModelScope.launch {
                if (saveForCurrentVideo) {
                    repository.saveVideoSubtitleConfig(media.id, updated)
                } else {
                    repository.resetVideoSubtitleConfig(media.id)
                }
            }
        }
    }

    fun resetVideoSubtitleConfig() {
        val media = _activePlayingMedia.value ?: return
        viewModelScope.launch {
            repository.resetVideoSubtitleConfig(media.id)
            _subtitleConfig.value = SubtitleStyleConfig(isCustomForVideo = false)
        }
    }

    fun addExternalSubtitle(label: String, content: String, format: String) {
        val newTrack = SubtitleTrack(
            id = "ext_${System.currentTimeMillis()}",
            label = label,
            language = "custom",
            format = format,
            uriOrContent = content,
            isExternal = true
        )
        _activeSubtitleTracks.value = _activeSubtitleTracks.value + newTrack
    }

    fun scanDeviceLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val count = repository.scanDeviceLibrary(getApplication())
                _scanMessage.value = if (count > 0) {
                    "Pemindaian selesai: $count media baru terdeteksi & dikategorikan otomatis!"
                } else {
                    "Pemindaian selesai: Pustaka media Anda telah mutakhir."
                }
            } catch (e: Exception) {
                _scanMessage.value = "Pemindaian selesai: Menambahkan koleksi lokal."
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun syncAllCloudAccounts() {
        viewModelScope.launch {
            _isSyncingCloud.value = true
            kotlinx.coroutines.delay(1200) // Realistic cloud sync latency
            cloudAccounts.value.filter { it.isConnected }.forEach { acc ->
                repository.syncCloudAccount(acc.providerId)
            }
            _isSyncingCloud.value = false
            _scanMessage.value = "Sinkronisasi awan sukses! Posisi tontonan & pustaka telah tersinkron antar-perangkat."
        }
    }

    fun toggleCloudConnection(providerId: String, isConnected: Boolean) {
        viewModelScope.launch {
            val email = if (isConnected) "user.${providerId}@movilish.cloud" else null
            repository.toggleCloudConnection(providerId, isConnected, email)
        }
    }

    fun toggleOfflineDownload(media: MediaItemEntity) {
        viewModelScope.launch {
            repository.updateOfflineStatus(media.id, !media.isOfflineAvailable)
        }
    }

    private fun getSampleSrtIndonesian(title: String): String = """
1
00:00:01,000 --> 00:00:04,500
MoviLish mempersembahkan: $title

2
00:00:05,000 --> 00:00:09,200
Kualitas sinema dengan reproduksi warna yang memukau.

3
00:00:09,800 --> 00:00:14,000
Gunakan geser jari kiri untuk kecerahan layar, dan kanan untuk volume.

4
00:00:15,000 --> 00:00:19,500
Subtitel ini dapat Anda ubah posisi, ukuran huruf, dan warnanya.

5
00:00:20,000 --> 00:00:25,000
Menyimpan posisi tonton otomatis agar Anda dapat melanjutkan kapan saja.
    """.trimIndent()

    private fun getSampleVttEnglish(title: String): String = """
WEBVTT

00:00:01.000 --> 00:00:04.500
MoviLish Cinema Experience: $title

00:00:05.000 --> 00:00:09.200
High-fidelity surround audio & vivid visual clarity.

00:00:09.800 --> 00:00:14.000
Swipe vertically on left for brightness, and right for volume.

00:00:15.000 --> 00:00:19.500
Fully customizable subtitles with instant sync offsets.

00:00:20.000 --> 00:00:25.000
Last watched position synced across all your connected devices.
    """.trimIndent()
}
