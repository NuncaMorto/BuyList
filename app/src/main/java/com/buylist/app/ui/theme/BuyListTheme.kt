package com.buylist.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.buylist.app.model.ItemKind

@Immutable
data class BadgeColors(
    val container: Color,
    val onContainer: Color,
)

@Immutable
data class ItemKindColorScheme(
    val recurring: BadgeColors,
    val need: BadgeColors,
    val want: BadgeColors,
) {
    fun forKind(kind: ItemKind): BadgeColors = when (kind) {
        ItemKind.RECURRING -> recurring
        ItemKind.NEED -> need
        ItemKind.WANT -> want
    }
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2855A8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E3FA),
    onPrimaryContainer = Color(0xFF0E2654),
    secondary = Color(0xFF1F6E66),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEEE8),
    onSecondaryContainer = Color(0xFF073631),
    tertiary = Color(0xFF9C5E14),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4C2),
    onTertiaryContainer = Color(0xFF3E2200),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF171C24),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF171C24),
    surfaceVariant = Color(0xFFE7ECF5),
    onSurfaceVariant = Color(0xFF475061),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F4FA),
    surfaceContainer = Color(0xFFECEFF7),
    surfaceContainerHigh = Color(0xFFE5E9F3),
    surfaceContainerHighest = Color(0xFFDFE4EF),
    outline = Color(0xFF778194),
    outlineVariant = Color(0xFFCCD3E0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFAEC6FF),
    onPrimary = Color(0xFF0A2A66),
    primaryContainer = Color(0xFF1D3F80),
    onPrimaryContainer = Color(0xFFD9E3FA),
    secondary = Color(0xFF8BD4C9),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF15514B),
    onSecondaryContainer = Color(0xFFCDEEE8),
    tertiary = Color(0xFFF3BF7E),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF6B3F09),
    onTertiaryContainer = Color(0xFFFFE4C2),
    background = Color(0xFF11141A),
    onBackground = Color(0xFFE3E7F0),
    surface = Color(0xFF11141A),
    onSurface = Color(0xFFE3E7F0),
    surfaceVariant = Color(0xFF282F3D),
    onSurfaceVariant = Color(0xFFB6C0D2),
    surfaceContainerLowest = Color(0xFF0C0F14),
    surfaceContainerLow = Color(0xFF171B23),
    surfaceContainer = Color(0xFF1C212B),
    surfaceContainerHigh = Color(0xFF242A36),
    surfaceContainerHighest = Color(0xFF2D3443),
    outline = Color(0xFF8892A6),
    outlineVariant = Color(0xFF3D4556),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val LightItemKindColors = ItemKindColorScheme(
    recurring = BadgeColors(
        container = Color(0xFFD2F1EA),
        onContainer = Color(0xFF0B463F),
    ),
    need = BadgeColors(
        container = Color(0xFFDCE6FA),
        onContainer = Color(0xFF153673),
    ),
    want = BadgeColors(
        container = Color(0xFFFFE6C7),
        onContainer = Color(0xFF5A3300),
    ),
)

private val DarkItemKindColors = ItemKindColorScheme(
    recurring = BadgeColors(
        container = Color(0xFF164D47),
        onContainer = Color(0xFFB8EFE5),
    ),
    need = BadgeColors(
        container = Color(0xFF1E3C75),
        onContainer = Color(0xFFD4E2FF),
    ),
    want = BadgeColors(
        container = Color(0xFF5D3809),
        onContainer = Color(0xFFFFDFB8),
    ),
)

val LocalItemKindColors = staticCompositionLocalOf { LightItemKindColors }

private val BuyListTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
fun BuyListTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val kindColors = if (darkTheme) DarkItemKindColors else LightItemKindColors

    CompositionLocalProvider(LocalItemKindColors provides kindColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BuyListTypography,
            content = content,
        )
    }
}

fun parseCategoryColor(colorHex: String, fallback: Color = Color(0xFF4F6D9A)): Color {
    val cleaned = colorHex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color((0xFF000000L or parsed).toInt())
        8 -> Color(parsed.toInt())
        else -> fallback
    }
}
