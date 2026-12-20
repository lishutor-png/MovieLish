package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.CinemaDanger
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftGray

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StopWarningOverlay(
    isScheduledStop: Boolean,
    message: String,
    remainingSeconds: Long,
    onAddMinutes: (Int) -> Unit,
    onCancelOrSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rootTag = if (isScheduledStop) "scheduled_stop_warning_overlay" else "sleep_timer_warning_overlay"
    val cancelLabel = if (isScheduledStop) "Abaikan jadwal hari ini" else "Batalkan Timer"
    val title = if (isScheduledStop) "Jadwal Berhenti Harian" else "Timer Tidur"
    val mins = (remainingSeconds / 60).coerceAtLeast(0)
    val secs = (remainingSeconds % 60).coerceAtLeast(0)
    val countdown = String.format("%02d:%02d", mins, secs)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(rootTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(DarkNavy.copy(alpha = 0.96f))
                .border(1.dp, BrightBlue.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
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
                            .background(ElectricBlue.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isScheduledStop) Icons.Default.Schedule else Icons.Default.Bedtime,
                            contentDescription = null,
                            tint = BrightBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            color = PureWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = message,
                            color = SoftGray,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElectricBlue.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = countdown,
                        color = BrightBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val extendOptions = listOf(
                5 to "Tambah 5 Menit",
                10 to "Tambah 10 Menit",
                15 to "Tambah 15 Menit",
                30 to "Tambah 30 Menit",
                60 to "Tambah 1 Jam"
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                extendOptions.forEach { (minutes, label) ->
                    OutlinedButton(
                        onClick = { onAddMinutes(minutes) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BrightBlue.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ElectricBlue.copy(alpha = 0.14f),
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag(
                                if (isScheduledStop) "btn_sched_add_${minutes}m"
                                else "btn_sleep_warn_add_${minutes}m"
                            )
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = onCancelOrSkip,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaDanger
                    ),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag(
                            if (isScheduledStop) "btn_sched_skip_today"
                            else "btn_sleep_warn_cancel"
                        )
                ) {
                    Text(
                        text = cancelLabel,
                        color = PureWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
