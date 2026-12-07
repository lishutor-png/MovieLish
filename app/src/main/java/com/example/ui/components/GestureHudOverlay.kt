package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.GestureType
import com.example.player.PlayerGestureHudState
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltSoft
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.DarkOnSurfaceVariant
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite

@Composable
fun GestureHudOverlay(
    hudState: PlayerGestureHudState,
    doubleTapSeekDelta: Long?, // -10000 or +10000
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val barHeight = (maxHeight * 0.34f).coerceIn(104.dp, 168.dp)

        // Vertical Volume Indicator (Left Side of Screen)
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.VOLUME,
            enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.94f, animationSpec = tween(110)),
            exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.94f, animationSpec = tween(260)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp)
        ) {
            val percent = (hudState.valuePercent * 100).toInt().coerceIn(0, 100)
            val icon = when {
                percent == 0 -> Icons.Default.VolumeMute
                percent < 50 -> Icons.Default.VolumeDown
                else -> Icons.Default.VolumeUp
            }
            VerticalIndicatorRail(
                percent = percent,
                progressFraction = hudState.valuePercent.coerceIn(0f, 1f),
                barHeight = barHeight,
                icon = icon,
                contentDescription = "Volume $percent%",
                containerTag = "hud_volume",
                barTag = "hud_volume_bar",
                percentTag = "hud_volume_percent"
            )
        }

        // Vertical Brightness Indicator (Right Side of Screen)
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.BRIGHTNESS,
            enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.94f, animationSpec = tween(110)),
            exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.94f, animationSpec = tween(260)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 20.dp)
        ) {
            val percent = (hudState.valuePercent * 100).toInt().coerceIn(0, 100)
            val icon = when {
                percent < 35 -> Icons.Default.BrightnessLow
                percent < 75 -> Icons.Default.BrightnessMedium
                else -> Icons.Default.BrightnessHigh
            }
            VerticalIndicatorRail(
                percent = percent,
                progressFraction = hudState.valuePercent.coerceIn(0f, 1f),
                barHeight = barHeight,
                icon = icon,
                contentDescription = "Kecerahan $percent%",
                containerTag = "hud_brightness",
                barTag = "hud_brightness_bar",
                percentTag = "hud_brightness_percent"
            )
        }

        // Horizontal Drag Seeking HUD
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.SEEK,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            val deltaSec = hudState.seekDeltaMs / 1000
            val deltaPrefix = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"

            Box(
                modifier = Modifier
                    .background(DeepBlack.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .border(1.dp, ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_seek"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (deltaSec >= 0) Icons.Default.FastForward else Icons.Default.FastRewind,
                        contentDescription = "Seek",
                        tint = BrightBlue,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = formatTime(hudState.seekTargetMs),
                            color = PureWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Geser: $deltaPrefix",
                            color = DarkOnSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Aspect Ratio Notification HUD
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.ASPECT_RATIO,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                modifier = Modifier
                    .background(DeepBlack.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .border(1.dp, ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_aspect_ratio"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AspectRatio,
                        contentDescription = "Rasio Layar",
                        tint = BrightBlue,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = hudState.message.ifBlank { "Rasio Diubah" },
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Screen Orientation Status HUD
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.ORIENTATION,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                modifier = Modifier
                    .background(DeepBlack.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .border(1.dp, CobaltBright, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_orientation_info"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ScreenRotation,
                        contentDescription = "Orientasi Layar",
                        tint = CobaltSoft,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = hudState.message.ifBlank { "Orientasi Layar" },
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Screen Lock Status HUD
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.LOCK_INFO,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            val isLockedMsg = hudState.message.contains("Terkunci", ignoreCase = true)
            Box(
                modifier = Modifier
                    .background(DarkBackground.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .border(1.dp, if (isLockedMsg) CinemaAmber.copy(alpha = 0.45f) else CobaltBright.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_lock_info"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isLockedMsg) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Status Kunci",
                        tint = if (isLockedMsg) CinemaAmber else CobaltSoft,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = hudState.message,
                        color = PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Sleep Timer Status HUD
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.SLEEP_TIMER,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                modifier = Modifier
                    .background(DarkBackground.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .border(1.dp, CobaltBright, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_sleep_timer_info"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = "Timer Tidur",
                        tint = CobaltSoft,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = hudState.message,
                        color = PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Audio Track & Audio Effects HUD
        AnimatedVisibility(
            visible = hudState.isVisible && (hudState.gestureType == GestureType.AUDIO_TRACK || hudState.gestureType == GestureType.AUDIO_EFFECT),
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                modifier = Modifier
                    .background(DarkBackground.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .border(1.dp, CobaltBright, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_audio_info"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (hudState.gestureType == GestureType.AUDIO_TRACK) Icons.Default.Audiotrack else Icons.Default.GraphicEq,
                        contentDescription = "Audio Info",
                        tint = CobaltSoft,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = hudState.message,
                        color = PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Repeat Mode Status HUD
        AnimatedVisibility(
            visible = hudState.isVisible && hudState.gestureType == GestureType.REPEAT_MODE,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            Box(
                modifier = Modifier
                    .background(DarkBackground.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .border(1.dp, CobaltBright, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("hud_repeat_mode_info"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = "Mode Putar",
                        tint = CobaltSoft,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = hudState.message,
                        color = PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Double Tap 10s Indicator (Positioned left or right based on seek direction)
        AnimatedVisibility(
            visible = doubleTapSeekDelta != null,
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.align(if ((doubleTapSeekDelta ?: 0L) < 0) Alignment.CenterStart else Alignment.CenterEnd)
        ) {
            val isForward = (doubleTapSeekDelta ?: 0L) > 0
            Box(
                modifier = Modifier
                    .padding(horizontal = 36.dp)
                    .background(DeepBlack.copy(alpha = 0.90f), RoundedCornerShape(14.dp))
                    .border(1.dp, BrightBlue.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag(if (isForward) "hud_double_tap_forward" else "hud_double_tap_rewind"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
                        contentDescription = "Double tap 10s",
                        tint = BrightBlue,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isForward) "+10 Detik" else "-10 Detik",
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalIndicatorRail(
    percent: Int,
    progressFraction: Float,
    barHeight: Dp,
    icon: ImageVector,
    contentDescription: String,
    containerTag: String,
    barTag: String,
    percentTag: String
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 70),
        label = "vertical_indicator_fill"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(DarkNavy.copy(alpha = 0.84f))
            .border(1.dp, ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp)
            .testTag(containerTag)
    ) {
        Text(
            text = "$percent%",
            color = PureWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(percentTag)
        )

        Box(
            modifier = Modifier
                .width(8.dp)
                .height(barHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x33FFFFFF))
                .testTag(barTag),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedProgress)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(BrightBlue, ElectricBlue)
                        )
                    )
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = BrightBlue,
            modifier = Modifier.size(22.dp)
        )
    }
}

fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val hours = minutes / 60
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes % 60, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
