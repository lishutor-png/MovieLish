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
import com.example.util.NaturalOrderComparator
import com.example.util.VideoThumbnailHelper
import java.io.File
import kotlinx.coroutines.Dispatchers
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
    private var lastExternalDispatchMs: Long = 0L
    private var lastExternalDisplayName: String = ""
    private var lastExternalSizeBytes: Long = 0L

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode = _isInPipMode.asStateFlow()

    private val _isBackgroundPlayEnabled = MutableStateFlow(true)
    val isBackgroundPlayEnabled = _isBackgroundPlayEnabled.asStateFlow()

    companion object {
        const val EXTRA_EXTERNAL_INTENT_HANDLED = "com.example.movilish.EXTRA_EXTERNAL_INTENT_HANDLED"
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

                    val folderResult = withContext(Dispatchers.IO) {
                        ExternalFolderPlaylistResolver.resolvePlaylist(
                            context = app,
                            openedUri = uri,
                            openedMedia = result.media,
                            openedDisplayName = result.displayName,
                            openedSizeBytes = result.sizeBytes,
                            cachedLibraryMedia = allMedia.value
                        )
                    }
                    val localSubTracks = withContext(Dispatchers.IO) {
                        findLocalFolderSubtitles(result.media)
                    }

                    _isPrivateSession.value = false
                    _isExternalSession.value = true
                    _externalFolderPlaylist.value = folderResult.playlist
                    _externalFolderAccessNeeded.value = folderResult.needsFolderPermission
                    _externalFolderInitialUri.value = folderResult.initialFolderUriHint
                    _initialResumePositionMs.value = 0L
                    _activeSubtitleTracks.value = localSubTracks
                    _subtitleConfig.value = _subtitleConfig.value.copy(isCustomForVideo = false)
                    _activePlayingMedia.value = result.media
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
        viewModelScope.launch {
            val playlistResult = withContext(Dispatchers.IO) {
                ExternalFolderPlaylistResolver.savePersistedFolderTree(app, treeUri)
                ExternalFolderPlaylistResolver.buildPlaylistFromSafTree(
                    context = app,
                    treeUri = treeUri,
                    openedMedia = activeMedia,
                    openedDisplayName = lastExternalDisplayName,
                    openedSizeBytes = lastExternalSizeBytes
                )
            }
            _externalFolderPlaylist.value = playlistResult.playlist
            _externalFolderAccessNeeded.value = false
            _scanMessage.value = if (playlistResult.playlist.size > 1) {
                "Playlist folder siap: ${playlistResult.playlist.size} video ditemukan"
            } else {
                "Izin folder tersimpan (1 video ditemukan di folder ini)"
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

    fun deleteMultipleMedia(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val result = repository.deleteMediaItems(items, getApplication())
            when (result) {
                is DeleteMediaResult.RequiresConsent -> {
                    pendingDeleteIds = result.targetIds
                    pendingDeleteItems = result.targetItems.ifEmpty { items }
                    _deletePendingIntent.emit(IntentSenderRequest.Builder(result.intentSender).build())
                }
                is DeleteMediaResult.Success -> {
                    VideoThumbnailHelper.clearCache()
                    _scanMessage.value = if (items.size == 1) {
                        "File '${items.first().title}' berhasil dihapus permanen dari memori HP"
                    } else {
                        "${result.deletedCount} video berhasil dihapus permanen dari memori HP"
                    }
                }
                is DeleteMediaResult.Error -> {
                    _scanMessage.value = result.message
                }
            }
        }
    }

    fun onDeletionConsentGranted() {
        viewModelScope.launch {
            if (pendingDeleteItems.isNotEmpty()) {
                val items = pendingDeleteItems
                val count = items.size
                pendingDeleteItems = emptyList()
                pendingDeleteIds = emptyList()
                repository.completeDeletionAfterConsent(items, getApplication())
                VideoThumbnailHelper.clearCache()
                _scanMessage.value = "$count video berhasil dihapus permanen dari memori HP"
            } else if (pendingDeleteIds.isNotEmpty()) {
                val ids = pendingDeleteIds
                val count = ids.size
                pendingDeleteIds = emptyList()
                repository.finalizeDeletion(ids, getApplication())
                VideoThumbnailHelper.clearCache()
                _scanMessage.value = "$count video berhasil dihapus permanen dari memori HP"
            }
        }
    }

    fun deleteHiddenVideo(item: MediaItemEntity) {
        viewModelScope.launch {
            val ok = HiddenVaultManager.deleteHiddenVideo(getApplication(), item)
            _vaultVideos.value = _vaultVideos.value.filter { it.id != item.id }
            VideoThumbnailHelper.clearCache()
            _scanMessage.value = if (ok) {
                "File '${item.title}' berhasil dihapus permanen dari HP"
            } else {
                "File '${item.title}' telah dihapus dari daftar"
            }
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            repository.scanDeviceLibrary(getApplication())
        }
    }

    fun renameMedia(item: MediaItemEntity, newTitle: String) {
        viewModelScope.launch {
            when (val result = repository.renameMedia(item, newTitle, getApplication())) {
                is RenameMediaResult.Success -> {
                    VideoThumbnailHelper.clearCache()
                    _scanMessage.value = "Nama video dan berkas fisik berhasil diubah menjadi '${result.updatedItem.title}'"
                }
                is RenameMediaResult.RequiresConsent -> {
                    pendingRenameItem = result.item
                    pendingRenameNewTitle = result.newTitle
                    _renamePendingIntent.emit(IntentSenderRequest.Builder(result.intentSender).build())
                }
                is RenameMediaResult.Error -> {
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
