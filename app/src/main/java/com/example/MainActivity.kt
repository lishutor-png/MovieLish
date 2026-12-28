package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.example.data.vault.HiddenVaultManager
import com.example.player.MoviLishPlayerView
import com.example.ui.MainViewModel
import com.example.ui.NightModeOption
import com.example.ui.components.MoviLishCinemaLogo
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftGray
import kotlinx.coroutines.delay
import com.example.ui.screens.CloudStorageScreen
import com.example.ui.screens.HiddenVaultScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OfflineDownloadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TvSeriesDetailScreen
import com.example.ui.theme.MoviLishTheme
import com.example.util.BiometricAuthHelper
import com.example.util.MediaSorter

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var launchedWithExternalIntent by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        launchedWithExternalIntent = viewModel.openExternalVideoIntent(intent)

        setContent {
            val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()

            MoviLishTheme(nightMode = nightMode) {
                MoviLishApp(
                    viewModel = viewModel,
                    launchedWithExternalIntent = launchedWithExternalIntent,
                    onRequestPip = { enterPipMode() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (viewModel.openExternalVideoIntent(intent)) {
            launchedWithExternalIntent = true
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.activePlayingMedia.value != null) {
            enterPipMode()
        }
    }

    fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setIsInPipMode(isInPictureInPictureMode)
    }

    override fun onResume() {
        super.onResume()
        // Automatically prune and sync when returning from other apps
        viewModel.refreshLibrary()
        viewModel.refreshScheduledStopState()
    }
}

@Composable
fun MoviLishApp(
    viewModel: MainViewModel,
    launchedWithExternalIntent: Boolean = false,
    onRequestPip: () -> Unit = {}
) {
    val context = LocalContext.current

    // State Collection
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val offlineMedia by viewModel.offlineMedia.collectAsStateWithLifecycle()
    val cloudMedia by viewModel.cloudMedia.collectAsStateWithLifecycle()
    val watchPositions by viewModel.watchPositions.collectAsStateWithLifecycle()
    val cloudAccounts by viewModel.cloudAccounts.collectAsStateWithLifecycle()

    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val scanMessage by viewModel.scanMessage.collectAsStateWithLifecycle()
    val isSyncingCloud by viewModel.isSyncingCloud.collectAsStateWithLifecycle()

    val activePlayingMedia by viewModel.activePlayingMedia.collectAsStateWithLifecycle()
    val activeSubtitleTracks by viewModel.activeSubtitleTracks.collectAsStateWithLifecycle()
    val subtitleConfig by viewModel.subtitleConfig.collectAsStateWithLifecycle()
    val initialResumePositionMs by viewModel.initialResumePositionMs.collectAsStateWithLifecycle()
    val selectedSeriesName by viewModel.selectedSeriesName.collectAsStateWithLifecycle()

    val isPrivateSession by viewModel.isPrivateSession.collectAsStateWithLifecycle()
    val isExternalSession by viewModel.isExternalSession.collectAsStateWithLifecycle()
    val externalFolderPlaylist by viewModel.externalFolderPlaylist.collectAsStateWithLifecycle()
    val externalFolderAccessNeeded by viewModel.externalFolderAccessNeeded.collectAsStateWithLifecycle()
    val externalFolderInitialUri by viewModel.externalFolderInitialUri.collectAsStateWithLifecycle()
    val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()
    val isBackgroundPlayEnabled by viewModel.isBackgroundPlayEnabled.collectAsStateWithLifecycle()
    val screenSleepWhenPaused by viewModel.screenSleepWhenPaused.collectAsStateWithLifecycle()
    val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val sleepTimerRemainingSeconds by viewModel.sleepTimerRemainingSeconds.collectAsStateWithLifecycle()
    val scheduledStopState by viewModel.scheduledStopState.collectAsStateWithLifecycle()
    val scheduledStopRemainingSeconds by viewModel.scheduledStopRemainingSeconds.collectAsStateWithLifecycle()
    val deleteFailureReport by viewModel.deleteFailureReport.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()

    var showBrandSplash by remember {
        mutableStateOf(!launchedWithExternalIntent && !isExternalSession && activePlayingMedia == null)
    }
    LaunchedEffect(launchedWithExternalIntent, isExternalSession, activePlayingMedia) {
        if (launchedWithExternalIntent || isExternalSession || activePlayingMedia != null) {
            showBrandSplash = false
        } else if (showBrandSplash) {
            delay(650)
            showBrandSplash = false
        }
    }

    val isVaultOpen by viewModel.isVaultOpen.collectAsStateWithLifecycle()
    val vaultFolderName by viewModel.vaultFolderName.collectAsStateWithLifecycle()
    val vaultVideos by viewModel.vaultVideos.collectAsStateWithLifecycle()
    val isVaultLoading by viewModel.isVaultLoading.collectAsStateWithLifecycle()

    var currentTab by remember { mutableIntStateOf(0) }

    // Storage Permission Handling (Auto-request & Auto-load from Internal & External Storage)
    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasStoragePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasStoragePermission = isGranted
        if (isGranted) {
            viewModel.scanDeviceLibrary()
        }
    }

    // Video File Picker (Manual file selector for picking any video file from internal/external memory)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.importPickedVideo(it)
        }
    }

    // Scoped Storage physical deletion launcher
    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.onDeletionConsentGranted()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.deletePendingIntent.collect { request ->
            deleteConsentLauncher.launch(request)
        }
    }

    // Scoped Storage physical rename launcher
    val renameConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.onRenameConsentGranted()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.renamePendingIntent.collect { request ->
            renameConsentLauncher.launch(request)
        }
    }

    // Auto-prompt permission or auto-scan on initial launch (skip blocking prompt if launched directly to play an external File Manager video)
    LaunchedEffect(Unit) {
        if (!hasStoragePermission) {
            if (!launchedWithExternalIntent && !isExternalSession && activePlayingMedia == null) {
                permissionLauncher.launch(permissionToRequest)
            }
        } else {
            viewModel.scanDeviceLibrary()
        }
    }

    // File Picker for External Subtitles (.srt, .vtt)
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            try {
                val content = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader ->
                    reader.readText()
                }
                if (!content.isNullOrBlank()) {
                    val displayName = it.lastPathSegment?.substringAfterLast('/') ?: "Eksternal Subtitle"
                    val format = if (content.startsWith("WEBVTT")) "VTT" else "SRT"
                    viewModel.addExternalSubtitle(displayName, content, format)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Directory Picker for Private Folder
    val hiddenFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            val doc = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, it)
            val name = doc?.name ?: it.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: ".privat"
            HiddenVaultManager.saveFolder(context, it, name)
            viewModel.openVault(it, name)
        }
    }

    // Directory Picker for External File Manager Folder Playlist Permission
    val externalFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            viewModel.grantExternalFolderAccess(it)
        }
    }

    // Biometric Trigger for Private Folder
    val fragmentActivity = context as? FragmentActivity
    val onTriggerVault: () -> Unit = {
        if (fragmentActivity != null) {
            BiometricAuthHelper.authenticate(
                activity = fragmentActivity,
                title = "Verifikasi Keamanan",
                subtitle = "Pindai sidik jari atau kunci layar perangkat untuk melanjutkan",
                onSuccess = {
                    val savedUri = HiddenVaultManager.getSavedFolderUri(context)
                    if (savedUri != null) {
                        val savedName = HiddenVaultManager.getSavedFolderName(context) ?: ".privat"
                        viewModel.openVault(savedUri, savedName)
                    } else {
                        // First time: let user pick any folder including .nama
                        hiddenFolderPickerLauncher.launch(null)
                    }
                },
                onError = { err ->
                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            val savedUri = HiddenVaultManager.getSavedFolderUri(context)
            if (savedUri != null) {
                val savedName = HiddenVaultManager.getSavedFolderName(context) ?: ".privat"
                viewModel.openVault(savedUri, savedName)
            } else {
                hiddenFolderPickerLauncher.launch(null)
            }
        }
    }

    // 1. If a video is playing, show the fullscreen cinema player (takes highest priority)
    if (activePlayingMedia != null) {
        val currentPlaying = activePlayingMedia!!
        val currentFolderVideos = remember(
            allMedia,
            vaultVideos,
            externalFolderPlaylist,
            currentPlaying.id,
            currentPlaying.fileUri,
            isPrivateSession,
            isExternalSession,
            sortOrder
        ) {
            if (isExternalSession) {
                externalFolderPlaylist.ifEmpty { listOf(currentPlaying) }
            } else {
                val rawList = if (isPrivateSession) {
                    vaultVideos
                } else {
                    val targetPath = currentPlaying.folderPath
                    val targetName = currentPlaying.folderName
                    val filtered = if (!targetPath.isNullOrBlank()) {
                        allMedia.filter { it.folderPath == targetPath }
                    } else {
                        allMedia.filter { it.folderName == targetName }
                    }
                    if (filtered.isNotEmpty()) filtered else listOf(currentPlaying)
                }
                MediaSorter.sort(rawList, sortOrder)
            }
        }

        key(currentPlaying.id, currentPlaying.fileUri) {
            MoviLishPlayerView(
                media = currentPlaying,
                initialPositionMs = initialResumePositionMs,
                subtitleTracks = activeSubtitleTracks,
                subtitleStyleConfig = subtitleConfig,
                onSavePosition = { pos, dur, completed ->
                    viewModel.savePlaybackPosition(pos, dur, completed)
                },
                onUpdateSubtitleConfig = { newConfig ->
                    viewModel.updateSubtitleConfig(newConfig)
                },
                onResetSubtitleConfig = {
                    viewModel.resetVideoSubtitleConfig()
                },
                onPickExternalSubtitle = {
                    subtitlePickerLauncher.launch(arrayOf("*/*", "text/plain", "application/x-subrip"))
                },
                onBack = {
                    viewModel.closePlayer()
                },
                isPrivateSession = isPrivateSession,
                isInPipMode = isInPipMode,
                onRequestPip = onRequestPip,
                folderPlaylist = currentFolderVideos,
                onPlayMedia = { nextMedia ->
                    viewModel.playFromPlaylist(nextMedia)
                },
                showExternalFolderAccessAction = isExternalSession && externalFolderAccessNeeded,
                onRequestExternalFolderAccess = {
                    externalFolderPickerLauncher.launch(externalFolderInitialUri)
                },
                screenSleepWhenPaused = screenSleepWhenPaused,
                sleepTimerState = sleepTimerState,
                sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                onSetSleepTimer = { viewModel.setSleepTimer(it) },
                onExtendSleepTimer = { viewModel.extendSleepTimer(it) },
                onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                scheduledStopState = scheduledStopState,
                scheduledStopRemainingSeconds = scheduledStopRemainingSeconds,
                onSnoozeScheduledStop = { viewModel.snoozeScheduledStop(it) },
                onSkipScheduledStopToday = { viewModel.skipScheduledStopToday() },
                autoStopEvents = viewModel.autoStopEvent,
                onDeleteCurrentVideo = { target, playlist ->
                    viewModel.deleteCurrentPlayingVideo(target, playlist)
                },
                onRenameCurrentVideo = { target, newName ->
                    viewModel.renameMedia(target, newName)
                },
                playlistSortOrder = sortOrder,
                onChangePlaylistSortOrder = { order ->
                    viewModel.setSortOrder(order)
                }
            )
        }
        return
    }

    // 2. If Private Folder is open, show the private vault screen
    if (isVaultOpen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            HiddenVaultScreen(
                folderName = vaultFolderName,
                videos = vaultVideos,
                isLoading = isVaultLoading,
                onPlayVideo = { video ->
                    viewModel.playMedia(video, isPrivate = true)
                },
                onChangeFolder = {
                    hiddenFolderPickerLauncher.launch(null)
                },
                onRefresh = {
                    viewModel.refreshVault()
                },
                onClose = {
                    viewModel.closeVault()
                },
                onDeleteVideo = { video ->
                    viewModel.deleteHiddenVideo(video)
                },
                onRenameVideo = { video, newName ->
                    viewModel.renameHiddenVideo(video, newName)
                },
                sortOrder = sortOrder,
                onSortOrderChange = { order ->
                    viewModel.setSortOrder(order)
                }
            )
        }
        return
    }

    // If viewing a TV Series detail page
    if (selectedSeriesName != null) {
        val seriesEpisodes = remember(allMedia, selectedSeriesName) {
            allMedia.filter { it.seriesName == selectedSeriesName }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TvSeriesDetailScreen(
                seriesName = selectedSeriesName!!,
                episodes = seriesEpisodes,
                watchPositions = watchPositions,
                onPlayEpisode = { viewModel.playMedia(it) },
                onBack = { viewModel.selectSeries(null) }
            )
        }
        return
    }

    // Main App Shell
    val navColors = NavigationBarItemDefaults.colors(
        selectedIconColor = com.example.ui.theme.PureWhite,
        selectedTextColor = com.example.ui.theme.BrightBlue,
        indicatorColor = com.example.ui.theme.ElectricBlue,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                NavigationBar(
                    containerColor = if (nightMode == NightModeOption.AMOLED_BLACK) Color.Black else MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.testTag("main_bottom_nav")
                ) {
                    // Tab 0: Library / Pustaka
                    NavigationBarItem(
                        selected = currentTab == 0,
                        onClick = { currentTab = 0 },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == 0) Icons.Filled.Movie else Icons.Outlined.Movie,
                                contentDescription = "Pustaka"
                            )
                        },
                        label = {
                            Text(
                                text = "Pustaka",
                                fontSize = 11.sp,
                                fontWeight = if (currentTab == 0) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                            )
                        },
                        colors = navColors,
                        modifier = Modifier.testTag("nav_library")
                    )

                    // Tab 1: Cloud Storage
                    NavigationBarItem(
                        selected = currentTab == 1,
                        onClick = { currentTab = 1 },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == 1) Icons.Filled.Cloud else Icons.Outlined.Cloud,
                                contentDescription = "Cloud"
                            )
                        },
                        label = {
                            Text(
                                text = "Cloud",
                                fontSize = 11.sp,
                                fontWeight = if (currentTab == 1) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                            )
                        },
                        colors = navColors,
                        modifier = Modifier.testTag("nav_cloud")
                    )

                    // Tab 2: Offline Player
                    NavigationBarItem(
                        selected = currentTab == 2,
                        onClick = { currentTab = 2 },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == 2) Icons.Filled.DownloadDone else Icons.Outlined.DownloadDone,
                                contentDescription = "Offline"
                            )
                        },
                        label = {
                            Text(
                                text = "Offline",
                                fontSize = 11.sp,
                                fontWeight = if (currentTab == 2) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                            )
                        },
                        colors = navColors,
                        modifier = Modifier.testTag("nav_offline")
                    )

                    // Tab 3: Settings
                    NavigationBarItem(
                        selected = currentTab == 3,
                        onClick = { currentTab = 3 },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == 3) Icons.Filled.Settings else Icons.Outlined.Settings,
                                contentDescription = "Pengaturan"
                            )
                        },
                        label = {
                            Text(
                                text = "Pengaturan",
                                fontSize = 11.sp,
                                fontWeight = if (currentTab == 3) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                            )
                        },
                        colors = navColors,
                        modifier = Modifier.testTag("nav_settings")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                0 -> HomeScreen(
                    mediaList = allMedia,
                    watchPositions = watchPositions,
                    selectedFilter = selectedFilter,
                    selectedFolder = selectedFolder,
                    viewMode = viewMode,
                    searchQuery = searchQuery,
                    nightMode = nightMode,
                    isScanning = isScanning,
                    scanMessage = scanMessage,
                    onFilterChange = { viewModel.setFilter(it) },
                    onSelectFolder = { viewModel.selectFolder(it) },
                    onViewModeChange = { viewModel.setViewMode(it) },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onToggleNightMode = {
                        val next = when (nightMode) {
                            NightModeOption.DARK -> NightModeOption.AMOLED_BLACK
                            NightModeOption.AMOLED_BLACK -> NightModeOption.LIGHT
                            NightModeOption.LIGHT -> NightModeOption.DARK
                            NightModeOption.SYSTEM -> NightModeOption.DARK
                        }
                        viewModel.setNightMode(next)
                    },
                    onScanDevice = {
                        if (!hasStoragePermission) {
                            permissionLauncher.launch(permissionToRequest)
                        } else {
                            viewModel.scanDeviceLibrary()
                        }
                    },
                    onClearScanMessage = { viewModel.clearScanMessage() },
                    onPlayMedia = { viewModel.playMedia(it) },
                    onSelectSeries = { viewModel.selectSeries(it) },
                    hasStoragePermission = hasStoragePermission,
                    onRequestPermission = { permissionLauncher.launch(permissionToRequest) },
                    onPickVideo = { videoPickerLauncher.launch(arrayOf("video/*")) },
                    onDeleteSingleMedia = { viewModel.deleteSingleMedia(it) },
                    onDeleteMultipleMedia = { viewModel.deleteMultipleMedia(it) },
                    onRenameMedia = { item, newName -> viewModel.renameMedia(item, newName) },
                    onRemoveFromContinueWatching = { viewModel.removeFromContinueWatching(it.id) },
                    onTriggerVault = onTriggerVault,
                    deleteFailureReport = deleteFailureReport,
                    onDismissDeleteFailureReport = { viewModel.dismissDeleteFailureReport() },
                    sortOrder = sortOrder,
                    onSortOrderChange = { viewModel.setSortOrder(it) }
                )

                1 -> CloudStorageScreen(
                    cloudAccounts = cloudAccounts,
                    cloudMediaList = cloudMedia,
                    watchPositions = watchPositions,
                    isSyncing = isSyncingCloud,
                    onSyncAll = { viewModel.syncAllCloudAccounts() },
                    onToggleAccount = { providerId, isConnected ->
                        viewModel.toggleCloudConnection(providerId, isConnected)
                    },
                    onPlayMedia = { viewModel.playMedia(it) },
                    onToggleOffline = { viewModel.toggleOfflineDownload(it) }
                )

                2 -> OfflineDownloadsScreen(
                    offlineMediaList = offlineMedia,
                    watchPositions = watchPositions,
                    onPlayMedia = { viewModel.playMedia(it) },
                    onRemoveOffline = { viewModel.toggleOfflineDownload(it) }
                )

                3 -> SettingsScreen(
                    currentNightMode = nightMode,
                    onSelectNightMode = { viewModel.setNightMode(it) },
                    isBackgroundPlayEnabled = isBackgroundPlayEnabled,
                    onToggleBackgroundPlay = { viewModel.toggleBackgroundPlay() },
                    screenSleepWhenPaused = screenSleepWhenPaused,
                    onToggleScreenSleepWhenPaused = { viewModel.toggleScreenSleepWhenPaused() },
                    sleepTimerState = sleepTimerState,
                    sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                    onSetSleepTimer = { viewModel.setSleepTimer(it) },
                    scheduledStopState = scheduledStopState,
                    onUpdateScheduledStop = { enabled, hour, minute ->
                        viewModel.updateScheduledStop(enabled, hour, minute)
                    },
                    onSkipScheduledStopToday = { viewModel.skipScheduledStopToday() }
                )
            }
        }
    }

    AnimatedVisibility(
        visible = showBrandSplash,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DeepBlack)
                .testTag("movilish_splash_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MoviLishCinemaLogo(size = 96.dp, showFrame = false)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Movie Lish",
                    color = PureWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Cinematic Video Player",
                    color = SoftGray,
                    fontSize = 12.sp
                )
            }
        }
    }
}
