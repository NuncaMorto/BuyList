package com.buylist.app.ui.theme

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buylist.app.data.preferences.ColorSchemeMode
import com.buylist.app.model.ItemKind

// BuyList Signature Emerald Expressive Palette — Light
val BuyListPrimaryLight = Color(0xFF0E6B47)
val BuyListPrimaryContainerLight = Color(0xFF9CEBC6)
val BuyListSecondaryLight = Color(0xFF4A6358)
val BuyListTertiaryLight = Color(0xFF006874)
val BuyListTertiaryContainerLight = Color(0xFF9EEFFD)
val BuyListSurfaceLight = Color(0xFFF3F8F4)
val BuyListSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val BuyListSurfaceContainerLowLight = Color(0xFFECF3EE)
val BuyListSurfaceContainerHighLight = Color(0xFFE1EBE4)

// BuyList Signature Emerald Expressive Palette — Dark
val BuyListPrimaryDark = Color(0xFF8AD6B3)
val BuyListPrimaryContainerDark = Color(0xFF005138)
val BuyListSecondaryDark = Color(0xFFB2CCC0)
val BuyListTertiaryDark = Color(0xFF4FD8EB)
val BuyListTertiaryContainerDark = Color(0xFF004F58)
val BuyListSurfaceDark = Color(0xFF0F1512)
val BuyListSurfaceContainerLowestDark = Color(0xFF0A100D)
val BuyListSurfaceContainerLowDark = Color(0xFF171D1A)
val BuyListSurfaceContainerHighDark = Color(0xFF252B28)

@Immutable
data class BuyListSemanticColors(
    val wantAccent: Color,
    val wantContainer: Color,
    val onWantContainer: Color,
)

val LightBuyListSemantics = BuyListSemanticColors(
    wantAccent = Color(0xFFC84B37),
    wantContainer = Color(0xFFFFDAD4),
    onWantContainer = Color(0xFF3E0500),
)

val DarkBuyListSemantics = BuyListSemanticColors(
    wantAccent = Color(0xFFFFB4A8),
    wantContainer = Color(0xFF7D2B1F),
    onWantContainer = Color(0xFFFFDAD4),
)

val LocalBuyListSemantics = staticCompositionLocalOf { LightBuyListSemantics }
val LocalBuyListDarkTheme = staticCompositionLocalOf { false }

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

val BuyListLightColorScheme = lightColorScheme(
    primary = BuyListPrimaryLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = BuyListPrimaryContainerLight,
    onPrimaryContainer = Color(0xFF002114),
    secondary = BuyListSecondaryLight,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8DA),
    onSecondaryContainer = Color(0xFF062017),
    tertiary = BuyListTertiaryLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = BuyListTertiaryContainerLight,
    onTertiaryContainer = Color(0xFF001F24),
    background = BuyListSurfaceLight,
    onBackground = Color(0xFF171D1A),
    surface = BuyListSurfaceLight,
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurfaceVariant = Color(0xFF404944),
    surfaceContainerLowest = BuyListSurfaceContainerLowestLight,
    surfaceContainerLow = BuyListSurfaceContainerLowLight,
    surfaceContainer = Color(0xFFE6EFE9),
    surfaceContainerHigh = BuyListSurfaceContainerHighLight,
    surfaceContainerHighest = Color(0xFFDBE5DE),
    outline = Color(0xFF707974),
    outlineVariant = Color(0xFFBFC9C2),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

