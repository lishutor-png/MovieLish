package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MediaItemEntity
import com.example.data.local.entity.WatchPositionEntity
import com.example.data.model.MediaFolder
import com.example.data.model.MediaType
import com.example.ui.LibraryFilter
import com.example.ui.NightModeOption
import com.example.ui.ViewMode
import com.example.ui.components.ContinueWatchingSection
import com.example.ui.components.FolderCard
import com.example.ui.components.MoviLishCinemaLogo
import com.example.ui.components.TvSeriesCard
import com.example.ui.components.VideoDetailBottomSheet
import com.example.ui.components.VideoListItem
import com.example.ui.components.formatTime
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.CinemaDanger
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.util.MediaSorter
import com.example.util.NaturalOrderComparator
import com.example.util.VideoSortOrder
import com.example.util.VideoThumbnailView

@Composable
fun HomeScreen(
    mediaList: List<MediaItemEntity>,
    watchPositions: Map<String, WatchPositionEntity>,
    selectedFilter: LibraryFilter,
    selectedFolder: String?,
    viewMode: ViewMode,
    searchQuery: String,
    nightMode: NightModeOption,
    isScanning: Boolean,
    scanMessage: String?,
    onFilterChange: (LibraryFilter) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onViewModeChange: (ViewMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleNightMode: () -> Unit,
    onScanDevice: () -> Unit,
    onClearScanMessage: () -> Unit,
    onPlayMedia: (MediaItemEntity) -> Unit,
    onSelectSeries: (String) -> Unit,
    hasStoragePermission: Boolean = true,
    onRequestPermission: () -> Unit = {},
    onPickVideo: () -> Unit = {},
    onDeleteSingleMedia: (MediaItemEntity) -> Unit = {},
    onDeleteMultipleMedia: (List<MediaItemEntity>) -> Unit = {},
    onRenameMedia: (MediaItemEntity, String) -> Unit = { _, _ -> },
    onRemoveFromContinueWatching: (MediaItemEntity) -> Unit = {},
    onTriggerVault: () -> Unit = {},
    deleteFailureReport: List<Pair<String, String>>? = null,
    onDismissDeleteFailureReport: () -> Unit = {},
    sortOrder: VideoSortOrder = VideoSortOrder.NAME_ASC,
    onSortOrderChange: (VideoSortOrder) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedMediaIds by remember { mutableStateOf(setOf<String>()) }
    var itemToDeleteSingle by remember { mutableStateOf<MediaItemEntity?>(null) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var itemToRename by remember { mutableStateOf<MediaItemEntity?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var itemToInspectDetail by remember { mutableStateOf<MediaItemEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    // Keep bulk selection strictly scoped to the currently open folder/list
    LaunchedEffect(selectedFolder) {
        selectedMediaIds = emptySet()
        isMultiSelectMode = false
    }

    // Intercept back button when in multi-select mode or inside a folder
    BackHandler(enabled = isMultiSelectMode || selectedFolder != null) {
        if (isMultiSelectMode) {
            isMultiSelectMode = false
            selectedMediaIds = emptySet()
        } else {
            onSelectFolder(null)
        }
    }

    // Folders grouping according to physical directories where videos reside
    val folderGroups = remember(mediaList) {
        mediaList.groupBy { it.folderName }
            .map { (name, items) ->
                MediaFolder(
                    name = name,
                    path = items.firstOrNull()?.folderPath,
                    videoCount = items.size,
                    totalDurationMs = items.sumOf { it.durationMs },
                    latestMedia = items.maxByOrNull { it.dateAdded },
                    items = items.sortedWith(NaturalOrderComparator::compareMedia)
                )
            }
            .sortedWith { a, b -> NaturalOrderComparator.compare(a.name, b.name) }
    }

    // Filtered folders by search query
    val filteredFolders = remember(folderGroups, searchQuery) {
        if (searchQuery.isBlank()) {
            folderGroups
        } else {
            folderGroups.filter { folder ->
                folder.name.contains(searchQuery, ignoreCase = true) ||
                    folder.items.any { it.title.contains(searchQuery, ignoreCase = true) }
            }
        }
    }

    // Videos inside currently opened folder (if inside a folder)
    val currentFolderItems = remember(mediaList, selectedFolder, selectedFilter, searchQuery, sortOrder) {
        if (selectedFolder == null) emptyList() else {
            val list = mediaList
                .filter { it.folderName == selectedFolder }
                .filter { item ->
                    val matchesType = when (selectedFilter) {
                        LibraryFilter.ALL -> true
                        LibraryFilter.MOVIES -> item.mediaType == MediaType.MOVIE
                        LibraryFilter.TV_SERIES -> item.mediaType == MediaType.TV_SERIES
                    }
                    val matchesQuery = if (searchQuery.isBlank()) true else {
                        item.title.contains(searchQuery, ignoreCase = true) ||
                            (item.seriesName?.contains(searchQuery, ignoreCase = true) == true)
                    }
                    matchesType && matchesQuery
                }
            MediaSorter.sort(list, sortOrder)
        }
    }

    // Filtered items across all media (when in ALL_VIDEOS mode)
    val allFilteredItems = remember(mediaList, selectedFilter, searchQuery, sortOrder) {
        val list = mediaList.filter { item ->
            val matchesType = when (selectedFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.MOVIES -> item.mediaType == MediaType.MOVIE
                LibraryFilter.TV_SERIES -> item.mediaType == MediaType.TV_SERIES
            }
            val matchesQuery = if (searchQuery.isBlank()) true else {
                item.title.contains(searchQuery, ignoreCase = true) ||
                    (item.seriesName?.contains(searchQuery, ignoreCase = true) == true)
            }
            matchesType && matchesQuery
        }
        MediaSorter.sort(list, sortOrder)
    }

    // In-progress videos for "Continue Watching"
    val inProgressItems = remember(mediaList, watchPositions) {
        watchPositions.values
            .filter { !it.isCompleted && it.positionMs > 5000L && it.positionMs < (it.durationMs - 5000L) }
            .sortedByDescending { it.lastWatchedTimestamp }
            .mapNotNull { pos ->
                val media = mediaList.find { it.id == pos.mediaId }
                if (media != null) Pair(media, pos) else null
            }
    }

    // Spotlight item from existing library (top continue watching or latest added)
    val spotlightItem = remember(inProgressItems, mediaList) {
        inProgressItems.firstOrNull()?.first ?: mediaList.maxByOrNull { it.dateAdded }
    }

    val cs = MaterialTheme.colorScheme
    val actionShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (nightMode == NightModeOption.AMOLED_BLACK) Color.Black else cs.background)
            .testTag("home_screen_root")
    ) {
        // App Header (or Multi-Select Action Mode Header or Folder Breadcrumb Header)
        if (isMultiSelectMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            isMultiSelectMode = false
                            selectedMediaIds = emptySet()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(actionShape)
                            .background(cs.surfaceVariant)
                            .testTag("btn_close_multi_select")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Batal Pilihan",
                            tint = cs.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "${selectedMediaIds.size} dipilih",
                        color = cs.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val scopedIds = if (selectedFolder != null) {
                        currentFolderItems.map { it.id }.toSet()
                    } else {
                        allFilteredItems.map { it.id }.toSet()
                    }
                    val allSelected = scopedIds.isNotEmpty() && selectedMediaIds.containsAll(scopedIds)

                    if (!allSelected) {
                        TextButton(
                            onClick = { selectedMediaIds = scopedIds },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("btn_select_all_toggle")
                        ) {
                            Text(
                                text = "Pilih Semua",
                                color = BrightBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (selectedMediaIds.isNotEmpty()) {
                        TextButton(
                            onClick = { selectedMediaIds = emptySet() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("btn_deselect_all")
                        ) {
                            Text(
                                text = "Batal Semua",
                                color = cs.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (selectedMediaIds.isNotEmpty()) {
                                showBatchDeleteConfirm = true
                            }
                        },
                        enabled = selectedMediaIds.isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(actionShape)
                            .background(
                                if (selectedMediaIds.isNotEmpty()) CinemaDanger.copy(alpha = 0.14f) else cs.surfaceVariant
                            )
                            .testTag("btn_batch_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus Video Terpilih",
                            tint = if (selectedMediaIds.isNotEmpty()) CinemaDanger else cs.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (selectedFolder == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    MoviLishCinemaLogo(
                        size = 42.dp,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onTriggerVault
                        )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Movie Lish",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = cs.onBackground,
                            letterSpacing = 0.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pemutar Video Sinema",
                            fontSize = 11.sp,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Enter Multi-Selection Mode
                    IconButton(
                        onClick = { isMultiSelectMode = true },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, actionShape)
                            .testTag("btn_enter_selection_mode")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Pilih Beberapa Video",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Pick Video from Files
                    IconButton(
                        onClick = onPickVideo,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(ElectricBlue.copy(alpha = 0.14f))
                            .border(1.dp, ElectricBlue.copy(alpha = 0.35f), actionShape)
                            .testTag("btn_pick_file")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Buka File Video",
                            tint = BrightBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Smart Media Scanner Button
                    IconButton(
                        onClick = onScanDevice,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(ElectricBlue.copy(alpha = 0.14f))
                            .border(1.dp, ElectricBlue.copy(alpha = 0.35f), actionShape)
                            .testTag("btn_scan_device")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                color = BrightBlue,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Pindai Media HP",
                                tint = BrightBlue,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Night Mode Toggle
                    IconButton(
                        onClick = onToggleNightMode,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, actionShape)
                            .testTag("btn_toggle_night_mode")
                    ) {
                        Icon(
                            imageVector = if (nightMode == NightModeOption.LIGHT) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Ganti Mode Malam",
                            tint = BrightBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        } else {
            // Folder Breadcrumb & Navigation Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { onSelectFolder(null) },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, actionShape)
                            .testTag("btn_back_to_folders")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Daftar Folder",
                            tint = cs.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = BrightBlue,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedFolder,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${currentFolderItems.size} video dalam folder",
                            fontSize = 11.sp,
                            color = cs.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { isMultiSelectMode = true },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, actionShape)
                            .testTag("btn_enter_selection_mode_folder")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Pilih Video",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onPickVideo,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(ElectricBlue.copy(alpha = 0.14f))
                            .border(1.dp, ElectricBlue.copy(alpha = 0.35f), actionShape)
                            .testTag("btn_pick_file_folder")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Buka File Video",
                            tint = BrightBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleNightMode,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(actionShape)
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, actionShape)
                            .testTag("btn_toggle_night_mode_folder")
                    ) {
                        Icon(
                            imageVector = if (nightMode == NightModeOption.LIGHT) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Ganti Mode Malam",
                            tint = BrightBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Notification / Scan Result Banner
        if (!scanMessage.isNullOrBlank()) {
            Snackbar(
                action = {
                    TextButton(onClick = onClearScanMessage) {
                        Text("OK", color = BrightBlue, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = cs.surface,
                contentColor = cs.onSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Text(scanMessage, fontSize = 13.sp)
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    text = if (selectedFolder != null) "Cari video di folder $selectedFolder..." else "Cari folder atau judul film...",
                    color = cs.onSurfaceVariant,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Cari", tint = cs.onSurfaceVariant)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Hapus", tint = cs.onSurfaceVariant)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cs.surface,
                unfocusedContainerColor = cs.surface,
                focusedBorderColor = BrightBlue,
                unfocusedBorderColor = cs.outlineVariant,
                focusedTextColor = cs.onSurface,
                unfocusedTextColor = cs.onSurface,
                cursorColor = BrightBlue
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("search_bar")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Mode and Filter Bar
        if (selectedFolder == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${folderGroups.size} Folder Video",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = viewMode == ViewMode.FOLDERS,
                        onClick = { onViewModeChange(ViewMode.FOLDERS) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Folder HP", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite,
                            containerColor = cs.surface,
                            labelColor = cs.onSurfaceVariant,
                            iconColor = cs.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = viewMode == ViewMode.FOLDERS,
                            borderColor = cs.outlineVariant,
                            selectedBorderColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("mode_folders")
                    )

                    FilterChip(
                        selected = viewMode == ViewMode.ALL_VIDEOS,
                        onClick = { onViewModeChange(ViewMode.ALL_VIDEOS) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Semua Video", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite,
                            containerColor = cs.surface,
                            labelColor = cs.onSurfaceVariant,
                            iconColor = cs.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = viewMode == ViewMode.ALL_VIDEOS,
                            borderColor = cs.outlineVariant,
                            selectedBorderColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("mode_all_videos")
                    )
                }
            }
        } else {
            // Sub-filter inside opened folder + Sort Option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedFilter == LibraryFilter.ALL,
                    onClick = { onFilterChange(LibraryFilter.ALL) },
                    label = { Text("Semua (${currentFolderItems.size})", fontSize = 11.sp) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = PureWhite,
                        containerColor = cs.surface,
                        labelColor = cs.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedFilter == LibraryFilter.ALL,
                        borderColor = cs.outlineVariant,
                        selectedBorderColor = ElectricBlue
                    ),
                    modifier = Modifier.testTag("filter_folder_all")
                )
                FilterChip(
                    selected = selectedFilter == LibraryFilter.MOVIES,
                    onClick = { onFilterChange(LibraryFilter.MOVIES) },
                    label = { Text("Film (${currentFolderItems.count { it.mediaType == MediaType.MOVIE }})", fontSize = 11.sp) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = PureWhite,
                        containerColor = cs.surface,
                        labelColor = cs.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedFilter == LibraryFilter.MOVIES,
                        borderColor = cs.outlineVariant,
                        selectedBorderColor = ElectricBlue
                    ),
                    modifier = Modifier.testTag("filter_folder_movies")
                )
                FilterChip(
                    selected = selectedFilter == LibraryFilter.TV_SERIES,
                    onClick = { onFilterChange(LibraryFilter.TV_SERIES) },
                    label = { Text("Serial (${currentFolderItems.count { it.mediaType == MediaType.TV_SERIES }})", fontSize = 11.sp) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = PureWhite,
                        containerColor = cs.surface,
                        labelColor = cs.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedFilter == LibraryFilter.TV_SERIES,
                        borderColor = cs.outlineVariant,
                        selectedBorderColor = ElectricBlue
                    ),
                    modifier = Modifier.testTag("filter_folder_tv")
                )

                Box {
                    FilterChip(
                        selected = true,
                        onClick = { showSortMenu = true },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Sort,
                                contentDescription = "Urutkan",
                                tint = BrightBlue,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = sortOrder.label,
                                fontSize = 11.sp,
                                color = BrightBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.14f),
                            selectedLabelColor = BrightBlue
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = true,
                            selectedBorderColor = ElectricBlue.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.testTag("btn_sort_order_folder")
                    )

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(cs.surface)
                    ) {
                        VideoSortOrder.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        color = if (option == sortOrder) BrightBlue else cs.onSurface,
                                        fontWeight = if (option == sortOrder) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    if (option == sortOrder) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = BrightBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    showSortMenu = false
                                    onSortOrderChange(option)
                                },
                                modifier = Modifier.testTag("sort_opt_${option.name}")
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // MAIN CONTENT AREA
        when {
            // Case A: A Folder is Opened -> Show Videos inside that Folder
            selectedFolder != null -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (currentFolderItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(cs.surface)
                                            .border(1.dp, cs.outlineVariant, RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.FolderOpen,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "Tidak ada video yang cocok di folder ini",
                                        color = cs.onSurfaceVariant,
                                        fontSize = 14.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = { onSelectFolder(null) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Kembali ke Daftar Folder", color = PureWhite, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(currentFolderItems, key = { it.id }) { video ->
                            VideoListItem(
                                media = video,
                                watchPosition = watchPositions[video.id],
                                onClick = {
                                    if (isMultiSelectMode) {
                                        selectedMediaIds = if (selectedMediaIds.contains(video.id)) {
                                            selectedMediaIds - video.id
                                        } else {
                                            selectedMediaIds + video.id
                                        }
                                    } else {
                                        onPlayMedia(video)
                                    }
                                },
                                isSelectionMode = isMultiSelectMode,
                                isSelected = selectedMediaIds.contains(video.id),
                                onToggleSelect = {
                                    if (!isMultiSelectMode) isMultiSelectMode = true
                                    selectedMediaIds = if (selectedMediaIds.contains(video.id)) {
                                        selectedMediaIds - video.id
                                    } else {
                                        selectedMediaIds + video.id
                                    }
                                },
                                onDeleteClick = {
                                    itemToDeleteSingle = video
                                },
                                onEditNameClick = {
                                    itemToRename = video
                                    renameInputText = video.title
                                },
                                onInfoClick = {
                                    itemToInspectDetail = video
                                }
                            )
                        }
                    }
                }
            }

            // Case B: Folder Browsing Mode
            viewMode == ViewMode.FOLDERS -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Featured Cinema Spotlight (only from existing media, when not searching)
                    if (searchQuery.isBlank() && spotlightItem != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FeaturedCinemaCard(
                                media = spotlightItem,
                                watchPosition = watchPositions[spotlightItem.id],
                                isContinueWatching = inProgressItems.any { it.first.id == spotlightItem.id },
                                onPlay = { onPlayMedia(spotlightItem) },
                                onInspectDetail = { itemToInspectDetail = spotlightItem }
                            )
                        }
                    }

                    // Continue Watching carousel
                    if (searchQuery.isBlank() && inProgressItems.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContinueWatchingSection(
                                itemsWithProgress = inProgressItems,
                                onPlay = onPlayMedia,
                                onRemoveFromHistory = onRemoveFromContinueWatching
                            )
                        }
                    }

                    // Folder Section Title
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Koleksi Folder Video",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onBackground
                            )
                            Text(
                                text = "${filteredFolders.size} folder",
                                fontSize = 12.sp,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }

                    // Folder Cards
                    items(filteredFolders, key = { "folder_${it.name}" }) { folder ->
                        FolderCard(
                            folder = folder,
                            onClick = { onSelectFolder(folder.name) }
                        )
                    }

                    // Empty State for Folders
                    if (filteredFolders.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyLibraryCard(
                                hasStoragePermission = hasStoragePermission,
                                searchQuery = searchQuery,
                                onRequestPermission = onRequestPermission,
                                onScanDevice = onScanDevice,
                                onPickVideo = onPickVideo
                            )
                        }
                    }
                }
            }

            // Case C: Flat All Videos View
            else -> {
                val tvSeriesGroups = remember(allFilteredItems) {
                    allFilteredItems
                        .filter { it.mediaType == MediaType.TV_SERIES && !it.seriesName.isNullOrBlank() }
                        .groupBy { it.seriesName!! }
                }

                val standaloneMovies = remember(allFilteredItems) {
                    allFilteredItems.filter { it.mediaType == MediaType.MOVIE }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (searchQuery.isBlank() && spotlightItem != null && selectedFilter == LibraryFilter.ALL) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FeaturedCinemaCard(
                                media = spotlightItem,
                                watchPosition = watchPositions[spotlightItem.id],
                                isContinueWatching = inProgressItems.any { it.first.id == spotlightItem.id },
                                onPlay = { onPlayMedia(spotlightItem) },
                                onInspectDetail = { itemToInspectDetail = spotlightItem }
                            )
                        }
                    }

                    if (searchQuery.isBlank() && inProgressItems.isNotEmpty() && selectedFilter == LibraryFilter.ALL) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContinueWatchingSection(
                                itemsWithProgress = inProgressItems,
                                onPlay = onPlayMedia,
                                onRemoveFromHistory = onRemoveFromContinueWatching
                            )
                        }
                    }

                    if ((selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.TV_SERIES) && tvSeriesGroups.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Serial Televisi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onBackground
                                )
                                Text(
                                    text = "${tvSeriesGroups.size} judul",
                                    fontSize = 12.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        items(tvSeriesGroups.keys.toList(), key = { "series_$it" }) { seriesName ->
                            val episodes = tvSeriesGroups[seriesName] ?: emptyList()
                            TvSeriesCard(
                                seriesName = seriesName,
                                episodes = episodes,
                                onClick = { onSelectSeries(seriesName) }
                            )
                        }
                    }

                    if ((selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.MOVIES) && standaloneMovies.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Koleksi Film",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onBackground
                                )
                                Text(
                                    text = "${standaloneMovies.size} film",
                                    fontSize = 12.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        items(standaloneMovies, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { movie ->
                            VideoListItem(
                                media = movie,
                                watchPosition = watchPositions[movie.id],
                                onClick = {
                                    if (isMultiSelectMode) {
                                        selectedMediaIds = if (selectedMediaIds.contains(movie.id)) {
                                            selectedMediaIds - movie.id
                                        } else {
                                            selectedMediaIds + movie.id
                                        }
                                    } else {
                                        onPlayMedia(movie)
                                    }
                                },
                                isSelectionMode = isMultiSelectMode,
                                isSelected = selectedMediaIds.contains(movie.id),
                                onToggleSelect = {
                                    if (!isMultiSelectMode) isMultiSelectMode = true
                                    selectedMediaIds = if (selectedMediaIds.contains(movie.id)) {
                                        selectedMediaIds - movie.id
                                    } else {
                                        selectedMediaIds + movie.id
                                    }
                                },
                                onDeleteClick = {
                                    itemToDeleteSingle = movie
                                },
                                onEditNameClick = {
                                    itemToRename = movie
                                    renameInputText = movie.title
                                },
                                onInfoClick = {
                                    itemToInspectDetail = movie
                                }
                            )
                        }
                    }

                    if (allFilteredItems.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyLibraryCard(
                                hasStoragePermission = hasStoragePermission,
                                searchQuery = searchQuery,
                                onRequestPermission = onRequestPermission,
                                onScanDevice = onScanDevice,
                                onPickVideo = onPickVideo
                            )
                        }
                    }
                }
            }
        }
    }

    // Video Detail Bottom Sheet
    if (itemToInspectDetail != null) {
        val target = itemToInspectDetail!!
        VideoDetailBottomSheet(
            media = target,
            watchPosition = watchPositions[target.id],
            onPlay = { onPlayMedia(target) },
            onRename = {
                itemToRename = target
                renameInputText = target.title
            },
            onDelete = {
                itemToDeleteSingle = target
            },
            onDismiss = { itemToInspectDetail = null }
        )
    }

    // Single Video Delete Dialog
    if (itemToDeleteSingle != null) {
        val target = itemToDeleteSingle
        AlertDialog(
            onDismissRequest = { itemToDeleteSingle = null },
            shape = RoundedCornerShape(18.dp),
            title = {
                Text("Hapus Video dari HP?", fontWeight = FontWeight.Bold, color = cs.onSurface)
            },
            text = {
                Text(
                    "Apakah Anda yakin ingin menghapus '${target?.title}'? File video ini akan dihapus permanen dari memori HP dan pustaka video.",
                    color = cs.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        itemToDeleteSingle = null
                        if (target != null) {
                            onDeleteSingleMedia(target)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaDanger),
                    modifier = Modifier.testTag("btn_confirm_delete_single")
                ) {
                    Text("Hapus Permanen", color = PureWhite, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { itemToDeleteSingle = null },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Batal", color = cs.onSurfaceVariant)
                }
            },
            containerColor = cs.surface
        )
    }

    // Batch Delete Dialog (shows count + filenames before explicit confirmation)
    if (showBatchDeleteConfirm) {
        val scopedSource = if (selectedFolder != null) currentFolderItems else allFilteredItems
        val selectedTargets = scopedSource.filter { selectedMediaIds.contains(it.id) }
        val count = selectedTargets.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            shape = RoundedCornerShape(18.dp),
            title = {
                Text("Hapus $count video yang dipilih?", fontWeight = FontWeight.Bold, color = cs.onSurface)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (selectedFolder != null) {
                            "Folder induk '$selectedFolder' dan berkas non-video tidak akan dihapus. Berkas berikut akan dihapus permanen:"
                        } else {
                            "Hanya video yang dipilih yang akan dihapus permanen dari penyimpanan:"
                        },
                        color = cs.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectedTargets.take(8).forEach { item ->
                            Text(
                                text = "• ${item.title}",
                                color = cs.onSurface,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selectedTargets.size > 8) {
                            Text(
                                text = "...dan ${selectedTargets.size - 8} video lainnya",
                                color = cs.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedMediaIds = emptySet()
                        isMultiSelectMode = false
                        showBatchDeleteConfirm = false
                        if (selectedTargets.isNotEmpty()) {
                            onDeleteMultipleMedia(selectedTargets)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaDanger),
                    modifier = Modifier.testTag("btn_confirm_batch_delete")
                ) {
                    Text("Hapus Semua yang Dipilih", color = PureWhite, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBatchDeleteConfirm = false },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_cancel_batch_delete")
                ) {
                    Text("Batal", color = cs.onSurfaceVariant)
                }
            },
            containerColor = cs.surface
        )
    }

    // Per-file partial/full delete failure report dialog
    if (!deleteFailureReport.isNullOrEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissDeleteFailureReport,
            shape = RoundedCornerShape(18.dp),
            containerColor = cs.surface,
            title = {
                Text(
                    text = "Beberapa Video Gagal Dihapus",
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Berkas berikut tetap disimpan dalam daftar karena gagal dihapus:",
                        color = cs.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    deleteFailureReport.forEach { (name, reason) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(text = name, color = cs.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(text = reason, color = CinemaDanger, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissDeleteFailureReport,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_dismiss_delete_failures")
                ) {
                    Text("Mengerti", color = PureWhite, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Rename Video Dialog
    if (itemToRename != null) {
        val target = itemToRename!!
        AlertDialog(
            onDismissRequest = { itemToRename = null },
            shape = RoundedCornerShape(18.dp),
            title = {
                Text("Ubah Nama Video", fontWeight = FontWeight.Bold, color = cs.onSurface)
            },
            text = {
                Column {
                    Text(
                        "Masukkan nama baru untuk file video ini (berkas fisik di memori HP akan ikut diganti):",
                        color = cs.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = renameInputText,
                        onValueChange = { renameInputText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = cs.surfaceVariant,
                            unfocusedContainerColor = cs.surfaceVariant,
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            focusedBorderColor = BrightBlue,
                            unfocusedBorderColor = cs.outlineVariant,
                            cursorColor = BrightBlue
                        ),
                        trailingIcon = {
                            if (renameInputText.isNotEmpty()) {
                                IconButton(onClick = { renameInputText = "" }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Hapus teks",
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_rename_video")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newTitle = renameInputText.trim()
                        if (newTitle.isNotEmpty()) {
                            onRenameMedia(target, newTitle)
                        }
                        itemToRename = null
                    },
                    enabled = renameInputText.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.testTag("btn_confirm_rename")
                ) {
                    Text("Simpan", color = PureWhite, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { itemToRename = null },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Batal", color = cs.onSurfaceVariant)
                }
            },
            containerColor = cs.surface
        )
    }
}

@Composable
private fun FeaturedCinemaCard(
    media: MediaItemEntity,
    watchPosition: WatchPositionEntity?,
    isContinueWatching: Boolean,
    onPlay: () -> Unit,
    onInspectDetail: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val progress = if (watchPosition != null && watchPosition.durationMs > 0) {
        (watchPosition.positionMs.toFloat() / watchPosition.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .testTag("featured_spotlight_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.2f)
                .background(DeepBlack)
        ) {
            VideoThumbnailView(
                uriString = if (!media.thumbnailUri.isNullOrBlank()) media.thumbnailUri else media.fileUri,
                modifier = Modifier.fillMaxSize(),
                placeholderIcon = Icons.Default.Movie,
                targetWidth = 480,
                targetHeight = 270
            )

            // Clean Cinematic Scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x44090B10),
                                0.45f to Color(0x66090B10),
                                1.0f to Color(0xF0090B10)
                            )
                        )
                    )
            )

            // Top Badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ElectricBlue)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isContinueWatching) "LANJUTKAN MENONTON" else "TERBARU DI PUSTAKA",
                    color = PureWhite,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }

            // Bottom Overlay Information & CTA
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                val meta = buildString {
                    append(media.format)
                    if (media.durationMs > 0) {
                        append(" • ${formatTime(media.durationMs)}")
                    }
                    if (media.folderName.isNotBlank()) {
                        append(" • ${media.folderName}")
                    }
                }
                Text(
                    text = meta,
                    color = Color(0xFFD0D6E2),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (progress > 0f) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = BrightBlue,
                        trackColor = Color(0x44FFFFFF)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("btn_featured_play")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isContinueWatching) "Lanjutkan" else "Putar Sekarang",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onInspectDetail,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0x66111722),
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("btn_featured_detail")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Detail Video",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Detail",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    hasStoragePermission: Boolean,
    searchQuery: String,
    onRequestPermission: () -> Unit,
    onScanDevice: () -> Unit,
    onPickVideo: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cs.surface)
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            MoviLishCinemaLogo(size = 64.dp, showFrame = false)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = when {
                    !hasStoragePermission -> "Izin Akses Video Diperlukan"
                    searchQuery.isNotEmpty() -> "Tidak ada folder cocok dengan \"$searchQuery\""
                    else -> "Pustaka Video Masih Kosong"
                },
                color = cs.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    !hasStoragePermission -> "Izinkan Movie Lish membaca penyimpanan internal dan kartu SD agar semua video otomatis tersusun rapi per folder."
                    searchQuery.isNotEmpty() -> "Coba gunakan kata kunci pencarian lain atau hapus filter pencarian."
                    else -> "Pindai penyimpanan perangkat untuk memuat koleksi film, serial, dan video pribadi Anda secara otomatis."
                },
                color = cs.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))

            if (!hasStoragePermission) {
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_request_permission")
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp), tint = PureWhite)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Berikan Izin & Muat Video", color = PureWhite, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onScanDevice,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_rescan_device")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp), tint = PureWhite)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pindai Ulang", color = PureWhite, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onPickVideo,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, cs.outlineVariant),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = cs.surfaceVariant,
                            contentColor = cs.onSurface
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_pick_manual_video")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = BrightBlue, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih File", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
