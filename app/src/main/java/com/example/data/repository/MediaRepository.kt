package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.MoviLishDatabase
import com.example.data.local.entity.CloudAccountEntity
import com.example.data.local.entity.MediaItemEntity
import com.example.data.local.entity.VideoSubtitleConfigEntity
import com.example.data.local.entity.WatchPositionEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.SubtitleBackgroundStyle
import com.example.data.model.SubtitleFontFamily
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleVerticalPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class DeleteMediaResult {
    data class Success(
        val deletedCount: Int,
        val deletedIds: List<String> = emptyList(),
        val failedItems: List<Pair<MediaItemEntity, String>> = emptyList()
    ) : DeleteMediaResult()
    data class RequiresConsent(
        val intentSender: android.content.IntentSender,
        val targetIds: List<String>,
        val targetItems: List<MediaItemEntity> = emptyList(),
        val alreadyDeletedIds: List<String> = emptyList(),
        val failedItems: List<Pair<MediaItemEntity, String>> = emptyList()
    ) : DeleteMediaResult()
    data class Error(
        val message: String,
        val failedItems: List<Pair<MediaItemEntity, String>> = emptyList()
    ) : DeleteMediaResult()
}

sealed class RenameMediaResult {
    data class Success(val updatedItem: MediaItemEntity) : RenameMediaResult()
    data class RequiresConsent(
        val intentSender: android.content.IntentSender,
        val item: MediaItemEntity,
        val newTitle: String
    ) : RenameMediaResult()
    data class Error(val message: String) : RenameMediaResult()
}

class MediaRepository(private val database: MoviLishDatabase) {
    private val mediaDao = database.mediaDao()
    private val watchDao = database.watchPositionDao()
    private val cloudDao = database.cloudAccountDao()
    private val videoSubtitleConfigDao = database.videoSubtitleConfigDao()

    val allMedia: Flow<List<MediaItemEntity>> = mediaDao.getAllMediaItems()
    val allMovies: Flow<List<MediaItemEntity>> = mediaDao.getMediaByType(MediaType.MOVIE)
    val allTvShows: Flow<List<MediaItemEntity>> = mediaDao.getMediaByType(MediaType.TV_SERIES)
    val offlineMedia: Flow<List<MediaItemEntity>> = mediaDao.getOfflineMedia()
    val cloudMedia: Flow<List<MediaItemEntity>> = mediaDao.getCloudMedia()
    val watchPositions: Flow<List<WatchPositionEntity>> = watchDao.getAllWatchPositions()
    val cloudAccounts: Flow<List<CloudAccountEntity>> = cloudDao.getAllAccounts()

    suspend fun getMediaById(id: String): MediaItemEntity? = withContext(Dispatchers.IO) {
        mediaDao.getMediaById(id)
    }

    suspend fun getWatchPosition(mediaId: String): WatchPositionEntity? = withContext(Dispatchers.IO) {
        watchDao.getPositionForMedia(mediaId)
    }

    fun observeWatchPosition(mediaId: String): Flow<WatchPositionEntity?> =
        watchDao.observePositionForMedia(mediaId)

    suspend fun saveWatchPosition(
        mediaId: String,
        positionMs: Long,
        durationMs: Long,
        isCompleted: Boolean = false,
        selectedSubtitleId: String? = null,
        subtitleVerticalOffsetDp: Int = 36,
        subtitleTimingOffsetMs: Long = 0L
    ) = withContext(Dispatchers.IO) {
        watchDao.saveWatchPosition(
            WatchPositionEntity(
                mediaId = mediaId,
                positionMs = positionMs,
                durationMs = durationMs,
                lastWatchedTimestamp = System.currentTimeMillis(),
                isCompleted = isCompleted,
                selectedSubtitleId = selectedSubtitleId,
                subtitleVerticalOffsetDp = subtitleVerticalOffsetDp,
                subtitleTimingOffsetMs = subtitleTimingOffsetMs
            )
        )
    }

    suspend fun insertMedia(item: MediaItemEntity) = withContext(Dispatchers.IO) {
        mediaDao.insertMedia(item)
    }

    suspend fun updateOfflineStatus(id: String, isOffline: Boolean) = withContext(Dispatchers.IO) {
        mediaDao.updateOfflineStatus(id, isOffline)
    }

    suspend fun deleteMedia(id: String) = withContext(Dispatchers.IO) {
        mediaDao.deleteMediaById(id)
        watchDao.clearWatchPosition(id)
    }

