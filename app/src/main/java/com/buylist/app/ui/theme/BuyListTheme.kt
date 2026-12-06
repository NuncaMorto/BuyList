package com.buylist.app.ui.theme

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buylist.app.model.ItemKind

@Immutable
data class BadgeColors(
    val container: Color,
    val onContainer: Color,
    val accent: Color,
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

object ExpressiveMotion {
    fun <T> spatialSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> gentleSpatialSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessLow,
    )

    fun <T> effectsSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )
}

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// Refined Editorial Material 3 Expressive Fallback Palettes (API < 31 or dynamicColor = false)
private val ExpressiveLightColorScheme = lightColorScheme(
    primary = Color(0xFF2351A6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E4FF),
    onPrimaryContainer = Color(0xFF0A2457),
    secondary = Color(0xFF0E6D61),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2F0E6),
    onSecondaryContainer = Color(0xFF033730),
    tertiary = Color(0xFFB55422),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCCB),
    onTertiaryContainer = Color(0xFF421802),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF151922),
    surface = Color(0xFFF6F7FB),
    onSurface = Color(0xFF151922),
    surfaceVariant = Color(0xFFE5EAF4),
    onSurfaceVariant = Color(0xFF464E60),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3FA),
    surfaceContainer = Color(0xFFEAEFF8),
    surfaceContainerHigh = Color(0xFFE2E8F4),
    surfaceContainerHighest = Color(0xFFDBE2F0),
    outline = Color(0xFF757F94),
    outlineVariant = Color(0xFFC9D1E1),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val ExpressiveDarkColorScheme = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF052969),
    primaryContainer = Color(0xFF193E83),
    onPrimaryContainer = Color(0xFFD9E4FF),
    secondary = Color(0xFF83D5C7),
    onSecondary = Color(0xFF003730),
    secondaryContainer = Color(0xFF0D5148),
    onSecondaryContainer = Color(0xFFC2F0E6),
    tertiary = Color(0xFFFFB691),
    onTertiary = Color(0xFF5A2104),
    tertiaryContainer = Color(0xFF7D3612),
    onTertiaryContainer = Color(0xFFFFDCCB),
    background = Color(0xFF0F131A),
    onBackground = Color(0xFFE3E7F2),
    surface = Color(0xFF0F131A),
    onSurface = Color(0xFFE3E7F2),
    surfaceVariant = Color(0xFF262D3B),
    onSurfaceVariant = Color(0xFFB5C0D4),
    surfaceContainerLowest = Color(0xFF0A0D13),
    surfaceContainerLow = Color(0xFF151A23),
    surfaceContainer = Color(0xFF1A202B),
    surfaceContainerHigh = Color(0xFF222936),
    surfaceContainerHighest = Color(0xFF2B3343),
    outline = Color(0xFF8893A8),
    outlineVariant = Color(0xFF3C4558),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

// Harmonized Semantic Kind Colors (Emerald/Teal for Recurring, Cobalt/Indigo for Need, Warm Coral/Amber for Want)
private val LightItemKindColors = ItemKindColorScheme(
    recurring = BadgeColors(
        container = Color(0xFFC8F2E8),
        onContainer = Color(0xFF06443B),
        accent = Color(0xFF0F8B78),
    ),
    need = BadgeColors(
        container = Color(0xFFD7E4FF),
        onContainer = Color(0xFF0F3170),
        accent = Color(0xFF2B5FC2),
    ),
    want = BadgeColors(
        container = Color(0xFFFFE2D1),
        onContainer = Color(0xFF5D2508),
        accent = Color(0xFFD9642C),
    ),
)

private val DarkItemKindColors = ItemKindColorScheme(
    recurring = BadgeColors(
        container = Color(0xFF104A42),
        onContainer = Color(0xFFB6F2E4),
        accent = Color(0xFF4CD6BE),
    ),
    need = BadgeColors(
        container = Color(0xFF193975),
        onContainer = Color(0xFFD2E2FF),
        accent = Color(0xFF85ADFF),
    ),
    want = BadgeColors(
        container = Color(0xFF662E12),
        onContainer = Color(0xFFFFDBC7),
        accent = Color(0xFFFF9C6B),
    ),
)

val LocalItemKindColors = staticCompositionLocalOf { LightItemKindColors }

private val BuyListTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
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
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun BuyListTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ExpressiveDarkColorScheme
        else -> ExpressiveLightColorScheme
    }
    val kindColors = if (darkTheme) DarkItemKindColors else LightItemKindColors

    CompositionLocalProvider(LocalItemKindColors provides kindColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = ExpressiveShapes,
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
