package com.example

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrack
import com.example.data.repository.ExternalFolderPlaylistResolver
import com.example.data.repository.SmartMediaScanner
import com.example.player.Media3TrackHelper
import com.example.player.SubtitleParser
import com.example.ui.MainViewModel
import com.example.ui.components.MoviLishCinemaLogo
import com.example.ui.components.SubtitleOverlay
import com.example.ui.components.SubtitleSettingsSheet
import com.example.ui.theme.MoviLishTheme
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MovieLishUpgradeVerificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `official Movie Lish brand logo asset preserves dimensions and renders proportionally`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val brandBmp = BitmapFactory.decodeResource(context.resources, R.drawable.movilish_brand_logo)
        assertNotNull("Official brand logo drawable must exist", brandBmp)
        assertTrue("Logo width should exceed height preserving original ratio", brandBmp.width > brandBmp.height)
        assertEquals(620, brandBmp.width)
        assertEquals(521, brandBmp.height)

        val launcherLogo = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_logo)
        assertNotNull("Adaptive foreground PNG logo must exist", launcherLogo)
        assertEquals(launcherLogo.width, launcherLogo.height)

        composeTestRule.setContent {
            MoviLishTheme {
                MoviLishCinemaLogo(size = 64.dp, showFrame = false)
            }
        }
        composeTestRule.onNodeWithTag("movilish_logo").assertIsDisplayed()
    }

    @Test
    fun `external file URI discovers folder siblings sorted naturally and skips non-video files`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val tempDir = createTempDirectory("movilish_playlist_").toFile().apply { deleteOnExit() }

        val ep1 = File(tempDir, "Episode_01.mkv").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val ep2 = File(tempDir, "Episode_02.mkv").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val ep10 = File(tempDir, "Episode_10.mkv").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        File(tempDir, "notes.txt").apply { writeText("not a video") }

        val openedUri = Uri.fromFile(ep2)
        val resolved = SmartMediaScanner.resolveExternalVideoFromUri(context, openedUri)
        assertTrue(resolved is SmartMediaScanner.ExternalVideoResolveResult.Success)
        val success = resolved as SmartMediaScanner.ExternalVideoResolveResult.Success

        val playlistResult = ExternalFolderPlaylistResolver.resolvePlaylist(
            context = context,
            openedUri = openedUri,
            openedMedia = success.media,
            openedDisplayName = success.displayName,
            openedSizeBytes = success.sizeBytes
        )

        assertFalse("Direct file:// folder read must not ask SAF permission", playlistResult.needsFolderPermission)
        assertEquals(3, playlistResult.playlist.size)
        assertEquals(1, playlistResult.activeIndex)
        assertEquals(Uri.fromFile(ep1).toString(), playlistResult.playlist[0].fileUri)
        assertEquals(Uri.fromFile(ep2).toString(), playlistResult.playlist[1].fileUri)
        assertEquals(Uri.fromFile(ep10).toString(), playlistResult.playlist[2].fileUri)
    }

    @Test
    fun `external folder playlist maintains strict alphabetical A-Z order and persists SAF permissions`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val tempDir = createTempDirectory("movilish_alpha_").toFile().apply { deleteOnExit() }

        val g = File(tempDir, "g_clip.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val h = File(tempDir, "h_clip.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val i = File(tempDir, "i_clip.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val j = File(tempDir, "j_clip.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val hUri = Uri.fromFile(h)
        val success = SmartMediaScanner.resolveExternalVideoFromUri(context, hUri) as SmartMediaScanner.ExternalVideoResolveResult.Success

        val playlistResult = ExternalFolderPlaylistResolver.resolvePlaylist(
            context = context,
            openedUri = hUri,
            openedMedia = success.media,
            openedDisplayName = success.displayName,
            openedSizeBytes = success.sizeBytes
        )

        assertEquals(listOf("g_clip.mp4", "h_clip.mp4", "i_clip.mp4", "j_clip.mp4"),
            playlistResult.playlist.map { Uri.parse(it.fileUri).lastPathSegment })
        assertEquals(1, playlistResult.activeIndex)

        // Persisted SAF folder permission save & reload
        val treeUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AMovies%2FAnime")
        ExternalFolderPlaylistResolver.savePersistedFolderTree(context, treeUri)
        assertTrue(ExternalFolderPlaylistResolver.getSavedFolderTrees(context).contains(treeUri))
    }

    @Test
    fun `restricted single content URI signals SAF permission option and playFromPlaylist keeps external session`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val provider = Robolectric.buildContentProvider(FileManagerAndPlayerHudTest.TestFileManagerProvider::class.java)
            .create("com.restricted.filemanager")
        assertNotNull(provider)

        val restrictedUri = Uri.parse("content://com.restricted.filemanager/PrivateVault/single.mkv")
        val resolved = SmartMediaScanner.resolveExternalVideoFromUri(app, restrictedUri) as SmartMediaScanner.ExternalVideoResolveResult.Success
        val playlistResult = ExternalFolderPlaylistResolver.resolvePlaylist(
            context = app,
            openedUri = restrictedUri,
            openedMedia = resolved.media,
            openedDisplayName = resolved.displayName,
            openedSizeBytes = resolved.sizeBytes
        )

        assertEquals(1, playlistResult.playlist.size)
        assertTrue("Single restricted content:// URI should flag optional SAF folder permission", playlistResult.needsFolderPermission)

        // Verify ViewModel playFromPlaylist keeps external session intact when advancing Next
        val vm = MainViewModel(app)
        val firstUri = Uri.parse("content://com.restricted.filemanager/folder/ep01.mkv")
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(firstUri, "video/x-matroska")
        assertTrue(vm.openExternalVideoIntent(intent))

        var waitedMs = 0L
        while (!vm.isExternalSession.value && waitedMs < 5000L) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(50)
            waitedMs += 50L
        }

        assertTrue(vm.isExternalSession.value)
        assertTrue(vm.externalFolderAccessNeeded.value)

        val secondItem = MediaItemEntity(
            id = "ext_2",
            title = "Episode 02",
            mediaType = MediaType.MOVIE,
            fileUri = "content://com.restricted.filemanager/folder/ep02.mkv",
            format = "MKV",
            durationMs = 60_000L,
            mediaSource = MediaSource.LOCAL,
            isOfflineAvailable = true,
            folderName = "folder"
        )
        vm.playFromPlaylist(secondItem)
        var switchedMs = 0L
        while (vm.activePlayingMedia.value?.id != "ext_2" && switchedMs < 3000L) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(30)
            switchedMs += 30L
        }

        assertTrue("Advancing to Next in external playlist must keep isExternalSession=true", vm.isExternalSession.value)
        assertEquals("ext_2", vm.activePlayingMedia.value?.id)
    }

    @Test
    fun `Media3 subtitle factory supports MKV embedded SRT ASS WebVTT PGS and VobSub formats`() {
        val factory = DefaultSubtitleParserFactory()
        val formats = listOf(
            Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_SUBRIP).build(),
            Format.Builder().setSampleMimeType(MimeTypes.TEXT_SSA).build(),
            Format.Builder().setSampleMimeType(MimeTypes.TEXT_VTT).build(),
            Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_PGS).build(),
            Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_VOBSUB).build()
        )
        formats.forEach { fmt ->
            assertTrue(
                "Media3 DefaultSubtitleParserFactory must support ${fmt.sampleMimeType}",
                factory.supportsFormat(fmt)
            )
        }
    }

    @Test
    fun `Media3TrackHelper maps MKV embedded tracks and cleans ASS and Unicode cues`() {
        val srtFmt = Format.Builder()
            .setSampleMimeType(MimeTypes.APPLICATION_SUBRIP)
            .setLanguage("ind")
            .setLabel("Indonesia")
            .build()
        val assFmt = Format.Builder()
            .setSampleMimeType(MimeTypes.TEXT_SSA)
            .setLanguage("eng")
            .setLabel("Fansub")
            .build()
        val pgsFmt = Format.Builder()
            .setSampleMimeType(MimeTypes.APPLICATION_PGS)
            .setLanguage("jpn")
            .build()

        val textGroup = TrackGroup("sub_group", srtFmt, assFmt, pgsFmt)
        val tracks = Tracks(
            listOf(
                Tracks.Group(
                    textGroup,
                    false,
                    intArrayOf(C.FORMAT_HANDLED, C.FORMAT_HANDLED, C.FORMAT_HANDLED),
                    booleanArrayOf(false, true, false)
                )
            )
        )

        val extracted = Media3TrackHelper.extractTracks(tracks)
        assertEquals(3, extracted.embeddedSubtitles.size)
        assertEquals("SRT / UTF-8", extracted.embeddedSubtitles[0].format)
        assertEquals("ASS / SSA", extracted.embeddedSubtitles[1].format)
        assertEquals("PGS (Bitmap)", extracted.embeddedSubtitles[2].format)
        assertEquals(extracted.embeddedSubtitles[1].id, extracted.selectedEmbeddedSubtitleId)
        assertTrue(extracted.embeddedSubtitles.all { it.isEmbedded && !it.isExternal })

        val cues = listOf(
            Cue.Builder().setText("{\\an8\\pos(320,50)}Halo Dunia\\N日本語テスト • café").build()
        )
        val cleaned = Media3TrackHelper.extractCueText(cues)
        assertEquals("Halo Dunia\n日本語テスト • café", cleaned)
    }

    @Test
    fun `SubtitleParser handles external ASS SSA and BOM SRT with sync offset`() {
        val assContent = """
            [Script Info]
            Title: Test MKV ASS

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:04.50,Default,,0,0,0,,{\i1}Dialog pertama\Nbaris kedua{\i0}
            Dialogue: 0,0:00:05.00,0:00:08.00,Default,,0,0,0,,Dialog Unicode: 한국어 & العربية
        """.trimIndent()

        val parsedAss = SubtitleParser.parse(assContent, "ASS")
        assertEquals(2, parsedAss.size)
        assertEquals("Dialog pertama\nbaris kedua", parsedAss[0].text)
        assertEquals(1000L, parsedAss[0].startTimeMs)
        assertEquals(4500L, parsedAss[0].endTimeMs)

        val activeCue = SubtitleParser.findCueAt(parsedAss, 6000L, timingOffsetMs = 0L)
        assertNotNull(activeCue)
        assertTrue(activeCue!!.text.contains("한국어"))

        val bomSrt = "\uFEFF1\n00:00:02,000 --> 00:00:05,000\nBaris BOM SRT\n"
        val parsedSrt = SubtitleParser.parse(bomSrt, "SRT")
        assertEquals(1, parsedSrt.size)
        assertEquals("Baris BOM SRT", parsedSrt[0].text)
    }

    @Test
    fun `SubtitleSettingsSheet displays MKV Internal and Eksternal badges and handles track toggle`() {
        val tracks = listOf(
            SubtitleTrack(
                id = "mkv_sub_0_0",
                label = "Indonesia • Trek 1",
                language = "ind",
                format = "SRT / UTF-8",
                uriOrContent = "",
                isEmbedded = true
            ),
            SubtitleTrack(
                id = "ext_1",
                label = "Film.id.srt",
                language = "id",
                format = "SRT",
                uriOrContent = "",
                isExternal = true
            )
        )
        var selectedId: String? = "mkv_sub_0_0"

        composeTestRule.setContent {
            MoviLishTheme {
                SubtitleSettingsSheet(
                    tracks = tracks,
                    selectedTrackId = selectedId,
                    config = SubtitleStyleConfig(),
                    onSelectTrack = { selectedId = it },
                    onUpdateConfig = {},
                    onResetToGlobal = {},
                    onPickExternalFile = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("MKV Internal").assertIsDisplayed()
        composeTestRule.onNodeWithText("Eksternal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("track_off").performClick()
        assertNull("Selecting track_off should disable subtitle", selectedId)
    }

    @Test
    fun `SubtitleOverlay renders both Unicode text and bitmap subtitle cues`() {
        val bmp = Bitmap.createBitmap(120, 40, Bitmap.Config.ARGB_8888)
        composeTestRule.setContent {
            MoviLishTheme {
                Box(modifier = Modifier.size(400.dp, 300.dp)) {
                    SubtitleOverlay(
                        text = "Subtitle Unicode • 日本語",
                        config = SubtitleStyleConfig(),
                        bitmapCues = listOf(bmp)
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("subtitle_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("subtitle_bitmap").assertIsDisplayed()
    }
}