val BuyListDarkColorScheme = darkColorScheme(
    primary = BuyListPrimaryDark,
    onPrimary = Color(0xFF003824),
    primaryContainer = BuyListPrimaryContainerDark,
    onPrimaryContainer = Color(0xFF9CEBC6),
    secondary = BuyListSecondaryDark,
    onSecondary = Color(0xFF1D352B),
    secondaryContainer = Color(0xFF334B41),
    onSecondaryContainer = Color(0xFFCCE8DA),
    tertiary = BuyListTertiaryDark,
    onTertiary = Color(0xFF00363D),
    tertiaryContainer = BuyListTertiaryContainerDark,
    onTertiaryContainer = Color(0xFF9EEFFD),
    background = BuyListSurfaceDark,
    onBackground = Color(0xFFDFE4DF),
    surface = BuyListSurfaceDark,
    onSurface = Color(0xFFDFE4DF),
    surfaceVariant = Color(0xFF404944),
    onSurfaceVariant = Color(0xFFBFC9C2),
    surfaceContainerLowest = BuyListSurfaceContainerLowestDark,
    surfaceContainerLow = BuyListSurfaceContainerLowDark,
    surfaceContainer = Color(0xFF1B221E),
    surfaceContainerHigh = BuyListSurfaceContainerHighDark,
    surfaceContainerHighest = Color(0xFF303633),
    outline = Color(0xFF89938D),
    outlineVariant = Color(0xFF404944),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val DefaultLightItemKindColors = ItemKindColorScheme(
    recurring = BadgeColors(
        container = BuyListLightColorScheme.tertiaryContainer,
        onContainer = BuyListLightColorScheme.onTertiaryContainer,
        accent = BuyListLightColorScheme.tertiary,
    ),
    need = BadgeColors(
        container = BuyListLightColorScheme.primaryContainer,
        onContainer = BuyListLightColorScheme.onPrimaryContainer,
        accent = BuyListLightColorScheme.primary,
    ),
    want = BadgeColors(
        container = LightBuyListSemantics.wantContainer,
        onContainer = LightBuyListSemantics.onWantContainer,
        accent = LightBuyListSemantics.wantAccent,
    ),
)

val LocalItemKindColors = staticCompositionLocalOf { DefaultLightItemKindColors }

val BuyListTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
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
        fontWeight = FontWeight.Medium,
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

val TerracottaPrimaryLight = Color(0xFFA0401A)
val IndigoPrimaryLight = Color(0xFF3E4E9C)
val RosePrimaryLight = Color(0xFFA82C5A)

val TerracottaLightColorScheme = BuyListLightColorScheme.copy(
    primary = TerracottaPrimaryLight,
    primaryContainer = Color(0xFFFFDBCD),
    onPrimaryContainer = Color(0xFF3A0C00),
    secondary = Color(0xFF77574B),
    secondaryContainer = Color(0xFFFFDBCD),
    onSecondaryContainer = Color(0xFF2C160D),
    tertiary = Color(0xFF695E2F),
    tertiaryContainer = Color(0xFFF2E2A8),
    onTertiaryContainer = Color(0xFF211B00),
    background = Color(0xFFFFF8F6),
    surface = Color(0xFFFFF8F6),
    surfaceContainerLow = Color(0xFFFDF1EC),
    surfaceContainer = Color(0xFFF7EAE4),
    surfaceContainerHigh = Color(0xFFF1E3DC),
    surfaceContainerHighest = Color(0xFFEBDCD5),
)

val TerracottaDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFFFB599),
    onPrimary = Color(0xFF5D1900),
    primaryContainer = Color(0xFF812904),
    onPrimaryContainer = Color(0xFFFFDBCD),
    tertiary = Color(0xFFD5C68E),
    tertiaryContainer = Color(0xFF50471A),
    onTertiaryContainer = Color(0xFFF2E2A8),
    background = Color(0xFF1A110E),
    surface = Color(0xFF1A110E),
    surfaceContainerLow = Color(0xFF221916),
    surfaceContainer = Color(0xFF271D1A),
    surfaceContainerHigh = Color(0xFF322824),
    surfaceContainerHighest = Color(0xFF3D322E),
)

val IndigoLightColorScheme = BuyListLightColorScheme.copy(
    primary = IndigoPrimaryLight,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF001453),
    secondary = Color(0xFF5A5D72),
    secondaryContainer = Color(0xFFDFE1F9),
    onSecondaryContainer = Color(0xFF171B2C),
    tertiary = Color(0xFF75546F),
    tertiaryContainer = Color(0xFFFFD7F5),
    onTertiaryContainer = Color(0xFF2C1229),
    background = Color(0xFFFAF8FF),
    surface = Color(0xFFFAF8FF),
    surfaceContainerLow = Color(0xFFF3F2FA),
    surfaceContainer = Color(0xFFEDECF5),
    surfaceContainerHigh = Color(0xFFE7E6EF),
    surfaceContainerHighest = Color(0xFFE1E1EA),
)

val IndigoDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFB8C4FF),
    onPrimary = Color(0xFF072271),
    primaryContainer = Color(0xFF253683),
    onPrimaryContainer = Color(0xFFDDE1FF),
    tertiary = Color(0xFFE4BADA),
    tertiaryContainer = Color(0xFF5C3D57),
    onTertiaryContainer = Color(0xFFFFD7F5),
    background = Color(0xFF121318),
    surface = Color(0xFF121318),
    surfaceContainerLow = Color(0xFF1A1B21),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF282A30),
    surfaceContainerHighest = Color(0xFF33343B),
)

