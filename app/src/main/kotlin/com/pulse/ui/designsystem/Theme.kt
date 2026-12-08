package com.pulse.ui.designsystem

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// Soft Pastel M3 Palette (Lavender/Periwinkle + Sage + Peach + Sky)
private val PastelLightColors = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFF4A6B5D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEEE0),
    onSecondaryContainer = Color(0xFF062118),
    tertiary = Color(0xFF8C5346),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDAD2),
    onTertiaryContainer = Color(0xFF390B04),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1C1B20),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454E),
    surfaceContainerLow = Color(0xFFF6F2FA),
    surfaceContainer = Color(0xFFF0ECF5),
    surfaceContainerHigh = Color(0xFFEAE6F0),
    outline = Color(0xFF7A757F),
    outlineVariant = Color(0xFFCAC4CF),
)

private val PastelDarkColors = darkColorScheme(
    primary = Color(0xFFCDBCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFB1D1C3),
    onSecondary = Color(0xFF1C382D),
    secondaryContainer = Color(0xFF335044),
    onSecondaryContainer = Color(0xFFCDEEE0),
    tertiary = Color(0xFFFFB4A4),
    onTertiary = Color(0xFF542319),
    tertiaryContainer = Color(0xFF703B30),
    onTertiaryContainer = Color(0xFFFFDAD2),
    background = Color(0xFF141318),
    onBackground = Color(0xFFE6E1E9),
    surface = Color(0xFF141318),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF49454E),
    onSurfaceVariant = Color(0xFFCAC4CF),
    surfaceContainerLow = Color(0xFF1C1B20),
    surfaceContainer = Color(0xFF201F25),
    surfaceContainerHigh = Color(0xFF2B2930),
    outline = Color(0xFF948F99),
    outlineVariant = Color(0xFF49454E),
)

private val InstantMotion = object : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

private fun ColorScheme.dusk(k: Float = 0.03f): ColorScheme = copy(
    background = lerp(background, onSurface, k),
    surface = lerp(surface, onSurface, k),
)

private fun ColorScheme.oled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0D),
    surfaceContainer = Color(0xFF121216),
)

val LocalCalmMotion = staticCompositionLocalOf { false }

@Composable
fun PulseTheme(
    darkMode: String = "system",
    oledBlack: Boolean = false,
    dynamicColor: Boolean = false,
    calmMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (darkMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    var scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> PastelDarkColors
        else -> PastelLightColors
    }
    scheme = if (isDark && oledBlack) scheme.oled() else scheme.dusk()

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalCalmMotion provides calmMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = if (calmMotion) InstantMotion else MotionScheme.expressive(),
            typography = PulseTypography,
            content = content,
        )
    }
}
