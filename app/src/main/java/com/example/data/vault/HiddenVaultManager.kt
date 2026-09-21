package com.example.data.vault

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object HiddenVaultManager {

    private const val PREF_NAME = "movilish_hidden_vault_prefs"
    private const val KEY_SAVED_URI = "saved_hidden_folder_uri"
    private const val KEY_SAVED_NAME = "saved_hidden_folder_name"

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "ts", "m4v",
        "wmv", "mpg", "mpeg", "m2ts", "vob", "rmvb", "divx", "ogv", "asf"
    )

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
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
        }
    }

    fun clearFolder(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    /**
     * Attempts to resolve the real physical File directory from a tree URI or file URI.
     * This bypasses Android DocumentProvider's default filtering of dot-prefixed folders (e.g. .privat, .rahasia).
     */
    private fun resolvePhysicalDir(uri: Uri): File? {
        try {
            if (uri.scheme == "file") {
                val p = uri.path ?: return null
                val f = File(p)
                if (f.exists() && f.isDirectory) return f
            }

            val raw = uri.toString()
            val decoded = Uri.decode(raw)

            // Pattern 1: primary:<subpath>
            val primaryTag = "primary:"
            val primaryIdx = decoded.indexOf(primaryTag)
            if (primaryIdx != -1) {
                val rel = decoded.substring(primaryIdx + primaryTag.length).trimStart('/')
                val extDir = Environment.getExternalStorageDirectory()
                val candidate = if (rel.isBlank()) extDir else File(extDir, rel)
                if (candidate.exists() && candidate.isDirectory) {
                    return candidate
                }
            }

            // Pattern 2: /tree/<volume>:<subpath>
            val treeTag = "/tree/"
            val treeIdx = decoded.indexOf(treeTag)
            if (treeIdx != -1) {
                val rest = decoded.substring(treeIdx + treeTag.length)
                val colon = rest.indexOf(':')
                if (colon != -1) {
                    val volume = rest.substring(0, colon)
                    val rel = rest.substring(colon + 1).trimStart('/')
                    val base = if (volume.equals("primary", ignoreCase = true)) {
                        Environment.getExternalStorageDirectory()
                    } else {
                        File("/storage/$volume")
                    }
                    val candidate = if (rel.isBlank()) base else File(base, rel)
                    if (candidate.exists() && candidate.isDirectory) {
                        return candidate
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    suspend fun scanHiddenFolder(context: Context, folderUri: Uri): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaItemEntity>()
        val seenPathsOrUris = mutableSetOf<String>()

        // 1. First Attempt: Direct Physical File Directory Scan
        // Direct java.io.File listing reads dot-prefixed directories (.nama) without AOSP filtering!
        val physicalDir = resolvePhysicalDir(folderUri)
        if (physicalDir != null && physicalDir.exists() && physicalDir.isDirectory) {
            val rootName = physicalDir.name.ifBlank { ".privat" }

            fun scanDirRecursively(dir: File, currentFolder: String) {
                val children = dir.listFiles() ?: return
                for (child in children) {
                    if (child.isDirectory) {
                        scanDirRecursively(child, child.name)
                    } else if (child.isFile) {
                        val name = child.name
                        val ext = child.extension.lowercase(Locale.ROOT)
                        val isVideo = ext in VIDEO_EXTENSIONS

                        if (isVideo) {
                            val path = child.absolutePath
                            if (path in seenPathsOrUris) continue
                            seenPathsOrUris.add(path)

                            var durationMs = 0L
                            try {
                                val mmr = MediaMetadataRetriever()
                                mmr.setDataSource(path)
                                val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                durationMs = dur?.toLongOrNull() ?: 0L
                                mmr.release()
                            } catch (_: Exception) {}

                            val sizeBytes = child.length()
                            val sizeFormatted = formatFileSize(sizeBytes)
                            val title = cleanVideoTitle(name)

                            result.add(
                                MediaItemEntity(
                                    id = "vault_f_${path.hashCode()}",
                                    title = title,
                                    mediaType = MediaType.MOVIE,
                                    fileUri = Uri.fromFile(child).toString(),
                                    format = ext.uppercase(Locale.ROOT).ifBlank { "VIDEO" },
                                    durationMs = durationMs,
                                    mediaSource = MediaSource.LOCAL,
                                    isOfflineAvailable = true,
                                    dateAdded = child.lastModified(),
                                    fileSizeFormatted = sizeFormatted,
                                    folderName = currentFolder,
                                    folderPath = dir.absolutePath
                                )
                            )
                        }
                    }
                }
            }

            try {
                scanDirRecursively(physicalDir, rootName)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // 2. Second Attempt: DocumentFile SAF Scan (fallback or complementary)
        val root = DocumentFile.fromTreeUri(context, folderUri)
        if (root != null) {
            val folderName = root.name ?: ".privat"

            fun scanDoc(doc: DocumentFile, currentFolderName: String) {
                if (doc.isDirectory) {
                    try {
                        doc.listFiles().forEach { child ->
                            scanDoc(child, child.name ?: currentFolderName)
                        }
                    } catch (_: Exception) {}
                } else if (doc.isFile) {
                    val fileName = doc.name ?: return
                    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val isVideo = (doc.type?.startsWith("video/") == true) || (ext in VIDEO_EXTENSIONS)

                    if (isVideo) {
                        val uriString = doc.uri.toString()
                        if (uriString in seenPathsOrUris) return
                        seenPathsOrUris.add(uriString)

                        var durationMs = 0L
                        try {
                            context.contentResolver.openFileDescriptor(doc.uri, "r")?.use { pfd ->
                                val mmr = MediaMetadataRetriever()
                                mmr.setDataSource(pfd.fileDescriptor)
                                val durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                durationMs = durStr?.toLongOrNull() ?: 0L
                                mmr.release()
                            }
                        } catch (_: Exception) {}

                        val sizeBytes = doc.length()
                        val sizeFormatted = formatFileSize(sizeBytes)
                        val title = cleanVideoTitle(fileName)

                        result.add(
                            MediaItemEntity(
                                id = "vault_d_${uriString.hashCode()}",
                                title = title,
                                mediaType = MediaType.MOVIE,
                                fileUri = uriString,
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
        }

        result.sortedByDescending { it.dateAdded }
    }

    private fun cleanVideoTitle(rawName: String): String {
        return when {
            rawName.lastIndexOf('.') > 0 -> rawName.substring(0, rawName.lastIndexOf('.'))
            rawName.startsWith('.') && rawName.length > 1 -> rawName.substring(1)
            else -> rawName
        }
    }

    private fun formatFileSize(sizeBytes: Long): String {
        return when {
            sizeBytes > 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", sizeBytes / (1024f * 1024f * 1024f))
            sizeBytes > 1024 * 1024 -> String.format(Locale.US, "%.1f MB", sizeBytes / (1024f * 1024f))
            sizeBytes > 1024 -> "${sizeBytes / 1024} KB"
            else -> "$sizeBytes B"
        }
    }

    suspend fun deleteHiddenVideo(context: Context, item: MediaItemEntity): Boolean = withContext(Dispatchers.IO) {
        var deleted = false
        var targetPath: String? = null

        // 1. Direct physical file deletion
        try {
            val uri = Uri.parse(item.fileUri)
            targetPath = if (uri.scheme == "file") uri.path else null
            if (targetPath.isNullOrBlank() && item.fileUri.startsWith("/")) {
                targetPath = item.fileUri
            }
            if (!targetPath.isNullOrBlank()) {
                val f = File(targetPath)
                if (f.exists()) {
                    deleted = f.delete()
                } else {
                    deleted = true
                }
            }
        } catch (_: Exception) {}

        // 2. Search directory by filename if path not directly pointing to file
        if (!deleted && !item.folderPath.isNullOrBlank()) {
            try {
                val dir = File(item.folderPath)
                if (dir.exists() && dir.isDirectory) {
                    val matching = dir.listFiles { f ->
                        f.isFile && (f.name == item.title || f.nameWithoutExtension == item.title ||
                                f.name.startsWith(item.title, ignoreCase = true))
                    }
                    matching?.forEach { f ->
                        if (f.delete()) {
                            deleted = true
                            targetPath = f.absolutePath
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        // 3. DocumentFile / DocumentsContract deletion if content URI
        if (item.fileUri.startsWith("content://")) {
            try {
                val uri = Uri.parse(item.fileUri)
                val doc = DocumentFile.fromSingleUri(context, uri)
                if (doc != null && doc.exists()) {
                    if (doc.delete()) deleted = true
                }
                if (!deleted && android.provider.DocumentsContract.isDocumentUri(context, uri)) {
                    if (android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)) {
                        deleted = true
                    }
                }
            } catch (_: Exception) {}
        }

        // Always blacklist deleted item so scanner never discovers it again
        val blacklistPrefs = context.getSharedPreferences("movilish_deleted_media", Context.MODE_PRIVATE)
        val editor = blacklistPrefs.edit()
        editor.putBoolean(item.id, true)
        editor.putBoolean(item.fileUri, true)
        if (!targetPath.isNullOrBlank()) {
            editor.putBoolean(targetPath, true)
            try {
                android.media.MediaScannerConnection.scanFile(context, arrayOf(targetPath), null, null)
            } catch (_: Exception) {}
        }
        editor.apply()

        deleted
    }
}
