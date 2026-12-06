package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.entity.MediaItemEntity
import com.example.data.local.entity.WatchPositionEntity
import com.example.ui.components.formatTime
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.util.NaturalOrderComparator
import com.example.util.VideoThumbnailView

@Composable
fun TvSeriesDetailScreen(
    seriesName: String,
    episodes: List<MediaItemEntity>,
    watchPositions: Map<String, WatchPositionEntity>,
    onPlayEpisode: (MediaItemEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seasons = remember(episodes) {
        episodes.mapNotNull { it.seasonNumber }.distinct().sorted()
            .ifEmpty { listOf(1) }
    }

    var selectedSeason by remember(seasons) {
        mutableIntStateOf(seasons.first())
    }

    val episodesInSeason = remember(episodes, selectedSeason) {
        episodes.filter { (it.seasonNumber ?: 1) == selectedSeason }
            .sortedWith { a, b ->
                val epA = a.episodeNumber
                val epB = b.episodeNumber
                if (epA != null && epB != null && epA != epB) {
                    epA.compareTo(epB)
                } else {
                    NaturalOrderComparator.compareMedia(a, b)
                }
            }
    }

    val primaryEpisodeToPlay = remember(episodesInSeason, watchPositions) {
        episodesInSeason.firstOrNull { ep ->
            val pos = watchPositions[ep.id]
            pos != null && !pos.isCompleted && pos.positionMs > 5000L
        } ?: episodesInSeason.firstOrNull()
    }

    val sampleEpisode = episodes.firstOrNull()
    val totalDurationMs = remember(episodes) { episodes.sumOf { it.durationMs } }
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background)
            .testTag("series_detail_root")
    ) {
        // Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp)
        ) {
            if (!sampleEpisode?.thumbnailUri.isNullOrBlank()) {
                AsyncImage(
                    model = sampleEpisode?.thumbnailUri,
                    contentDescription = seriesName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            // Gradient Overlays
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x99090B10),
                                Color(0x33090B10),
                                cs.background
                            )
                        )
                    )
            )

            // Rounded-Rectangle Back Button
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .padding(top = 14.dp, start = 16.dp)
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkNavy.copy(alpha = 0.85f))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                    .testTag("btn_series_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = PureWhite
                )
            }

            // Bottom Title inside Hero
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ElectricBlue)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "SERIAL TELEVISI",
                        color = PureWhite,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = seriesName,
                    color = cs.onBackground,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                val summaryMeta = buildString {
                    append("${seasons.size} Musim • ${episodes.size} Episode")
                    if (totalDurationMs > 0L) {
                        append(" • ${formatTime(totalDurationMs)}")
                    }
                }
                Text(
                    text = summaryMeta,
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }

        // Prominent Electric Blue Primary Play Button
        if (primaryEpisodeToPlay != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Button(
                    onClick = { onPlayEpisode(primaryEpisodeToPlay) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("btn_series_play_primary")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val epLabel = primaryEpisodeToPlay.episodeNumber?.let { "Episode $it" } ?: primaryEpisodeToPlay.title
                    Text(
                        text = "Putar $epLabel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Season Selector Tabs
        if (seasons.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(seasons) { season ->
                    FilterChip(
                        selected = selectedSeason == season,
                        onClick = { selectedSeason = season },
                        label = { Text("Musim $season", fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                            containerColor = cs.surface,
                            labelColor = cs.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedSeason == season,
                            borderColor = cs.outlineVariant,
                            selectedBorderColor = ElectricBlue
                        )
                    )
                }
            }
        }

        // Episodes List
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(episodesInSeason, key = { it.id }) { ep ->
                val watchPos = watchPositions[ep.id]
                val progress = if (watchPos != null && watchPos.durationMs > 0) {
                    (watchPos.positionMs.toFloat() / watchPos.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cs.surface),
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPlayEpisode(ep) }
                        .testTag("episode_item_${ep.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 104.dp, height = 62.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeepBlack)
                        ) {
                            VideoThumbnailView(
                                uriString = if (!ep.thumbnailUri.isNullOrBlank()) ep.thumbnailUri else ep.fileUri,
                                modifier = Modifier.fillMaxSize(),
                                placeholderIcon = Icons.Default.PlayArrow,
                                targetWidth = 180,
                                targetHeight = 100
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ElectricBlue.copy(alpha = 0.90f))
                                    .padding(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Putar",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (progress > 0f) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(2.5.dp),
                                    color = BrightBlue,
                                    trackColor = Color(0x66000000)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Episode ${ep.episodeNumber ?: 1}: ${ep.episodeTitle ?: ep.title}",
                                color = cs.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(ElectricBlue.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = ep.format,
                                        color = BrightBlue,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (ep.durationMs > 0) formatTime(ep.durationMs) else "HD",
                                    color = cs.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                if (progress > 0f) {
                                    Text(text = "•", color = cs.onSurfaceVariant, fontSize = 10.sp)
                                    Text(
                                        text = "${(progress * 100).toInt()}%",
                                        color = BrightBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
