package com.pulse.feature.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

@Immutable
data class SubjectTokenPalette(
    val token: String,
    val labelFa: String,
    val container: Color,
    val onContainer: Color,
    val accent: Color,
)

@Composable
fun subjectPaletteFor(colorTokenIndex: Int): SubjectTokenPalette {
    val cs = MaterialTheme.colorScheme
    return when (colorTokenIndex % 5) {
        1 -> SubjectTokenPalette(
            token = "secondary",
            labelFa = "سبز مریم‌گلی",
            container = cs.secondaryContainer,
            onContainer = cs.onSecondaryContainer,
            accent = cs.secondary,
        )
        2 -> SubjectTokenPalette(
            token = "tertiary",
            labelFa = "هلویی گرم",
            container = cs.tertiaryContainer,
            onContainer = cs.onTertiaryContainer,
            accent = cs.tertiary,
        )
        3 -> SubjectTokenPalette(
            token = "error",
            labelFa = "مرجانی",
            container = cs.errorContainer,
            onContainer = cs.onErrorContainer,
            accent = cs.error,
        )
        4 -> SubjectTokenPalette(
            token = "neutral",
            labelFa = "خنثی",
            container = cs.surfaceContainerHighest,
            onContainer = cs.onSurface,
            accent = cs.outline,
        )
        else -> SubjectTokenPalette(
            token = "primary",
            labelFa = "اسطوخودوس",
            container = cs.primaryContainer,
            onContainer = cs.onPrimaryContainer,
            accent = cs.primary,
        )
    }
}

val SUBJECT_COLOR_TOKENS = listOf(
    0 to "اسطوخودوس",
    1 to "سبز مریم‌گلی",
    2 to "هلویی گرم",
    3 to "مرجانی",
    4 to "خنثی",
)

val SUBJECT_ICON_TOKENS: List<Pair<String, ImageVector>> = listOf(
    "book" to Icons.Rounded.AutoStories,
    "science" to Icons.Rounded.Science,
    "biotech" to Icons.Rounded.Biotech,
    "math" to Icons.Rounded.Calculate,
    "code" to Icons.Rounded.Code,
    "language" to Icons.Rounded.Language,
    "psychology" to Icons.Rounded.Psychology,
    "art" to Icons.Rounded.Draw,
    "general" to Icons.Rounded.Workspaces,
)

fun subjectIconFor(iconToken: String): ImageVector =
    SUBJECT_ICON_TOKENS.firstOrNull { it.first == iconToken }?.second ?: Icons.Rounded.AutoStories