val RoseLightColorScheme = BuyListLightColorScheme.copy(
    primary = RosePrimaryLight,
    primaryContainer = Color(0xFFFFD9E2),
    onPrimaryContainer = Color(0xFF3E001D),
    secondary = Color(0xFF74565F),
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF2B151C),
    tertiary = Color(0xFF7C5635),
    tertiaryContainer = Color(0xFFFFDCC0),
    onTertiaryContainer = Color(0xFF2E1500),
    background = Color(0xFFFFF8F8),
    surface = Color(0xFFFFF8F8),
    surfaceContainerLow = Color(0xFFFDF0F2),
    surfaceContainer = Color(0xFFF7E9EC),
    surfaceContainerHigh = Color(0xFFF2E3E6),
    surfaceContainerHighest = Color(0xFFECDEE1),
)

val RoseDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFFFB0C8),
    onPrimary = Color(0xFF650032),
    primaryContainer = Color(0xFF8A1344),
    onPrimaryContainer = Color(0xFFFFD9E2),
    tertiary = Color(0xFFEFBD94),
    tertiaryContainer = Color(0xFF613F20),
    onTertiaryContainer = Color(0xFFFFDCC0),
    background = Color(0xFF1A1113),
    surface = Color(0xFF1A1113),
    surfaceContainerLow = Color(0xFF22191B),
    surfaceContainer = Color(0xFF261D1F),
    surfaceContainerHigh = Color(0xFF31272A),
    surfaceContainerHighest = Color(0xFF3C3235),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BuyListTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    colorSchemeMode: ColorSchemeMode = if (dynamicColor) {
        ColorSchemeMode.SYSTEM_DYNAMIC
    } else {
        ColorSchemeMode.STATIC_EMERALD
    },
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when (colorSchemeMode) {
        ColorSchemeMode.SYSTEM_DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) BuyListDarkColorScheme else BuyListLightColorScheme
            }
        }
        ColorSchemeMode.STATIC_TERRACOTTA -> {
            if (darkTheme) TerracottaDarkColorScheme else TerracottaLightColorScheme
        }
        ColorSchemeMode.STATIC_INDIGO -> {
            if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
        }
        ColorSchemeMode.STATIC_ROSE -> {
            if (darkTheme) RoseDarkColorScheme else RoseLightColorScheme
        }
        ColorSchemeMode.STATIC_EMERALD -> {
            if (darkTheme) BuyListDarkColorScheme else BuyListLightColorScheme
        }
    }
    val semantics = if (darkTheme) DarkBuyListSemantics else LightBuyListSemantics
    val kindColors = ItemKindColorScheme(
        recurring = BadgeColors(
            container = colorScheme.tertiaryContainer,
            onContainer = colorScheme.onTertiaryContainer,
            accent = colorScheme.tertiary,
        ),
        need = BadgeColors(
            container = colorScheme.primaryContainer,
            onContainer = colorScheme.onPrimaryContainer,
            accent = colorScheme.primary,
        ),
        want = BadgeColors(
            container = semantics.wantContainer,
            onContainer = semantics.onWantContainer,
            accent = semantics.wantAccent,
        ),
    )

    CompositionLocalProvider(
        LocalBuyListSemantics provides semantics,
        LocalBuyListDarkTheme provides darkTheme,
        LocalItemKindColors provides kindColors,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = ExpressiveShapes,
            typography = BuyListTypography,
            content = content,
        )
    }
}

@Composable
fun segmentedListCardContainerColor(): Color = if (LocalBuyListDarkTheme.current) {
    MaterialTheme.colorScheme.surfaceContainerLow
} else {
    MaterialTheme.colorScheme.surfaceContainerLowest
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ItemKind.expressiveShape(): Shape = when (this) {
    ItemKind.RECURRING -> MaterialShapes.Clover4Leaf.toShape()
    ItemKind.NEED -> MaterialShapes.Arch.toShape()
    ItemKind.WANT -> MaterialShapes.Sunny.toShape()
}

fun ItemKind.expressiveIcon(): ImageVector = when (this) {
    ItemKind.RECURRING -> BuyListIcons.RecurringCycle
    ItemKind.NEED -> BuyListIcons.Check
    ItemKind.WANT -> BuyListIcons.Sparkle
}

@Composable
fun ItemKindShapeBadge(
    kind: ItemKind,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    iconSize: Dp = 15.dp,
    containerColor: Color = LocalItemKindColors.current.forKind(kind).container,
    contentColor: Color = LocalItemKindColors.current.forKind(kind).onContainer,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(kind.expressiveShape())
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = kind.expressiveIcon(),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

fun parseCategoryColor(colorHex: String, fallback: Color = Color(0xFF4A6358)): Color {
    val cleaned = colorHex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color((0xFF000000L or parsed).toInt())
        8 -> Color(parsed.toInt())
        else -> fallback
    }
}
