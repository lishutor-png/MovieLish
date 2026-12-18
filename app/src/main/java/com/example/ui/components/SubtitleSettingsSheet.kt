package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SubtitleBackgroundStyle
import com.example.data.model.SubtitleFontFamily
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.SubtitleTrack
import com.example.data.model.SubtitleVerticalPosition
import com.example.ui.theme.CobaltBrand
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltContainerDark
import com.example.ui.theme.CobaltSoft
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOnSurface
import com.example.ui.theme.DarkOnSurfaceVariant
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSettingsSheet(
    tracks: List<SubtitleTrack>,
    selectedTrackId: String?,
    config: SubtitleStyleConfig,
    onSelectTrack: (String?) -> Unit,
    onUpdateConfig: (SubtitleStyleConfig) -> Unit,
    onResetToGlobal: () -> Unit,
    onPickExternalFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkBackground,
        contentColor = DarkOnSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = null,
                        tint = CobaltSoft,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Pengaturan Subtitle",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkOnSurface
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("btn_close_subtitle_sheet")) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup",
                        tint = DarkOnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Per-Video Settings Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (config.isCustomForVideo) CobaltContainerDark else DarkSurface
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CobaltBrand.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    tint = CobaltSoft,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Simpan Khusus Video Ini",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkOnSurface
                                )
                                Text(
                                    text = if (config.isCustomForVideo) "Pengaturan subtitle tersimpan khusus untuk video ini" else "Mengikuti gaya subtitle global",
                                    fontSize = 11.sp,
                                    color = DarkOnSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = config.isCustomForVideo,
                            onCheckedChange = { isCustom ->
                                onUpdateConfig(config.copy(isCustomForVideo = isCustom))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CobaltBrand,
                                uncheckedThumbColor = DarkOnSurfaceVariant,
                                uncheckedTrackColor = DarkSurfaceVariant
                            ),
                            modifier = Modifier.testTag("switch_per_video_subtitle")
                        )
                    }

                    if (config.isCustomForVideo) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = onResetToGlobal,
                                colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("btn_reset_subtitle_to_global")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = CobaltSoft
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Kembalikan ke Global",
                                    fontSize = 12.sp,
                                    color = DarkOnSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Subtitle Selection
            Text(
                text = "Trek Subtitle",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkOnSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Off option
            Card(
                onClick = { onSelectTrack(null) },
                colors = CardDefaults.cardColors(
                    containerColor = if (selectedTrackId == null) CobaltContainerDark else DarkSurface
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .testTag("track_off")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nonaktifkan Subtitle",
                        color = if (selectedTrackId == null) CobaltSoft else DarkOnSurface,
                        fontWeight = if (selectedTrackId == null) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedTrackId == null) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = CobaltSoft)
                    }
                }
            }

            if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkSurface)
                        .padding(12.dp)
                        .testTag("subtitle_empty_tracks")
                ) {
                    Text(
                        text = "Tidak ada trek subtitle internal terdeteksi di video ini. Anda tetap dapat memuat file eksternal (.SRT / .VTT / .ASS).",
                        color = DarkOnSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Available Tracks
            tracks.forEach { track ->
                val isSelected = selectedTrackId == track.id
                Card(
                    onClick = { onSelectTrack(track.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) CobaltContainerDark else DarkSurface
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .testTag("track_${track.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = track.label,
                                    color = if (isSelected) CobaltSoft else DarkOnSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (track.isEmbedded) CobaltBrand.copy(alpha = 0.24f)
                                            else DarkSurfaceVariant
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (track.isEmbedded) "MKV Internal" else "Eksternal",
                                        color = if (track.isEmbedded) CobaltSoft else DarkOnSurfaceVariant,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            val langText = if (track.language == "und") "UMUM" else track.language.uppercase()
                            Text(
                                text = "$langText • Format ${track.format}",
                                color = DarkOnSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = CobaltSoft)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Button to load external SRT/VTT/ASS file
            OutlinedButton(
                onClick = onPickExternalFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_load_external_subtitle"),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = CobaltSoft
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Muat File Subtitle Eksternal (.SRT / .VTT / .ASS)")
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 1. Jenis Font Subtitle (Font Family)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextFields, contentDescription = null, tint = CobaltSoft, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Jenis Font Subtitle",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkOnSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val fonts = listOf(
                    SubtitleFontFamily.DEFAULT to "Default",
                    SubtitleFontFamily.SANS_SERIF to "Sans",
                    SubtitleFontFamily.SERIF to "Serif",
                    SubtitleFontFamily.MONOSPACE to "Mono",
                    SubtitleFontFamily.CURSIVE to "Cursive"
                )
                fonts.forEach { (family, label) ->
                    FilterChip(
                        selected = config.fontFamily == family,
                        onClick = { onUpdateConfig(config.copy(fontFamily = family)) },
                        label = { Text(label, fontSize = 12.sp) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltBrand,
                            selectedLabelColor = Color.White,
                            containerColor = DarkSurface,
                            labelColor = DarkOnSurfaceVariant
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. Subtitle Position
            Text(
                text = "Posisi Vertikal Subtitle",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkOnSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubtitleVerticalPosition.entries.forEach { pos ->
                    val label = when (pos) {
                        SubtitleVerticalPosition.BOTTOM -> "Bawah"
                        SubtitleVerticalPosition.CENTER -> "Tengah"
                        SubtitleVerticalPosition.TOP -> "Atas"
                    }
                    FilterChip(
                        selected = config.verticalPosition == pos,
                        onClick = { onUpdateConfig(config.copy(verticalPosition = pos)) },
                        label = { Text(label) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltBrand,
                            selectedLabelColor = Color.White,
                            containerColor = DarkSurface,
                            labelColor = DarkOnSurfaceVariant
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Vertical Offset Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Jarak Tepi (Offset)",
                    fontSize = 13.sp,
                    color = DarkOnSurfaceVariant
                )
                Text(
                    text = "${config.verticalOffsetDp} dp",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = CobaltSoft
                )
            }
            Slider(
                value = config.verticalOffsetDp.toFloat(),
                onValueChange = { onUpdateConfig(config.copy(verticalOffsetDp = it.toInt())) },
                valueRange = 10f..120f,
                colors = SliderDefaults.colors(
                    thumbColor = CobaltBright,
                    activeTrackColor = CobaltBrand,
                    inactiveTrackColor = DarkOutline
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Subtitle Size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ukuran Teks Subtitle",
                    fontSize = 13.sp,
                    color = DarkOnSurfaceVariant
                )
                Text(
                    text = "${config.fontSizeSp} sp",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = CobaltSoft
                )
            }
            Slider(
                value = config.fontSizeSp.toFloat(),
                onValueChange = { onUpdateConfig(config.copy(fontSizeSp = it.toInt())) },
                valueRange = 14f..32f,
                colors = SliderDefaults.colors(
                    thumbColor = CobaltBright,
                    activeTrackColor = CobaltBrand,
                    inactiveTrackColor = DarkOutline
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Subtitle Text Color
            Text(
                text = "Warna Teks Subtitle",
                fontSize = 13.sp,
                color = DarkOnSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val colors = listOf(
                    0xFFFFFFFF to "Putih",
                    0xFFFACC15 to "Kuning",
                    0xFF38BDF8 to "Sian",
                    0xFF4ADE80 to "Hijau",
                    0xFFF43F5E to "Merah Muda",
                    0xFFFB923C to "Oranye"
                )
                colors.forEach { (hex, _) ->
                    val isSelected = config.textColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(hex))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) CobaltBright else Color(0x66000000),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onUpdateConfig(config.copy(textColorHex = hex)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Background Style
            Text(
                text = "Latar Belakang Subtitle",
                fontSize = 13.sp,
                color = DarkOnSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubtitleBackgroundStyle.entries.forEach { style ->
                    val label = when (style) {
                        SubtitleBackgroundStyle.TRANSLUCENT_BLACK -> "Transparan"
                        SubtitleBackgroundStyle.SOLID_BLACK -> "Pekat"
                        SubtitleBackgroundStyle.SHADOW_OUTLINE -> "Bayangan"
                        SubtitleBackgroundStyle.NONE -> "Polos"
                    }
                    FilterChip(
                        selected = config.backgroundStyle == style,
                        onClick = { onUpdateConfig(config.copy(backgroundStyle = style)) },
                        label = { Text(label, fontSize = 12.sp) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltBrand,
                            selectedLabelColor = Color.White,
                            containerColor = DarkSurface,
                            labelColor = DarkOnSurfaceVariant
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 6. Subtitle Audio Sync Delay
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = DarkOnSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sinkronisasi Waktu Subtitle",
                        fontSize = 13.sp,
                        color = DarkOnSurface
                    )
                }
                val sec = config.timingOffsetMs / 1000f
                Text(
                    text = "${if (sec > 0) "+$sec" else "$sec"}s",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = CobaltSoft
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(-2000L, -1000L, -500L, 0L, 500L, 1000L, 2000L).forEach { offset ->
                    val sec = offset / 1000f
                    val label = if (offset == 0L) "0s" else if (offset > 0) "+${sec}s" else "${sec}s"
                    FilterChip(
                        selected = config.timingOffsetMs == offset,
                        onClick = { onUpdateConfig(config.copy(timingOffsetMs = offset)) },
                        label = { Text(label, fontSize = 11.sp) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltBrand,
                            selectedLabelColor = Color.White,
                            containerColor = DarkSurface,
                            labelColor = DarkOnSurfaceVariant
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
