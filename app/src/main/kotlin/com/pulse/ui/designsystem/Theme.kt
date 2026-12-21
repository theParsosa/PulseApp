package com.pulse.ui.designsystem

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Immutable
data class PulseAccentPreset(
    val id: String,
    val labelFa: String,
    val swatchLight: Color,
    val swatchDark: Color,
    val light: ColorScheme,
    val dark: ColorScheme,
)

// Signature Pulse Brand Palette — balanced multi-hue ribbon harmony (Teal / Violet / Coral-Amber)
private val PulseBrandLightColors = lightColorScheme(
    primary = Color(0xFF0E7F78),             // Calm logo teal (primary action — no purple overload)
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBFEEE9),    // Airy aqua-teal container
    onPrimaryContainer = Color(0xFF002421),
    secondary = Color(0xFF6B3FD1),           // Logo violet (highlights, focus, badges)
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBE0FF),
    onSecondaryContainer = Color(0xFF23005B),
    tertiary = Color(0xFFD95826),            // Logo coral-amber (energy, essential priorities)
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDD0),
    onTertiaryContainer = Color(0xFF3A0D00),
    background = Color(0xFFFCFBF8),          // Warm neutral gallery pearl (lets all 3 hues sing!)
    onBackground = Color(0xFF19191E),
    surface = Color(0xFFFCFBF8),
    onSurface = Color(0xFF19191E),
    surfaceVariant = Color(0xFFE4E1E8),
    onSurfaceVariant = Color(0xFF47454E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F0F4),
    surfaceContainer = Color(0xFFEAE6ED),    // Crisp separation against #FCFBF8 background
    surfaceContainerHigh = Color(0xFFE0DCE5),
    surfaceContainerHighest = Color(0xFFD7D2DC),
    outline = Color(0xFF797582),
    outlineVariant = Color(0xFFC9C4CF),
)

private val PulseBrandDarkColors = darkColorScheme(
    primary = Color(0xFF56D8CE),             // Luminous logo teal
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF08524D),
    onPrimaryContainer = Color(0xFFBFEEE9),
    secondary = Color(0xFFC9B4FF),           // Soft logo violet
    onSecondary = Color(0xFF381082),
    secondaryContainer = Color(0xFF4F28A3),
    onSecondaryContainer = Color(0xFFEBE0FF),
    tertiary = Color(0xFFFFAB89),            // Warm logo coral-peach
    onTertiary = Color(0xFF5B1B00),
    tertiaryContainer = Color(0xFF812E0D),
    onTertiaryContainer = Color(0xFFFFDDD0),
    background = Color(0xFF101116),          // Clean obsidian-slate (neutral, lets teal/violet/coral shine)
    onBackground = Color(0xFFE7E5EC),
    surface = Color(0xFF101116),
    onSurface = Color(0xFFE7E5EC),
    surfaceVariant = Color(0xFF44434E),
    onSurfaceVariant = Color(0xFFC6C3CE),
    surfaceContainerLowest = Color(0xFF0B0C10),
    surfaceContainerLow = Color(0xFF17181F),
    surfaceContainer = Color(0xFF1E2029),
    surfaceContainerHigh = Color(0xFF282A35),
    surfaceContainerHighest = Color(0xFF323542),
    outline = Color(0xFF908D9A),
    outlineVariant = Color(0xFF44434E),
)

// Default Soft Pastel M3 Palette (Lavender / Sage / Peach)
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
    surfaceContainerLow = Color(0xFFF2EDF7),
    surfaceContainer = Color(0xFFE8E2F0),
    surfaceContainerHigh = Color(0xFFDFD8E8),
    surfaceContainerHighest = Color(0xFFD5CDE0),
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
    surfaceContainerHighest = Color(0xFF36343B),
    outline = Color(0xFF948F99),
    outlineVariant = Color(0xFF49454E),
)

// Iris (ZedSecure-inspired Indigo + Teal + Soft Rose)
private val IrisLightColors = lightColorScheme(
    primary = Color(0xFF5646D6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3DFFF),
    onPrimaryContainer = Color(0xFF16046B),
    secondary = Color(0xFF286A66),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFBDF0EB),
    onSecondaryContainer = Color(0xFF00201E),
    tertiary = Color(0xFFA23E6E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E5),
    onTertiaryContainer = Color(0xFF3D0022),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1A1B23),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1A1B23),
    surfaceVariant = Color(0xFFE4E1EE),
    onSurfaceVariant = Color(0xFF464652),
    surfaceContainerLow = Color(0xFFEFF0F8),
    surfaceContainer = Color(0xFFE5E4F0),
    surfaceContainerHigh = Color(0xFFDBD9E8),
    surfaceContainerHighest = Color(0xFFD2D0E0),
    outline = Color(0xFF777683),
    outlineVariant = Color(0xFFC7C5D3),
)