    suspend fun finalizeDeletion(ids: List<String>, context: Context) = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        ids.forEach { id ->
            editor.remove(id)
            watchDao.clearWatchPosition(id)
            videoSubtitleConfigDao.resetConfigForVideo(id)
        }
        editor.apply()
        mediaDao.deleteMediaByIds(ids)
    }

    suspend fun deleteMediaItems(items: List<MediaItemEntity>, context: Context): DeleteMediaResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext DeleteMediaResult.Success(0)

        val deletedBlacklistPrefs = context.getSharedPreferences("movilish_deleted_media", Context.MODE_PRIVATE)
        val blacklistEditor = deletedBlacklistPrefs.edit()

        val contentUrisToRequest = mutableListOf<Uri>()
        val itemsNeedingConsent = mutableListOf<MediaItemEntity>()
        val successfullyDeletedIds = mutableListOf<String>()
        val failedItems = mutableListOf<Pair<MediaItemEntity, String>>()

        for (item in items) {
            var isDeleted = false
            var realFilePath: String? = null
            var failureReason: String? = null
            var needsConsentForItem = false

            // Safety check: only delete video files, never parent folders or non-video files
            if (!isDeletableVideoItem(item, context)) {
                failedItems.add(item to "Berkas bukan video yang didukung atau merupakan folder")
                continue
            }

            val isContentUri = item.fileUri.startsWith("content://")
            val parsedUri = try { Uri.parse(item.fileUri) } catch (_: Exception) { null }
            val isMediaStoreUri = isContentUri && (
                parsedUri?.authority == android.provider.MediaStore.AUTHORITY ||
                    item.fileUri.startsWith("content://media/")
                )

            // 1. Resolve real physical file path (supports file://, externalstorage.documents, FileProvider, and MediaStore)
            try {
                if (parsedUri != null) {
                    realFilePath = ExternalFolderPlaylistResolver.resolvePhysicalPathForUri(context, parsedUri)
                }
                if (realFilePath.isNullOrBlank() && item.fileUri.startsWith("/")) {
                    realFilePath = item.fileUri
                }

                // If realFilePath not resolved, match exact filename inside folderPath (never fuzzy prefixes)
                if (realFilePath.isNullOrBlank() && !item.folderPath.isNullOrBlank()) {
                    val folder = java.io.File(item.folderPath)
                    if (folder.exists() && folder.isDirectory) {
                        val candidates = folder.listFiles { f ->
                            f.isFile && (f.name == item.title || f.nameWithoutExtension == item.title) &&
                                f.extension.lowercase() in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS
                        }
                        if (!candidates.isNullOrEmpty()) {
                            realFilePath = candidates.first().absolutePath
                        }
                    }
                }
            } catch (_: Exception) {}

            // 2. Physical File Deletion (never delete a directory!)
            if (!realFilePath.isNullOrBlank()) {
                try {
                    val f = java.io.File(realFilePath)
                    if (f.isDirectory) {
                        failedItems.add(item to "Target adalah folder, bukan berkas video")
                        continue
                    }
                    if (f.exists()) {
                        val ok = f.delete()
                        if (ok || !f.exists()) {
                            isDeleted = true
                        } else {
                            failureReason = "Izin hapus berkas ditolak oleh sistem atau penyimpanan hanya-baca"
                        }
                    } else if (!isContentUri) {
                        failureReason = "Berkas video fisik tidak ditemukan di penyimpanan"
                    }
                } catch (e: SecurityException) {
                    failureReason = "Izin hapus berkas ditolak: ${e.message ?: "akses dibatasi"}"
                } catch (e: Exception) {
                    failureReason = "Gagal menghapus berkas: ${e.message ?: "kesalahan I/O"}"
                }
            }

            // 3. Storage Access Framework (SAF) Document Deletion (direct URI + persisted tree lookup for .folder)
            if (!isDeleted) {
                val safUris = LinkedHashSet<Uri>()
                if (isContentUri && parsedUri != null && !isMediaStoreUri) {
                    safUris.add(parsedUri)
                }
                val savedTreeDocUri = try {
                    ExternalFolderPlaylistResolver.resolveDocumentUriFromSavedTrees(context, item)
                } catch (_: Exception) {
                    null
                }
                if (savedTreeDocUri != null) {
                    safUris.add(savedTreeDocUri)
                }

                for (safUri in safUris) {
                    if (isDeleted) break
                    try {
                        if (android.provider.DocumentsContract.isDocumentUri(context, safUri)) {
                            val ok = android.provider.DocumentsContract.deleteDocument(context.contentResolver, safUri)
                            if (ok) isDeleted = true
                        }
                    } catch (e: SecurityException) {
                        failureReason = "Izin tulis/hapus folder SAF belum diberikan. Berikan ulang akses folder."
                    } catch (_: Exception) {}

                    if (!isDeleted) {
                        try {
                            val docFile = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, safUri)
                            if (docFile != null && docFile.exists()) {
                                if (docFile.isDirectory) {
                                    failedItems.add(item to "Target adalah folder, bukan berkas video")
                                    isDeleted = false
                                    failureReason = "Target adalah folder, bukan berkas video"
                                    break
                                }
                                if (docFile.delete() && !docFile.exists()) {
                                    isDeleted = true
                                }
                            }
                        } catch (e: SecurityException) {
                            failureReason = "Izin tulis/hapus folder SAF belum diberikan. Berikan ulang akses folder."
                        } catch (_: Exception) {}
                    }
                }
            }

            // Double-check physical file disappearance when we know the physical path
            if (isDeleted && !realFilePath.isNullOrBlank()) {
                try {
                    val verifyFile = java.io.File(realFilePath)
                    if (verifyFile.exists()) {
                        isDeleted = false
                        failureReason = "Berkas fisik masih ada di penyimpanan. Izinkan akses tulis folder untuk menghapus."
                    }
                } catch (_: Exception) {}
            }

            // 4. ContentResolver Deletion strictly for MediaStore URIs
            if (isMediaStoreUri && !isDeleted && parsedUri != null) {
                try {
                    val rows = context.contentResolver.delete(parsedUri, null, null)
                    if (rows > 0) {
                        isDeleted = true
                    } else {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            contentUrisToRequest.add(parsedUri)
                            itemsNeedingConsent.add(item)
                            needsConsentForItem = true
                        } else if (failureReason == null) {
                            failureReason = "Berkas tidak dapat dihapus dari MediaStore"
                        }
                    }
                } catch (e: Exception) {
                    // On Android 10 (Q) RecoverableSecurityException
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && e is android.app.RecoverableSecurityException) {
                        if (successfullyDeletedIds.isNotEmpty()) {
                            blacklistEditor.apply()
                            finalizeDeletion(successfullyDeletedIds, context)
                        }
                        return@withContext DeleteMediaResult.RequiresConsent(
                            intentSender = e.userAction.actionIntent.intentSender,
                            targetIds = listOf(item.id),
                            targetItems = listOf(item),
                            alreadyDeletedIds = successfullyDeletedIds.toList(),
                            failedItems = failedItems.toList()
                        )
                    }
                    // On Android 11+ (R) SecurityException
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        contentUrisToRequest.add(parsedUri)
                        itemsNeedingConsent.add(item)
                        needsConsentForItem = true
                    } else {
                        failureReason = "Izin menghapus berkas ditolak oleh sistem"
                    }
                }
            }

            if (!isDeleted && !needsConsentForItem && failureReason == null) {
                failureReason = if (isContentUri && !isMediaStoreUri) {
                    "Izin hapus ke folder tersembunyi belum tersedia. Ketuk AKSES FOLDER lalu pilih folder tersebut agar file fisik bisa dihapus."
                } else {
                    "Berkas tidak memiliki izin hapus"
                }
            }

            // 5. Record result strictly: only remove & blacklist confirmed deletions
            if (isDeleted) {
                successfullyDeletedIds.add(item.id)
                blacklistEditor.putBoolean(item.id, true)
                blacklistEditor.putBoolean(item.fileUri, true)
                if (!realFilePath.isNullOrBlank()) {
                    blacklistEditor.putBoolean(realFilePath, true)
                    try {
                        android.media.MediaScannerConnection.scanFile(
                            context,
                            arrayOf(realFilePath),
                            null,
                            null
                        )
                    } catch (_: Exception) {}
                }
            } else if (!needsConsentForItem) {
                failedItems.add(item to (failureReason ?: "Berkas tidak memiliki izin hapus"))
            }
        }
        blacklistEditor.apply()

        // Clean DB records for items that already succeeded before consent prompt
        if (successfullyDeletedIds.isNotEmpty()) {
            finalizeDeletion(successfullyDeletedIds, context)
        }

        // If Scoped Storage requires OS confirmation dialog on Android 11+
        if (contentUrisToRequest.isNotEmpty() && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            try {
                val pendingIntent = android.provider.MediaStore.createDeleteRequest(context.contentResolver, contentUrisToRequest)
                return@withContext DeleteMediaResult.RequiresConsent(
                    intentSender = pendingIntent.intentSender,
                    targetIds = itemsNeedingConsent.map { it.id },
                    targetItems = itemsNeedingConsent,
                    alreadyDeletedIds = successfullyDeletedIds.toList(),
                    failedItems = failedItems.toList()
                )
            } catch (e: Exception) {
                itemsNeedingConsent.forEach { pending ->
                    failedItems.add(pending to "Izin hapus sistem diperlukan: ${e.message ?: "tidak dapat meminta persetujuan"}")
                }
            }
        }

        if (successfullyDeletedIds.isNotEmpty()) {
            return@withContext DeleteMediaResult.Success(
                deletedCount = successfullyDeletedIds.size,
                deletedIds = successfullyDeletedIds.toList(),
                failedItems = failedItems.toList()
            )
        }

        val errorSummary = if (failedItems.isNotEmpty()) {
            failedItems.first().second
        } else {
            "Gagal menghapus berkas video yang dipilih"
        }
        DeleteMediaResult.Error(errorSummary, failedItems.toList())
    }

    private fun isDeletableVideoItem(item: MediaItemEntity, context: Context): Boolean {
        val uriStr = item.fileUri
        if (uriStr.isBlank()) return false
        if (uriStr.startsWith("file://")) {
            val path = Uri.parse(uriStr).path ?: return false
            val f = java.io.File(path)
            if (f.exists() && f.isDirectory) return false
            val ext = f.extension.lowercase()
            return ext.isBlank() || ext in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS
        }
        if (uriStr.startsWith("/")) {
            val f = java.io.File(uriStr)
            if (f.exists() && f.isDirectory) return false
            val ext = f.extension.lowercase()
            return ext.isBlank() || ext in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS
        }
        if (uriStr.startsWith("content://")) {
            val uri = Uri.parse(uriStr)
            val mime = try { context.contentResolver.getType(uri)?.lowercase() } catch (_: Exception) { null }
            if (mime != null && !mime.startsWith("video/") && mime != "application/x-matroska" && mime != "application/octet-stream" && mime != "application/mp4") {
                return false
            }
            val fmt = item.format.lowercase().removePrefix(".")
            return fmt.isBlank() || fmt in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS || mime?.startsWith("video/") == true
        }
        return false
    }

    suspend fun completeDeletionAfterConsent(items: List<MediaItemEntity>, context: Context) = withContext(Dispatchers.IO) {
        val deletedBlacklistPrefs = context.getSharedPreferences("movilish_deleted_media", Context.MODE_PRIVATE)
        val blacklistEditor = deletedBlacklistPrefs.edit()

        for (item in items) {
            blacklistEditor.putBoolean(item.id, true)
            blacklistEditor.putBoolean(item.fileUri, true)

            // 1. Re-attempt contentResolver.delete (now granted permission)
            if (item.fileUri.startsWith("content://")) {
                try {
                    val uri = Uri.parse(item.fileUri)
                    context.contentResolver.delete(uri, null, null)
                } catch (_: Exception) {}
            }

            // 2. Physical file cleanup
            try {
                val rawPath = if (item.fileUri.startsWith("file://")) {
                    Uri.parse(item.fileUri).path
                } else if (item.fileUri.startsWith("content://")) {
                    var p: String? = null
                    context.contentResolver.query(
                        Uri.parse(item.fileUri),
                        arrayOf(android.provider.MediaStore.Video.Media.DATA),
                        null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(android.provider.MediaStore.Video.Media.DATA)
                            if (idx != -1) p = cursor.getString(idx)
                        }
                    }
                    p
                } else item.fileUri

                if (!rawPath.isNullOrBlank()) {
                    blacklistEditor.putBoolean(rawPath, true)
                    val f = java.io.File(rawPath)
                    if (f.exists()) {
                        f.delete()
                    }
                    try {
                        android.media.MediaScannerConnection.scanFile(context, arrayOf(rawPath), null, null)
                    } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
        }
        blacklistEditor.apply()

        finalizeDeletion(items.map { it.id }, context)
    }

    suspend fun deleteSingleMedia(item: MediaItemEntity, context: Context): DeleteMediaResult = withContext(Dispatchers.IO) {
        deleteMediaItems(listOf(item), context)
    }

    fun isMediaFileAvailable(item: MediaItemEntity, context: Context): Boolean {
        val deletedBlacklist = context.getSharedPreferences("movilish_deleted_media", Context.MODE_PRIVATE)
        if (deletedBlacklist.contains(item.id) || deletedBlacklist.contains(item.fileUri)) {
            return false
        }

        return try {
            if (item.fileUri.startsWith("content://")) {
                val uri = Uri.parse(item.fileUri)
                // Test if file content is actually openable / present on device
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
                    it.length > 0 || it.declaredLength >= 0
                } ?: false
            } else if (item.fileUri.startsWith("file://")) {
                val path = Uri.parse(item.fileUri).path
                path != null && java.io.File(path).exists() && java.io.File(path).length() > 0
            } else {
                val f = java.io.File(item.fileUri)
                f.exists() && f.length() > 0
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun pruneOrphanedMedia(context: Context): Int = withContext(Dispatchers.IO) {
        val localItems = mediaDao.getAllLocalMediaSync()
        val orphanedIds = mutableListOf<String>()

        for (item in localItems) {
            if (!isMediaFileAvailable(item, context)) {
                orphanedIds.add(item.id)
            }
        }

        if (orphanedIds.isNotEmpty()) {
            finalizeDeletion(orphanedIds, context)
        }
        orphanedIds.size
    }

    suspend fun removeWatchProgress(mediaId: String) = withContext(Dispatchers.IO) {
        watchDao.clearWatchPosition(mediaId)
    }

    suspend fun renameMedia(item: MediaItemEntity, newTitle: String, context: Context): RenameMediaResult = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return@withContext RenameMediaResult.Error("Nama tidak boleh kosong")
        if (INVALID_FILENAME_CHARS.containsMatchIn(trimmed)) {
            return@withContext RenameMediaResult.Error("Nama file tidak boleh mengandung karakter / \\ : * ? \" < > |")
        }

        val isEphemeralItem = isEphemeralHiddenOrExternal(item)
        val parsedUri = try { Uri.parse(item.fileUri) } catch (_: Exception) { null }
        val isContentUri = item.fileUri.startsWith("content://")
        val isMediaStoreUri = isContentUri && (
            parsedUri?.authority == android.provider.MediaStore.AUTHORITY ||
                item.fileUri.startsWith("content://media/")
            )

        // 1. Determine original file extension
        val ext = getMediaFileExtension(item, context)

        // 2. Resolve clean base title and new physical filename
        val (cleanTitle, newFileName) = resolveCleanTitleAndFileName(trimmed, ext)

        // 3. Resolve physical file path on device storage (supports regular & dot-prefixed hidden folders)
        val physicalPath = resolvePhysicalPath(item, context)

        var physicallyRenamed = false
        var updatedFileUri = item.fileUri
        var updatedFolderPath = item.folderPath
        var failureReason: String? = null

        // 4. Try direct file rename on physical storage
        if (!physicalPath.isNullOrBlank()) {
            try {
                val oldFile = java.io.File(physicalPath)
                if (oldFile.exists()) {
                    val parent = oldFile.parentFile
                    if (parent != null) {
                        val newFile = java.io.File(parent, newFileName)
                        if (newFile.canonicalPath == oldFile.canonicalPath) {
                            physicallyRenamed = true
                        } else if (newFile.exists()) {
                            return@withContext RenameMediaResult.Error("Nama file '$newFileName' sudah ada di folder ini.")
                        } else if (oldFile.renameTo(newFile) && newFile.exists()) {
                            physicallyRenamed = true
                            if (item.fileUri.startsWith("file://")) {
                                updatedFileUri = Uri.fromFile(newFile).toString()
                            } else if (item.fileUri.startsWith("/")) {
                                updatedFileUri = newFile.absolutePath
                            }
                            updatedFolderPath = newFile.parent ?: item.folderPath

                            // Rescan both old and new paths in Android MediaScanner
                            try {
                                android.media.MediaScannerConnection.scanFile(
                                    context,
                                    arrayOf(oldFile.absolutePath, newFile.absolutePath),
                                    null,
                                    null
                                )
                            } catch (_: Exception) {}

                            // If it's a MediaStore content URI, also update MediaStore record
                            if (isMediaStoreUri && parsedUri != null) {
                                try {
                                    val values = android.content.ContentValues().apply {
                                        put(android.provider.MediaStore.Video.Media.DATA, newFile.absolutePath)
                                        put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, newFileName)
                                        put(android.provider.MediaStore.Video.Media.TITLE, cleanTitle)
                                    }
                                    context.contentResolver.update(parsedUri, values, null, null)
                                } catch (_: Exception) {}
                            }
                        } else {
                            failureReason = "Izin mengubah nama berkas fisik ditolak oleh sistem."
                        }
                    }
                }
            } catch (e: SecurityException) {
                failureReason = "Izin ubah nama ditolak: ${e.message ?: "akses dibatasi"}"
            } catch (e: Exception) {
                failureReason = "Gagal mengubah nama berkas: ${e.message ?: "kesalahan I/O"}"
            }
        }

        // 5. Try SAF Document rename (direct URI + persisted tree lookup for dot-prefixed hidden folders)
        if (!physicallyRenamed) {
            val safUris = LinkedHashSet<Uri>()
            if (isContentUri && parsedUri != null && !isMediaStoreUri) {
                safUris.add(parsedUri)
            }
            val savedTreeDocUri = try {
                ExternalFolderPlaylistResolver.resolveDocumentUriFromSavedTrees(context, item)
            } catch (_: Exception) {
                null
            }
            if (savedTreeDocUri != null) {
                safUris.add(savedTreeDocUri)
            }

            for (safUri in safUris) {
                if (physicallyRenamed) break
                try {
                    if (android.provider.DocumentsContract.isDocumentUri(context, safUri)) {
                        val renamedUri = android.provider.DocumentsContract.renameDocument(
                            context.contentResolver,
                            safUri,
                            newFileName
                        )
                        if (renamedUri != null) {
                            physicallyRenamed = true
                            updatedFileUri = renamedUri.toString()
                        }
                    }
                } catch (e: SecurityException) {
                    failureReason = "Izin tulis folder SAF belum tersedia. Berikan ulang akses folder."
                } catch (_: Exception) {}

                if (!physicallyRenamed) {
                    try {
                        val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, safUri)
                        if (doc != null && doc.exists() && doc.renameTo(newFileName)) {
                            physicallyRenamed = true
                            updatedFileUri = doc.uri.toString()
                        }
                    } catch (e: SecurityException) {
                        failureReason = "Izin tulis folder SAF belum tersedia. Berikan ulang akses folder."
                    } catch (_: Exception) {}
                }
            }
        }

        // 6. Try MediaStore update strictly for MediaStore content:// URIs
        if (!physicallyRenamed && isMediaStoreUri && parsedUri != null) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, newFileName)
                put(android.provider.MediaStore.Video.Media.TITLE, cleanTitle)
            }
            try {
                val rows = context.contentResolver.update(parsedUri, values, null, null)
                if (rows > 0) {
                    physicallyRenamed = true
                    if (!physicalPath.isNullOrBlank()) {
                        val oldF = java.io.File(physicalPath)
                        val newF = java.io.File(oldF.parentFile, newFileName)
                        try {
                            android.media.MediaScannerConnection.scanFile(
                                context,
                                arrayOf(oldF.absolutePath, newF.absolutePath),
                                null,
                                null
                            )
                        } catch (_: Exception) {}
                    }
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    try {
                        val pendingIntent = android.provider.MediaStore.createWriteRequest(
                            context.contentResolver,
                            listOf(parsedUri)
                        )
                        return@withContext RenameMediaResult.RequiresConsent(
                            intentSender = pendingIntent.intentSender,
                            item = item,
                            newTitle = cleanTitle
                        )
                    } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && e is android.app.RecoverableSecurityException) {
                    return@withContext RenameMediaResult.RequiresConsent(
                        intentSender = e.userAction.actionIntent.intentSender,
                        item = item,
                        newTitle = cleanTitle
                    )
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    try {
                        val pendingIntent = android.provider.MediaStore.createWriteRequest(
                            context.contentResolver,
                            listOf(parsedUri)
                        )
                        return@withContext RenameMediaResult.RequiresConsent(
                            intentSender = pendingIntent.intentSender,
                            item = item,
                            newTitle = cleanTitle
                        )
                    } catch (_: Exception) {}
                }
                failureReason = "Izin ubah nama MediaStore ditolak oleh sistem."
            }
        }

        // CRITICAL: Never fake success when the physical file was not actually renamed!
        if (!physicallyRenamed) {
            return@withContext RenameMediaResult.Error(
                failureReason ?: if (isContentUri && !isMediaStoreUri) {
                    "Berkas fisik tidak dapat diganti namanya. Ketuk AKSES FOLDER lalu pilih folder tersebut untuk memberi izin tulis."
                } else {
                    "Gagal mengganti nama berkas fisik di penyimpanan perangkat."
                }
            )
        }

        val updatedItem = item.copy(
            title = cleanTitle,
            fileUri = updatedFileUri,
            folderPath = updatedFolderPath
        )

        // 7. Store persistently & update Room DB ONLY for main library items (never leak hidden/external items into Home!)
        if (!isEphemeralItem) {
            val prefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)
            val editor = prefs.edit()
            editor.putString(item.id, cleanTitle)
            editor.putString(item.fileUri, cleanTitle)
            editor.putString(updatedFileUri, cleanTitle)
            if (!physicalPath.isNullOrBlank()) {
                editor.putString(physicalPath, cleanTitle)
                val oldF = java.io.File(physicalPath)
                val newF = java.io.File(oldF.parentFile, newFileName)
                editor.putString(newF.absolutePath, cleanTitle)
            }
            editor.apply()

            mediaDao.insertMedia(updatedItem)
        }

        RenameMediaResult.Success(updatedItem)
    }

    private fun isEphemeralHiddenOrExternal(item: MediaItemEntity): Boolean {
        return item.id.startsWith("ext_") ||
            item.id.startsWith("external_") ||
            item.id.startsWith("vault_") ||
            SmartMediaScanner.isInsideHiddenFolder(item.folderPath, item.folderName)
    }

    suspend fun completeRenameAfterConsent(item: MediaItemEntity, newTitle: String, context: Context): Boolean = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim()
        val ext = getMediaFileExtension(item, context)
        val (cleanTitle, newFileName) = resolveCleanTitleAndFileName(trimmed, ext)
        val physicalPath = resolvePhysicalPath(item, context)

        // 1. With write consent granted, update MediaStore DISPLAY_NAME & TITLE
        if (item.fileUri.startsWith("content://")) {
            val uri = android.net.Uri.parse(item.fileUri)
            try {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, newFileName)
                    put(android.provider.MediaStore.Video.Media.TITLE, cleanTitle)
                }
                context.contentResolver.update(uri, values, null, null)
            } catch (_: Exception) {}
        }

        // 2. Physical file rename if accessible
        var updatedFileUri = item.fileUri
        var updatedFolderPath = item.folderPath

        if (!physicalPath.isNullOrBlank()) {
            try {
                val oldFile = java.io.File(physicalPath)
                if (oldFile.exists()) {
                    val newFile = java.io.File(oldFile.parentFile, newFileName)
                    if (oldFile.renameTo(newFile)) {
                        if (item.fileUri.startsWith("file://")) {
                            updatedFileUri = "file://${newFile.absolutePath}"
                        }
                        updatedFolderPath = newFile.parent ?: item.folderPath
                    }
                    android.media.MediaScannerConnection.scanFile(
                        context,
                        arrayOf(oldFile.absolutePath, newFile.absolutePath),
                        null,
                        null
                    )
                }
            } catch (_: Exception) {}
        }

        // 3. Update SharedPreferences
        val prefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putString(item.id, cleanTitle)
        editor.putString(item.fileUri, cleanTitle)
        editor.putString(updatedFileUri, cleanTitle)
        if (!physicalPath.isNullOrBlank()) {
            editor.putString(physicalPath, cleanTitle)
            val oldF = java.io.File(physicalPath)
            val newF = java.io.File(oldF.parentFile, newFileName)
            editor.putString(newF.absolutePath, cleanTitle)
        }
        editor.apply()

        // 4. Update Room DB
        val updatedItem = item.copy(
            title = cleanTitle,
            fileUri = updatedFileUri,
            folderPath = updatedFolderPath
        )
        mediaDao.insertMedia(updatedItem)
        true
    }

    private fun getMediaFileExtension(item: MediaItemEntity, context: Context): String {
        try {
            if (item.fileUri.startsWith("file://")) {
                val path = android.net.Uri.parse(item.fileUri).path
                val ext = path?.substringAfterLast('.', "")
                if (!ext.isNullOrBlank()) return ext.lowercase()
            }
        } catch (_: Exception) {}

        if (item.fileUri.startsWith("content://")) {
            try {
                val uri = android.net.Uri.parse(item.fileUri)
                context.contentResolver.query(
                    uri,
                    arrayOf(
                        android.provider.MediaStore.Video.Media.DISPLAY_NAME,
                        android.provider.MediaStore.Video.Media.DATA
                    ),
                    null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameCol = cursor.getColumnIndex(android.provider.MediaStore.Video.Media.DISPLAY_NAME)
                        if (nameCol != -1) {
                            val name = cursor.getString(nameCol)
                            val ext = name?.substringAfterLast('.', "")
                            if (!ext.isNullOrBlank()) return ext.lowercase()
                        }
                        val dataCol = cursor.getColumnIndex(android.provider.MediaStore.Video.Media.DATA)
                        if (dataCol != -1) {
                            val data = cursor.getString(dataCol)
                            val ext = data?.substringAfterLast('.', "")
                            if (!ext.isNullOrBlank()) return ext.lowercase()
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        if (item.format.isNotBlank() && item.format.length <= 5) {
            return item.format.lowercase().removePrefix(".")
        }

        return "mp4"
    }

    private fun resolveCleanTitleAndFileName(inputTitle: String, ext: String): Pair<String, String> {
        val cleanExt = ext.lowercase().removePrefix(".")
        val cleanTitle: String
        val newFileName: String
        if (inputTitle.endsWith(".$cleanExt", ignoreCase = true)) {
            cleanTitle = inputTitle.substringBeforeLast('.')
            newFileName = inputTitle
        } else {
            cleanTitle = inputTitle
            newFileName = "$inputTitle.$cleanExt"
        }
        return Pair(cleanTitle, newFileName)
    }

    private fun resolvePhysicalPath(item: MediaItemEntity, context: Context): String? {
        try {
            val parsed = try { Uri.parse(item.fileUri) } catch (_: Exception) { null }
            if (parsed != null) {
                val resolved = ExternalFolderPlaylistResolver.resolvePhysicalPathForUri(context, parsed)
                if (!resolved.isNullOrBlank()) return resolved
            }
            if (item.fileUri.startsWith("/")) {
                return item.fileUri
            }
            if (!item.folderPath.isNullOrBlank()) {
                val folder = java.io.File(item.folderPath)
                if (folder.exists() && folder.isDirectory) {
                    val matching = folder.listFiles { f ->
                        f.isFile && (f.name == item.title || f.nameWithoutExtension == item.title) &&
                            f.extension.lowercase() in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS
                    }
                    if (!matching.isNullOrEmpty()) {
                        return matching.first().absolutePath
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    companion object {
        private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|]")
    }

    suspend fun scanDeviceLibrary(context: Context): Int = withContext(Dispatchers.IO) {
        // 1. First prune files that have been deleted externally
        pruneOrphanedMedia(context)

        // 2. Scan current device media from MediaStore
        val scanned = SmartMediaScanner.scanDeviceMediaStore(context)
        val prefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)
        val merged = scanned.map { item ->
            val customTitle = prefs.getString(item.id, null)
                ?: prefs.getString(item.fileUri, null)
                ?: (resolvePhysicalPath(item, context)?.let { prefs.getString(it, null) })
            if (!customTitle.isNullOrBlank()) {
                item.copy(title = customTitle)
            } else {
                item
            }
        }

        // 3. Remove local items no longer present in MediaStore
        val currentLocal = mediaDao.getAllLocalMediaSync()
        val scannedUris = merged.map { it.fileUri }.toSet()
        val missingIds = currentLocal
            .filter { it.fileUri.startsWith("content://") && it.fileUri !in scannedUris }
            .map { it.id }

        if (missingIds.isNotEmpty()) {
            finalizeDeletion(missingIds, context)
        }

        // 4. Insert or update existing items
        if (merged.isNotEmpty()) {
            mediaDao.insertMediaList(merged)
        }

        merged.size
    }

    suspend fun getVideoSubtitleConfig(mediaId: String): SubtitleStyleConfig? = withContext(Dispatchers.IO) {
        val entity = videoSubtitleConfigDao.getConfigForVideo(mediaId) ?: return@withContext null
        SubtitleStyleConfig(
            verticalPosition = try { SubtitleVerticalPosition.valueOf(entity.verticalPosition) } catch (_: Exception) { SubtitleVerticalPosition.BOTTOM },
            verticalOffsetDp = entity.verticalOffsetDp,
            fontSizeSp = entity.fontSizeSp,
            textColorHex = entity.textColorHex,
            backgroundStyle = try { SubtitleBackgroundStyle.valueOf(entity.backgroundStyle) } catch (_: Exception) { SubtitleBackgroundStyle.TRANSLUCENT_BLACK },
            fontFamily = try { SubtitleFontFamily.valueOf(entity.fontFamily) } catch (_: Exception) { SubtitleFontFamily.DEFAULT },
            isCustomForVideo = true
        )
    }

    suspend fun saveVideoSubtitleConfig(mediaId: String, config: SubtitleStyleConfig) = withContext(Dispatchers.IO) {
        videoSubtitleConfigDao.saveConfig(
            VideoSubtitleConfigEntity(
                mediaId = mediaId,
                fontSizeSp = config.fontSizeSp,
                verticalPosition = config.verticalPosition.name,
                verticalOffsetDp = config.verticalOffsetDp,
                textColorHex = config.textColorHex,
                backgroundStyle = config.backgroundStyle.name,
                fontFamily = config.fontFamily.name
            )
        )
    }

    suspend fun resetVideoSubtitleConfig(mediaId: String) = withContext(Dispatchers.IO) {
        videoSubtitleConfigDao.resetConfigForVideo(mediaId)
    }

    suspend fun syncCloudAccount(providerId: String) = withContext(Dispatchers.IO) {
        cloudDao.updateSyncTimestamp(providerId, System.currentTimeMillis())
    }

    suspend fun toggleCloudConnection(providerId: String, isConnected: Boolean, email: String? = null) = withContext(Dispatchers.IO) {
        cloudDao.updateConnection(providerId, isConnected, email)
        if (isConnected) {
            cloudDao.updateSyncTimestamp(providerId, System.currentTimeMillis())
        }
    }

    suspend fun importPickedVideo(context: Context, uri: Uri): MediaItemEntity? = withContext(Dispatchers.IO) {
        val item = SmartMediaScanner.createMediaItemFromUri(context, uri)
        if (item != null) {
            mediaDao.insertMedia(item)
        }
        item
    }

    suspend fun initializeCuratedMediaIfNeeded(context: Context? = null) = withContext(Dispatchers.IO) {
        // Hapus semua sample / demo video bawaan agar aplikasi kosongan
        mediaDao.deleteDemoMedia()

        // Pindai otomatis media lokal dari memori HP jika context tersedia
        if (context != null) {
            try {
                val scanned = SmartMediaScanner.scanDeviceMediaStore(context)
                if (scanned.isNotEmpty()) {
                    mediaDao.insertMediaList(scanned)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Siapkan akun cloud jika belum ada
        val accounts = cloudDao.getAllAccounts()
        // Cek jika akun cloud belum diinisialisasi
        val initialAccounts = listOf(
            CloudAccountEntity(
                providerId = "gdrive",
                providerName = "Google Drive",
                isConnected = false,
                userEmail = null,
                storageUsedGb = 0.0,
                storageTotalGb = 15.0,
                lastSyncTimestamp = 0L,
                autoSyncEnabled = false
            ),
            CloudAccountEntity(
                providerId = "dropbox",
                providerName = "Dropbox",
                isConnected = false,
                userEmail = null,
                storageUsedGb = 0.0,
                storageTotalGb = 5.0,
                lastSyncTimestamp = 0L,
                autoSyncEnabled = false
            ),
            CloudAccountEntity(
                providerId = "onedrive",
                providerName = "Microsoft OneDrive",
                isConnected = false,
                userEmail = null,
                storageUsedGb = 0.0,
                storageTotalGb = 5.0,
                lastSyncTimestamp = 0L,
                autoSyncEnabled = false
            ),
            CloudAccountEntity(
                providerId = "webdav",
                providerName = "Nextcloud / WebDAV Server",
                isConnected = false,
                userEmail = null,
                storageUsedGb = 0.0,
                storageTotalGb = 50.0,
                lastSyncTimestamp = 0L,
                autoSyncEnabled = false
            )
        )
        try {
            cloudDao.insertAll(initialAccounts)
        } catch (_: Exception) {}
    }
}
