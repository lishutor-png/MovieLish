package com.example.util

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoThumbnailHelper {
    // 6MB maximum memory cache for thumbnails to guarantee low RAM footprint
    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = (maxMemory / 16).coerceIn(2048, 6144) // 2MB - 6MB

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSize) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    suspend fun getThumbnail(
        context: Context,
        uriString: String,
        targetWidth: Int = 160,
        targetHeight: Int = 90
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${uriString}_${targetWidth}x${targetHeight}"
        memoryCache.get(cacheKey)?.let { return@withContext it }

        var resultBitmap: Bitmap? = null
        val uri = try { Uri.parse(uriString) } catch (_: Exception) { null } ?: return@withContext null

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uriString.startsWith("content://")) {
                // High-performance Android 10+ system thumbnail loader
                resultBitmap = try {
                    context.contentResolver.loadThumbnail(uri, Size(targetWidth, targetHeight), null)
                } catch (_: Exception) {
                    null
                }
            }

            // Fallback for file:// or failed loadThumbnail
            if (resultBitmap == null) {
                val retriever = MediaMetadataRetriever()
                try {
                    if (uriString.startsWith("content://")) {
                        retriever.setDataSource(context, uri)
                    } else if (uriString.startsWith("file://")) {
                        val path = uri.path
                        if (path != null && File(path).exists()) {
                            retriever.setDataSource(path)
                        }
                    } else if (File(uriString).exists()) {
                        retriever.setDataSource(uriString)
                    }

                    resultBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            1_000_000, // 1 second in
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            targetWidth,
                            targetHeight
                        )
                    } else {
                        val frame = retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        frame?.let {
                            Bitmap.createScaledBitmap(it, targetWidth, targetHeight, true)
                        }
                    }
                } catch (_: Exception) {
                    // Fallback to beginning frame if 1 second offset fails
                    try {
                        resultBitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let {
                            Bitmap.createScaledBitmap(it, targetWidth, targetHeight, true)
                        }
                    } catch (_: Exception) {}
                } finally {
                    try { retriever.release() } catch (_: Exception) {}
                }
            }

            if (resultBitmap != null) {
                memoryCache.put(cacheKey, resultBitmap)
            }
        } catch (_: Exception) {}

        resultBitmap
    }

    fun clearCache() {
        memoryCache.evictAll()
    }
}

@Composable
fun VideoThumbnailView(
    uriString: String,
    modifier: Modifier = Modifier,
    placeholderIcon: ImageVector = Icons.Default.Movie,
    targetWidth: Int = 160,
    targetHeight: Int = 90
) {
    val context = LocalContext.current
    val bitmapState = produceState<Bitmap?>(initialValue = null, uriString) {
        value = VideoThumbnailHelper.getThumbnail(context, uriString, targetWidth, targetHeight)
    }

    val bitmap = bitmapState.value
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF0A0E1A)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = placeholderIcon,
                contentDescription = null,
                tint = Color(0x4481A8FF),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