private val IrisDarkColors = darkColorScheme(
    primary = Color(0xFFC7BFFF),
    onPrimary = Color(0xFF271494),
    primaryContainer = Color(0xFF3E2EB2),
    onPrimaryContainer = Color(0xFFE3DFFF),
    secondary = Color(0xFF8CD6CF),
    onSecondary = Color(0xFF003734),
    secondaryContainer = Color(0xFF0A514D),
    onSecondaryContainer = Color(0xFFBDF0EB),
    tertiary = Color(0xFFFFB0CE),
    onTertiary = Color(0xFF630A3D),
    tertiaryContainer = Color(0xFF822455),
    onTertiaryContainer = Color(0xFFFFD9E5),
    background = Color(0xFF12131A),
    onBackground = Color(0xFFE3E1EC),
    surface = Color(0xFF12131A),
    onSurface = Color(0xFFE3E1EC),
    surfaceVariant = Color(0xFF464652),
    onSurfaceVariant = Color(0xFFC7C5D3),
    surfaceContainerLow = Color(0xFF1A1B23),
    surfaceContainer = Color(0xFF1E1F28),
    surfaceContainerHigh = Color(0xFF282A34),
    surfaceContainerHighest = Color(0xFF333540),
    outline = Color(0xFF918F9D),
    outlineVariant = Color(0xFF464652),
)

// Teal (Calm Seafoam + Slate + Coral)
private val TealLightColors = lightColorScheme(
    primary = Color(0xFF00796B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDF2E9),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E1),
    onSecondaryContainer = Color(0xFF06201B),
    tertiary = Color(0xFF8E513A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBCF),
    onTertiaryContainer = Color(0xFF361102),
    background = Color(0xFFF5FBF9),
    onBackground = Color(0xFF161D1C),
    surface = Color(0xFFF5FBF9),
    onSurface = Color(0xFF161D1C),
    surfaceVariant = Color(0xFFDAE5E1),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceContainerLow = Color(0xFFEBF3F0),
    surfaceContainer = Color(0xFFDFEAE6),
    surfaceContainerHigh = Color(0xFFD4E2DD),
    surfaceContainerHighest = Color(0xFFCADAD4),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
)

private val TealDarkColors = darkColorScheme(
    primary = Color(0xFF6CD9CA),
    onPrimary = Color(0xFF003831),
    primaryContainer = Color(0xFF005147),
    onPrimaryContainer = Color(0xFFBDF2E9),
    secondary = Color(0xFFB1CCC5),
    onSecondary = Color(0xFF1C3530),
    secondaryContainer = Color(0xFF334B46),
    onSecondaryContainer = Color(0xFFCCE8E1),
    tertiary = Color(0xFFFFB59B),
    onTertiary = Color(0xFF54230F),
    tertiaryContainer = Color(0xFF703924),
    onTertiaryContainer = Color(0xFFFFDBCF),
    background = Color(0xFF0F1514),
    onBackground = Color(0xFFDDE4E1),
    surface = Color(0xFF0F1514),
    onSurface = Color(0xFFDDE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceContainerLow = Color(0xFF161D1C),
    surfaceContainer = Color(0xFF1A2220),
    surfaceContainerHigh = Color(0xFF242C2A),
    surfaceContainerHighest = Color(0xFF2F3735),
    outline = Color(0xFF889390),
    outlineVariant = Color(0xFF3F4946),
)

// Ocean (Clear Sapphire + Mint + Honey)
private val OceanLightColors = lightColorScheme(
    primary = Color(0xFF1E63D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001945),
    secondary = Color(0xFF426458),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC5EADA),
    onSecondaryContainer = Color(0xFF002117),
    tertiary = Color(0xFF8C5A1E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB7),
    onTertiaryContainer = Color(0xFF2D1600),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF191B22),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF191B22),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceContainerLow = Color(0xFFEEF1F9),
    surfaceContainer = Color(0xFFE3E7F2),
    surfaceContainerHigh = Color(0xFFD8DDEB),
    surfaceContainerHighest = Color(0xFFCED4E4),
    outline = Color(0xFF747780),
    outlineVariant = Color(0xFFC4C6D0),
)

