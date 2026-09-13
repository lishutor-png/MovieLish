package com.example.data.vault

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object HiddenVaultManager {

    private const val PREF_NAME = "movilish_hidden_vault_prefs"
    private const val KEY_SAVED_URI = "saved_hidden_folder_uri"
    private const val KEY_SAVED_NAME = "saved_hidden_folder_name"

    fun getSavedFolderUri(context: Context): Uri? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val uriStr = prefs.getString(KEY_SAVED_URI, null) ?: return null
        return try {
            Uri.parse(uriStr)
        } catch (e: Exception) {
            null
        }
    }

    fun getSavedFolderName(context: Context): String? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SAVED_NAME, null)
    }

    fun saveFolder(context: Context, uri: Uri, displayName: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_SAVED_URI, uri.toString())
            .putString(KEY_SAVED_NAME, displayName)
            .apply()

        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: Exception) {
            // Ignore if persistable permission cannot be taken
        }
    }

    fun clearFolder(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    suspend fun scanHiddenFolder(context: Context, folderUri: Uri): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaItemEntity>()
        val root = DocumentFile.fromTreeUri(context, folderUri) ?: return@withContext emptyList()
        val folderName = root.name ?: ".privat"

        val videoExtensions = setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "ts", "m4v", "wmv")

        fun scanDoc(doc: DocumentFile, currentFolderName: String) {
            if (doc.isDirectory) {
                doc.listFiles().forEach { child ->
                    scanDoc(child, child.name ?: currentFolderName)
                }
            } else if (doc.isFile) {
                val fileName = doc.name ?: return
                val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val isVideo = (doc.type?.startsWith("video/") == true) || (ext in videoExtensions)

                if (isVideo) {
                    var durationMs = 0L
                    try {
                        context.contentResolver.openFileDescriptor(doc.uri, "r")?.use { pfd ->
                            val mmr = MediaMetadataRetriever()
                            mmr.setDataSource(pfd.fileDescriptor)
                            val durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            durationMs = durStr?.toLongOrNull() ?: 0L
                            mmr.release()
                        }
                    } catch (e: Exception) {
                        // ignore duration extraction failure
                    }

                    val sizeBytes = doc.length()
                    val sizeFormatted = when {
                        sizeBytes > 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", sizeBytes / (1024f * 1024f * 1024f))
                        sizeBytes > 1024 * 1024 -> String.format(Locale.US, "%.1f MB", sizeBytes / (1024f * 1024f))
                        sizeBytes > 1024 -> "${sizeBytes / 1024} KB"
                        else -> "$sizeBytes B"
                    }

                    val title = if (fileName.contains('.')) fileName.substringBeforeLast('.') else fileName

                    result.add(
                        MediaItemEntity(
                            id = "vault_${doc.uri.toString().hashCode()}",
                            title = title,
                            mediaType = MediaType.MOVIE,
                            fileUri = doc.uri.toString(),
                            format = ext.uppercase(Locale.ROOT).ifBlank { "VIDEO" },
                            durationMs = durationMs,
                            mediaSource = MediaSource.LOCAL,
                            isOfflineAvailable = true,
                            dateAdded = doc.lastModified(),
                            fileSizeFormatted = sizeFormatted,
                            folderName = currentFolderName,
                            folderPath = doc.uri.path
                        )
                    )
                }
            }
        }

        try {
            root.listFiles().forEach { child ->
                scanDoc(child, folderName)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        result.sortedByDescending { it.dateAdded }
    }
}
