package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.ui.NightModeOption

private val CinemaDarkColorScheme = darkColorScheme(
    primary = BrightBlue,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlue,
    onPrimaryContainer = PureWhite,
    secondary = SoftBlue,
    onSecondary = Color(0xFF091330),
    secondaryContainer = CobaltContainerDark,
    onSecondaryContainer = Color(0xFFE4ECFF),
    tertiary = ElectricBlue,
    onTertiary = PureWhite,
    background = DeepBlack,
    onBackground = PureWhite,
    surface = DarkNavy,
    onSurface = PureWhite,
    surfaceVariant = DarkNavyElevated,
    onSurfaceVariant = SoftGray,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1D2638),
    error = CinemaDanger,
    onError = PureWhite
)

private val AmoledDarkColorScheme = darkColorScheme(
    primary = BrightBlue,
    onPrimary = PureWhite,
    primaryContainer = ElectricBlue,
    onPrimaryContainer = PureWhite,
    secondary = SoftBlue,
    onSecondary = Color(0xFF091330),
    secondaryContainer = CobaltContainerDark,
    onSecondaryContainer = Color(0xFFE4ECFF),
    tertiary = ElectricBlue,
    onTertiary = PureWhite,
    background = AmoledBackground,
    onBackground = PureWhite,
    surface = AmoledSurface,
    onSurface = PureWhite,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = SoftGray,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1A2233),
    error = CinemaDanger,
    onError = PureWhite
)

private val CinemaLightColorScheme = lightColorScheme(
    primary = CobaltBrand,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = Color(0xFF0E2666),
    secondary = CobaltDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EEFA),
    onSecondaryContainer = Color(0xFF162C66),
    tertiary = CinemaAmber,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFE1E8F5),
    error = CinemaDanger,
    onError = Color.White
)

@Composable
fun MoviLishTheme(
    nightMode: NightModeOption = NightModeOption.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (nightMode) {
        NightModeOption.DARK -> CinemaDarkColorScheme
        NightModeOption.AMOLED_BLACK -> AmoledDarkColorScheme
        NightModeOption.LIGHT -> CinemaLightColorScheme
        NightModeOption.SYSTEM -> if (isSystemInDarkTheme()) CinemaDarkColorScheme else CinemaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MoviLishTheme(
        nightMode = if (darkTheme) NightModeOption.DARK else NightModeOption.LIGHT,
        content = content
    )
}
