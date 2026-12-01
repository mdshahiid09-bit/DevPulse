package com.devpulse.core.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.devpulse.domain.model.ThemeMode

@Immutable
data class DevPulseColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val running: Color,
    val runningContainer: Color,
    val codeBackground: Color,
    val codeLineNumber: Color,
    val diffAddedBg: Color,
    val diffRemovedBg: Color
)

private val LightDevPulseColors = DevPulseColors(
    success = Color(0xFF1A7F37),
    successContainer = Color(0xFFDAFBE1),
    warning = Color(0xFF9A6700),
    warningContainer = Color(0xFFFFF8C5),
    running = Color(0xFF0969DA),
    runningContainer = Color(0xFFDDF4FF),
    codeBackground = Color(0xFFF6F8FA),
    codeLineNumber = Color(0xFF6E7781),
    diffAddedBg = Color(0xFFE6FFEC),
    diffRemovedBg = Color(0xFFFFEBE9)
)

private val DarkDevPulseColors = DevPulseColors(
    success = Color(0xFF3FB950),
    successContainer = Color(0xFF0F2D19),
    warning = Color(0xFFD29922),
    warningContainer = Color(0xFF2E2208),
    running = Color(0xFF58A6FF),
    runningContainer = Color(0xFF0C2342),
    codeBackground = Color(0xFF0D1117),
    codeLineNumber = Color(0xFF6E7681),
    diffAddedBg = Color(0xFF12261E),
    diffRemovedBg = Color(0xFF2D1619)
)

val LocalDevPulseColors = staticCompositionLocalOf { LightDevPulseColors }

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF0969DA),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E9FF),
    onPrimaryContainer = Color(0xFF001C3B),
    secondary = Color(0xFF526070),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E4F7),
    onSecondaryContainer = Color(0xFF0F1D2A),
    tertiary = Color(0xFF6B5778),
    background = Color(0xFFF8FAFD),
    surface = Color(0xFFF8FAFD),
    surfaceVariant = Color(0xFFE6ECF5),
    error = Color(0xFFCF222E),
    errorContainer = Color(0xFFFFDAD6)
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF58A6FF),
    onPrimary = Color(0xFF002F65),
    primaryContainer = Color(0xFF0A4386),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFFBCC7D8),
    onSecondary = Color(0xFF26313F),
    secondaryContainer = Color(0xFF3C4757),
    onSecondaryContainer = Color(0xFFD8E3F4),
    tertiary = Color(0xFFD6BEE4),
    background = Color(0xFF0D1117),
    surface = Color(0xFF161B22),
    surfaceVariant = Color(0xFF21262D),
    error = Color(0xFFFF7B72),
    errorContainer = Color(0xFF5A161A)
)

private val AmoledColors: ColorScheme = DarkColors.copy(
    background = Color.Black,
    surface = Color(0xFF080A0D),
    surfaceVariant = Color(0xFF14181F)
)

val DevPulseTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

val MonospaceCodeStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 12.sp,
    lineHeight = 18.sp
)

@Composable
fun DevPulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        themeMode == ThemeMode.AMOLED -> AmoledColors
        isDark -> DarkColors
        else -> LightColors
    }

    val finalScheme = if (themeMode == ThemeMode.AMOLED) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color(0xFF07090C)
        )
    } else {
        baseScheme
    }

    val customColors = if (isDark) DarkDevPulseColors else LightDevPulseColors

    CompositionLocalProvider(LocalDevPulseColors provides customColors) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = DevPulseTypography,
            content = content
        )
    }
}
