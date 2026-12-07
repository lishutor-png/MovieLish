package com.example

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.SmartMediaScanner
import com.example.player.GestureType
import com.example.player.PlayerGestureHudState
import com.example.ui.MainViewModel
import com.example.ui.components.GestureHudOverlay
import com.example.ui.theme.MoviLishTheme
import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileManagerAndPlayerHudTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    class TestFileManagerProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            val name = uri.lastPathSegment ?: "video.mp4"
            return MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply {
                addRow(arrayOf<Any>(name, 12_500_000L))
            }
        }

        override fun getType(uri: Uri): String {
            return when {
                uri.toString().endsWith(".pdf") -> "application/pdf"
                uri.toString().endsWith(".mkv") -> "video/x-matroska"
                else -> "video/mp4"
            }
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val tmp = File.createTempFile("movilish_test_", ".mp4")
            tmp.writeBytes(byteArrayOf(0, 0, 0, 24, 102, 116, 121, 112))
            tmp.deleteOnExit()
            return ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }

    @Test
    fun `manifest registers ACTION_VIEW for video content and file URIs with singleTask`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://com.example.filemanager/external/movie.mp4"), "video/mp4")
            addCategory(Intent.CATEGORY_DEFAULT)
        }

        val resolved = pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val mainEntry = resolved.find { it.activityInfo.name == MainActivity::class.java.name }
        assertNotNull("MainActivity must handle ACTION_VIEW video/*", mainEntry)
        assertTrue("MainActivity must be exported", mainEntry!!.activityInfo.exported)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, mainEntry.activityInfo.launchMode)
    }

    @Test
    fun `resolveExternalVideoFromUri reads content URI via ContentResolver without file copy`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Robolectric.buildContentProvider(TestFileManagerProvider::class.java)
            .create("com.test.filemanager")

        val uri = Uri.parse("content://com.test.filemanager/Movies/Film_Seru.mp4")
        val result = SmartMediaScanner.resolveExternalVideoFromUri(context, uri)
        assertTrue(
            "Expected Success result for content:// video URI",
            result is SmartMediaScanner.ExternalVideoResolveResult.Success
        )
        val media = (result as SmartMediaScanner.ExternalVideoResolveResult.Success).media
        assertEquals(uri.toString(), media.fileUri)
        assertEquals("Film Seru", media.title)
        assertEquals("MP4", media.format)
    }

    @Test
    fun `resolveExternalVideoFromUri rejects non-video MIME type and unsupported scheme with informative message`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Robolectric.buildContentProvider(TestFileManagerProvider::class.java)
            .create("com.test.filemanager")

        val pdfUri = Uri.parse("content://com.test.filemanager/Docs/document.pdf")
        val pdfResult = SmartMediaScanner.resolveExternalVideoFromUri(context, pdfUri)
        assertTrue(pdfResult is SmartMediaScanner.ExternalVideoResolveResult.UnsupportedOrError)
        val pdfMsg = (pdfResult as SmartMediaScanner.ExternalVideoResolveResult.UnsupportedOrError).message
        assertTrue(pdfMsg.contains("tidak didukung", ignoreCase = true))

        val badSchemeResult = SmartMediaScanner.resolveExternalVideoFromUri(
            context,
            Uri.parse("ftp://server/video.mp4")
        )
        assertTrue(badSchemeResult is SmartMediaScanner.ExternalVideoResolveResult.UnsupportedOrError)
        val schemeMsg = (badSchemeResult as SmartMediaScanner.ExternalVideoResolveResult.UnsupportedOrError).message
        assertTrue(schemeMsg.contains("tidak didukung", ignoreCase = true))
    }

    @Test
    fun `MainViewModel deduplicates handled ACTION_VIEW intent and processes new intent cleanly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app)

        val uri = Uri.parse("content://com.files.provider/videos/sample.mkv")
        val shadowResolver = Shadows.shadowOf(app.contentResolver)
        shadowResolver.registerInputStream(uri, ByteArrayInputStream(byteArrayOf(1, 2, 3)))

        val firstIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/x-matroska")
        }
        val handledFirst = vm.openExternalVideoIntent(firstIntent)
        assertTrue(handledFirst)
        assertTrue(firstIntent.getBooleanExtra(MainViewModel.EXTRA_EXTERNAL_INTENT_HANDLED, false))

        // Re-delivering the exact same already-handled Intent instance must NOT replay
        val handledDuplicate = vm.openExternalVideoIntent(firstIntent)
        assertFalse(handledDuplicate)

        // A brand new Intent via onNewIntent must be accepted
        val secondUri = Uri.parse("content://com.files.provider/videos/second.mp4")
        val secondIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(secondUri, "video/mp4")
        }
        shadowResolver.registerInputStream(secondUri, ByteArrayInputStream(byteArrayOf(4, 5, 6)))
        assertTrue(vm.openExternalVideoIntent(secondIntent))
    }

    @Test
    fun `GestureHudOverlay places vertical volume indicator on left edge in portrait`() {
        composeTestRule.setContent {
            MoviLishTheme {
                Box(modifier = Modifier.size(width = 400.dp, height = 800.dp)) {
                    GestureHudOverlay(
                        hudState = PlayerGestureHudState(
                            gestureType = GestureType.VOLUME,
                            valuePercent = 0.72f,
                            isVisible = true
                        ),
                        doubleTapSeekDelta = null
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_volume").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_volume_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("72%").assertIsDisplayed()

        val bounds = composeTestRule.onNodeWithTag("hud_volume").getUnclippedBoundsInRoot()
        assertTrue("Volume HUD should stay on left half of screen", bounds.right < 200.dp)
        val barBounds = composeTestRule.onNodeWithTag("hud_volume_bar").getUnclippedBoundsInRoot()
        assertTrue(
            "Volume indicator bar must be taller than wide (vertical)",
            (barBounds.bottom - barBounds.top) > (barBounds.right - barBounds.left)
        )
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun `GestureHudOverlay places vertical brightness indicator on right edge in landscape`() {
        composeTestRule.setContent {
            MoviLishTheme {
                Box(modifier = Modifier.size(width = 800.dp, height = 360.dp)) {
                    GestureHudOverlay(
                        hudState = PlayerGestureHudState(
                            gestureType = GestureType.BRIGHTNESS,
                            valuePercent = 0.45f,
                            isVisible = true
                        ),
                        doubleTapSeekDelta = null
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_brightness").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_brightness_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("45%").assertIsDisplayed()

        val bounds = composeTestRule.onNodeWithTag("hud_brightness").getUnclippedBoundsInRoot()
        assertTrue("Brightness HUD should stay on right half of screen", bounds.left > 400.dp)
        val barBounds = composeTestRule.onNodeWithTag("hud_brightness_bar").getUnclippedBoundsInRoot()
        assertTrue(
            "Brightness indicator bar must be taller than wide (vertical)",
            (barBounds.bottom - barBounds.top) > (barBounds.right - barBounds.left)
        )
    }
}
