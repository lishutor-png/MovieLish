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
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AudioSettingsState
import com.example.data.model.AudioTrackItem
import com.example.data.model.SimpleEqualizerPreset
import com.example.ui.theme.CinemaAmber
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
fun AudioSettingsSheet(
    audioState: AudioSettingsState,
    availableAudioTracks: List<AudioTrackItem>,
    selectedAudioTrackIndex: Int?,
    onUpdateAudioState: (AudioSettingsState) -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onToggleAudioOnlyMode: (Boolean) -> Unit,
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
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = CobaltSoft,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Kontrol Audio",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkOnSurface
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp).testTag("btn_close_audio_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup",
                        tint = DarkOnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Audio-Only Mode Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (audioState.isAudioOnlyMode) CobaltContainerDark else DarkSurface
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(CobaltBrand.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = CobaltSoft,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Mode Hanya Audio",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkOnSurface
                            )
                            Text(
                                text = "Layar hitam hemat baterai untuk mendengar audio",
                                fontSize = 11.sp,
                                color = DarkOnSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = audioState.isAudioOnlyMode,
                        onCheckedChange = {
                            onToggleAudioOnlyMode(it)
                            onUpdateAudioState(audioState.copy(isAudioOnlyMode = it))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CobaltBrand,
                            uncheckedThumbColor = DarkOnSurfaceVariant,
                            uncheckedTrackColor = DarkSurfaceVariant
                        ),
                        modifier = Modifier.testTag("switch_audio_only_mode")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Volume Control & Volume Boost (> 100%)
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // System Volume Slider (0% - 100%)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = CobaltSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Volume Suara",
                                fontSize = 13.sp,
                                color = DarkOnSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${audioState.volumePercent}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CobaltSoft
                        )
                    }

                    Slider(
                        value = audioState.volumePercent.toFloat(),
                        onValueChange = {
                            onUpdateAudioState(audioState.copy(volumePercent = it.toInt()))
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = CobaltBright,
                            activeTrackColor = CobaltBrand,
                            inactiveTrackColor = DarkOutline
                        ),
                        modifier = Modifier.testTag("slider_volume_normal")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Volume Boost (> 100% up to 200%)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SurroundSound,
                                contentDescription = null,
                                tint = if (audioState.volumeBoostPercent > 0) CinemaAmber else DarkOnSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Penguat Suara (Volume > 100%)",
                                fontSize = 13.sp,
                                color = DarkOnSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val totalVol = audioState.volumePercent + audioState.volumeBoostPercent
                        Text(
                            text = if (audioState.volumeBoostPercent > 0) "$totalVol% (+${audioState.volumeBoostPercent}%)" else "Mati (100%)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (audioState.volumeBoostPercent > 0) CinemaAmber else DarkOnSurfaceVariant
                        )
                    }

                    Slider(
                        value = audioState.volumeBoostPercent.toFloat(),
                        onValueChange = {
                            onUpdateAudioState(audioState.copy(volumeBoostPercent = it.toInt()))
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = CinemaAmber,
                            activeTrackColor = Color(0xFFD97706),
                            inactiveTrackColor = DarkOutline
                        ),
                        modifier = Modifier.testTag("slider_volume_boost")
                    )

                    Text(
                        text = "Amplifikasi audio software hingga 200% untuk video dengan rekaman suara kecil.",
                        fontSize = 11.sp,
                        color = DarkOnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 3. Simple Equalizer & Bass Boost
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Equalizer Sederhana",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkOnSurface
                        )
                        Text(
                            text = audioState.equalizerPreset.displayName,
                            fontSize = 12.sp,
                            color = CobaltSoft,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Preset Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presetsRow1 = listOf(
                            SimpleEqualizerPreset.NORMAL,
                            SimpleEqualizerPreset.CINEMA,
                            SimpleEqualizerPreset.BASS_BOOST
                        )
                        presetsRow1.forEach { preset ->
                            FilterChip(
                                selected = audioState.equalizerPreset == preset,
                                onClick = {
                                    onUpdateAudioState(
                                        audioState.copy(
                                            equalizerPreset = preset,
                                            bassBoostPercent = if (preset == SimpleEqualizerPreset.BASS_BOOST) 80 else audioState.bassBoostPercent
                                        )
                                    )
                                },
                                label = { Text(preset.displayName, fontSize = 11.sp) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltBrand,
                                    selectedLabelColor = Color.White,
                                    containerColor = DarkBackground,
                                    labelColor = DarkOnSurfaceVariant
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presetsRow2 = listOf(
                            SimpleEqualizerPreset.VOCAL,
                            SimpleEqualizerPreset.POP,
                            SimpleEqualizerPreset.ROCK
                        )
                        presetsRow2.forEach { preset ->
                            FilterChip(
                                selected = audioState.equalizerPreset == preset,
                                onClick = {
                                    onUpdateAudioState(audioState.copy(equalizerPreset = preset))
                                },
                                label = { Text(preset.displayName, fontSize = 11.sp) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltBrand,
                                    selectedLabelColor = Color.White,
                                    containerColor = DarkBackground,
                                    labelColor = DarkOnSurfaceVariant
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bass Boost Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Penguat Bass (Bass Boost)",
                            fontSize = 13.sp,
                            color = DarkOnSurface
                        )
                        Text(
                            text = "${audioState.bassBoostPercent}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CobaltSoft
                        )
                    }

                    Slider(
                        value = audioState.bassBoostPercent.toFloat(),
                        onValueChange = {
                            onUpdateAudioState(audioState.copy(bassBoostPercent = it.toInt()))
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = CobaltBright,
                            activeTrackColor = CobaltBrand,
                            inactiveTrackColor = DarkOutline
                        ),
                        modifier = Modifier.testTag("slider_bass_boost")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 4. Audio Track Selection
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Audiotrack,
                            contentDescription = null,
                            tint = CobaltSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pilihan Audio Track",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkOnSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (availableAudioTracks.isEmpty()) {
                        Text(
                            text = "Trek audio bawaan (Stereo Default)",
                            fontSize = 13.sp,
                            color = DarkOnSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            availableAudioTracks.forEach { track ->
                                val isSelected = track.index == selectedAudioTrackIndex ||
                                        (selectedAudioTrackIndex == null && track.isSelected)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) CobaltContainerDark else DarkBackground)
                                        .border(
                                            1.dp,
                                            if (isSelected) CobaltBright else Color.Transparent,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onSelectAudioTrack(track.index) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = track.title,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = DarkOnSurface
                                        )
                                        if (track.language.isNotEmpty()) {
                                            Text(
                                                text = "Bahasa: ${track.language}",
                                                fontSize = 11.sp,
                                                color = DarkOnSurfaceVariant
                                            )
                                        }
                                    }

                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Dipilih",
                                            tint = CobaltSoft,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 5. Audio Synchronization (Delay Sync Offset)
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                tint = CobaltSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sinkronisasi Audio",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkOnSurface
                            )
                        }

                        Text(
                            text = if (audioState.audioDelayMs == 0L) "Sinkron (0 ms)" else "${if (audioState.audioDelayMs > 0) "+" else ""}${audioState.audioDelayMs} ms",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (audioState.audioDelayMs != 0L) CinemaAmber else CobaltSoft
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUpdateAudioState(audioState.copy(audioDelayMs = audioState.audioDelayMs - 50L))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("-50 ms", fontSize = 12.sp, color = DarkOnSurface)
                        }

                        Button(
                            onClick = {
                                onUpdateAudioState(audioState.copy(audioDelayMs = 0L))
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset (0)", fontSize = 12.sp, color = DarkOnSurface)
                        }

                        OutlinedButton(
                            onClick = {
                                onUpdateAudioState(audioState.copy(audioDelayMs = audioState.audioDelayMs + 50L))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+50 ms", fontSize = 12.sp, color = DarkOnSurface)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Atur keterlambatan suara jika audio mendahului atau tertinggal dari video.",
                        fontSize = 11.sp,
                        color = DarkOnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
