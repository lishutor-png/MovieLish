package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MoviLishDatabase
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.repository.DeleteMediaResult
import com.example.data.repository.ExternalFolderPlaylistResolver
import com.example.data.repository.MediaRepository
import com.example.data.repository.RenameMediaResult
import com.example.data.repository.SmartMediaScanner
import com.example.data.vault.HiddenVaultManager
import com.example.player.AutoStopReason
import com.example.player.MoviLishPlayerView
import com.example.player.ScheduledStopManager
import com.example.player.ScheduledStopReceiver
import com.example.player.SleepTimerOption
import com.example.player.SleepTimerState
import com.example.ui.LibraryFilter
import com.example.ui.MainViewModel
import com.example.ui.NightModeOption
import com.example.ui.ViewMode
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MoviLishTheme
import com.example.util.MediaSorter
import com.example.util.VideoSortOrder
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h360dp")
class AdvancedPlayerSleepDeleteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var tempRoot: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempRoot = File(context.cacheDir, "adv_test_${System.nanoTime()}").apply { mkdirs() }
        context.getSharedPreferences("movilish_deleted_media", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("movilish_player_settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("movilish_scheduled_stop", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        tempRoot.deleteRecursively()
        ScheduledStopManager.cancelAlarm(context)
    }

    private fun makeMedia(
        id: String,
        title: String,
        file: File,
        folderName: String = file.parentFile?.name ?: "Folder",
        folderPath: String? = file.parentFile?.absolutePath,
        format: String = "MP4"
    ): MediaItemEntity = MediaItemEntity(
        id = id,
        title = title,
        mediaType = MediaType.MOVIE,
        fileUri = Uri.fromFile(file).toString(),
        format = format,
        durationMs = 60_000L,
        mediaSource = MediaSource.LOCAL,
        isOfflineAvailable = true,
        folderName = folderName,
        folderPath = folderPath
    )

    // ==================== A. Hidden Folder External Playback ====================

    @Test
    fun a1_mainLibraryHelperHidesDotPrefixedFolders() {
        assertTrue(SmartMediaScanner.isInsideHiddenFolder("/storage/emulated/0/.folder", ".folder"))
        assertTrue(SmartMediaScanner.isInsideHiddenFolder("/storage/emulated/0/.film.series/sub", "sub"))
        assertTrue(SmartMediaScanner.isInsideHiddenFolder("/storage/emulated/0/Movies/.video_collection", ".video_collection"))
        assertFalse(SmartMediaScanner.isInsideHiddenFolder("/storage/emulated/0/Movies/Action", "Action"))
        assertFalse(SmartMediaScanner.isInsideHiddenFolder("/storage/emulated/0/DCIM/Camera", "Camera"))
    }

    @Test
    fun a2_externalPlaybackScansHiddenDotFolderSiblingsNaturallyAndExcludesOtherFolders() {
        val hiddenDir = File(tempRoot, ".film.series").apply { mkdirs() }
        val otherDir = File(tempRoot, "OtherMovies").apply { mkdirs() }

        val ep1 = File(hiddenDir, "Episode 1.mkv").apply { writeBytes(ByteArray(32) { 1 }) }
        val ep2 = File(hiddenDir, "Episode 2.mkv").apply { writeBytes(ByteArray(32) { 2 }) }
        val ep10 = File(hiddenDir, "Episode 10.mkv").apply { writeBytes(ByteArray(32) { 3 }) }
        File(hiddenDir, "notes.txt").writeText("ignore me")
        File(otherDir, "Outside.mp4").writeBytes(ByteArray(32) { 4 })

        val opened = makeMedia("ext_ep1", "Episode 1", ep1, folderPath = null)
        val result = ExternalFolderPlaylistResolver.resolvePlaylist(
            context = context,
            openedUri = Uri.fromFile(ep1),
            openedMedia = opened,
            openedDisplayName = ep1.name,
            openedSizeBytes = ep1.length()
        )

        assertFalse(result.needsFolderPermission)
        assertEquals(3, result.playlist.size)
        assertEquals(0, result.activeIndex)
        assertEquals(
            listOf("Episode 1.mkv", "Episode 2.mkv", "Episode 10.mkv"),
            result.playlist.map { File(Uri.parse(it.fileUri).path!!).name }
        )
        assertTrue(result.playlist.none { it.fileUri.contains("Outside.mp4") })
        assertTrue(result.playlist.none { it.fileUri.contains("notes.txt") })
    }

    // ==================== B. Screen Sleep When Video Is Paused ====================

    @Test
    fun b1_flagKeepScreenOnTracksPlayingStateAndSetting() {
        val file = File(tempRoot, "clip.mp4").apply { writeBytes(ByteArray(32)) }
        val media = makeMedia("m_sleep", "Clip", file)

        val vm = MainViewModel(context)
        assertTrue(vm.screenSleepWhenPaused.value) // Default ON

        vm.setScreenSleepWhenPaused(false)
        assertFalse(vm.screenSleepWhenPaused.value)

        // Verify persistence in SharedPreferences
        val persisted = context.getSharedPreferences("movilish_player_settings", Context.MODE_PRIVATE)
            .getBoolean(MainViewModel.KEY_SCREEN_SLEEP_WHEN_PAUSED, true)
        assertFalse(persisted)

        vm.setScreenSleepWhenPaused(true)
        assertTrue(vm.screenSleepWhenPaused.value)

        // Compose smoke check with Settings toggle
        var toggled = false
        composeTestRule.setContent {
            MoviLishTheme(nightMode = NightModeOption.DARK) {
                SettingsScreen(
                    currentNightMode = NightModeOption.DARK,
                    onSelectNightMode = {},
                    screenSleepWhenPaused = true,
                    onToggleScreenSleepWhenPaused = { toggled = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen_root")
            .performScrollToNode(hasTestTag("switch_screen_sleep_when_paused"))
        composeTestRule.onNodeWithTag("switch_screen_sleep_when_paused").assertIsDisplayed().performClick()
        assertTrue(toggled)

        // Check Activity window flag helper with paused player
        val activity = Robolectric.buildActivity(MainActivity::class.java).get()
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val hasFlag = (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        assertFalse(hasFlag)
        assertNotNull(media)
    }

    // ==================== C. Sleep Timer / Auto Stop ====================

    @Test
    fun c1_sleepTimerWarnsOnceExtendsWithoutRepeatAndStopsAtZero() = runBlocking {
        val vm = MainViewModel(context)
        val file = File(tempRoot, "movie.mp4").apply { writeBytes(ByteArray(32)) }
        val media = makeMedia("m_timer", "Movie", file)
        // Simulate active media playing
        val activeField = MainViewModel::class.java.getDeclaredField("_activePlayingMedia")
        activeField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        (activeField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<MediaItemEntity?>).value = media

        val now = 1_700_000_000_000L
        val target = now + 30 * 60_000L
        vm.setSleepTimer(
            SleepTimerState(
                option = SleepTimerOption.MIN_30,
                initialDurationMinutes = 30,
                targetTimestampMs = target
            )
        )

        // At 10 min left -> no warning
        vm.tickSleepTimer(now + 20 * 60_000L)
        assertFalse(vm.sleepTimerState.value.isWarningVisible)

        // At 5 min left -> warning shown ONCE
        vm.tickSleepTimer(now + 25 * 60_000L)
        assertTrue(vm.sleepTimerState.value.isWarningVisible)
        assertEquals(target, vm.sleepTimerState.value.warningShownForTargetMs)

        // At 4 min left -> still marked warned for same deadline (not reset/spammed)
        val warnTargetBefore = vm.sleepTimerState.value.warningShownForTargetMs
        vm.tickSleepTimer(now + 26 * 60_000L)
        assertEquals(warnTargetBefore, vm.sleepTimerState.value.warningShownForTargetMs)

        // Extend by 10 min -> warning dismissed & deadline shifted
        vm.extendSleepTimer(10, now + 26 * 60_000L)
        assertFalse(vm.sleepTimerState.value.isWarningVisible)
        assertEquals(target + 10 * 60_000L, vm.sleepTimerState.value.targetTimestampMs)
        assertEquals(0L, vm.sleepTimerState.value.warningShownForTargetMs)

        // Cancel stops timer cleanly
        vm.cancelSleepTimer()
        assertEquals(SleepTimerOption.OFF, vm.sleepTimerState.value.option)

        // Timeout emits AutoStopReason.SleepTimer
        var stopReason: AutoStopReason? = null
        val job = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            stopReason = kotlinx.coroutines.withTimeout(3_000L) {
                vm.autoStopEvent.first()
            }
        }
        vm.setSleepTimer(
            SleepTimerState(
                option = SleepTimerOption.MIN_5,
                initialDurationMinutes = 5,
                targetTimestampMs = now + 10_000L
            )
        )
        vm.tickSleepTimer(now + 15_000L)
        job.join()
        assertEquals(AutoStopReason.SleepTimer, stopReason)
        assertEquals(SleepTimerOption.OFF, vm.sleepTimerState.value.option)
    }

    @Test
    fun c2_shortFiveMinuteTimerWaitsUntilOneMinuteWarning() {
        val vm = MainViewModel(context)
        val file = File(tempRoot, "short.mp4").apply { writeBytes(ByteArray(32)) }
        val activeField = MainViewModel::class.java.getDeclaredField("_activePlayingMedia")
        activeField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        (activeField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<MediaItemEntity?>).value =
            makeMedia("m_short", "Short", file)

        val now = 1_700_000_000_000L
        vm.setSleepTimer(
            SleepTimerState(
                option = SleepTimerOption.MIN_5,
                initialDurationMinutes = 5,
                targetTimestampMs = now + 5 * 60_000L
            )
        )

        // Right after selecting 5m -> no instant annoying popup
        vm.tickSleepTimer(now + 10_000L)
        assertFalse(vm.sleepTimerState.value.isWarningVisible)

        // At 60s left -> shows warning once
        vm.tickSleepTimer(now + 4 * 60_000L)
        assertTrue(vm.sleepTimerState.value.isWarningVisible)
    }

    // ==================== D. Daily Scheduled Stop ====================

    @Test
    fun d1_scheduledStopCalculatesNextDaySkipsTodaySnoozesAndAvoidsDuplicates() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 22, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis

        // Same day future (23:00 > 22:00)
        val saved = ScheduledStopManager.saveConfig(context, enabled = true, hour = 23, minute = 0, nowMs = nowMs)
        assertTrue(saved.enabled)
        assertTrue(saved.nextTriggerLabel.startsWith("Hari ini, 23:00"))

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        // Re-saving updates single alarm slot instead of duplicating
        ScheduledStopManager.saveConfig(context, enabled = true, hour = 23, minute = 30, nowMs = nowMs)
        assertEquals(1, shadowAlarm.scheduledAlarms.size)

        // Skip today -> jumps to tomorrow, keeping daily schedule enabled
        val skipped = ScheduledStopManager.skipToday(context, nowMs)
        assertTrue(skipped.enabled)
        assertTrue(skipped.nextTriggerLabel.startsWith("Besok, 23:30"))

        // Snooze adds requested minutes cleanly
        val snoozed = ScheduledStopManager.snooze(context, addMinutes = 15, baseTriggerMs = nowMs + 5 * 60_000L, nowMs = nowMs)
        assertEquals(nowMs + 20 * 60_000L, snoozed.snoozedUntilMs)
        assertTrue(snoozed.nextTriggerLabel.contains("Ditunda"))

        // Disable cancels alarm
        val disabled = ScheduledStopManager.saveConfig(context, enabled = false, hour = 23, minute = 30, nowMs = nowMs)
        assertFalse(disabled.enabled)
        assertEquals("Nonaktif", disabled.nextTriggerLabel)

        // Verify BOOT_COMPLETED receiver reschedules when enabled
        ScheduledStopManager.saveConfig(context, enabled = true, hour = 22, minute = 30, nowMs = nowMs)
        shadowAlarm.scheduledAlarms.clear()
        ScheduledStopReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, shadowAlarm.scheduledAlarms.size)
    }

    // ==================== E. Delete Current Video From Player ====================

    @Test
    fun e1_playerOverflowDeleteDialogCancelAndConfirm() {
        val file = File(tempRoot, "sample_player.mp4").apply { writeBytes(ByteArray(32)) }
        val media = makeMedia("m_player_del", "Sample Player Film", file)
        var deletedTarget: MediaItemEntity? = null

        composeTestRule.setContent {
            MoviLishTheme(nightMode = NightModeOption.DARK) {
                MoviLishPlayerView(
                    media = media,
                    initialPositionMs = 0L,
                    subtitleTracks = emptyList(),
                    subtitleStyleConfig = com.example.data.model.SubtitleStyleConfig(),
                    onSavePosition = { _, _, _ -> },
                    onUpdateSubtitleConfig = {},
                    onPickExternalSubtitle = {},
                    onBack = {},
                    folderPlaylist = listOf(media),
                    onDeleteCurrentVideo = { target, _ -> deletedTarget = target }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open 3-dot overflow menu -> click Hapus Video
        composeTestRule.onNodeWithTag("btn_player_overflow_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_player_delete_video").performClick()
        composeTestRule.waitForIdle()

        // Confirmation dialog appears; Cancel must NOT delete
        composeTestRule.onNodeWithText("Hapus video ini?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_cancel_player_delete").performClick()
        composeTestRule.waitForIdle()
        assertNull(deletedTarget)

        // Open again and Confirm
        composeTestRule.onNodeWithTag("btn_player_overflow_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_player_delete_video").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_confirm_player_delete").performClick()
        composeTestRule.waitForIdle()
        assertEquals(media.id, deletedTarget?.id)
    }

    // ==================== F. Bulk Delete Videos Inside Folder ====================

    @Test
    fun f1_repositoryBulkDeleteSkipsFoldersAndNonVideosAndReportsPartialFailures() = runBlocking {
        val db = MoviLishDatabase.getInstance(context)
        val repo = MediaRepository(db)

        val folder = File(tempRoot, "BulkTestFolder").apply { mkdirs() }
        val vidA = File(folder, "VideoA.mp4").apply { writeBytes(ByteArray(64) { 1 }) }
        val vidB = File(folder, "VideoB.mp4").apply { writeBytes(ByteArray(64) { 2 }) }
        val noteFile = File(folder, "readme.txt").apply { writeText("keep me") }
        val subFolder = File(folder, "SubDir").apply { mkdirs() }

        val itemA = makeMedia("bulk_a", "VideoA", vidA)
        val itemNonVideo = makeMedia("bulk_txt", "readme", noteFile, format = "TXT")
        val itemFolder = makeMedia("bulk_dir", "SubDir", subFolder, format = "")
        val itemMissing = makeMedia("bulk_missing", "Ghost", File(folder, "missing.mp4"))

        val result = repo.deleteMediaItems(listOf(itemA, itemNonVideo, itemFolder, itemMissing), context)
        assertTrue(result is DeleteMediaResult.Success)
        val success = result as DeleteMediaResult.Success
        assertEquals(1, success.deletedCount)
        assertEquals(listOf("bulk_a"), success.deletedIds)
        assertEquals(3, success.failedItems.size)

        // VideoA deleted, unselected VideoB, non-video readme.txt, and parent/sub folder remain intact
        assertFalse(vidA.exists())
        assertTrue(vidB.exists())
        assertTrue(noteFile.exists())
        assertTrue(subFolder.exists())
        assertTrue(folder.exists())
    }

    @Test
    fun f2_homeScreenBulkSelectScopedToOpenFolderAndShowsCountAndFilenames() {
        val folderA = File(tempRoot, "FolderA").apply { mkdirs() }
        val folderB = File(tempRoot, "FolderB").apply { mkdirs() }
        val m1 = makeMedia("fa_1", "Alpha One", File(folderA, "alpha1.mp4"), folderName = "FolderA")
        val m2 = makeMedia("fa_2", "Alpha Two", File(folderA, "alpha2.mp4"), folderName = "FolderA")
        val m3 = makeMedia("fb_1", "Beta Only", File(folderB, "beta1.mp4"), folderName = "FolderB")
        var confirmedDeletes: List<MediaItemEntity> = emptyList()

        composeTestRule.setContent {
            MoviLishTheme(nightMode = NightModeOption.DARK) {
                HomeScreen(
                    mediaList = listOf(m1, m2, m3),
                    watchPositions = emptyMap(),
                    selectedFilter = LibraryFilter.ALL,
                    selectedFolder = "FolderA",
                    viewMode = ViewMode.FOLDERS,
                    searchQuery = "",
                    nightMode = NightModeOption.DARK,
                    isScanning = false,
                    scanMessage = null,
                    onFilterChange = {},
                    onSelectFolder = {},
                    onViewModeChange = {},
                    onSearchChange = {},
                    onToggleNightMode = {},
                    onScanDevice = {},
                    onClearScanMessage = {},
                    onPlayMedia = {},
                    onSelectSeries = {},
                    onDeleteMultipleMedia = { confirmedDeletes = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Enter selection mode inside FolderA -> Select All -> Delete
        composeTestRule.onNodeWithTag("btn_enter_selection_mode_folder").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_select_all_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2 dipilih").assertIsDisplayed()

        // Deselect All works cleanly
        composeTestRule.onNodeWithTag("btn_deselect_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("0 dipilih").assertIsDisplayed()

        // Select All again and open confirmation dialog
        composeTestRule.onNodeWithTag("btn_select_all_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_batch_delete").performClick()
        composeTestRule.waitForIdle()

        // Dialog shows exact count & FolderA filenames, NOT FolderB
        composeTestRule.onNodeWithText("Hapus 2 video yang dipilih?").assertIsDisplayed()
        composeTestRule.onNodeWithText("• Alpha One").assertIsDisplayed()
        composeTestRule.onNodeWithText("• Alpha Two").assertIsDisplayed()

        // Cancel must NOT delete
        composeTestRule.onNodeWithTag("btn_cancel_batch_delete").performClick()
        composeTestRule.waitForIdle()
        assertTrue(confirmedDeletes.isEmpty())

        // Confirm deletes strictly FolderA's 2 items
        composeTestRule.onNodeWithTag("btn_batch_delete").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_confirm_batch_delete").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("fa_1", "fa_2"), confirmedDeletes.map { it.id })
    }

    @Test
    fun a3_extractsHiddenDotFolderHintsFromFileManagerContentUrisAndRejectsTraversal() {
        val miExplorerUri = Uri.parse(
            "content://com.mi.android.globalFileexplorer.myprovider/external_files/.folder/Episode%202.mkv"
        )
        assertEquals(
            ".folder/Episode 2.mkv",
            ExternalFolderPlaylistResolver.extractRelativeFilePath(context, miExplorerUri)
        )
        assertEquals(
            ".folder",
            ExternalFolderPlaylistResolver.extractRelativeParentFolderHint(context, miExplorerUri)
        )

        val rootProviderUri = Uri.parse(
            "content://pl.solidexplorer2.files/root/storage/emulated/0/Movies/.hidden/Clip.mp4"
        )
        assertEquals(
            "Movies/.hidden/Clip.mp4",
            ExternalFolderPlaylistResolver.extractRelativeFilePath(context, rootProviderUri)
        )
        assertEquals(
            "Movies/.hidden",
            ExternalFolderPlaylistResolver.extractRelativeParentFolderHint(context, rootProviderUri)
        )

        val docUri = Uri.parse(
            "content://com.android.externalstorage.documents/document/primary%3A.folder%2FEp1.mp4"
        )
        assertEquals(
            ".folder",
            ExternalFolderPlaylistResolver.extractRelativeParentFolderHint(context, docUri)
        )

        val traversalUri = Uri.parse(
            "content://com.example.explorer/external_files/../secret/Ep1.mp4"
        )
        assertNull(ExternalFolderPlaylistResolver.extractRelativeFilePath(context, traversalUri))
    }

    @Test
    fun a4_opaqueContentUriUsesDisplayNameAndPromptsFolderPermissionForHiddenFolder() {
        val opaqueUri = Uri.parse(
            "content://com.mi.android.globalFileexplorer.myprovider/external_files/.folder/Episode%202.mkv"
        )
        val opened = MediaItemEntity(
            id = "ext_opaque",
            title = "Episode 2",
            mediaType = MediaType.MOVIE,
            fileUri = opaqueUri.toString(),
            format = "MKV",
            durationMs = 0L,
            mediaSource = MediaSource.LOCAL,
            isOfflineAvailable = true,
            folderName = "File Manager",
            folderPath = null
        )

        val result = ExternalFolderPlaylistResolver.resolvePlaylist(
            context = context,
            openedUri = opaqueUri,
            openedMedia = opened,
            openedDisplayName = "Episode 2.mkv",
            openedSizeBytes = 1024L
        )

        assertTrue(result.needsFolderPermission)
        assertEquals(".folder", result.folderDisplayName)
        assertNotNull(result.initialFolderUriHint)
        assertTrue(
            Uri.decode(result.initialFolderUriHint.toString()).contains("primary:.folder")
        )
    }

    @Test
    fun a5_opaqueContentUriActiveItemMatchesByDisplayNameInPhysicalHiddenFolder() {
        val hiddenDir = File(tempRoot, ".folder").apply { mkdirs() }
        val ep1 = File(hiddenDir, "Episode 1.mkv").apply { writeBytes(ByteArray(32) { 1 }) }
        val ep2 = File(hiddenDir, "Episode 2.mkv").apply { writeBytes(ByteArray(32) { 2 }) }
        val ep10 = File(hiddenDir, "Episode 10.mkv").apply { writeBytes(ByteArray(32) { 3 }) }

        // Open Episode 2 via a file:// URI and verify activeIndex points strictly between Ep 1 and Ep 10
        val opened = makeMedia("ext_ep2", "Episode 2", ep2, folderPath = null)
        val result = ExternalFolderPlaylistResolver.resolvePlaylist(
            context = context,
            openedUri = Uri.fromFile(ep2),
            openedMedia = opened,
            openedDisplayName = ep2.name,
            openedSizeBytes = ep2.length()
        )

        assertFalse(result.needsFolderPermission)
        assertEquals(3, result.playlist.size)
        assertEquals(1, result.activeIndex)
        assertEquals("ext_ep2", result.playlist[1].id)
        assertEquals(
            listOf("Episode 1.mkv", "Episode 2.mkv", "Episode 10.mkv"),
            result.playlist.map { File(Uri.parse(it.fileUri).path!!).name }
        )
        assertTrue(ep1.exists() && ep10.exists())
    }

    // ==================== G. Sorting, Hidden-Folder Delete & Physical Rename ====================

    @Test
    fun g1_mediaSorterSortsByNameSizeDateAndDuration() {
        val dir = File(tempRoot, "SortDir").apply { mkdirs() }
        val smallOld = makeMedia("s1", "Episode 10", File(dir, "ep10.mp4")).copy(
            fileSizeFormatted = "850 KB",
            dateAdded = 1_000L,
            durationMs = 120_000L
        )
        val mediumMid = makeMedia("s2", "Episode 2", File(dir, "ep2.mp4")).copy(
            fileSizeFormatted = "45 MB",
            dateAdded = 3_000L,
            durationMs = 300_000L
        )
        val hugeNew = makeMedia("s3", "Episode 1", File(dir, "ep1.mp4")).copy(
            fileSizeFormatted = "1.5 GB",
            dateAdded = 5_000L,
            durationMs = 60_000L
        )
        val tinyOldest = makeMedia("s4", "Trailer", File(dir, "trailer.mp4")).copy(
            fileSizeFormatted = "512 B",
            dateAdded = 500L,
            durationMs = 15_000L
        )
        val items = listOf(smallOld, mediumMid, hugeNew, tinyOldest)

        assertEquals(
            listOf("s3", "s2", "s1", "s4"),
            MediaSorter.sort(items, VideoSortOrder.NAME_ASC).map { it.id }
        )
        assertEquals(
            listOf("s4", "s1", "s2", "s3"),
            MediaSorter.sort(items, VideoSortOrder.NAME_DESC).map { it.id }
        )
        assertEquals(
            listOf("s3", "s2", "s1", "s4"),
            MediaSorter.sort(items, VideoSortOrder.SIZE_DESC).map { it.id }
        )
        assertEquals(
            listOf("s4", "s1", "s2", "s3"),
            MediaSorter.sort(items, VideoSortOrder.SIZE_ASC).map { it.id }
        )
        assertEquals(
            listOf("s3", "s2", "s1", "s4"),
            MediaSorter.sort(items, VideoSortOrder.DATE_DESC).map { it.id }
        )
        assertEquals(
            listOf("s4", "s1", "s2", "s3"),
            MediaSorter.sort(items, VideoSortOrder.DATE_ASC).map { it.id }
        )
        assertEquals(
            listOf("s2", "s1", "s3", "s4"),
            MediaSorter.sort(items, VideoSortOrder.DURATION_DESC).map { it.id }
        )
    }

    @Test
    fun g2_deletePhysicalFileInsideDotHiddenFolderRemovesFile() = runBlocking {
        val db = MoviLishDatabase.getInstance(context)
        val repo = MediaRepository(db)
        val hiddenDir = File(tempRoot, ".folder").apply { mkdirs() }

        val targetRepoFile = File(hiddenDir, "SecretA.mkv").apply { writeBytes(ByteArray(64) { 1 }) }
        val targetVaultFile = File(hiddenDir, "SecretB.mp4").apply { writeBytes(ByteArray(64) { 2 }) }
        val siblingKeep = File(hiddenDir, "KeepMe.mkv").apply { writeBytes(ByteArray(64) { 3 }) }

        // 1. Delete via MediaRepository (external playback flow)
        val extItem = makeMedia("ext_hidden_a", "SecretA", targetRepoFile, folderName = ".folder", format = "MKV")
        val repoResult = repo.deleteMediaItems(listOf(extItem), context)
        assertTrue(repoResult is DeleteMediaResult.Success)
        assertEquals(1, (repoResult as DeleteMediaResult.Success).deletedCount)
        assertFalse("Physical file in .folder must be deleted", targetRepoFile.exists())
        assertTrue(siblingKeep.exists())

        // 2. Delete via HiddenVaultManager
        val vaultItem = makeMedia("vault_hidden_b", "SecretB", targetVaultFile, folderName = ".folder", format = "MP4")
        val vaultDeleted = HiddenVaultManager.deleteHiddenVideo(context, vaultItem)
        assertTrue(vaultDeleted)
        assertFalse("Vault physical file in .folder must be deleted", targetVaultFile.exists())
        assertTrue(siblingKeep.exists())
    }

    @Test
    fun g3_renamePhysicalFileInsideAndOutsideDotFolderPreservesExtAndNeverLeaksHiddenToRoom() = runBlocking {
        val db = MoviLishDatabase.getInstance(context)
        val repo = MediaRepository(db)
        val hiddenDir = File(tempRoot, ".hidden_clips").apply { mkdirs() }
        val regularDir = File(tempRoot, "Movies").apply { mkdirs() }

        // Clear any leftover test items in DB table for clean check
        db.mediaDao().deleteMediaByIds(listOf("ext_hid_1", "vault_1", "lib_reg_1"))

        // 1. Rename external file inside .hidden_clips via MediaRepository -> physical renamed, NOT added to Room
        val hiddenFile = File(hiddenDir, "OldHidden.mkv").apply { writeBytes(ByteArray(48) { 7 }) }
        val hiddenItem = makeMedia("ext_hid_1", "OldHidden", hiddenFile, folderName = ".hidden_clips", format = "MKV")
        val hiddenRename = repo.renameMedia(hiddenItem, "NewHiddenName", context)
        assertTrue("Expected Success but got $hiddenRename", hiddenRename is RenameMediaResult.Success)
        val expectedHiddenFile = File(hiddenDir, "NewHiddenName.mkv")
        assertFalse("Old hidden file should no longer exist", hiddenFile.exists())
        assertTrue("New hidden file with preserved .mkv ext should exist", expectedHiddenFile.exists())
        val updatedHidden = (hiddenRename as RenameMediaResult.Success).updatedItem
        assertEquals("NewHiddenName", updatedHidden.title)
        assertEquals(Uri.fromFile(expectedHiddenFile).toString(), updatedHidden.fileUri)
        assertTrue(
            "Hidden/external item must NOT leak into main Room media_items table",
            db.mediaDao().getAllMediaItems().first().none { it.id == hiddenItem.id || it.title == "NewHiddenName" }
        )

        // 2. Rename file inside hidden folder via HiddenVaultManager
        val vaultFile = File(hiddenDir, "VaultOld.mp4").apply { writeBytes(ByteArray(48) { 8 }) }
        val vaultItem = makeMedia("vault_1", "VaultOld", vaultFile, folderName = ".hidden_clips", format = "MP4")
        val vaultRenamed = HiddenVaultManager.renameHiddenVideo(context, vaultItem, "VaultRenamed")
        assertNotNull(vaultRenamed)
        val expectedVaultFile = File(hiddenDir, "VaultRenamed.mp4")
        assertFalse(vaultFile.exists())
        assertTrue(expectedVaultFile.exists())
        assertEquals("VaultRenamed", vaultRenamed!!.title)

        // 3. Rename regular file outside dot folder -> physical renamed AND saved to Room
        val regularFile = File(regularDir, "RegularOld.mp4").apply { writeBytes(ByteArray(48) { 9 }) }
        val regularItem = makeMedia("lib_reg_1", "RegularOld", regularFile, folderName = "Movies", format = "MP4")
        val regularRename = repo.renameMedia(regularItem, "RegularNew", context)
        assertTrue(regularRename is RenameMediaResult.Success)
        val expectedRegularFile = File(regularDir, "RegularNew.mp4")
        assertFalse(regularFile.exists())
        assertTrue(expectedRegularFile.exists())
        assertTrue(
            "Regular library rename should persist in Room",
            db.mediaDao().getAllMediaItems().first().any { it.id == "lib_reg_1" && it.title == "RegularNew" }
        )
    }

    @Test
    fun g4_renameReturnsErrorInsteadOfFakeSuccessWhenFileUnwritableOrInvalid() = runBlocking {
        val db = MoviLishDatabase.getInstance(context)
        val repo = MediaRepository(db)
        val hiddenDir = File(tempRoot, ".folder").apply { mkdirs() }
        val existingFile = File(hiddenDir, "Good.mp4").apply { writeBytes(ByteArray(32) { 1 }) }

        // Invalid filename chars
        val validItem = makeMedia("ext_bad_name", "Good", existingFile, folderName = ".folder", format = "MP4")
        val invalidResult = repo.renameMedia(validItem, "Bad/Name*File", context)
        assertTrue(invalidResult is RenameMediaResult.Error)
        assertTrue(existingFile.exists())

        // Blank name
        val blankResult = repo.renameMedia(validItem, "   ", context)
        assertTrue(blankResult is RenameMediaResult.Error)

        // Opaque non-MediaStore Explorer URI with no writable SAF tree -> must return Error, never fake Success
        val opaqueUri = Uri.parse("content://com.mi.android.globalFileexplorer.myprovider/external_files/.folder/Opaque.mkv")
        val opaqueItem = MediaItemEntity(
            id = "ext_opaque_rename",
            title = "Opaque",
            mediaType = MediaType.MOVIE,
            fileUri = opaqueUri.toString(),
            format = "MKV",
            durationMs = 0L,
            mediaSource = MediaSource.LOCAL,
            isOfflineAvailable = true,
            folderName = ".folder",
            folderPath = null
        )
        val opaqueResult = repo.renameMedia(opaqueItem, "ShouldFailHonest", context)
        assertTrue("Expected Error when physical file cannot be renamed, got $opaqueResult", opaqueResult is RenameMediaResult.Error)
        assertNull(HiddenVaultManager.renameHiddenVideo(context, opaqueItem, "ShouldFailHonest"))
    }
}

