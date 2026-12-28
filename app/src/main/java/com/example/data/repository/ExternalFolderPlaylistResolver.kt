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
import com.example.util.MediaSorter
import com.example.util.NaturalOrderComparator
import com.example.util.VideoSortOrder
import java.io.File
import java.io.FileInputStream
import java.util.Locale

data class ExternalFolderPlaylistResult(
    val playlist: List<MediaItemEntity>,
    val activeIndex: Int,
    val needsFolderPermission: Boolean,
    val initialFolderUriHint: Uri? = null,
    val folderDisplayName: String? = null,
    val matchedInGrantedTree: Boolean = false
)

object ExternalFolderPlaylistResolver {

    private const val PREF_EXTERNAL_TREES = "movilish_external_folder_trees"
    private const val KEY_SAVED_TREE_URIS = "saved_tree_uris"
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    private val EXTRA_VIDEO_EXTENSIONS = setOf(
        "vob", "ogv", "divx", "rmvb", "asf"
    )

    private val ALL_SUPPORTED_VIDEO_EXTENSIONS: Set<String> by lazy {
        SmartMediaScanner.SUPPORTED_VIDEO_EXTENSIONS + EXTRA_VIDEO_EXTENSIONS
    }

    private val COMMON_FILE_PROVIDER_ROOT_PREFIXES = listOf(
        "external_files/",
        "external_storage/",
        "external_path/",
        "external/",
        "ext_files/",
        "files/",
        "raw/",
        "root/"
    )

    private val SKIPPED_SCAN_SUBPATHS = setOf(
        "android/data",
        "android/obb"
    )