private val OceanDarkColors = darkColorScheme(
    primary = Color(0xFFAAC7FF),
    onPrimary = Color(0xFF002F6D),
    primaryContainer = Color(0xFF05459B),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFA9CEBE),
    onSecondary = Color(0xFF14372B),
    secondaryContainer = Color(0xFF2B4E41),
    onSecondaryContainer = Color(0xFFC5EADA),
    tertiary = Color(0xFFFFBE71),
    onTertiary = Color(0xFF4B2800),
    tertiaryContainer = Color(0xFF6B3E07),
    onTertiaryContainer = Color(0xFFFFDDB7),
    background = Color(0xFF111319),
    onBackground = Color(0xFFE2E2EB),
    surface = Color(0xFF111319),
    onSurface = Color(0xFFE2E2EB),
    surfaceVariant = Color(0xFF44474F),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLow = Color(0xFF191B22),
    surfaceContainer = Color(0xFF1D2027),
    surfaceContainerHigh = Color(0xFF282A31),
    surfaceContainerHighest = Color(0xFF32353C),
    outline = Color(0xFF8E909A),
    outlineVariant = Color(0xFF44474F),
)

// Rose (Soft Berry + Eucalyptus + Warm Clay)
private val RoseLightColors = lightColorScheme(
    primary = Color(0xFFB2396A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9E4),
    onPrimaryContainer = Color(0xFF3E001E),
    secondary = Color(0xFF4B665A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEECDC),
    onSecondaryContainer = Color(0xFF072117),
    tertiary = Color(0xFF87553B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBC9),
    onTertiaryContainer = Color(0xFF331202),
    background = Color(0xFFFFF8F9),
    onBackground = Color(0xFF21191C),
    surface = Color(0xFFFFF8F9),
    onSurface = Color(0xFF21191C),
    surfaceVariant = Color(0xFFF0DEE3),
    onSurfaceVariant = Color(0xFF504347),
    surfaceContainerLow = Color(0xFFF6ECF0),
    surfaceContainer = Color(0xFFEDE0E6),
    surfaceContainerHigh = Color(0xFFE4D5DC),
    surfaceContainerHighest = Color(0xFFDBCAD2),
    outline = Color(0xFF827377),
    outlineVariant = Color(0xFFD4C2C7),
)

private val RoseDarkColors = darkColorScheme(
    primary = Color(0xFFFFB0C8),
    onPrimary = Color(0xFF630A36),
    primaryContainer = Color(0xFF84214E),
    onPrimaryContainer = Color(0xFFFFD9E4),
    secondary = Color(0xFFB2D0C0),
    onSecondary = Color(0xFF1E372C),
    secondaryContainer = Color(0xFF344E42),
    onSecondaryContainer = Color(0xFFCEECDC),
    tertiary = Color(0xFFFBB899),
    onTertiary = Color(0xFF4E2510),
    tertiaryContainer = Color(0xFF6A3B24),
    onTertiaryContainer = Color(0xFFFFDBC9),
    background = Color(0xFF181114),
    onBackground = Color(0xFFEDE0E3),
    surface = Color(0xFF181114),
    onSurface = Color(0xFFEDE0E3),
    surfaceVariant = Color(0xFF504347),
    onSurfaceVariant = Color(0xFFD4C2C7),
    surfaceContainerLow = Color(0xFF21191C),
    surfaceContainer = Color(0xFF251D20),
    surfaceContainerHigh = Color(0xFF30282A),
    surfaceContainerHighest = Color(0xFF3B3235),
    outline = Color(0xFF9C8D92),
    outlineVariant = Color(0xFF504347),
)

// Amber (Warm Gold + Forest + Plum)
private val AmberLightColors = lightColorScheme(
    primary = Color(0xFF9E5D0E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDDB9),
    onPrimaryContainer = Color(0xFF321800),
    secondary = Color(0xFF4E654E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0EBCE),
    onSecondaryContainer = Color(0xFF0C200E),
    tertiary = Color(0xFF7B5074),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7F6),
    onTertiaryContainer = Color(0xFF300D2D),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF201B15),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF201B15),
    surfaceVariant = Color(0xFFEDE0D4),
    onSurfaceVariant = Color(0xFF4E453C),
    surfaceContainerLow = Color(0xFFF6EDE5),
    surfaceContainer = Color(0xFFECE1D6),
    surfaceContainerHigh = Color(0xFFE2D5C8),
    surfaceContainerHighest = Color(0xFFD9CABD),
    outline = Color(0xFF80756B),
    outlineVariant = Color(0xFFD1C4B8),
)

