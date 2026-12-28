package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MediaItemEntity
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.CinemaDanger
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.util.MediaSorter
import com.example.util.VideoSortOrder
import com.example.util.VideoThumbnailView
import java.util.concurrent.TimeUnit

@Composable
fun HiddenVaultScreen(
    folderName: String,
    videos: List<MediaItemEntity>,
    isLoading: Boolean,
    onPlayVideo: (MediaItemEntity) -> Unit,
    onChangeFolder: () -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
    onDeleteVideo: (MediaItemEntity) -> Unit = {},
    onRenameVideo: (MediaItemEntity, String) -> Unit = { _, _ -> },
    sortOrder: VideoSortOrder = VideoSortOrder.NAME_ASC,
    onSortOrderChange: (VideoSortOrder) -> Unit = {}
) {
    var itemToDelete by remember { mutableStateOf<MediaItemEntity?>(null) }
    var itemToRename by remember { mutableStateOf<MediaItemEntity?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_hidden_vault"),
        color = cs.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(cs.surfaceVariant)
                                .testTag("btn_close_vault")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = cs.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = BrightBlue,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = folderName,
                                color = cs.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (videos.isNotEmpty()) "${videos.size} Berkas Media" else "Pustaka Media",
                                color = cs.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(cs.surfaceVariant)
                                .testTag("btn_refresh_vault")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Segarkan",
                                tint = cs.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = onChangeFolder,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(ElectricBlue.copy(alpha = 0.16f))
                                .testTag("btn_change_vault_folder")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Ganti Folder",
                                tint = BrightBlue
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = cs.outlineVariant)
            }

            // Content Area
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = BrightBlue)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Memindai berkas dalam folder...",
                            color = cs.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                }
            } else if (videos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, RoundedCornerShape(18.dp))
                            .padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ElectricBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = BrightBlue,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Tidak Ada Video Ditemukan",
                            color = cs.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Pastikan folder '$folderName' berisi file video (seperti .mp4, .mkv, .webm).",
                            color = cs.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = onRefresh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_empty_vault_refresh")
                            ) {
                                Text("Segarkan", color = BrightBlue, fontWeight = FontWeight.SemiBold)
                            }

                            ElevatedButton(
                                onClick = onChangeFolder,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.elevatedButtonColors(
                                    containerColor = ElectricBlue,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_empty_vault_change_folder")
                            ) {
                                Text("Pilih Folder Lain", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                val sortedVideos = remember(videos, sortOrder) {
                    MediaSorter.sort(videos, sortOrder)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${sortedVideos.size} Video Ditemukan",
                                color = cs.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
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
                                    modifier = Modifier.testTag("btn_sort_order_vault")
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
                                            modifier = Modifier.testTag("vault_sort_opt_${option.name}")
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    items(sortedVideos, key = { it.id }) { video ->
                        HiddenVideoCard(
                            video = video,
                            onClick = { onPlayVideo(video) },
                            onRenameClick = {
                                itemToRename = video
                                renameInputText = video.title
                            },
                            onDeleteClick = { itemToDelete = video }
                        )
                    }
                }
            }
        }

        // Delete Confirmation Dialog for Vault Videos
        if (itemToDelete != null) {
            val target = itemToDelete
            AlertDialog(
                onDismissRequest = { itemToDelete = null },
                shape = RoundedCornerShape(18.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = CinemaDanger,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "Hapus Video dari HP?",
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                },
                text = {
                    Text(
                        text = "File '${target?.title}' akan dihapus secara permanen dari memori penyimpanan HP Anda dan tidak akan muncul kembali.",
                        color = cs.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (target != null) {
                                onDeleteVideo(target)
                            }
                            itemToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaDanger),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_confirm_delete_vault_video")
                    ) {
                        Text("Hapus Permanen", color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { itemToDelete = null },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.onSurfaceVariant)
                    ) {
                        Text("Batal")
                    }
                },
                containerColor = cs.surface
            )
        }

        // Rename Confirmation Dialog for Vault Videos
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
                            text = "Nama berkas fisik (.${target.format.lowercase()}) akan ikut diubah.",
                            color = cs.onSurfaceVariant,
                            fontSize = 13.sp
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
                                .testTag("input_rename_vault_video")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val newName = renameInputText.trim()
                            if (newName.isNotEmpty()) {
                                onRenameVideo(target, newName)
                            }
                            itemToRename = null
                        },
                        enabled = renameInputText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_confirm_rename_vault_video")
                    ) {
                        Text("Simpan", color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { itemToRename = null }) {
                        Text("Batal", color = cs.onSurfaceVariant)
                    }
                },
                containerColor = cs.surface
            )
        }
    }
}

@Composable
fun HiddenVideoCard(
    video: MediaItemEntity,
    onClick: () -> Unit,
    onRenameClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surface)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("hidden_video_card_${video.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 88.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DeepBlack),
                contentAlignment = Alignment.Center
            ) {
                VideoThumbnailView(
                    uriString = if (!video.thumbnailUri.isNullOrBlank()) video.thumbnailUri else video.fileUri,
                    modifier = Modifier.fillMaxSize(),
                    placeholderIcon = Icons.Default.PlayArrow,
                    targetWidth = 160,
                    targetHeight = 96
                )

                if (video.durationMs > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = formatVaultDuration(video.durationMs),
                            color = PureWhite,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = video.title,
                    color = cs.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ElectricBlue.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = video.format,
                            color = BrightBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!video.fileSizeFormatted.isNullOrBlank()) {
                        Text(
                            text = video.fileSizeFormatted,
                            color = cs.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onRenameClick != null) {
                    IconButton(
                        onClick = onRenameClick,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricBlue.copy(alpha = 0.14f))
                            .testTag("btn_rename_vault_${video.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ubah Nama Video",
                            tint = BrightBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (onDeleteClick != null) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaDanger.copy(alpha = 0.14f))
                            .testTag("btn_delete_vault_${video.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus Video dari HP",
                            tint = CinemaDanger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElectricBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Putar Video",
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun formatVaultDuration(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    val hours = TimeUnit.MILLISECONDS.toHours(ms)
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes % 60, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
