package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.MediaItemEntity
import com.example.data.local.entity.WatchPositionEntity
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.CinemaDanger
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.util.VideoThumbnailView

@Composable
fun ContinueWatchingSection(
    itemsWithProgress: List<Pair<MediaItemEntity, WatchPositionEntity>>,
    onPlay: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier,
    onRemoveFromHistory: ((MediaItemEntity) -> Unit)? = null
) {
    if (itemsWithProgress.isEmpty()) return
    val cs = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = BrightBlue,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Lanjutkan Menonton",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground
            )
        }

        LazyRow(
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(itemsWithProgress, key = { it.first.id }) { (media, pos) ->
                val progress = if (pos.durationMs > 0) {
                    (pos.positionMs.toFloat() / pos.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val remainingMs = (pos.durationMs - pos.positionMs).coerceAtLeast(0L)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cs.surface),
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier
                        .width(216.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPlay(media) }
                        .testTag("continue_card_${media.id}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp)
                                .background(DeepBlack)
                        ) {
                            VideoThumbnailView(
                                uriString = if (!media.thumbnailUri.isNullOrBlank()) media.thumbnailUri else media.fileUri,
                                modifier = Modifier.fillMaxSize(),
                                placeholderIcon = Icons.Default.PlayArrow,
                                targetWidth = 240,
                                targetHeight = 135
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x99090B10))
                                        )
                                    )
                            )

                            // Rounded-rectangle Play button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ElectricBlue.copy(alpha = 0.90f))
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Lanjutkan",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // Remove from Continue Watching history button
                            if (onRemoveFromHistory != null) {
                                IconButton(
                                    onClick = { onRemoveFromHistory(media) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DarkNavy.copy(alpha = 0.90f))
                                        .border(1.dp, CinemaDanger.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                        .testTag("btn_remove_continue_${media.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus dari Lanjutkan Menonton",
                                        tint = CinemaDanger,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            // Remaining time badge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DeepBlack.copy(alpha = 0.86f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Sisa ${formatTime(remainingMs)}",
                                    color = PureWhite,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = BrightBlue,
                                trackColor = Color(0x66000000)
                            )
                        }

                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = media.title,
                                color = cs.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Dari ${formatTime(pos.positionMs)}",
                                color = BrightBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
