package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import java.util.UUID
import java.util.regex.Pattern

data class ScannedMediaMetadata(
    val title: String,
    val mediaType: MediaType,
    val seriesName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val releaseYear: Int? = null,
    val format: String = "MP4"
)

object SmartMediaScanner {

    // Regex for S01E02, s1e2, s01.e02
    private val PATTERN_S_E = Pattern.compile(
        "^(.+?)[.\\s_\\-\\[\\(]+[sS](\\d{1,2})[.\\s_\\-]*[eE](\\d{1,2})[.\\s_\\-\\]\\)]*(.*)$",
        Pattern.CASE_INSENSITIVE
    )

    // Regex for 1x02, 01x02
    private val PATTERN_X = Pattern.compile(
        "^(.+?)[.\\s_\\-\\[\\(]+(\\d{1,2})[xX](\\d{1,2})[.\\s_\\-\\]\\)]*(.*)$"
    )

    // Regex for Season 1 Episode 2
    private val PATTERN_SEASON_EP = Pattern.compile(
        "^(.+?)[.\\s_\\-\\[\\(]+[sS]eason[.\\s_\\-]*(\\d{1,2})[.\\s_\\-]+[eE]pisode[.\\s_\\-]*(\\d{1,2})[.\\s_\\-\\]\\)]*(.*)$",
        Pattern.CASE_INSENSITIVE
    )

    // Regex for Ep 01, EP01
    private val PATTERN_EP = Pattern.compile(
        "^(.+?)[.\\s_\\-\\[\\(]+(?:[eE][pP]|[eE][pP]isode)[.\\s_\\-]*(\\d{1,3})[.\\s_\\-\\]\\)]*(.*)$",
        Pattern.CASE_INSENSITIVE
    )

    // Regex for Movie with Year (e.g. Title.2023.1080p)
    private val PATTERN_YEAR = Pattern.compile(
        "^(.+?)[.\\s_\\-\\[\\(]+((?:19|20)\\d{2})[.\\s_\\-\\]\\)]*(.*)$"
    )

    /**
     * Parses a raw file name into clean movie/tv show metadata
     */
    fun parseFilename(rawName: String): ScannedMediaMetadata {
        // Strip extension
        val dotIndex = rawName.lastIndexOf('.')
        val nameWithoutExt = if (dotIndex > 0) rawName.substring(0, dotIndex) else rawName
        val extension = if (dotIndex > 0) rawName.substring(dotIndex + 1).uppercase() else "MP4"

        // 1. Try SxxExx
        var matcher = PATTERN_S_E.matcher(nameWithoutExt)
        if (matcher.find()) {
            val series = cleanTitle(matcher.group(1) ?: "")
            val season = matcher.group(2)?.toIntOrNull() ?: 1
            val episode = matcher.group(3)?.toIntOrNull() ?: 1
            val extra = matcher.group(4)?.let { cleanTitle(it) }
            val epTitle = if (!extra.isNullOrBlank()) extra else "Episode $episode"
            return ScannedMediaMetadata(
                title = "$series S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}",
                mediaType = MediaType.TV_SERIES,
                seriesName = series,
                seasonNumber = season,
                episodeNumber = episode,
                episodeTitle = epTitle,
                format = extension
            )
        }

        // 2. Try Season X Episode Y
        matcher = PATTERN_SEASON_EP.matcher(nameWithoutExt)
        if (matcher.find()) {
            val series = cleanTitle(matcher.group(1) ?: "")
            val season = matcher.group(2)?.toIntOrNull() ?: 1
            val episode = matcher.group(3)?.toIntOrNull() ?: 1
            return ScannedMediaMetadata(
                title = "$series S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}",
                mediaType = MediaType.TV_SERIES,
                seriesName = series,
                seasonNumber = season,
                episodeNumber = episode,
                episodeTitle = "Episode $episode",
                format = extension
            )
        }

        // 3. Try 1x02
        matcher = PATTERN_X.matcher(nameWithoutExt)
        if (matcher.find()) {
            val series = cleanTitle(matcher.group(1) ?: "")
            val season = matcher.group(2)?.toIntOrNull() ?: 1
            val episode = matcher.group(3)?.toIntOrNull() ?: 1
            return ScannedMediaMetadata(
                title = "$series S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}",
                mediaType = MediaType.TV_SERIES,
                seriesName = series,
                seasonNumber = season,
                episodeNumber = episode,
                episodeTitle = "Episode $episode",
                format = extension
            )
        }

        // 4. Try EPxx
        matcher = PATTERN_EP.matcher(nameWithoutExt)
        if (matcher.find()) {
            val series = cleanTitle(matcher.group(1) ?: "")
            val episode = matcher.group(2)?.toIntOrNull() ?: 1
            return ScannedMediaMetadata(
                title = "$series Episode $episode",
                mediaType = MediaType.TV_SERIES,
                seriesName = series,
                seasonNumber = 1,
                episodeNumber = episode,
                episodeTitle = "Episode $episode",
                format = extension
            )
        }

        // 5. Try Movie with Year
        matcher = PATTERN_YEAR.matcher(nameWithoutExt)
        if (matcher.find()) {
            val title = cleanTitle(matcher.group(1) ?: "")
            val year = matcher.group(2)?.toIntOrNull()
            return ScannedMediaMetadata(
                title = title,
                mediaType = MediaType.MOVIE,
                releaseYear = year,
                format = extension
            )
        }

        // 6. Default: Movie with sanitized title
        return ScannedMediaMetadata(
            title = cleanTitle(nameWithoutExt),
            mediaType = MediaType.MOVIE,
            format = extension
        )
    }

