package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.ScheduledStopManager
import com.example.player.ScheduledStopState
import com.example.player.SleepTimerOption
import com.example.player.SleepTimerState
import com.example.ui.NightModeOption
import com.example.ui.components.MoviLishCinemaLogo
import com.example.ui.components.SleepTimerSheet
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentNightMode: NightModeOption,
    onSelectNightMode: (NightModeOption) -> Unit,
    isBackgroundPlayEnabled: Boolean = true,
    onToggleBackgroundPlay: () -> Unit = {},
    screenSleepWhenPaused: Boolean = true,
    onToggleScreenSleepWhenPaused: () -> Unit = {},
    sleepTimerState: SleepTimerState = SleepTimerState(),
    sleepTimerRemainingSeconds: Long = 0L,
    onSetSleepTimer: (SleepTimerState) -> Unit = {},
    scheduledStopState: ScheduledStopState = ScheduledStopState(),
    onUpdateScheduledStop: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onSkipScheduledStopToday: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background)
            .testTag("settings_screen_root"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoviLishCinemaLogo(size = 42.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Pengaturan",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onBackground
                    )
                    Text(
                        text = "Tampilan, pemutaran latar, gestur, dan subtitle",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Section 1: Tampilan
        item {
            Text(
                text = "Tampilan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val modes = listOf(
                        NightModeOption.DARK to Triple("Mode Sinema Gelap", "Latar hitam pekat dengan aksen biru elegan", Icons.Default.DarkMode),
                        NightModeOption.AMOLED_BLACK to Triple("Mode Malam Murni (AMOLED)", "Hitam murni 100% hemat daya layar", Icons.Default.Nightlight),
                        NightModeOption.LIGHT to Triple("Mode Terang", "Tampilan cerah bersih dengan aksen biru", Icons.Default.LightMode)
                    )

                    modes.forEach { (mode, data) ->
                        val (title, subtitle, icon) = data
                        val isSelected = currentNightMode == mode

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) ElectricBlue.copy(alpha = 0.14f) else Color.Transparent
                                )
                                .clickable { onSelectNightMode(mode) }
                                .padding(vertical = 12.dp, horizontal = 12.dp)
                                .testTag("night_mode_${mode.name}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) ElectricBlue.copy(alpha = 0.22f) else cs.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) BrightBlue else cs.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = if (isSelected) BrightBlue else cs.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = subtitle,
                                    color = cs.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = BrightBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Pemutaran & Gestur
        item {
            Text(
                text = "Pemutaran & Gestur",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_pip_settings")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = BrightBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Pemutaran Latar Belakang",
                                    color = cs.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Audio tetap berjalan saat aplikasi diminimalkan",
                                    color = cs.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Switch(
                            checked = isBackgroundPlayEnabled,
                            onCheckedChange = { onToggleBackgroundPlay() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = ElectricBlue,
                                uncheckedThumbColor = cs.onSurfaceVariant,
                                uncheckedTrackColor = cs.surfaceVariant
                            ),
                            modifier = Modifier.testTag("switch_background_play")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.surfaceVariant)
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = BrightBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Picture-in-Picture (PiP)",
                                    color = cs.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tekan ikon PiP di pemutar video atau tekan Beranda untuk menonton dalam jendela mengambang.",
                                color = cs.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GestureGuideRow(
                        icon = Icons.Default.LightMode,
                        title = "Geser Vertikal Kiri: Kecerahan Layar",
                        subtitle = "Atur kecerahan layar langsung tanpa membuka panel sistem"
                    )
                    GestureGuideRow(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        title = "Geser Vertikal Kanan: Volume Suara",
                        subtitle = "Kontrol volume halus dari 0% hingga 100%"
                    )
                    GestureGuideRow(
                        icon = Icons.Default.FastForward,
                        title = "Geser Horisontal: Lompat Durasi",
                        subtitle = "Geser kanan/kiri untuk maju atau mundur cepat"
                    )
                    GestureGuideRow(
                        icon = Icons.Default.TouchApp,
                        title = "Ketuk Dua Kali: Lompat 10 Detik",
                        subtitle = "Sisi kiri untuk mundur 10 detik, sisi kanan untuk maju 10 detik"
                    )
                }
            }
        }

        // Section 3: Layanan & Fitur
        item {
            Text(
                text = "Fitur Pemutar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Subtitles, contentDescription = null, tint = BrightBlue, modifier = Modifier.size(19.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Dukungan Subtitle Fleksibel",
                            color = cs.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Mendukung format SRT & VTT, pengaturan posisi vertikal, jarak tepi, ukuran font, gaya latar, dan sinkronisasi waktu.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Screen Sleep When Paused toggle card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_screen_sleep_settings")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenLockPortrait,
                                contentDescription = null,
                                tint = BrightBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Screen Sleep When Paused",
                                color = cs.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Biarkan layar mati mengikuti batas waktu Android saat video dijeda",
                                color = cs.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Switch(
                        checked = screenSleepWhenPaused,
                        onCheckedChange = { onToggleScreenSleepWhenPaused() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = ElectricBlue,
                            uncheckedThumbColor = cs.onSurfaceVariant,
                            uncheckedTrackColor = cs.surfaceVariant
                        ),
                        modifier = Modifier.testTag("switch_screen_sleep_when_paused")
                    )
                }
            }
        }

        // Interactive Sleep Timer card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(
                    1.dp,
                    if (sleepTimerState.option != SleepTimerOption.OFF) BrightBlue else cs.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showSleepTimerSheet = true }
                    .testTag("card_settings_sleep_timer")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Bedtime, contentDescription = null, tint = BrightBlue, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Sleep Timer / Auto Stop",
                                    color = cs.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                val statusText = when {
                                    sleepTimerState.option == SleepTimerOption.OFF -> "Nonaktif • Ketuk untuk mengatur"
                                    sleepTimerState.option == SleepTimerOption.END_OF_VIDEO -> "Aktif • Berhenti di akhir video"
                                    else -> {
                                        val mins = (sleepTimerRemainingSeconds / 60).coerceAtLeast(0)
                                        val secs = (sleepTimerRemainingSeconds % 60).coerceAtLeast(0)
                                        String.format("Aktif • Sisa %02d:%02d", mins, secs)
                                    }
                                }
                                Text(
                                    text = statusText,
                                    color = if (sleepTimerState.option != SleepTimerOption.OFF) BrightBlue else cs.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = if (sleepTimerState.option != SleepTimerOption.OFF) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showSleepTimerSheet = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BrightBlue.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("btn_open_settings_sleep_timer")
                        ) {
                            Text(
                                text = if (sleepTimerState.option == SleepTimerOption.OFF) "Atur" else "Ubah",
                                color = BrightBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Preset 5, 10, 15, 30, 45, 60, 90, 120 menit, atau waktu kustom. Peringatan muncul sekali sebelum pemutaran berhenti.",
                        color = cs.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Daily Scheduled Stop card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(
                    1.dp,
                    if (scheduledStopState.enabled) BrightBlue else cs.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_scheduled_stop")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = BrightBlue, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Scheduled Stop (Jadwal Harian)",
                                    color = cs.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (scheduledStopState.enabled) {
                                        "Setiap hari ${ScheduledStopManager.formatTimeHm(scheduledStopState.hour, scheduledStopState.minute)}"
                                    } else {
                                        "Nonaktif"
                                    },
                                    color = if (scheduledStopState.enabled) BrightBlue else cs.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = if (scheduledStopState.enabled) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }

                        Switch(
                            checked = scheduledStopState.enabled,
                            onCheckedChange = { isOn ->
                                onUpdateScheduledStop(isOn, scheduledStopState.hour, scheduledStopState.minute)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = ElectricBlue,
                                uncheckedThumbColor = cs.onSurfaceVariant,
                                uncheckedTrackColor = cs.surfaceVariant
                            ),
                            modifier = Modifier.testTag("switch_scheduled_stop")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.surfaceVariant)
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Jadwal berikutnya: ${scheduledStopState.nextTriggerLabel}",
                                color = cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("text_next_scheduled_stop")
                            )
                            Text(
                                text = "Hanya menghentikan pemutaran dan audio Movie Lish lalu membiarkan layar tidur normal sesuai pengaturan Android.",
                                color = cs.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showTimePickerDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("btn_pick_scheduled_time")
                        ) {
                            Text(
                                text = "Pilih Jam (${ScheduledStopManager.formatTimeHm(scheduledStopState.hour, scheduledStopState.minute)})",
                                color = PureWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (scheduledStopState.enabled) {
                            OutlinedButton(
                                onClick = onSkipScheduledStopToday,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, cs.outlineVariant),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("btn_settings_skip_today")
                            ) {
                                Text(
                                    text = "Abaikan Hari Ini",
                                    color = cs.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Tentang
        item {
            Text(
                text = "Tentang",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MoviLishCinemaLogo(size = 38.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Movie Lish",
                                color = cs.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Cinematic Modern Edition • v1.0.0",
                                color = cs.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pemutar video sinema minimalis dan responsif untuk film, serial, subtitle kustom, sinkronisasi cloud, serta pemutaran offline.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            state = sleepTimerState,
            onSetTimer = { newState ->
                onSetSleepTimer(newState)
                showSleepTimerSheet = false
            },
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showTimePickerDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = scheduledStopState.hour,
            initialMinute = scheduledStopState.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            containerColor = cs.surface,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    text = "Pilih Jam Berhenti Harian",
                    color = cs.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateScheduledStop(true, pickerState.hour, pickerState.minute)
                        showTimePickerDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_confirm_scheduled_time")
                ) {
                    Text("Simpan", color = PureWhite, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTimePickerDialog = false },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Batal", color = cs.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun GestureGuideRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ElectricBlue.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BrightBlue,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                color = cs.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = cs.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}