private val AmberDarkColors = darkColorScheme(
    primary = Color(0xFFFFB870),
    onPrimary = Color(0xFF4F2A00),
    primaryContainer = Color(0xFF703F00),
    onPrimaryContainer = Color(0xFFFFDDB9),
    secondary = Color(0xFFB5CEB3),
    onSecondary = Color(0xFF213622),
    secondaryContainer = Color(0xFF374D37),
    onSecondaryContainer = Color(0xFFD0EBCE),
    tertiary = Color(0xFFECB6E0),
    onTertiary = Color(0xFF482243),
    tertiaryContainer = Color(0xFF61385B),
    onTertiaryContainer = Color(0xFFFFD7F6),
    background = Color(0xFF17130E),
    onBackground = Color(0xFFECE0D7),
    surface = Color(0xFF17130E),
    onSurface = Color(0xFFECE0D7),
    surfaceVariant = Color(0xFF4E453C),
    onSurfaceVariant = Color(0xFFD1C4B8),
    surfaceContainerLow = Color(0xFF201B15),
    surfaceContainer = Color(0xFF241F19),
    surfaceContainerHigh = Color(0xFF2F2923),
    surfaceContainerHighest = Color(0xFF3A342D),
    outline = Color(0xFF9A8E83),
    outlineVariant = Color(0xFF4E453C),
)

// Warm Paper (Box-inspired warm study paper + terracotta accent)
private val WarmPaperLightColors = lightColorScheme(
    primary = Color(0xFFB45235),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBD0),
    onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF5D604E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E5CD),
    onSecondaryContainer = Color(0xFF1A1D0F),
    tertiary = Color(0xFF7B5733),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCBE),
    onTertiaryContainer = Color(0xFF2C1600),
    background = Color(0xFFFAF9F5),
    onBackground = Color(0xFF1A1A18),
    surface = Color(0xFFFAF9F5),
    onSurface = Color(0xFF1A1A18),
    surfaceVariant = Color(0xFFEDE9DF),
    onSurfaceVariant = Color(0xFF4C4941),
    surfaceContainerLow = Color(0xFFF5F3EC),
    surfaceContainer = Color(0xFFEFEDE5),
    surfaceContainerHigh = Color(0xFFE9E6DD),
    surfaceContainerHighest = Color(0xFFE3E0D5),
    outline = Color(0xFF7D786F),
    outlineVariant = Color(0xFFD0CBC0),
)

private val WarmPaperDarkColors = darkColorScheme(
    primary = Color(0xFFD9957E),
    onPrimary = Color(0xFF541C0B),
    primaryContainer = Color(0xFF76321D),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFC5C9B2),
    onSecondary = Color(0xFF2F3223),
    secondaryContainer = Color(0xFF454937),
    onSecondaryContainer = Color(0xFFE2E5CD),
    tertiary = Color(0xFFEEBE90),
    onTertiary = Color(0xFF472A09),
    tertiaryContainer = Color(0xFF61401D),
    onTertiaryContainer = Color(0xFFFFDCBE),
    background = Color(0xFF161614),
    onBackground = Color(0xFFEBEAE4),
    surface = Color(0xFF161614),
    onSurface = Color(0xFFEBEAE4),
    surfaceVariant = Color(0xFF4C4941),
    onSurfaceVariant = Color(0xFFD0CBC0),
    surfaceContainerLow = Color(0xFF1D1D1A),
    surfaceContainer = Color(0xFF22221F),
    surfaceContainerHigh = Color(0xFF2C2C28),
    surfaceContainerHighest = Color(0xFF373632),
    outline = Color(0xFF99948A),
    outlineVariant = Color(0xFF4C4941),
)