    private fun cleanTitle(raw: String): String {
        return raw.replace(Regex("[._\\-]+"), " ")
            .replace(Regex("(?i)\\b(1080p|720p|480p|2160p|4k|bluray|webrip|web-dl|x264|x265|hevc|aac|dts)\\b"), "")
            .trim()
    }

    /**
     * Scans Android device MediaStore for local videos from both Internal and External (SD Card) storage
     */
    fun scanDeviceMediaStore(context: Context): List<MediaItemEntity> {
        val list = mutableListOf<MediaItemEntity>()
        val contentResolver: ContentResolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        )

        val urisToScan = listOf(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.INTERNAL_CONTENT_URI
        )

        // Persistent blacklist of files deleted by user to prevent reappearance on rescan
        val deletedBlacklistPrefs = context.getSharedPreferences("movilish_deleted_media", Context.MODE_PRIVATE)
        val renamedPrefs = context.getSharedPreferences("movilish_renamed_titles", Context.MODE_PRIVATE)

        // Exclude pending and trashed items on modern Android
        val selectionClauses = mutableListOf<String>()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            selectionClauses.add("${MediaStore.Video.Media.IS_PENDING} = 0")
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            selectionClauses.add("${MediaStore.MediaColumns.IS_TRASHED} = 0")
        }
        val querySelection = if (selectionClauses.isNotEmpty()) selectionClauses.joinToString(" AND ") else null

        for (baseUri in urisToScan) {
            try {
                val cursor: Cursor? = contentResolver.query(
                    baseUri,
                    projection,
                    querySelection,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )

                cursor?.use {
                    val idCol = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val durationCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val sizeCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val dateAddedCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                    val bucketCol = it.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    val dataCol = it.getColumnIndex(MediaStore.Video.Media.DATA)

                    while (it.moveToNext()) {
                        val mediaStoreId = it.getLong(idCol)
                        val displayName = it.getString(nameCol) ?: "Video_$mediaStoreId"
                        val durationMs = it.getLong(durationCol)
                        val sizeBytes = it.getLong(sizeCol)
                        val dateAdded = it.getLong(dateAddedCol) * 1000L

                        val bucketName = if (bucketCol != -1) it.getString(bucketCol) else null
                        val dataPath = if (dataCol != -1) it.getString(dataCol) else null

                        val contentUri = Uri.withAppendedPath(baseUri, mediaStoreId.toString()).toString()
                        val itemId = "local_${baseUri.lastPathSegment}_$mediaStoreId"

                        // Check if file was explicitly deleted by user
                        val isDeleted = deletedBlacklistPrefs.contains(itemId) ||
                                deletedBlacklistPrefs.contains(contentUri) ||
                                (!dataPath.isNullOrBlank() && deletedBlacklistPrefs.contains(dataPath))

                        if (isDeleted) {
                            // Ensure physical file is cleaned up if it still lingers
                            if (!dataPath.isNullOrBlank()) {
                                try {
                                    val f = java.io.File(dataPath)
                                    if (f.exists()) {
                                        f.delete()
                                    }
                                } catch (_: Exception) {}
                            }
                            continue
                        }

                        // Check if physical file actually exists (avoid ghost entries)
                        if (!dataPath.isNullOrBlank()) {
                            val f = java.io.File(dataPath)
                            if (!f.exists()) {
                                continue
                            }
                        }

                        val folderName = when {
                            !bucketName.isNullOrBlank() -> bucketName
                            !dataPath.isNullOrBlank() -> {
                                try {
                                    java.io.File(dataPath).parentFile?.name ?: "Video"
                                } catch (_: Exception) {
                                    "Video"
                                }
                            }
                            baseUri == MediaStore.Video.Media.INTERNAL_CONTENT_URI -> "Memori Internal"
                            else -> "Penyimpanan HP"
                        }

                        val folderPath = dataPath?.let { path ->
                            try {
                                java.io.File(path).parent
                            } catch (_: Exception) {
                                null
                            }
                        }

                        // Main library rule: keep dot-prefixed hidden folders out of main collection.
                        // (External playback via File Manager uses ExternalFolderPlaylistResolver separately.)
                        if (isInsideHiddenFolder(folderPath, folderName)) {
                            continue
                        }

                        // Check if already in list
                        if (list.any { item -> item.fileUri == contentUri }) continue

                        val meta = parseFilename(displayName)
                        val customTitle = renamedPrefs.getString(itemId, null)
                            ?: renamedPrefs.getString(contentUri, null)
                            ?: if (!dataPath.isNullOrBlank()) renamedPrefs.getString(dataPath, null) else null
                        val finalTitle = if (!customTitle.isNullOrBlank()) customTitle else meta.title
                        val sizeFormatted = formatFileSize(sizeBytes)

                        list.add(
                            MediaItemEntity(
                                id = "local_${baseUri.lastPathSegment}_$mediaStoreId",
                                title = finalTitle,
                                mediaType = meta.mediaType,
                                seriesName = meta.seriesName,
                                seasonNumber = meta.seasonNumber,
                                episodeNumber = meta.episodeNumber,
                                episodeTitle = meta.episodeTitle,
                                fileUri = contentUri,
                                format = meta.format,
                                durationMs = durationMs,
                                mediaSource = MediaSource.LOCAL,
                                isOfflineAvailable = true,
                                releaseYear = meta.releaseYear,
                                fileSizeFormatted = sizeFormatted,
                                dateAdded = dateAdded,
                                folderName = folderName,
                                folderPath = folderPath
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return list
    }

    sealed class ExternalVideoResolveResult {
        data class Success(
            val media: MediaItemEntity,
            val displayName: String = "",
            val sizeBytes: Long = 0L
        ) : ExternalVideoResolveResult()
        data class UnsupportedOrError(val message: String) : ExternalVideoResolveResult()
    }

    val SUPPORTED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "3gp", "3gpp", "avi", "mov", "m4v", "ts", "mts", "m2ts", "flv", "wmv", "mpeg", "mpg"
    )

    fun resolveExternalVideoFromUri(context: Context, uri: Uri): ExternalVideoResolveResult {
        val scheme = uri.scheme?.lowercase()
        if (scheme != ContentResolver.SCHEME_CONTENT && scheme != ContentResolver.SCHEME_FILE) {
            return ExternalVideoResolveResult.UnsupportedOrError(
                "Sumber video (${scheme ?: "tidak dikenal"}) tidak didukung."
            )
        }

        val mimeType = try {
            context.contentResolver.getType(uri)?.lowercase()
        } catch (_: Exception) {
            null
        }

        var displayName: String? = null
        var sizeBytes = 0L

        var effectiveUri = uri
        var effectiveScheme = scheme

        if (scheme == ContentResolver.SCHEME_CONTENT) {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1) displayName = cursor.getString(nameIndex)
                        if (sizeIndex != -1 && !cursor.isNull(sizeIndex)) sizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            } catch (e: SecurityException) {
                return ExternalVideoResolveResult.UnsupportedOrError(
                    "Izin akses ke berkas video ini ditolak oleh aplikasi sumber."
                )
            } catch (_: Exception) {}
        } else if (scheme == ContentResolver.SCHEME_FILE && uri.path != null) {
            val file = java.io.File(uri.path!!)
            displayName = file.name
            val readable = ExternalFolderPlaylistResolver.isFileActuallyReadable(file)
            if (readable) {
                sizeBytes = file.length()
            } else {
                // On Android 11+ Scoped Storage, dot-prefixed folders can block direct file:// access.
                // Try remapping seamlessly to an already-granted SAF folder tree if available.
                val safReplacement = ExternalFolderPlaylistResolver.resolveReadableFileFromSavedTrees(
                    context = context,
                    fileUri = uri,
                    displayName = file.name,
                    sizeBytes = if (file.exists()) file.length() else 0L
                )
                if (safReplacement != null) {
                    effectiveUri = safReplacement
                    effectiveScheme = ContentResolver.SCHEME_CONTENT
                    try {
                        context.contentResolver.query(
                            safReplacement,
                            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (nameIndex != -1) displayName = cursor.getString(nameIndex) ?: displayName
                                if (sizeIndex != -1 && !cursor.isNull(sizeIndex)) sizeBytes = cursor.getLong(sizeIndex)
                            }
                        }
                    } catch (_: Exception) {}
                } else if (file.exists()) {
                    return ExternalVideoResolveResult.UnsupportedOrError(
                        "Izin membaca berkas di folder tersembunyi ditolak oleh sistem Android. Buka melalui izin akses folder di aplikasi."
                    )
                } else {
                    return ExternalVideoResolveResult.UnsupportedOrError(
                        "Berkas video tidak ditemukan atau akses ke folder tersembunyi dibatasi sistem Android."
                    )
                }
            }
        }

        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: effectiveUri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Video Eksternal"

        val extFromName = resolvedName.substringAfterLast('.', "").lowercase()
        val isSupportedMime = mimeType == null ||
            mimeType.startsWith("video/") ||
            mimeType == "application/x-matroska" ||
            mimeType == "application/octet-stream" ||
            mimeType == "application/mp4"

        if (!isSupportedMime && extFromName !in SUPPORTED_VIDEO_EXTENSIONS) {
            return ExternalVideoResolveResult.UnsupportedOrError(
                "Format berkas ($mimeType) tidak didukung sebagai video oleh Movie Lish."
            )
        }

        // Verify the ContentResolver stream can actually be opened before playback
        if (effectiveScheme == ContentResolver.SCHEME_CONTENT) {
            val canOpen = try {
                context.contentResolver.openAssetFileDescriptor(effectiveUri, "r")?.use { true }
                    ?: (context.contentResolver.openInputStream(effectiveUri)?.use { true } ?: false)
            } catch (_: SecurityException) {
                return ExternalVideoResolveResult.UnsupportedOrError(
                    "Izin membaca berkas video eksternal tidak tersedia."
                )
            } catch (_: Exception) {
                false
            }
            if (!canOpen) {
                return ExternalVideoResolveResult.UnsupportedOrError(
                    "Berkas video tidak dapat dibuka atau sudah dipindahkan."
                )
            }
        }

        val media = buildMediaItemFromUriMetadata(
            context = context,
            uri = effectiveUri,
            displayName = resolvedName,
            sizeBytes = sizeBytes,
            mimeType = mimeType,
            idPrefix = "external"
        ) ?: return ExternalVideoResolveResult.UnsupportedOrError(
            "Gagal membaca metadata berkas video."
        )

        return ExternalVideoResolveResult.Success(
            media = media,
            displayName = resolvedName,
            sizeBytes = sizeBytes
        )
    }

    /**
     * Creates a MediaItemEntity from a user-picked content Uri (e.g. from File Picker)
     */
    fun createMediaItemFromUri(context: Context, uri: Uri): MediaItemEntity? {
        return try {
            var displayName = "Video_${System.currentTimeMillis()}"
            var sizeBytes = 0L

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex != -1) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex != -1) sizeBytes = cursor.getLong(sizeIndex)
                }
            }

            val mimeType = try {
                context.contentResolver.getType(uri)
            } catch (_: Exception) {
                null
            }

            buildMediaItemFromUriMetadata(
                context = context,
                uri = uri,
                displayName = displayName,
                sizeBytes = sizeBytes,
                mimeType = mimeType,
                idPrefix = "picked"
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun buildMediaItemFromUriMetadata(
        context: Context,
        uri: Uri,
        displayName: String,
        sizeBytes: Long,
        mimeType: String?,
        idPrefix: String
    ): MediaItemEntity? {
        return try {
            var durationMs = 0L
            try {
                val retriever = MediaMetadataRetriever()
                try {
                    if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                        val fdSet = try {
                            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                retriever.setDataSource(pfd.fileDescriptor)
                                true
                            } ?: false
                        } catch (_: Exception) {
                            false
                        }
                        if (!fdSet) {
                            retriever.setDataSource(context, uri)
                        }
                    } else if (uri.scheme == ContentResolver.SCHEME_FILE && uri.path != null) {
                        retriever.setDataSource(uri.path)
                    } else {
                        retriever.setDataSource(context, uri)
                    }
                    val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    durationMs = durStr?.toLongOrNull() ?: 0L
                } finally {
                    retriever.release()
                }
            } catch (_: Exception) {}

            val meta = parseFilename(displayName)
            val resolvedFormat = when {
                displayName.contains('.') -> meta.format
                mimeType != null -> formatFromMimeType(mimeType)
                else -> meta.format
            }
            val sizeFormatted = formatFileSize(sizeBytes)

            val folderHint = try {
                val path = uri.path ?: ""
                val segments = path.split("/")
                if (segments.size > 2) segments[segments.size - 2] else "File Manager"
            } catch (_: Exception) {
                "File Manager"
            }

            val stableId = if (idPrefix == "external") {
                "external_${uri.toString().hashCode()}"
            } else {
                "picked_${UUID.randomUUID()}"
            }

            MediaItemEntity(
                id = stableId,
                title = meta.title,
                mediaType = meta.mediaType,
                seriesName = meta.seriesName,
                seasonNumber = meta.seasonNumber,
                episodeNumber = meta.episodeNumber,
                episodeTitle = meta.episodeTitle,
                fileUri = uri.toString(),
                format = resolvedFormat,
                durationMs = durationMs,
                mediaSource = MediaSource.LOCAL,
                isOfflineAvailable = true,
                releaseYear = meta.releaseYear,
                fileSizeFormatted = sizeFormatted,
                dateAdded = System.currentTimeMillis(),
                folderName = if (folderHint.isNotBlank() && !folderHint.startsWith("primary") && !folderHint.contains(":")) folderHint else "File Manager",
                folderPath = null
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun formatFromMimeType(mimeType: String): String {
        return when (mimeType.lowercase()) {
            "video/mp4" -> "MP4"
            "video/x-matroska" -> "MKV"
            "video/webm" -> "WEBM"
            "video/3gpp" -> "3GP"
            "video/avi", "video/x-msvideo", "video/msvideo" -> "AVI"
            "video/quicktime" -> "MOV"
            "video/mp2t" -> "TS"
            "video/x-flv" -> "FLV"
            "video/x-ms-wmv" -> "WMV"
            else -> mimeType.substringAfter('/', "VIDEO").uppercase().take(8)
        }
    }

    fun isInsideHiddenFolder(folderPath: String?, folderName: String?): Boolean {
        if (!folderName.isNullOrBlank() && folderName.startsWith(".") && folderName != "." && folderName != "..") {
            return true
        }
        if (!folderPath.isNullOrBlank()) {
            val segments = folderPath.replace('\\', '/').split('/')
            for (seg in segments) {
                if (seg.startsWith(".") && seg != "." && seg != "..") {
                    return true
                }
            }
        }
        return false
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 MB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.1f GB", gb)
            mb >= 1.0 -> String.format("%.1f MB", mb)
            else -> String.format("%.0f KB", kb)
        }
    }
}