    fun savePersistedFolderTree(context: Context, treeUri: Uri) {
        try {
            val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, rwFlags)
        } catch (_: Exception) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
        }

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

        // Also reuse user-granted hidden folder tree URI if already granted
        try {
            com.example.data.vault.HiddenVaultManager.getSavedFolderUri(context)?.let {
                uris.add(it.toString())
            }
        } catch (_: Exception) {}

        return uris.mapNotNull {
            try {
                Uri.parse(it)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun isFileActuallyReadable(file: File): Boolean {
        if (!file.exists() || !file.isFile) return false
        return try {
            FileInputStream(file).use { true }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Resolves an unreadable file:// URI (e.g. a dot-prefixed hidden folder under Android 11+ Scoped Storage)
     * to a playable SAF DocumentFile URI if any persisted SAF tree already grants access to that file.
     */
    fun resolveReadableFileFromSavedTrees(
        context: Context,
        fileUri: Uri,
        displayName: String = "",
        sizeBytes: Long = 0L
    ): Uri? {
        val targetName = displayName.ifBlank { extractFileName(fileUri.toString()) }
        val relPath = extractRelativeFilePath(context, fileUri)
        val savedTrees = getSavedFolderTrees(context)
        for (treeUri in savedTrees) {
            val docTree = try {
                DocumentFile.fromTreeUri(context, treeUri)
            } catch (_: Exception) {
                null
            } ?: continue
            if (!docTree.exists()) continue

            // Fast exact match by relative path inside the granted tree
            if (!relPath.isNullOrBlank()) {
                val exactDoc = findDocumentByRelativePath(context, treeUri, docTree, relPath)
                if (exactDoc != null && exactDoc.isFile && exactDoc.canRead()) {
                    return exactDoc.uri
                }
            }

            // Fallback match by folder hint + filename
            val matchedFolder = findMatchingFolderInTree(
                context = context,
                treeUri = treeUri,
                rootDoc = docTree,
                openedUri = fileUri,
                openedDisplayName = targetName,
                openedSizeBytes = sizeBytes
            ) ?: continue
            val matchedFile = try {
                matchedFolder.listFiles().firstOrNull { doc ->
                    doc.isFile &&
                        doc.name.equals(targetName, ignoreCase = true) &&
                        (sizeBytes <= 0L || doc.length() <= 0L || doc.length() == sizeBytes)
                }
            } catch (_: Exception) {
                null
            }
            if (matchedFile != null && matchedFile.canRead()) {
                return matchedFile.uri
            }
        }
        return null
    }

    /**
     * Resolves a physical filesystem path (without requiring FileInputStream readability)
     * from file://, absolute paths, externalstorage.documents, third-party FileProvider URIs,
     * or MediaStore DATA. Used by delete and rename operations on regular & dot-prefixed folders.
     */
    fun resolvePhysicalPathForUri(context: Context, uri: Uri): String? {
        return try {
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val extRoot = Environment.getExternalStorageDirectory()
            val storageBase = File("/storage")

            if (scheme == ContentResolver.SCHEME_FILE) {
                val p = uri.path ?: return null
                return File(p).absolutePath
            }
            if (scheme.isNullOrBlank() && uri.toString().startsWith("/")) {
                return File(uri.toString()).absolutePath
            }

            if (uri.authority == EXTERNAL_STORAGE_AUTHORITY) {
                val docId = if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.getDocumentId(uri)
                } else {
                    val decoded = Uri.decode(uri.toString())
                    val docIdx = decoded.indexOf("/document/")
                    if (docIdx != -1) decoded.substring(docIdx + "/document/".length) else null
                }
                if (!docId.isNullOrBlank()) {
                    val colon = docId.indexOf(':')
                    if (colon != -1) {
                        val volume = docId.substring(0, colon)
                        val rel = docId.substring(colon + 1).trimStart('/')
                        if (isSafeRelativePath(rel)) {
                            val base = if (volume.equals("primary", ignoreCase = true)) {
                                extRoot
                            } else {
                                File("/storage/$volume")
                            }
                            val f = if (rel.isBlank()) base else File(base, rel)
                            if (isWithinStorageRoot(f, base)) return f.absolutePath
                        }
                    }
                }
            }

            // Third-party FileProvider content:// paths
            if (scheme == ContentResolver.SCHEME_CONTENT && uri.authority != MediaStore.AUTHORITY) {
                val rel = extractRelativeFilePath(context, uri)
                if (!rel.isNullOrBlank() && isSafeRelativePath(rel)) {
                    val candidate = File(extRoot, rel)
                    if (isWithinStorageRoot(candidate, extRoot) && candidate.exists()) {
                        return candidate.absolutePath
                    }
                }
                val decodedPath = Uri.decode(uri.path ?: "").replace('\\', '/')
                val storageIdx = decodedPath.indexOf("/storage/")
                if (storageIdx != -1) {
                    val candidate = File(decodedPath.substring(storageIdx))
                    if (isWithinStorageRoot(candidate, storageBase) && candidate.exists()) {
                        return candidate.absolutePath
                    }
                }
            }

            // MediaStore DATA fallback
            if (scheme == ContentResolver.SCHEME_CONTENT) {
                try {
                    context.contentResolver.query(
                        uri,
                        arrayOf(MediaStore.Video.Media.DATA),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                            if (idx != -1) {
                                val path = cursor.getString(idx)
                                if (!path.isNullOrBlank()) return path
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Finds a matching DocumentFile URI inside any persisted SAF tree (from Akses Folder or Hidden Vault)
     * so delete/rename can execute via SAF even when the video was opened from a read-only Explorer URI.
     */
    fun resolveDocumentUriFromSavedTrees(context: Context, item: MediaItemEntity): Uri? {
        val uri = try {
            Uri.parse(item.fileUri)
        } catch (_: Exception) {
            return null
        }
        val displayName = buildCandidateDisplayName(item, uri)
        val expectedBytes = MediaSorter.parseSizeToBytes(item.fileSizeFormatted)
        val relPath = extractRelativeFilePath(context, uri)
            ?: item.folderPath?.let { fp ->
                val extRoot = Environment.getExternalStorageDirectory().absolutePath.replace('\\', '/').trimEnd('/')
                stripStorageRootPrefix("${fp.replace('\\', '/').trimEnd('/')}/$displayName", extRoot)
            }

        val savedTrees = getSavedFolderTrees(context)
        for (treeUri in savedTrees) {
            val docTree = try {
                DocumentFile.fromTreeUri(context, treeUri)
            } catch (_: Exception) {
                null
            } ?: continue
            if (!docTree.exists()) continue

            if (!relPath.isNullOrBlank()) {
                val exact = findDocumentByRelativePath(context, treeUri, docTree, relPath)
                if (exact != null && exact.exists() && exact.isFile) {
                    return exact.uri
                }
            }

            val matchedFolder = findMatchingFolderInTree(
                context = context,
                treeUri = treeUri,
                rootDoc = docTree,
                openedUri = uri,
                openedDisplayName = displayName,
                openedSizeBytes = expectedBytes
            ) ?: continue
            val matchedFile = try {
                matchedFolder.listFiles().firstOrNull { doc ->
                    doc.isFile && (
                        doc.uri == uri ||
                            doc.name.equals(displayName, ignoreCase = true) ||
                            doc.name?.substringBeforeLast('.').equals(item.title, ignoreCase = true)
                        )
                }
            } catch (_: Exception) {
                null
            }
            if (matchedFile != null && matchedFile.exists()) {
                return matchedFile.uri
            }
        }
        return null
    }

    private fun buildCandidateDisplayName(item: MediaItemEntity, uri: Uri): String {
        val fromUri = extractFileName(uri.toString())
        if (fromUri.contains('.') && !fromUri.startsWith("content:")) return fromUri
        val ext = item.format.lowercase(Locale.ROOT).removePrefix(".").takeIf { it.isNotBlank() && it.length <= 5 }
        return if (ext != null && !item.title.endsWith(".$ext", ignoreCase = true)) {
            "${item.title}.$ext"
        } else {
            item.title.ifBlank { fromUri }
        }
    }

    fun buildPlaylistFromSafTree(
        context: Context,
        treeUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long,
        openedUri: Uri? = null,
        sortOrder: VideoSortOrder = VideoSortOrder.NAME_ASC
    ): ExternalFolderPlaylistResult {
        val effectiveOpenedUri = openedUri ?: try {
            Uri.parse(openedMedia.fileUri)
        } catch (_: Exception) {
            null
        }
        val rootDoc = try {
            DocumentFile.fromTreeUri(context, treeUri)
        } catch (_: Exception) {
            null
        }

        if (rootDoc != null && rootDoc.exists()) {
            val matchedFolder = if (effectiveOpenedUri != null) {
                findMatchingFolderInTree(
                    context = context,
                    treeUri = treeUri,
                    rootDoc = rootDoc,
                    openedUri = effectiveOpenedUri,
                    openedDisplayName = openedDisplayName,
                    openedSizeBytes = openedSizeBytes
                )
            } else null

            val targetFolder = matchedFolder ?: rootDoc
            val scan = scanDocumentFolder(
                folderDoc = targetFolder,
                openedMedia = openedMedia,
                openedDisplayName = openedDisplayName,
                openedSizeBytes = openedSizeBytes
            )
            val foundActiveInTree = matchedFolder != null || scan.matchedActive
            val activeItem = scan.matchedActiveItem ?: openedMedia
            return finalizePlaylist(
                candidates = scan.items,
                openedMedia = activeItem,
                openedDisplayName = openedDisplayName,
                openedSizeBytes = openedSizeBytes,
                needsFolderPermission = !foundActiveInTree && scan.items.size <= 1,
                initialFolderUriHint = treeUri,
                folderDisplayName = targetFolder.name ?: openedMedia.folderName,
                matchedInGrantedTree = foundActiveInTree,
                sortOrder = sortOrder
            )
        }

        // Physical fallback only when tree URI maps to a truly readable directory
        val physicalDir = resolvePhysicalDirFromUri(treeUri)
        if (physicalDir != null && physicalDir.canRead()) {
            val matchedPhysicalDir = findPhysicalParentDirRecursively(
                rootDir = physicalDir,
                targetName = openedDisplayName,
                maxDepth = 5
            ) ?: physicalDir
            val physScan = scanPhysicalDirectory(matchedPhysicalDir, openedMedia, openedDisplayName)
            if (physScan.items.isNotEmpty() && !physScan.hasUnreadableSiblings) {
                return finalizePlaylist(
                    candidates = physScan.items,
                    openedMedia = openedMedia,
                    openedDisplayName = openedDisplayName,
                    openedSizeBytes = openedSizeBytes,
                    needsFolderPermission = false,
                    initialFolderUriHint = treeUri,
                    folderDisplayName = matchedPhysicalDir.name,
                    matchedInGrantedTree = true,
                    sortOrder = sortOrder
                )
            }
        }

        return finalizePlaylist(
            candidates = listOf(openedMedia),
            openedMedia = openedMedia,
            openedDisplayName = openedDisplayName,
            openedSizeBytes = openedSizeBytes,
            needsFolderPermission = true,
            initialFolderUriHint = treeUri,
            folderDisplayName = openedMedia.folderName,
            matchedInGrantedTree = false,
            sortOrder = sortOrder
        )
    }

    fun resolvePlaylist(
        context: Context,
        openedUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long,
        cachedLibraryMedia: List<MediaItemEntity> = emptyList(),
        sortOrder: VideoSortOrder = VideoSortOrder.NAME_ASC
    ): ExternalFolderPlaylistResult {
        val scheme = openedUri.scheme?.lowercase(Locale.ROOT)
        val folderHintUri = buildInitialFolderUriHint(context, openedUri)
        val extractedParentHint = extractRelativeParentFolderHint(context, openedUri)
        val baseOpenedMedia = if (
            !extractedParentHint.isNullOrBlank() &&
            (openedMedia.folderName.isNullOrBlank() || openedMedia.folderName == "File Manager")
        ) {
            openedMedia.copy(folderName = extractedParentHint.substringAfterLast('/'))
        } else {
            openedMedia
        }
        var sawUnreadablePhysicalSiblings = false

        // 1. Check already-persisted SAF folder trees FIRST when dealing with content:// URIs
        //    (or dot-prefixed hidden folders), because SAF URIs remain playable under Android 11+ Scoped Storage.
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
                    val scan = scanDocumentFolder(
                        folderDoc = matchedFolder,
                        openedMedia = baseOpenedMedia,
                        openedDisplayName = openedDisplayName,
                        openedSizeBytes = openedSizeBytes
                    )
                    if (scan.items.size > 1) {
                        val activeItem = scan.matchedActiveItem ?: baseOpenedMedia
                        return finalizePlaylist(
                            candidates = scan.items,
                            openedMedia = activeItem,
                            openedDisplayName = openedDisplayName,
                            openedSizeBytes = openedSizeBytes,
                            needsFolderPermission = false,
                            initialFolderUriHint = treeUri,
                            folderDisplayName = matchedFolder.name,
                            matchedInGrantedTree = true,
                            sortOrder = sortOrder
                        )
                    }
                }
            }
        }

        // 2. Direct file:// parent directory listing (works for File Manager file:// & readable hidden folders)
        if (scheme == ContentResolver.SCHEME_FILE && !openedUri.path.isNullOrBlank()) {
            val file = File(openedUri.path!!)
            val parentDir = file.parentFile
            if (parentDir != null && parentDir.exists() && parentDir.isDirectory && parentDir.canRead()) {
                val enrichedOpened = if (baseOpenedMedia.folderPath.isNullOrBlank()) {
                    baseOpenedMedia.copy(
                        folderName = parentDir.name,
                        folderPath = parentDir.absolutePath
                    )
                } else baseOpenedMedia
                val physScan = scanPhysicalDirectory(parentDir, enrichedOpened, openedDisplayName)
                if (physScan.hasUnreadableSiblings) {
                    sawUnreadablePhysicalSiblings = true
                } else if (physScan.items.isNotEmpty()) {
                    return finalizePlaylist(
                        candidates = physScan.items,
                        openedMedia = enrichedOpened,
                        openedDisplayName = openedDisplayName,
                        openedSizeBytes = openedSizeBytes,
                        needsFolderPermission = false,
                        initialFolderUriHint = folderHintUri,
                        folderDisplayName = parentDir.name,
                        sortOrder = sortOrder
                    )
                }
            }
        }

        // 3. Physical directory resolution from externalstorage.documents, FileProvider content:// paths, or MediaStore DATA
        //    Works for dot-prefixed hidden folders (e.g., .folder, .film.series, .video_collection) when actually readable.
        val directPhysicalFile = resolvePhysicalFileFromDocumentUri(context, openedUri)
            ?: resolvePhysicalFileFromContentProviderUri(openedUri)
            ?: resolvePhysicalFileFromMediaStoreData(context, openedUri)
        if (directPhysicalFile != null) {
            val parentDir = directPhysicalFile.parentFile
            if (parentDir != null && parentDir.exists() && parentDir.isDirectory && parentDir.canRead()) {
                val enrichedOpened = if (baseOpenedMedia.folderPath.isNullOrBlank()) {
                    baseOpenedMedia.copy(
                        folderName = parentDir.name,
                        folderPath = parentDir.absolutePath
                    )
                } else baseOpenedMedia
                val physScan = scanPhysicalDirectory(parentDir, enrichedOpened, openedDisplayName)
                if (physScan.hasUnreadableSiblings) {
                    sawUnreadablePhysicalSiblings = true
                } else if (physScan.items.size > 1 || (physScan.items.isNotEmpty() && !sawUnreadablePhysicalSiblings)) {
                    return finalizePlaylist(
                        candidates = physScan.items,
                        openedMedia = enrichedOpened,
                        openedDisplayName = openedDisplayName,
                        openedSizeBytes = openedSizeBytes,
                        needsFolderPermission = false,
                        initialFolderUriHint = folderHintUri,
                        folderDisplayName = parentDir.name,
                        sortOrder = sortOrder
                    )
                }
            }
        }

        // 4. Physical fallback inside persisted tree URIs (only when files are genuinely readable via FileInputStream)
        for (treeUri in savedTrees) {
            val physicalDir = resolvePhysicalDirFromUri(treeUri)
            if (physicalDir != null && physicalDir.canRead()) {
                val matchedPhysicalDir = findPhysicalParentDirRecursively(
                    rootDir = physicalDir,
                    targetName = openedDisplayName,
                    maxDepth = 5
                )
                if (matchedPhysicalDir != null && matchedPhysicalDir.canRead()) {
                    val physScan = scanPhysicalDirectory(matchedPhysicalDir, baseOpenedMedia, openedDisplayName)
                    if (physScan.hasUnreadableSiblings) {
                        sawUnreadablePhysicalSiblings = true
                    } else if (physScan.items.size > 1) {
                        return finalizePlaylist(
                            candidates = physScan.items,
                            openedMedia = baseOpenedMedia.copy(
                                folderName = matchedPhysicalDir.name,
                                folderPath = matchedPhysicalDir.absolutePath
                            ),
                            openedDisplayName = openedDisplayName,
                            openedSizeBytes = openedSizeBytes,
                            needsFolderPermission = false,
                            initialFolderUriHint = treeUri,
                            folderDisplayName = matchedPhysicalDir.name,
                            sortOrder = sortOrder
                        )
                    }
                }
            }
        }

        // 5. MediaStore bucket query (works for MediaStore content:// URIs & non-hidden indexed folders)
        if (scheme == ContentResolver.SCHEME_CONTENT && !isDotHiddenHint(extractedParentHint)) {
            val mediaStoreSiblings = queryMediaStoreFolderSiblings(
                context = context,
                openedUri = openedUri,
                openedMedia = baseOpenedMedia,
                openedDisplayName = openedDisplayName,
                openedSizeBytes = openedSizeBytes,
                expectedFolderName = extractedParentHint?.substringAfterLast('/')
            )
            if (mediaStoreSiblings.size > 1) {
                return finalizePlaylist(
                    candidates = mediaStoreSiblings,
                    openedMedia = baseOpenedMedia,
                    openedDisplayName = openedDisplayName,
                    openedSizeBytes = openedSizeBytes,
                    needsFolderPermission = false,
                    initialFolderUriHint = folderHintUri,
                    folderDisplayName = mediaStoreSiblings.firstOrNull()?.folderName,
                    sortOrder = sortOrder
                )
            }
        }

        // 6. Fallback lookup against already-scanned in-memory library items
        val matchingCached = cachedLibraryMedia.find {
            it.fileUri == openedUri.toString() ||
                (!openedDisplayName.isBlank() &&
                    openedSizeBytes > 0L &&
                    it.fileUri.endsWith("/$openedDisplayName", ignoreCase = true))
        }
        if (matchingCached != null && !isDotHiddenHint(extractedParentHint)) {
            val cachedSiblings = if (!matchingCached.folderPath.isNullOrBlank()) {
                cachedLibraryMedia.filter { it.folderPath == matchingCached.folderPath }
            } else {
                cachedLibraryMedia.filter { it.folderName == matchingCached.folderName }
            }
            if (cachedSiblings.size > 1) {
                return finalizePlaylist(
                    candidates = cachedSiblings,
                    openedMedia = baseOpenedMedia,
                    openedDisplayName = openedDisplayName,
                    openedSizeBytes = openedSizeBytes,
                    needsFolderPermission = false,
                    initialFolderUriHint = folderHintUri,
                    folderDisplayName = matchingCached.folderName,
                    sortOrder = sortOrder
                )
            }
        }

        // Single URI permission only (or Scoped Storage blocked direct reading of hidden folder siblings):
        // Keep active playback running and prompt user to grant SAF folder access once.
        val needsPerm = scheme == ContentResolver.SCHEME_CONTENT ||
            sawUnreadablePhysicalSiblings ||
            isDotHiddenHint(extractedParentHint)
        return finalizePlaylist(
            candidates = listOf(baseOpenedMedia),
            openedMedia = baseOpenedMedia,
            openedDisplayName = openedDisplayName,
            openedSizeBytes = openedSizeBytes,
            needsFolderPermission = needsPerm,
            initialFolderUriHint = folderHintUri,
            folderDisplayName = extractedParentHint?.substringAfterLast('/') ?: baseOpenedMedia.folderName,
            sortOrder = sortOrder
        )
    }

    private fun isDotHiddenHint(pathOrName: String?): Boolean {
        if (pathOrName.isNullOrBlank()) return false
        return pathOrName.replace('\\', '/')
            .split('/')
            .any { it.startsWith(".") && it != "." && it != ".." }
    }

    private fun finalizePlaylist(
        candidates: List<MediaItemEntity>,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long,
        needsFolderPermission: Boolean,
        initialFolderUriHint: Uri?,
        folderDisplayName: String?,
        matchedInGrantedTree: Boolean = false,
        sortOrder: VideoSortOrder = VideoSortOrder.NAME_ASC
    ): ExternalFolderPlaylistResult {
        val openedLogicalName = openedDisplayName.ifBlank { extractFileName(openedMedia.fileUri) }
        val deduped = mutableListOf<MediaItemEntity>()
        val seenKeys = mutableSetOf<String>()
        var insertedActive = false

        for (item in candidates) {
            val itemLogicalName = itemDisplayNameForSorting(item, openedMedia, openedLogicalName)
            val isSameActive = item.id == openedMedia.id ||
                item.fileUri == openedMedia.fileUri ||
                (openedLogicalName.isNotBlank() &&
                    itemLogicalName.equals(openedLogicalName, ignoreCase = true) &&
                    (openedSizeBytes <= 0L ||
                        openedMedia.fileSizeFormatted == "0 MB" ||
                        item.fileSizeFormatted == "0 MB" ||
                        item.fileSizeFormatted == openedMedia.fileSizeFormatted))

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

        val sorted = MediaSorter.sort(deduped, sortOrder) { item ->
            itemDisplayNameForSorting(item, openedMedia, openedLogicalName)
        }
        val activeIdx = sorted.indexOfFirst {
            it.id == openedMedia.id || it.fileUri == openedMedia.fileUri
        }.coerceAtLeast(0)

        return ExternalFolderPlaylistResult(
            playlist = sorted,
            activeIndex = activeIdx,
            needsFolderPermission = needsFolderPermission && sorted.size <= 1,
            initialFolderUriHint = initialFolderUriHint,
            folderDisplayName = folderDisplayName,
            matchedInGrantedTree = matchedInGrantedTree
        )
    }

    private fun itemDisplayNameForSorting(
        item: MediaItemEntity,
        openedMedia: MediaItemEntity,
        openedLogicalName: String
    ): String {
        if ((item.id == openedMedia.id || item.fileUri == openedMedia.fileUri) && openedLogicalName.isNotBlank()) {
            return openedLogicalName
        }
        val fromUri = extractFileName(item.fileUri)
        val hasExtension = fromUri.contains('.') && !fromUri.startsWith("content:")
        return if (hasExtension) fromUri else item.title.ifBlank { fromUri }
    }

    private data class PhysicalScanResult(
        val items: List<MediaItemEntity>,
        val hasUnreadableSiblings: Boolean
    )

    private fun scanPhysicalDirectory(
        dir: File,
        openedMedia: MediaItemEntity,
        openedDisplayName: String
    ): PhysicalScanResult {
        val files = try {
            dir.listFiles()
        } catch (_: Exception) {
            null
        } ?: return PhysicalScanResult(emptyList(), false)

        val results = mutableListOf<MediaItemEntity>()
        var hasUnreadableSiblings = false
        val openedPath = try {
            val u = Uri.parse(openedMedia.fileUri)
            if (u.scheme == ContentResolver.SCHEME_FILE && u.path != null) File(u.path!!).canonicalPath else null
        } catch (_: Exception) {
            null
        }

        for (child in files) {
            if (!child.isFile) continue
            val ext = child.extension.lowercase(Locale.ROOT)
            if (ext !in ALL_SUPPORTED_VIDEO_EXTENSIONS) continue

            val canonical = try { child.canonicalPath } catch (_: Exception) { child.absolutePath }
            val isActiveMatch = (openedPath != null && canonical == openedPath) ||
                (openedDisplayName.isNotBlank() && child.name.equals(openedDisplayName, ignoreCase = true))

            if (isActiveMatch) {
                results.add(openedMedia)
                continue
            }

            if (child.length() <= 0L) continue

            // Under Android 11+ Scoped Storage, dot-prefixed folders can list filenames without granting read access.
            // Never insert unplayable file:// URIs into the playlist; signal that SAF folder permission is needed.
            if (!isFileActuallyReadable(child)) {
                hasUnreadableSiblings = true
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
        return PhysicalScanResult(results, hasUnreadableSiblings)
    }

    private data class DocumentScanResult(
        val items: List<MediaItemEntity>,
        val matchedActive: Boolean,
        val matchedActiveItem: MediaItemEntity?
    )

    private fun scanDocumentFolder(
        folderDoc: DocumentFile,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long
    ): DocumentScanResult {
        val children = try {
            folderDoc.listFiles()
        } catch (_: Exception) {
            return DocumentScanResult(emptyList(), false, null)
        }
        val items = mutableListOf<MediaItemEntity>()
        val folderTitle = folderDoc.name ?: openedMedia.folderName ?: "Folder"
        val openedUriStr = openedMedia.fileUri
        val openedIsUnreadableFile = openedMedia.fileUri.startsWith("file://") && try {
            val p = Uri.parse(openedMedia.fileUri).path
            p != null && !isFileActuallyReadable(File(p))
        } catch (_: Exception) {
            true
        }
        var matchedActive = false
        var matchedActiveItem: MediaItemEntity? = null

        for (doc in children) {
            if (!doc.isFile) continue
            val name = doc.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mimeOk = doc.type?.startsWith("video/") == true || doc.type == "application/x-matroska"
            if (!mimeOk && ext !in ALL_SUPPORTED_VIDEO_EXTENSIONS) continue

            val isSameActive = doc.uri.toString() == openedUriStr ||
                (openedDisplayName.isNotBlank() &&
                    name.equals(openedDisplayName, ignoreCase = true) &&
                    (openedSizeBytes <= 0L || doc.length() <= 0L || doc.length() == openedSizeBytes))
            if (isSameActive) {
                matchedActive = true
                // Prefer the playable SAF DocumentFile URI if the incoming URI was an unreadable file:// path
                val replacement = if (openedIsUnreadableFile) {
                    openedMedia.copy(
                        id = "ext_saf_${doc.uri.toString().hashCode()}",
                        fileUri = doc.uri.toString(),
                        folderName = folderTitle
                    )
                } else {
                    openedMedia.copy(folderName = folderTitle)
                }
                matchedActiveItem = replacement
                items.add(replacement)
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
        return DocumentScanResult(items, matchedActive, matchedActiveItem)
    }

    private fun findDocumentByRelativePath(
        context: Context,
        treeUri: Uri,
        rootDoc: DocumentFile,
        relativeFilePath: String
    ): DocumentFile? {
        val cleanRel = relativeFilePath.replace('\\', '/').trim('/')
        if (cleanRel.isBlank()) return null

        // O(1) direct externalstorage document lookup when treeUri is from DocumentsContract
        try {
            if (treeUri.authority == EXTERNAL_STORAGE_AUTHORITY) {
                val treeId = DocumentsContract.getTreeDocumentId(treeUri)
                val colon = treeId.indexOf(':')
                if (colon != -1) {
                    val treeVol = treeId.substring(0, colon)
                    val treeRel = treeId.substring(colon + 1).trim('/')
                    if (treeRel.isEmpty() || cleanRel == treeRel || cleanRel.startsWith("$treeRel/")) {
                        val docId = "$treeVol:$cleanRel"
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val doc = DocumentFile.fromSingleUri(context, docUri)
                        if (doc != null && doc.exists()) return doc
                    }
                }
            }
        } catch (_: Exception) {}

        // Segment traversal relative to tree root
        try {
            val treeRel = if (treeUri.authority == EXTERNAL_STORAGE_AUTHORITY) {
                DocumentsContract.getTreeDocumentId(treeUri).substringAfter(':', "").trim('/')
            } else {
                ""
            }
            val relativeFromTree = when {
                treeRel.isEmpty() -> cleanRel
                cleanRel.startsWith("$treeRel/") -> cleanRel.removePrefix("$treeRel/")
                else -> return null
            }
            var cursorDoc: DocumentFile? = rootDoc
            for (segment in relativeFromTree.split('/')) {
                if (segment.isBlank()) continue
                cursorDoc = cursorDoc?.findFile(segment)
                    ?: cursorDoc?.listFiles()?.firstOrNull {
                        it.name.equals(segment, ignoreCase = false)
                    }
                if (cursorDoc == null) break
            }
            return cursorDoc
        } catch (_: Exception) {
            return null
        }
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
                (openedDisplayName.isNotBlank() &&
                    doc.name.equals(openedDisplayName, ignoreCase = true) &&
                    (openedSizeBytes <= 0L || doc.length() <= 0L || doc.length() == openedSizeBytes)))
        }
        if (foundInRoot) return rootDoc

        // Fast path: match relative parent folder extracted from externalstorage.documents, file://, or FileProvider URI
        val parentRelPath = extractRelativeParentFolderHint(context, openedUri)
        if (!parentRelPath.isNullOrBlank() && treeUri.authority == EXTERNAL_STORAGE_AUTHORITY) {
            try {
                val treeId = DocumentsContract.getTreeDocumentId(treeUri)
                val colon = treeId.indexOf(':')
                if (colon != -1) {
                    val treeVol = treeId.substring(0, colon)
                    val treeRel = treeId.substring(colon + 1).trim('/')
                    if (treeRel.isEmpty() || parentRelPath == treeRel || parentRelPath.startsWith("$treeRel/")) {
                        // O(1) DocumentsContract lookup first (works reliably for dot-prefixed hidden folders!)
                        val directFolderUri = DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            "$treeVol:$parentRelPath"
                        )
                        val directDoc = DocumentFile.fromTreeUri(context, treeUri)?.let {
                            try {
                                val single = DocumentFile.fromSingleUri(context, directFolderUri)
                                if (single != null && single.exists() && single.isDirectory) {
                                    // Convert to traversable tree DocumentFile backed by the exact subfolder
                                    traverseTreeSegments(rootDoc, parentRelPath, treeRel) ?: single
                                } else null
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (directDoc != null && directDoc.isDirectory) {
                            return directDoc
                        }

                        val traversed = traverseTreeSegments(rootDoc, parentRelPath, treeRel)
                        if (traversed != null && traversed.isDirectory) {
                            return traversed
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        // Bounded DFS fallback inside persisted tree (includes dot-prefixed hidden folders, skips Android/data & obb)
        return findDocumentFolderRecursively(
            dirDoc = rootDoc,
            openedUri = openedUri,
            openedDisplayName = openedDisplayName,
            openedSizeBytes = openedSizeBytes,
            currentRelPath = "",
            depth = 0,
            maxDepth = 5
        )
    }

    private fun traverseTreeSegments(
        rootDoc: DocumentFile,
        parentRelPath: String,
        treeRel: String
    ): DocumentFile? {
        val relativeFromTree = if (treeRel.isEmpty()) {
            parentRelPath
        } else {
            parentRelPath.removePrefix(treeRel).trim('/')
        }
        var cursorDoc: DocumentFile? = rootDoc
        if (relativeFromTree.isNotBlank()) {
            for (segment in relativeFromTree.split('/')) {
                if (segment.isBlank()) continue
                cursorDoc = cursorDoc?.findFile(segment)
                    ?: try {
                        cursorDoc?.listFiles()?.firstOrNull {
                            it.isDirectory && it.name.equals(segment, ignoreCase = false)
                        }
                    } catch (_: Exception) {
                        null
                    }
                if (cursorDoc == null) break
            }
        }
        return cursorDoc
    }

    private fun findDocumentFolderRecursively(
        dirDoc: DocumentFile,
        openedUri: Uri,
        openedDisplayName: String,
        openedSizeBytes: Long,
        currentRelPath: String,
        depth: Int,
        maxDepth: Int
    ): DocumentFile? {
        if (depth > maxDepth) return null
        val children = try {
            dirDoc.listFiles()
        } catch (_: Exception) {
            return null
        }
        for (child in children) {
            if (child.isFile) {
                val matches = child.uri == openedUri ||
                    (openedDisplayName.isNotBlank() &&
                        child.name.equals(openedDisplayName, ignoreCase = true) &&
                        (openedSizeBytes <= 0L || child.length() <= 0L || child.length() == openedSizeBytes))
                if (matches) return dirDoc
            }
        }
        if (depth < maxDepth) {
            for (child in children) {
                if (child.isDirectory) {
                    val name = child.name ?: continue
                    val nextRel = if (currentRelPath.isEmpty()) name else "$currentRelPath/$name"
                    if (nextRel.lowercase(Locale.ROOT) in SKIPPED_SCAN_SUBPATHS) continue
                    val found = findDocumentFolderRecursively(
                        dirDoc = child,
                        openedUri = openedUri,
                        openedDisplayName = openedDisplayName,
                        openedSizeBytes = openedSizeBytes,
                        currentRelPath = nextRel,
                        depth = depth + 1,
                        maxDepth = maxDepth
                    )
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findPhysicalParentDirRecursively(
        rootDir: File,
        targetName: String,
        maxDepth: Int,
        depth: Int = 0
    ): File? {
        if (depth > maxDepth || !rootDir.exists() || !rootDir.isDirectory || !rootDir.canRead()) return null
        val children = try {
            rootDir.listFiles()
        } catch (_: Exception) {
            null
        } ?: return null
        if (targetName.isNotBlank() && children.any { it.isFile && it.name.equals(targetName, ignoreCase = true) }) {
            return rootDir
        }
        if (depth < maxDepth) {
            for (child in children) {
                if (child.isDirectory && child.canRead()) {
                    val found = findPhysicalParentDirRecursively(child, targetName, maxDepth, depth + 1)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun queryMediaStoreFolderSiblings(
        context: Context,
        openedUri: Uri,
        openedMedia: MediaItemEntity,
        openedDisplayName: String,
        openedSizeBytes: Long,
        expectedFolderName: String? = null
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
        if (targetBucketId.isNullOrBlank() && openedDisplayName.isNotBlank() && openedSizeBytes > 0L) {
            try {
                val selection = "${MediaStore.Video.Media.DISPLAY_NAME} = ? AND ${MediaStore.Video.Media.SIZE} = ?"
                val args = arrayOf(openedDisplayName, openedSizeBytes.toString())
                resolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    probeProjection,
                    selection,
                    args,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val bnCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                        val candidateFolder = if (bnCol != -1) c.getString(bnCol) else null
                        if (expectedFolderName.isNullOrBlank() ||
                            candidateFolder.equals(expectedFolderName, ignoreCase = true)
                        ) {
                            val bCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                            val dCol = c.getColumnIndex(MediaStore.Video.Media.DATA)
                            if (bCol != -1) targetBucketId = c.getString(bCol)
                            targetFolderName = candidateFolder
                            if (dCol != -1) {
                                val dataPath = c.getString(dCol)
                                if (!dataPath.isNullOrBlank()) {
                                    targetFolderPath = File(dataPath).parent
                                }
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

    /**
     * Extracts a clean storage-relative file path (e.g. ".folder/ep1.mp4") from
     * externalstorage.documents, file://, or third-party File Manager FileProvider URIs.
     */
    internal fun extractRelativeFilePath(context: Context, uri: Uri): String? {
        try {
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val extRoot = Environment.getExternalStorageDirectory().absolutePath.replace('\\', '/').trimEnd('/')

            if (scheme == ContentResolver.SCHEME_FILE) {
                val p = uri.path?.replace('\\', '/') ?: return null
                return stripStorageRootPrefix(p, extRoot)
            }

            if (uri.authority == EXTERNAL_STORAGE_AUTHORITY) {
                val docId = if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.getDocumentId(uri)
                } else {
                    val decoded = Uri.decode(uri.toString())
                    val docIdx = decoded.indexOf("/document/")
                    if (docIdx != -1) decoded.substring(docIdx + "/document/".length) else return null
                }
                val colon = docId.indexOf(':')
                if (colon != -1) {
                    val rel = docId.substring(colon + 1).replace('\\', '/').trim('/')
                    if (rel.isNotBlank() && isSafeRelativePath(rel)) return rel
                }
            }

            val decodedPath = Uri.decode(uri.path ?: return null).replace('\\', '/')
            // Direct embedded storage path inside FileProvider URIs (e.g. /root/storage/emulated/0/.folder/ep1.mp4)
            stripStorageRootPrefix(decodedPath, extRoot)?.let { return it }

            // Embedded "primary:" segment inside decoded URI string
            val decodedFull = Uri.decode(uri.toString()).replace('\\', '/')
            val primaryIdx = decodedFull.indexOf("primary:")
            if (primaryIdx != -1) {
                val rel = decodedFull.substring(primaryIdx + "primary:".length)
                    .substringBefore('?')
                    .substringBefore('#')
                    .trim('/')
                if (rel.isNotBlank() && isSafeRelativePath(rel)) return rel
            }

            // Common FileProvider root prefixes (e.g. /external_files/.folder/ep1.mp4)
            val trimmed = decodedPath.trimStart('/')
            for (prefix in COMMON_FILE_PROVIDER_ROOT_PREFIXES) {
                if (trimmed.startsWith(prefix, ignoreCase = true)) {
                    val rel = trimmed.substring(prefix.length).trim('/')
                    if (rel.isNotBlank() && isSafeRelativePath(rel)) return rel
                }
            }
        } catch (_: Exception) {}
        return null
    }

    internal fun extractRelativeParentFolderHint(context: Context, uri: Uri): String? {
        val relFile = extractRelativeFilePath(context, uri) ?: return null
        if (!relFile.contains('/')) return null
        val parent = relFile.substringBeforeLast('/').trim('/')
        return parent.takeIf { it.isNotBlank() && isSafeRelativePath(it) }
    }

    private fun stripStorageRootPrefix(path: String, extRoot: String): String? {
        val candidates = listOf(
            "$extRoot/",
            "/storage/emulated/0/",
            "/sdcard/",
            "/mnt/sdcard/"
        )
        for (prefix in candidates) {
            val idx = path.indexOf(prefix, ignoreCase = true)
            if (idx != -1) {
                val rel = path.substring(idx + prefix.length).trim('/')
                if (rel.isNotBlank() && isSafeRelativePath(rel)) return rel
            }
        }
        return null
    }

    private fun isSafeRelativePath(rel: String): Boolean {
        val segments = rel.split('/')
        return segments.none { it == ".." || it.contains('\u0000') }
    }

    private fun buildInitialFolderUriHint(context: Context, openedUri: Uri): Uri? {
        return try {
            if (openedUri.authority == EXTERNAL_STORAGE_AUTHORITY) {
                val decoded = Uri.decode(openedUri.toString())
                val docIdx = decoded.indexOf("/document/")
                if (docIdx != -1) {
                    val docId = decoded.substring(docIdx + "/document/".length)
                    val parentId = if (docId.contains('/')) docId.substringBeforeLast('/') else docId.substringBefore(':') + ":"
                    return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, parentId)
                }
            }
            val parentRel = extractRelativeParentFolderHint(context, openedUri)
            if (!parentRel.isNullOrBlank()) {
                DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:$parentRel")
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolvePhysicalFileFromDocumentUri(context: Context, uri: Uri): File? {
        return try {
            if (uri.authority == EXTERNAL_STORAGE_AUTHORITY &&
                DocumentsContract.isDocumentUri(context, uri)
            ) {
                val docId = DocumentsContract.getDocumentId(uri)
                val colon = docId.indexOf(':')
                if (colon != -1) {
                    val volume = docId.substring(0, colon)
                    val rel = docId.substring(colon + 1).trimStart('/')
                    if (!isSafeRelativePath(rel)) return null
                    val base = if (volume.equals("primary", ignoreCase = true)) {
                        Environment.getExternalStorageDirectory()
                    } else {
                        File("/storage/$volume")
                    }
                    val f = if (rel.isBlank()) base else File(base, rel)
                    if (isWithinStorageRoot(f, base) && isFileActuallyReadable(f)) f else null
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    internal fun resolvePhysicalFileFromContentProviderUri(uri: Uri): File? {
        if (uri.scheme?.lowercase(Locale.ROOT) != ContentResolver.SCHEME_CONTENT) return null
        if (uri.authority == MediaStore.AUTHORITY || uri.authority == EXTERNAL_STORAGE_AUTHORITY) return null
        return try {
            val extRoot = Environment.getExternalStorageDirectory()
            val decodedPath = Uri.decode(uri.path ?: return null).replace('\\', '/')
            val candidatePaths = mutableListOf<File>()

            // Case 1: embedded absolute /storage/... or /sdcard/... path
            val storageIdx = decodedPath.indexOf("/storage/")
            if (storageIdx != -1) {
                candidatePaths.add(File(decodedPath.substring(storageIdx)))
            }
            val sdcardIdx = decodedPath.indexOf("/sdcard/")
            if (sdcardIdx != -1) {
                candidatePaths.add(File(extRoot, decodedPath.substring(sdcardIdx + "/sdcard/".length)))
            }

            // Case 2: common FileProvider root aliases
            val trimmed = decodedPath.trimStart('/')
            for (prefix in COMMON_FILE_PROVIDER_ROOT_PREFIXES) {
                if (trimmed.startsWith(prefix, ignoreCase = true)) {
                    val rel = trimmed.substring(prefix.length).trim('/')
                    if (rel.isNotBlank() && isSafeRelativePath(rel)) {
                        candidatePaths.add(File(extRoot, rel))
                    }
                }
            }

            val storageBase = File("/storage")
            candidatePaths.firstOrNull { candidate ->
                (isWithinStorageRoot(candidate, extRoot) || isWithinStorageRoot(candidate, storageBase)) &&
                    isFileActuallyReadable(candidate)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isWithinStorageRoot(target: File, root: File): Boolean {
        return try {
            val canonicalTarget = target.canonicalPath
            val canonicalRoot = root.canonicalPath
            canonicalTarget == canonicalRoot || canonicalTarget.startsWith("$canonicalRoot${File.separator}")
        } catch (_: Exception) {
            false
        }
    }

    private fun resolvePhysicalFileFromMediaStoreData(context: Context, uri: Uri): File? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Video.Media.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    if (idx != -1) {
                        val path = cursor.getString(idx)
                        if (!path.isNullOrBlank()) {
                            val f = File(path)
                            if (isFileActuallyReadable(f)) return f
                        }
                    }
                }
            }
            null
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
                    if (!isSafeRelativePath(rel)) return null
                    val base = if (volume.equals("primary", ignoreCase = true)) {
                        Environment.getExternalStorageDirectory()
                    } else {
                        File("/storage/$volume")
                    }
                    val candidate = if (rel.isBlank()) base else File(base, rel)
                    if (isWithinStorageRoot(candidate, base) && candidate.exists() && candidate.isDirectory) candidate else null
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
