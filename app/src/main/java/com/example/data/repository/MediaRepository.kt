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
    data class Success(val deletedCount: Int) : DeleteMediaResult()
    data class RequiresConsent(
        val intentSender: android.content.IntentSender,
        val targetIds: List<String>,
        val targetItems: List<MediaItemEntity> = emptyList()
    ) : DeleteMediaResult()
    data class Error(val message: String) : DeleteMediaResult()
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

        for (item in items) {
            var isDeleted = false
            var realFilePath: String? = null

            // 1. Resolve real physical file path if possible
            try {
                if (item.fileUri.startsWith("file://")) {
                    realFilePath = Uri.parse(item.fileUri).path
                } else if (item.fileUri.startsWith("content://")) {
                    val uri = Uri.parse(item.fileUri)
                    try {
                        context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.MediaStore.Video.Media.DATA),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val idx = cursor.getColumnIndex(android.provider.MediaStore.Video.Media.DATA)
                                if (idx != -1) {
                                    realFilePath = cursor.getString(idx)
                                }
                            }
                        }
                    } catch (_: Exception) {}
                } else {
                    realFilePath = item.fileUri
                }

                // If realFilePath not resolved, search within folderPath
                if (realFilePath.isNullOrBlank() && !item.folderPath.isNullOrBlank()) {
                    val folder = java.io.File(item.folderPath)
                    if (folder.exists() && folder.isDirectory) {
                        val candidates = folder.listFiles { f ->
                            f.isFile && (f.name == item.title || f.nameWithoutExtension == item.title ||
                                    f.name.startsWith(item.title, ignoreCase = true))
                        }
                        if (!candidates.isNullOrEmpty()) {
                            realFilePath = candidates.first().absolutePath
                        }
                    }
                }
            } catch (_: Exception) {}

            // 2. Physical File Deletion
            if (!realFilePath.isNullOrBlank()) {
                try {
                    val f = java.io.File(realFilePath)
                    if (f.exists()) {
                        val ok = f.delete()
                        if (ok || !f.exists()) {
                            isDeleted = true
                        }
                    } else {
                        isDeleted = true
                    }
                } catch (_: Exception) {}
            }

            // 3. Storage Access Framework (SAF) Document Deletion if applicable
            if (item.fileUri.startsWith("content://")) {
                val uri = Uri.parse(item.fileUri)
                try {
                    if (android.provider.DocumentsContract.isDocumentUri(context, uri)) {
                        val ok = android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
                        if (ok) isDeleted = true
                    }
                } catch (_: Exception) {}

                try {
                    val docFile = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)
                    if (docFile != null && docFile.exists()) {
                        if (docFile.delete()) isDeleted = true
                    }
                } catch (_: Exception) {}
            }

            // 4. ContentResolver Deletion for MediaStore
            if (item.fileUri.startsWith("content://")) {
                val uri = Uri.parse(item.fileUri)
                try {
                    val rows = context.contentResolver.delete(uri, null, null)
                    if (rows > 0) {
                        isDeleted = true
                    } else if (!isDeleted) {
                        // Might require scoped storage consent on Android 11+
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            contentUrisToRequest.add(uri)
                            itemsNeedingConsent.add(item)
                        }
                    }
                } catch (e: Exception) {
                    // On Android 10 (Q) RecoverableSecurityException
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && e is android.app.RecoverableSecurityException) {
                        return@withContext DeleteMediaResult.RequiresConsent(
                            intentSender = e.userAction.actionIntent.intentSender,
                            targetIds = listOf(item.id),
                            targetItems = listOf(item)
                        )
                    }
                    // On Android 11+ (R) SecurityException
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        contentUrisToRequest.add(uri)
                        itemsNeedingConsent.add(item)
                    }
                }
            }

            // 5. If confirmed deleted physically or via content resolver
            if (isDeleted) {
                successfullyDeletedIds.add(item.id)
                // Add to persistent blacklist so it is never re-indexed on app launch
                blacklistEditor.putBoolean(item.id, true)
                blacklistEditor.putBoolean(item.fileUri, true)
                if (!realFilePath.isNullOrBlank()) {
                    blacklistEditor.putBoolean(realFilePath, true)
                    // Notify OS MediaScanner that this file is deleted
                    try {
                        android.media.MediaScannerConnection.scanFile(
                            context,
                            arrayOf(realFilePath),
                            null,
                            null
                        )
                    } catch (_: Exception) {}
                }
            }
        }
        blacklistEditor.apply()

        // If Scoped Storage requires OS confirmation dialog on Android 11+
        if (contentUrisToRequest.isNotEmpty() && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            try {
                val pendingIntent = android.provider.MediaStore.createDeleteRequest(context.contentResolver, contentUrisToRequest)
                return@withContext DeleteMediaResult.RequiresConsent(
                    intentSender = pendingIntent.intentSender,
                    targetIds = itemsNeedingConsent.map { it.id },
                    targetItems = itemsNeedingConsent
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Clean DB records for items that succeeded
        if (successfullyDeletedIds.isNotEmpty()) {
            finalizeDeletion(successfullyDeletedIds, context)
            return@withContext DeleteMediaResult.Success(successfullyDeletedIds.size)
        }

        DeleteMediaResult.Success(0)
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

    suspend fun renameMedia(item: MediaItemEntity, newTitle: String, context: Context): Boolean = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return@withContext false

        // 1. Permanently store rename in SharedPreferences to protect from MediaStore rescan overrides
        val prefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)
        prefs.edit()
            .putString(item.id, trimmed)
            .putString(item.fileUri, trimmed)
            .apply()

        var updatedFileUri = item.fileUri
        var updatedFolderPath = item.folderPath

        try {
            if (item.fileUri.startsWith("file://")) {
                val oldFile = java.io.File(android.net.Uri.parse(item.fileUri).path ?: "")
                if (oldFile.exists()) {
                    val ext = oldFile.extension
                    val newFileName = if (ext.isNotEmpty()) "$trimmed.$ext" else trimmed
                    val newFile = java.io.File(oldFile.parentFile, newFileName)
                    if (oldFile.renameTo(newFile)) {
                        updatedFileUri = "file://${newFile.absolutePath}"
                        updatedFolderPath = newFile.parent ?: item.folderPath
                        prefs.edit()
                            .putString(updatedFileUri, trimmed)
                            .apply()
                    }
                }
            } else if (item.fileUri.startsWith("content://")) {
                try {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Video.Media.TITLE, trimmed)
                        put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, trimmed)
                    }
                    context.contentResolver.update(android.net.Uri.parse(item.fileUri), values, null, null)
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {
            // Keep existing path if physical file rename is restricted by OS
        }

        mediaDao.insertMedia(
            item.copy(
                title = trimmed,
                fileUri = updatedFileUri,
                folderPath = updatedFolderPath
            )
        )
        true
    }

    suspend fun scanDeviceLibrary(context: Context): Int = withContext(Dispatchers.IO) {
        // 1. First prune files that have been deleted externally
        pruneOrphanedMedia(context)

        // 2. Scan current device media from MediaStore
        val scanned = SmartMediaScanner.scanDeviceMediaStore(context)
        val prefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)
        val merged = scanned.map { item ->
            val customTitle = prefs.getString(item.id, null) ?: prefs.getString(item.fileUri, null)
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
