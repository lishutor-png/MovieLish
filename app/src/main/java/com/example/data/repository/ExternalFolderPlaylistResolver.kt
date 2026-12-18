package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.MediaSource
import com.example.util.NaturalOrderComparator
import java.io.File
import java.util.Locale

data class ExternalFolderPlaylistResult(
    val playlist: List<MediaItemEntity>,
    val activeIndex: Int,
    val needsFolderPermission: Boolean,
    val initialFolderUriHint: Uri? = null,
    val folderDisplayName: String? = null
)

object ExternalFolderPlaylistResolver {

    private const val PREF_EXTERNAL_TREES = "movilish_external_folder_trees"
    private const val KEY_SAVED_TREE_URIS = "saved_tree_uris"

    fun savePersistedFolderTree(context: Context, treeUri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {}

        val prefs = context.getSharedPreferences(PREF_EXTERNAL_TREES, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_SAVED_TREE_URIS, emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add(treeUri.toString())
        prefs.edit().putStringSet(KEY_SAVED_TREE_URIS, existing).apply()
    }

    fun getSavedFolderTrees(context: Context): List<Uri> {
        val uris = LinkedHashSet<String>()
        try {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .forEach { uris.add(it.uri.toString()) }
        } catch (_: Exception) {}

        val prefs = context.getSharedPreferences(PREF_EXTERNAL_TREES, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY_SAVED_TREE_URIS, emptySet())?.let { uris.addAll(it) }

        return uris.mapNotNull {
            try {
                Uri.parse(it)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun buildPlaylistFromSafTree(
        context: Context,
        treeUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long
    ): ExternalFolderPlaylistResult {
        val siblings = scanDocumentTreeFolder(context, treeUri, openedMedia, openedDisplayName, openedSizeBytes)
        return finalizePlaylist(
            candidates = siblings,
            openedMedia = openedMedia,
            needsFolderPermission = false,
            initialFolderUriHint = treeUri,
            folderDisplayName = DocumentFile.fromTreeUri(context, treeUri)?.name ?: openedMedia.folderName
        )
    }

    fun resolvePlaylist(
        context: Context,
        openedUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long,
        cachedLibraryMedia: List<MediaItemEntity> = emptyList()
    ): ExternalFolderPlaylistResult {
        val scheme = openedUri.scheme?.lowercase(Locale.ROOT)
        val folderHintUri = buildInitialFolderUriHint(openedUri)

        // 1. Direct file:// parent directory listing (works for File Manager file:// & accessible local paths)
        if (scheme == ContentResolver.SCHEME_FILE && !openedUri.path.isNullOrBlank()) {
            val file = File(openedUri.path!!)
            val parentDir = file.parentFile
            if (parentDir != null && parentDir.exists() && parentDir.isDirectory && parentDir.canRead()) {
                val items = scanPhysicalDirectory(parentDir, openedMedia)
                if (items.isNotEmpty()) {
                    return finalizePlaylist(
                        candidates = items,
                        openedMedia = openedMedia,
                        needsFolderPermission = false,
                        initialFolderUriHint = folderHintUri,
                        folderDisplayName = parentDir.name
                    )
                }
            }
        }

        // 2. Check already-persisted SAF folder trees (Internal Storage or SD Card granted via ACTION_OPEN_DOCUMENT_TREE)
        val savedTrees = getSavedFolderTrees(context)
        for (treeUri in savedTrees) {
            val docTree = try {
                DocumentFile.fromTreeUri(context, treeUri)
            } catch (_: Exception) {
                null
            }
            if (docTree != null && docTree.exists()) {
                val matchedFolder = findMatchingFolderInTree(
                    context = context,
                    treeUri = treeUri,
                    rootDoc = docTree,
                    openedUri = openedUri,
                    openedDisplayName = openedDisplayName,
                    openedSizeBytes = openedSizeBytes
                )
                if (matchedFolder != null) {
                    val treeSiblings = scanDocumentFolder(
                        folderDoc = matchedFolder,
                        openedMedia = openedMedia,
                        openedDisplayName = openedDisplayName,
                        openedSizeBytes = openedSizeBytes
                    )
                    if (treeSiblings.size > 1) {
                        return finalizePlaylist(
                            candidates = treeSiblings,
                            openedMedia = openedMedia,
                            needsFolderPermission = false,
                            initialFolderUriHint = treeUri,
                            folderDisplayName = matchedFolder.name
                        )
                    }
                }
            }

            // Physical fallback if tree points to a readable directory on internal/SD volume
            val physicalDir = resolvePhysicalDirFromUri(treeUri)
            if (physicalDir != null && physicalDir.canRead()) {
                val hasTarget = physicalDir.listFiles()?.any {
                    it.isFile && it.name.equals(openedDisplayName, ignoreCase = true)
                } == true
                if (hasTarget) {
                    val items = scanPhysicalDirectory(physicalDir, openedMedia)
                    if (items.size > 1) {
                        return finalizePlaylist(
                            candidates = items,
                            openedMedia = openedMedia,
                            needsFolderPermission = false,
                            initialFolderUriHint = treeUri,
                            folderDisplayName = physicalDir.name
                        )
                    }
                }
            }
        }

        // 3. Physical directory resolution directly from externalstorage.documents content:// URI if readable
        val directPhysicalFile = resolvePhysicalFileFromDocumentUri(context, openedUri)
        if (directPhysicalFile != null) {
            val parentDir = directPhysicalFile.parentFile
            if (parentDir != null && parentDir.exists() && parentDir.isDirectory && parentDir.canRead()) {
                val items = scanPhysicalDirectory(parentDir, openedMedia)
                if (items.size > 1) {
                    return finalizePlaylist(
                        candidates = items,
                        openedMedia = openedMedia,
                        needsFolderPermission = false,
                        initialFolderUriHint = folderHintUri,
                        folderDisplayName = parentDir.name
                    )
                }
            }
        }

        // 4. MediaStore bucket query (works for MediaStore content:// URIs & File Managers indexing storage via MediaStore)
        if (scheme == ContentResolver.SCHEME_CONTENT) {
            val mediaStoreSiblings = queryMediaStoreFolderSiblings(
                context = context,
                openedUri = openedUri,
                openedMedia = openedMedia,
                openedDisplayName = openedDisplayName,
                openedSizeBytes = openedSizeBytes
            )
            if (mediaStoreSiblings.size > 1) {
                return finalizePlaylist(
                    candidates = mediaStoreSiblings,
                    openedMedia = openedMedia,
                    needsFolderPermission = false,
                    initialFolderUriHint = folderHintUri,
                    folderDisplayName = mediaStoreSiblings.firstOrNull()?.folderName
                )
            }
        }

        // 5. Fallback lookup against already-scanned in-memory library items
        val matchingCached = cachedLibraryMedia.find {
            it.fileUri == openedUri.toString() ||
                (!openedDisplayName.isBlank() && it.fileUri.endsWith("/$openedDisplayName", ignoreCase = true))
        }
        if (matchingCached != null) {
            val cachedSiblings = if (!matchingCached.folderPath.isNullOrBlank()) {
                cachedLibraryMedia.filter { it.folderPath == matchingCached.folderPath }
            } else {
                cachedLibraryMedia.filter { it.folderName == matchingCached.folderName }
            }
            if (cachedSiblings.size > 1) {
                return finalizePlaylist(
                    candidates = cachedSiblings,
                    openedMedia = openedMedia,
                    needsFolderPermission = false,
                    initialFolderUriHint = folderHintUri,
                    folderDisplayName = matchingCached.folderName
                )
            }
        }

        // Single URI permission only — keep active playback running and allow optional SAF folder permission grant
        return finalizePlaylist(
            candidates = listOf(openedMedia),
            openedMedia = openedMedia,
            needsFolderPermission = scheme == ContentResolver.SCHEME_CONTENT,
            initialFolderUriHint = folderHintUri,
            folderDisplayName = openedMedia.folderName
        )
    }

    private fun finalizePlaylist(
        candidates: List<MediaItemEntity>,
        openedMedia: MediaItemEntity,
        needsFolderPermission: Boolean,
        initialFolderUriHint: Uri?,
        folderDisplayName: String?
    ): ExternalFolderPlaylistResult {
        val openedFileName = extractFileName(openedMedia.fileUri)
        val deduped = mutableListOf<MediaItemEntity>()
        val seenKeys = mutableSetOf<String>()
        var insertedActive = false

        for (item in candidates) {
            val itemFileName = extractFileName(item.fileUri)
            val isSameActive = item.id == openedMedia.id ||
                item.fileUri == openedMedia.fileUri ||
                (openedFileName.isNotBlank() &&
                    itemFileName.equals(openedFileName, ignoreCase = true) &&
                    (openedMedia.fileSizeFormatted == "0 MB" || item.fileSizeFormatted == openedMedia.fileSizeFormatted))

            val chosen = if (isSameActive) {
                insertedActive = true
                openedMedia
            } else {
                item
            }
            val key = chosen.fileUri.ifBlank { chosen.id }
            if (seenKeys.add(key)) {
                deduped.add(chosen)
            }
        }

        if (!insertedActive) {
            deduped.add(openedMedia)
        }

        val sorted = deduped.sortedWith { a, b ->
            val keyA = extractFileName(a.fileUri).ifBlank { a.title }
            val keyB = extractFileName(b.fileUri).ifBlank { b.title }
            NaturalOrderComparator.compare(keyA, keyB)
        }
        val activeIdx = sorted.indexOfFirst {
            it.id == openedMedia.id || it.fileUri == openedMedia.fileUri
        }.coerceAtLeast(0)

        return ExternalFolderPlaylistResult(
            playlist = sorted,
            activeIndex = activeIdx,
            needsFolderPermission = needsFolderPermission && sorted.size <= 1,
            initialFolderUriHint = initialFolderUriHint,
            folderDisplayName = folderDisplayName
        )
    }

    private fun scanPhysicalDirectory(
        dir: File,
        openedMedia: MediaItemEntity
    ): List<MediaItemEntity> {
        val files = dir.listFiles() ?: return emptyList()
        val results = mutableListOf<MediaItemEntity>()
        val openedPath = try {
            val u = Uri.parse(openedMedia.fileUri)
            if (u.scheme == "file" && u.path != null) File(u.path!!).canonicalPath else null
        } catch (_: Exception) {
            null
        }

        for (child in files) {
            if (!child.isFile || child.length() <= 0L) continue
            val ext = child.extension.lowercase(Locale.ROOT)
            if (ext !in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS) continue

            val canonical = try { child.canonicalPath } catch (_: Exception) { child.absolutePath }
            if (openedPath != null && canonical == openedPath) {
                results.add(openedMedia)
                continue
            }

            val meta = SmartMediaScanner.parseFilename(child.name)
            results.add(
                MediaItemEntity(
                    id = "ext_dir_${canonical.hashCode()}",
                    title = meta.title,
                    mediaType = meta.mediaType,
                    seriesName = meta.seriesName,
                    seasonNumber = meta.seasonNumber,
                    episodeNumber = meta.episodeNumber,
                    episodeTitle = meta.episodeTitle,
                    fileUri = Uri.fromFile(child).toString(),
                    format = meta.format,
                    durationMs = 0L,
                    mediaSource = MediaSource.LOCAL,
                    isOfflineAvailable = true,
                    releaseYear = meta.releaseYear,
                    fileSizeFormatted = SmartMediaScanner.formatFileSize(child.length()),
                    dateAdded = child.lastModified(),
                    folderName = dir.name,
                    folderPath = dir.absolutePath
                )
            )
        }
        return results
    }

    private fun scanDocumentTreeFolder(
        context: Context,
        treeUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long
    ): List<MediaItemEntity> {
        val rootDoc = try {
            DocumentFile.fromTreeUri(context, treeUri)
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        return scanDocumentFolder(rootDoc, openedMedia, openedDisplayName, openedSizeBytes)
    }

    private fun scanDocumentFolder(
        folderDoc: DocumentFile,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long
    ): List<MediaItemEntity> {
        val children = try {
            folderDoc.listFiles()
        } catch (_: Exception) {
            return emptyList()
        }
        val items = mutableListOf<MediaItemEntity>()
        val folderTitle = folderDoc.name ?: "Folder"
        val openedUriStr = openedMedia.fileUri

        for (doc in children) {
            if (!doc.isFile) continue
            val name = doc.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mimeOk = doc.type?.startsWith("video/") == true || doc.type == "application/x-matroska"
            if (!mimeOk && ext !in SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS) continue

            val isSameActive = doc.uri.toString() == openedUriStr ||
                (name.equals(openedDisplayName, ignoreCase = true) &&
                    (openedSizeBytes <= 0L || doc.length() == openedSizeBytes))
            if (isSameActive) {
                items.add(openedMedia)
                continue
            }

            val meta = SmartMediaScanner.parseFilename(name)
            items.add(
                MediaItemEntity(
                    id = "ext_saf_${doc.uri.toString().hashCode()}",
                    title = meta.title,
                    mediaType = meta.mediaType,
                    seriesName = meta.seriesName,
                    seasonNumber = meta.seasonNumber,
                    episodeNumber = meta.episodeNumber,
                    episodeTitle = meta.episodeTitle,
                    fileUri = doc.uri.toString(),
                    format = meta.format,
                    durationMs = 0L,
                    mediaSource = MediaSource.LOCAL,
                    isOfflineAvailable = true,
                    releaseYear = meta.releaseYear,
                    fileSizeFormatted = SmartMediaScanner.formatFileSize(doc.length()),
                    dateAdded = doc.lastModified(),
                    folderName = folderTitle,
                    folderPath = null
                )
            )
        }
        return items
    }

    private fun findMatchingFolderInTree(
        context: Context,
        treeUri: Uri,
        rootDoc: DocumentFile,
        openedUri: Uri,
        openedDisplayName: String,
        openedSizeBytes: Long
    ): DocumentFile? {
        // Direct match on tree root
        val rootFiles = try {
            rootDoc.listFiles()
        } catch (_: Exception) {
            return null
        }
        val foundInRoot = rootFiles.any { doc ->
            doc.isFile && (doc.uri == openedUri ||
                (doc.name.equals(openedDisplayName, ignoreCase = true) &&
                    (openedSizeBytes <= 0L || doc.length() == openedSizeBytes)))
        }
        if (foundInRoot) return rootDoc

        // If externalstorage document URI specifies subfolder path inside a broader persisted tree
        try {
            if (DocumentsContract.isDocumentUri(context, openedUri) &&
                openedUri.authority == "com.android.externalstorage.documents"
            ) {
                val docId = DocumentsContract.getDocumentId(openedUri)
                val treeId = DocumentsContract.getTreeDocumentId(treeUri)
                if (docId.startsWith(treeId) && docId.contains('/')) {
                    val parentDocId = docId.substringBeforeLast('/')
                    val relativeFromTree = parentDocId.removePrefix(treeId).trimStart('/')
                    var cursorDoc: DocumentFile? = rootDoc
                    if (relativeFromTree.isNotBlank()) {
                        for (segment in relativeFromTree.split('/')) {
                            cursorDoc = cursorDoc?.findFile(segment)
                            if (cursorDoc == null) break
                        }
                    }
                    if (cursorDoc != null && cursorDoc.isDirectory) {
                        return cursorDoc
                    }
                }
            }
        } catch (_: Exception) {}

        return null
    }

    private fun queryMediaStoreFolderSiblings(
        context: Context,
        openedUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long
    ): List<MediaItemEntity> {
        val resolver = context.contentResolver
        var targetBucketId: String? = null
        var targetFolderName: String? = null
        var targetFolderPath: String? = null

        val probeProjection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        )

        // Attempt A: Direct query on openedUri if it's already a MediaStore URI
        if (openedUri.authority == MediaStore.AUTHORITY || openedUri.toString().startsWith("content://media/")) {
            try {
                resolver.query(openedUri, probeProjection, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val bCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                        val bnCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                        val dCol = c.getColumnIndex(MediaStore.Video.Media.DATA)
                        if (bCol != -1) targetBucketId = c.getString(bCol)
                        if (bnCol != -1) targetFolderName = c.getString(bnCol)
                        if (dCol != -1) {
                            val dataPath = c.getString(dCol)
                            if (!dataPath.isNullOrBlank()) {
                                targetFolderPath = File(dataPath).parent
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        // Attempt B: Match by DISPLAY_NAME (+ optional SIZE) in MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        if (targetBucketId.isNullOrBlank() && openedDisplayName.isNotBlank()) {
            try {
                val selection = if (openedSizeBytes > 0L) {
                    "${MediaStore.Video.Media.DISPLAY_NAME} = ? AND ${MediaStore.Video.Media.SIZE} = ?"
                } else {
                    "${MediaStore.Video.Media.DISPLAY_NAME} = ?"
                }
                val args = if (openedSizeBytes > 0L) {
                    arrayOf(openedDisplayName, openedSizeBytes.toString())
                } else {
                    arrayOf(openedDisplayName)
                }
                resolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    probeProjection,
                    selection,
                    args,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val bCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                        val bnCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                        val dCol = c.getColumnIndex(MediaStore.Video.Media.DATA)
                        if (bCol != -1) targetBucketId = c.getString(bCol)
                        if (bnCol != -1) targetFolderName = c.getString(bnCol)
                        if (dCol != -1) {
                            val dataPath = c.getString(dCol)
                            if (!dataPath.isNullOrBlank()) {
                                targetFolderPath = File(dataPath).parent
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        if (targetBucketId.isNullOrBlank()) return emptyList()

        val siblings = mutableListOf<MediaItemEntity>()
        val listProjection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        )

        try {
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                listProjection,
                "${MediaStore.Video.Media.BUCKET_ID} = ?",
                arrayOf(targetBucketId),
                null
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val bnCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val dataCol = c.getColumnIndex(MediaStore.Video.Media.DATA)

                while (c.moveToNext()) {
                    val msId = c.getLong(idCol)
                    val dispName = c.getString(nameCol) ?: continue
                    val durMs = c.getLong(durCol)
                    val szBytes = c.getLong(sizeCol)
                    val dateAdded = c.getLong(dateCol) * 1000L
                    val bn = if (bnCol != -1) c.getString(bnCol) else targetFolderName
                    val dataPath = if (dataCol != -1) c.getString(dataCol) else null

                    val msUri = Uri.withAppendedPath(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        msId.toString()
                    ).toString()

                    val isSameActive = msUri == openedUri.toString() ||
                        (dispName.equals(openedDisplayName, ignoreCase = true) &&
                            (openedSizeBytes <= 0L || szBytes == openedSizeBytes))
                    if (isSameActive) {
                        siblings.add(openedMedia)
                        continue
                    }

                    val meta = SmartMediaScanner.parseFilename(dispName)
                    siblings.add(
                        MediaItemEntity(
                            id = "ext_ms_$msId",
                            title = meta.title,
                            mediaType = meta.mediaType,
                            seriesName = meta.seriesName,
                            seasonNumber = meta.seasonNumber,
                            episodeNumber = meta.episodeNumber,
                            episodeTitle = meta.episodeTitle,
                            fileUri = msUri,
                            format = meta.format,
                            durationMs = durMs,
                            mediaSource = MediaSource.LOCAL,
                            isOfflineAvailable = true,
                            releaseYear = meta.releaseYear,
                            fileSizeFormatted = SmartMediaScanner.formatFileSize(szBytes),
                            dateAdded = dateAdded,
                            folderName = bn ?: targetFolderName ?: "Folder",
                            folderPath = dataPath?.let { File(it).parent } ?: targetFolderPath
                        )
                    )
                }
            }
        } catch (_: Exception) {}

        return siblings
    }

    private fun buildInitialFolderUriHint(openedUri: Uri): Uri? {
        return try {
            if (openedUri.authority == "com.android.externalstorage.documents") {
                val decoded = Uri.decode(openedUri.toString())
                val docIdx = decoded.indexOf("/document/")
                if (docIdx != -1) {
                    val docId = decoded.substring(docIdx + "/document/".length)
                    val parentId = if (docId.contains('/')) docId.substringBeforeLast('/') else docId.substringBefore(':') + ":"
                    Uri.parse("content://com.android.externalstorage.documents/document/${Uri.encode(parentId)}")
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun resolvePhysicalFileFromDocumentUri(context: Context, uri: Uri): File? {
        return try {
            if (uri.authority == "com.android.externalstorage.documents" &&
                DocumentsContract.isDocumentUri(context, uri)
            ) {
                val docId = DocumentsContract.getDocumentId(uri)
                val colon = docId.indexOf(':')
                if (colon != -1) {
                    val volume = docId.substring(0, colon)
                    val rel = docId.substring(colon + 1).trimStart('/')
                    val base = if (volume.equals("primary", ignoreCase = true)) {
                        Environment.getExternalStorageDirectory()
                    } else {
                        File("/storage/$volume")
                    }
                    val f = if (rel.isBlank()) base else File(base, rel)
                    if (f.exists() && f.isFile) f else null
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun resolvePhysicalDirFromUri(uri: Uri): File? {
        return try {
            val decoded = Uri.decode(uri.toString())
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
                    if (candidate.exists() && candidate.isDirectory) candidate else null
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun extractFileName(fileUri: String): String {
        return try {
            val parsed = Uri.parse(fileUri)
            val decoded = Uri.decode(parsed.lastPathSegment ?: fileUri)
            decoded.substringAfterLast('/')
        } catch (_: Exception) {
            fileUri.substringAfterLast('/')
        }
    }
}