val PulseAccentPresets: List<PulseAccentPreset> = listOf(
    PulseAccentPreset("pulse", "پالس", Color(0xFF0E7F78), Color(0xFF56D8CE), PulseBrandLightColors, PulseBrandDarkColors),
    PulseAccentPreset("lavender", "یاسی آرام", Color(0xFF6750A4), Color(0xFFCDBCFF), PastelLightColors, PastelDarkColors),
    PulseAccentPreset("warm_paper", "کاغذ گرم", Color(0xFFB45235), Color(0xFFD9957E), WarmPaperLightColors, WarmPaperDarkColors),
    PulseAccentPreset("iris", "نیلی زد", Color(0xFF5646D6), Color(0xFFC7BFFF), IrisLightColors, IrisDarkColors),
    PulseAccentPreset("teal", "سبز آبی", Color(0xFF00796B), Color(0xFF6CD9CA), TealLightColors, TealDarkColors),
    PulseAccentPreset("ocean", "اقیانوس", Color(0xFF1E63D0), Color(0xFFAAC7FF), OceanLightColors, OceanDarkColors),
    PulseAccentPreset("rose", "رز پاستلی", Color(0xFFB2396A), Color(0xFFFFB0C8), RoseLightColors, RoseDarkColors),
    PulseAccentPreset("amber", "کهربایی", Color(0xFF9E5D0E), Color(0xFFFFB870), AmberLightColors, AmberDarkColors),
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
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF1A1A1A),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0B),
    surfaceContainer = Color(0xFF0F0F0F),
    surfaceContainerHigh = Color(0xFF161616),
    surfaceContainerHighest = Color(0xFF1E1E1E),
)

@Composable
private fun rememberAnimatedColorScheme(
    target: ColorScheme,
    animate: Boolean,
): ColorScheme {
    if (!animate) return target
    val spec = spring<Color>(stiffness = Spring.StiffnessMediumLow)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "cs-primary").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "cs-onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "cs-primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "cs-onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, spec, label = "cs-secondary").value,
        onSecondary = animateColorAsState(target.onSecondary, spec, label = "cs-onSecondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "cs-secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, spec, label = "cs-onSecondaryContainer").value,
        tertiary = animateColorAsState(target.tertiary, spec, label = "cs-tertiary").value,
        onTertiary = animateColorAsState(target.onTertiary, spec, label = "cs-onTertiary").value,
        tertiaryContainer = animateColorAsState(target.tertiaryContainer, spec, label = "cs-tertiaryContainer").value,
        onTertiaryContainer = animateColorAsState(target.onTertiaryContainer, spec, label = "cs-onTertiaryContainer").value,
        background = animateColorAsState(target.background, spec, label = "cs-background").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "cs-onBackground").value,
        surface = animateColorAsState(target.surface, spec, label = "cs-surface").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "cs-onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "cs-surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "cs-onSurfaceVariant").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "cs-surfaceContainerLow").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "cs-surfaceContainer").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "cs-surfaceContainerHigh").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "cs-surfaceContainerHighest").value,
        outline = animateColorAsState(target.outline, spec, label = "cs-outline").value,
        outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "cs-outlineVariant").value,
    )
}

val LocalCalmMotion = staticCompositionLocalOf { false }
val LocalPulseLightColorScheme = staticCompositionLocalOf { PulseBrandLightColors }
val LocalPulseDarkColorScheme = staticCompositionLocalOf { PulseBrandDarkColors }

@Composable
fun PulseTheme(
    darkMode: String = "system",
    oledBlack: Boolean = false,
    dynamicColor: Boolean = false,
    calmMotion: Boolean = false,
    accentPreset: String = "pulse",
    content: @Composable () -> Unit,
) {
    val isDark = when (darkMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val preset = PulseAccentPresets.firstOrNull { it.id == accentPreset } ?: PulseAccentPresets.first()
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val lightBase = (if (useDynamic) dynamicLightColorScheme(context) else preset.light).dusk()
    val darkBase = (if (useDynamic) dynamicDarkColorScheme(context) else preset.dark).let {
        if (oledBlack) it.oled() else it.dusk()
    }
    val targetScheme = if (isDark) darkBase else lightBase
    val scheme = rememberAnimatedColorScheme(targetScheme, animate = !calmMotion)

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalCalmMotion provides calmMotion,
        LocalPulseLightColorScheme provides lightBase,
        LocalPulseDarkColorScheme provides darkBase,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = if (calmMotion) InstantMotion else MotionScheme.expressive(),
            typography = PulseTypography,
            content = content,
        )
    }
}
