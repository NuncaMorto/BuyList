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
val OceanPrimaryLight = Color(0xFF00658E)
val AmberPrimaryLight = Color(0xFF8D5400)
val VioletPrimaryLight = Color(0xFF6B3FA0)
val TealPrimaryLight = Color(0xFF006A6A)
val CrimsonPrimaryLight = Color(0xFFB3261E)
val SagePrimaryLight = Color(0xFF4C662B)
val SlatePrimaryLight = Color(0xFF46586B)
val SunsetPrimaryLight = Color(0xFFC04A00)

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

val OceanLightColorScheme = BuyListLightColorScheme.copy(
    primary = OceanPrimaryLight,
    primaryContainer = Color(0xFFC7E7FF),
    onPrimaryContainer = Color(0xFF001E2E),
    secondary = Color(0xFF4F616E),
    secondaryContainer = Color(0xFFD2E5F5),
    onSecondaryContainer = Color(0xFF0B1E29),
    tertiary = Color(0xFF62597C),
    tertiaryContainer = Color(0xFFE8DDFF),
    onTertiaryContainer = Color(0xFF1E1635),
    background = Color(0xFFF6FAFE),
    surface = Color(0xFFF6FAFE),
    surfaceContainerLow = Color(0xFFEEF4F9),
    surfaceContainer = Color(0xFFE7EFF5),
    surfaceContainerHigh = Color(0xFFE1E9F0),
    surfaceContainerHighest = Color(0xFFDBE3EA),
)

val OceanDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFF86CFFF),
    onPrimary = Color(0xFF00344C),
    primaryContainer = Color(0xFF004C6D),
    onPrimaryContainer = Color(0xFFC7E7FF),
    secondary = Color(0xFFB6C9D8),
    secondaryContainer = Color(0xFF374955),
    onSecondaryContainer = Color(0xFFD2E5F5),
    tertiary = Color(0xFFCCC0E9),
    tertiaryContainer = Color(0xFF4A4263),
    onTertiaryContainer = Color(0xFFE8DDFF),
    background = Color(0xFF0F1418),
    surface = Color(0xFF0F1418),
    surfaceContainerLow = Color(0xFF171C20),
    surfaceContainer = Color(0xFF1B2024),
    surfaceContainerHigh = Color(0xFF252B2F),
    surfaceContainerHighest = Color(0xFF30353A),
)

val AmberLightColorScheme = BuyListLightColorScheme.copy(
    primary = AmberPrimaryLight,
    primaryContainer = Color(0xFFFFDDBA),
    onPrimaryContainer = Color(0xFF2D1600),
    secondary = Color(0xFF725A42),
    secondaryContainer = Color(0xFFFEDDBE),
    onSecondaryContainer = Color(0xFF281806),
    tertiary = Color(0xFF56633B),
    tertiaryContainer = Color(0xFFD9E9B6),
    onTertiaryContainer = Color(0xFF141F01),
    background = Color(0xFFFFF8F3),
    surface = Color(0xFFFFF8F3),
    surfaceContainerLow = Color(0xFFFDF2E8),
    surfaceContainer = Color(0xFFF7ECE1),
    surfaceContainerHigh = Color(0xFFF1E6DA),
    surfaceContainerHighest = Color(0xFFEBE0D4),
)

val AmberDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFFFB86B),
    onPrimary = Color(0xFF4B2800),
    primaryContainer = Color(0xFF6B3B00),
    onPrimaryContainer = Color(0xFFFFDDBA),
    secondary = Color(0xFFE0C1A3),
    secondaryContainer = Color(0xFF58432C),
    onSecondaryContainer = Color(0xFFFEDDBE),
    tertiary = Color(0xFFBECD9C),
    tertiaryContainer = Color(0xFF3F4B26),
    onTertiaryContainer = Color(0xFFD9E9B6),
    background = Color(0xFF18120C),
    surface = Color(0xFF18120C),
    surfaceContainerLow = Color(0xFF201A14),
    surfaceContainer = Color(0xFF251E18),
    surfaceContainerHigh = Color(0xFF2F2822),
    surfaceContainerHighest = Color(0xFF3B332C),
)

val VioletLightColorScheme = BuyListLightColorScheme.copy(
    primary = VioletPrimaryLight,
    primaryContainer = Color(0xFFECDCFF),
    onPrimaryContainer = Color(0xFF24005A),
    secondary = Color(0xFF645A70),
    secondaryContainer = Color(0xFFEBDEF7),
    onSecondaryContainer = Color(0xFF1F182A),
    tertiary = Color(0xFF7F525E),
    tertiaryContainer = Color(0xFFFFD9E1),
    onTertiaryContainer = Color(0xFF32101B),
    background = Color(0xFFFEF7FF),
    surface = Color(0xFFFEF7FF),
    surfaceContainerLow = Color(0xFFF8F1FA),
    surfaceContainer = Color(0xFFF2EBF4),
    surfaceContainerHigh = Color(0xFFECE5EF),
    surfaceContainerHighest = Color(0xFFE6DFE9),
)

val VioletDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFD6BAFF),
    onPrimary = Color(0xFF3C0E70),
    primaryContainer = Color(0xFF532787),
    onPrimaryContainer = Color(0xFFECDCFF),
    secondary = Color(0xFFCEC2DA),
    secondaryContainer = Color(0xFF4C4357),
    onSecondaryContainer = Color(0xFFEBDEF7),
    tertiary = Color(0xFFF1B7C5),
    tertiaryContainer = Color(0xFF653B46),
    onTertiaryContainer = Color(0xFFFFD9E1),
    background = Color(0xFF151218),
    surface = Color(0xFF151218),
    surfaceContainerLow = Color(0xFF1D1A20),
    surfaceContainer = Color(0xFF211E24),
    surfaceContainerHigh = Color(0xFF2C282F),
    surfaceContainerHighest = Color(0xFF37333A),
)

val TealLightColorScheme = BuyListLightColorScheme.copy(
    primary = TealPrimaryLight,
    primaryContainer = Color(0xFF9CF1F0),
    onPrimaryContainer = Color(0xFF002020),
    secondary = Color(0xFF4A6363),
    secondaryContainer = Color(0xFFCCE8E7),
    onSecondaryContainer = Color(0xFF051F1F),
    tertiary = Color(0xFF4B607C),
    tertiaryContainer = Color(0xFFD3E4FF),
    onTertiaryContainer = Color(0xFF041C35),
    background = Color(0xFFF4FBFA),
    surface = Color(0xFFF4FBFA),
    surfaceContainerLow = Color(0xFFEEF5F4),
    surfaceContainer = Color(0xFFE8EFEF),
    surfaceContainerHigh = Color(0xFFE2EAE9),
    surfaceContainerHighest = Color(0xFFDCE4E3),
)

val TealDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFF80D5D4),
    onPrimary = Color(0xFF003737),
    primaryContainer = Color(0xFF004F4F),
    onPrimaryContainer = Color(0xFF9CF1F0),
    secondary = Color(0xFFB0CCCB),
    secondaryContainer = Color(0xFF324B4B),
    onSecondaryContainer = Color(0xFFCCE8E7),
    tertiary = Color(0xFFB3C8E8),
    tertiaryContainer = Color(0xFF334863),
    onTertiaryContainer = Color(0xFFD3E4FF),
    background = Color(0xFF0E1514),
    surface = Color(0xFF0E1514),
    surfaceContainerLow = Color(0xFF161D1D),
    surfaceContainer = Color(0xFF1A2121),
    surfaceContainerHigh = Color(0xFF252B2B),
    surfaceContainerHighest = Color(0xFF303636),
)

val CrimsonLightColorScheme = BuyListLightColorScheme.copy(
    primary = CrimsonPrimaryLight,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF775652),
    secondaryContainer = Color(0xFFFFDAD6),
    onSecondaryContainer = Color(0xFF2C1512),
    tertiary = Color(0xFF715B2E),
    tertiaryContainer = Color(0xFFFEDFA6),
    onTertiaryContainer = Color(0xFF261900),
    background = Color(0xFFFFF8F7),
    surface = Color(0xFFFFF8F7),
    surfaceContainerLow = Color(0xFFFDF1EF),
    surfaceContainer = Color(0xFFF8EAE8),
    surfaceContainerHigh = Color(0xFFF2E4E2),
    surfaceContainerHighest = Color(0xFFECDFDC),
)

val CrimsonDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF690005),
    primaryContainer = Color(0xFF93000A),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFE7BDB8),
    secondaryContainer = Color(0xFF5D3F3C),
    onSecondaryContainer = Color(0xFFFFDAD6),
    tertiary = Color(0xFFE0C38C),
    tertiaryContainer = Color(0xFF584419),
    onTertiaryContainer = Color(0xFFFEDFA6),
    background = Color(0xFF1A1110),
    surface = Color(0xFF1A1110),
    surfaceContainerLow = Color(0xFF231918),
    surfaceContainer = Color(0xFF271D1C),
    surfaceContainerHigh = Color(0xFF322826),
    surfaceContainerHighest = Color(0xFF3D3231),
)

val SageLightColorScheme = BuyListLightColorScheme.copy(
    primary = SagePrimaryLight,
    primaryContainer = Color(0xFFCDEDA3),
    onPrimaryContainer = Color(0xFF102000),
    secondary = Color(0xFF586249),
    secondaryContainer = Color(0xFFDCE7C8),
    onSecondaryContainer = Color(0xFF151E0B),
    tertiary = Color(0xFF386663),
    tertiaryContainer = Color(0xFFBCECE7),
    onTertiaryContainer = Color(0xFF00201E),
    background = Color(0xFFF9FAEF),
    surface = Color(0xFFF9FAEF),
    surfaceContainerLow = Color(0xFFF3F4E9),
    surfaceContainer = Color(0xFFEEEFE3),
    surfaceContainerHigh = Color(0xFFE8E9DE),
    surfaceContainerHighest = Color(0xFFE2E3D8),
)

val SageDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFB1D18A),
    onPrimary = Color(0xFF1F3701),
    primaryContainer = Color(0xFF354E16),
    onPrimaryContainer = Color(0xFFCDEDA3),
    secondary = Color(0xFFC0CBAD),
    secondaryContainer = Color(0xFF404A33),
    onSecondaryContainer = Color(0xFFDCE7C8),
    tertiary = Color(0xFFA0D0CB),
    tertiaryContainer = Color(0xFF1F4E4B),
    onTertiaryContainer = Color(0xFFBCECE7),
    background = Color(0xFF12140E),
    surface = Color(0xFF12140E),
    surfaceContainerLow = Color(0xFF1A1C16),
    surfaceContainer = Color(0xFF1E201A),
    surfaceContainerHigh = Color(0xFF282B24),
    surfaceContainerHighest = Color(0xFF33362E),
)

val SlateLightColorScheme = BuyListLightColorScheme.copy(
    primary = SlatePrimaryLight,
    primaryContainer = Color(0xFFD3E4F6),
    onPrimaryContainer = Color(0xFF0B1D2C),
    secondary = Color(0xFF545F6D),
    secondaryContainer = Color(0xFFD8E3F2),
    onSecondaryContainer = Color(0xFF111C28),
    tertiary = Color(0xFF6A5873),
    tertiaryContainer = Color(0xFFF2DBFA),
    onTertiaryContainer = Color(0xFF24152C),
    background = Color(0xFFF7F9FC),
    surface = Color(0xFFF7F9FC),
    surfaceContainerLow = Color(0xFFF1F4F8),
    surfaceContainer = Color(0xFFEBEEF2),
    surfaceContainerHigh = Color(0xFFE5E8EC),
    surfaceContainerHighest = Color(0xFFDFE3E7),
)

val SlateDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFB7C9DC),
    onPrimary = Color(0xFF203242),
    primaryContainer = Color(0xFF354859),
    onPrimaryContainer = Color(0xFFD3E4F6),
    secondary = Color(0xFFBCC7D6),
    secondaryContainer = Color(0xFF3D4855),
    onSecondaryContainer = Color(0xFFD8E3F2),
    tertiary = Color(0xFFD5BFDD),
    tertiaryContainer = Color(0xFF51415A),
    onTertiaryContainer = Color(0xFFF2DBFA),
    background = Color(0xFF111417),
    surface = Color(0xFF111417),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF272A2E),
    surfaceContainerHighest = Color(0xFF323539),
)

val SunsetLightColorScheme = BuyListLightColorScheme.copy(
    primary = SunsetPrimaryLight,
    primaryContainer = Color(0xFFFFDBC9),
    onPrimaryContainer = Color(0xFF3A1000),
    secondary = Color(0xFF775748),
    secondaryContainer = Color(0xFFFFDBC9),
    onSecondaryContainer = Color(0xFF2C160B),
    tertiary = Color(0xFF695E2E),
    tertiaryContainer = Color(0xFFF3E2A6),
    onTertiaryContainer = Color(0xFF221B00),
    background = Color(0xFFFFF8F5),
    surface = Color(0xFFFFF8F5),
    surfaceContainerLow = Color(0xFFFDF1EB),
    surfaceContainer = Color(0xFFF7EBE4),
    surfaceContainerHigh = Color(0xFFF2E5DE),
    surfaceContainerHighest = Color(0xFFECDFD8),
)

val SunsetDarkColorScheme = BuyListDarkColorScheme.copy(
    primary = Color(0xFFFFB68F),
    onPrimary = Color(0xFF601F00),
    primaryContainer = Color(0xFF883000),
    onPrimaryContainer = Color(0xFFFFDBC9),
    secondary = Color(0xFFE7BEAB),
    secondaryContainer = Color(0xFF5D4032),
    onSecondaryContainer = Color(0xFFFFDBC9),
    tertiary = Color(0xFFD6C68D),
    tertiaryContainer = Color(0xFF514719),
    onTertiaryContainer = Color(0xFFF3E2A6),
    background = Color(0xFF1A120E),
    surface = Color(0xFF1A120E),
    surfaceContainerLow = Color(0xFF231A15),
    surfaceContainer = Color(0xFF271E19),
    surfaceContainerHigh = Color(0xFF322823),
    surfaceContainerHighest = Color(0xFF3D332D),
)

@Immutable
data class PaletteSwatchColors(
    val primary: Color,
    val container: Color,
    val tertiary: Color,
)

fun ColorSchemeMode.swatchColors(): PaletteSwatchColors = when (this) {
    ColorSchemeMode.STATIC_EMERALD -> PaletteSwatchColors(BuyListPrimaryLight, BuyListPrimaryContainerLight, BuyListTertiaryLight)
    ColorSchemeMode.STATIC_TERRACOTTA -> PaletteSwatchColors(TerracottaPrimaryLight, Color(0xFFFFDBCD), Color(0xFF695E2F))
    ColorSchemeMode.STATIC_INDIGO -> PaletteSwatchColors(IndigoPrimaryLight, Color(0xFFDDE1FF), Color(0xFF75546F))
    ColorSchemeMode.STATIC_ROSE -> PaletteSwatchColors(RosePrimaryLight, Color(0xFFFFD9E2), Color(0xFF7C5635))
    ColorSchemeMode.STATIC_OCEAN -> PaletteSwatchColors(OceanPrimaryLight, Color(0xFFC7E7FF), Color(0xFF62597C))
    ColorSchemeMode.STATIC_AMBER -> PaletteSwatchColors(AmberPrimaryLight, Color(0xFFFFDDBA), Color(0xFF56633B))
    ColorSchemeMode.STATIC_VIOLET -> PaletteSwatchColors(VioletPrimaryLight, Color(0xFFECDCFF), Color(0xFF7F525E))
    ColorSchemeMode.STATIC_TEAL -> PaletteSwatchColors(TealPrimaryLight, Color(0xFF9CF1F0), Color(0xFF4B607C))
    ColorSchemeMode.STATIC_CRIMSON -> PaletteSwatchColors(CrimsonPrimaryLight, Color(0xFFFFDAD6), Color(0xFF715B2E))
    ColorSchemeMode.STATIC_SAGE -> PaletteSwatchColors(SagePrimaryLight, Color(0xFFCDEDA3), Color(0xFF386663))
    ColorSchemeMode.STATIC_SLATE -> PaletteSwatchColors(SlatePrimaryLight, Color(0xFFD3E4F6), Color(0xFF6A5873))
    ColorSchemeMode.STATIC_SUNSET -> PaletteSwatchColors(SunsetPrimaryLight, Color(0xFFFFDBC9), Color(0xFF695E2E))
    ColorSchemeMode.SYSTEM_DYNAMIC -> PaletteSwatchColors(BuyListTertiaryLight, BuyListTertiaryContainerLight, BuyListPrimaryLight)
}

fun storeBrandColor(storeName: String, darkTheme: Boolean): Color? {
    val normalized = storeName.trim().lowercase()
    if (normalized.isEmpty()) return null
    return when {
        "shopee" in normalized -> Color(0xFFEE4D2D)
        "aliexpress" in normalized -> Color(0xFFE62E04)
        "amazon" in normalized -> if (darkTheme) Color(0xFFFFB020) else Color(0xFFE68A00)
        "mercado livre" in normalized || "mercadolivre" in normalized ->
            if (darkTheme) Color(0xFFFFE600) else Color(0xFFC99700)
        "nike" in normalized -> if (darkTheme) Color(0xFFE2E2E2) else Color(0xFF222222)
        "adidas" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
        "terabyte" in normalized -> Color(0xFFF97316)
        "pichau" in normalized -> Color(0xFFDC2626)
        "c&a" in normalized || normalized == "cea" -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF0054A6)
        "renner" in normalized -> Color(0xFFC8102E)
        "riachuelo" in normalized -> Color(0xFFE11D48)
        "araujo" in normalized -> if (darkTheme) Color(0xFF38BDF8) else Color(0xFF0072CE)
        "kabum" in normalized -> Color(0xFFFF6500)
        "magalu" in normalized || "magazine" in normalized -> if (darkTheme) Color(0xFF38BDF8) else Color(0xFF0086FF)
        "shein" in normalized -> if (darkTheme) Color(0xFFE5E7EB) else Color(0xFF27272A)
        "under armour" in normalized || "underarmour" in normalized -> if (darkTheme) Color(0xFFE5E7EB) else Color(0xFF1D1D1D)
        "olympikus" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF003DA5)
        "mizuno" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF002D72)
        "track&field" in normalized || "track & field" in normalized || "track and field" in normalized ->
            if (darkTheme) Color(0xFFCBD5E1) else Color(0xFF111827)
        "hering" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF004B8D)
        "reserva" in normalized -> Color(0xFFC8102E)
        "fast shop" in normalized || "fastshop" in normalized -> Color(0xFFE30613)
        "samsung" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF1428A0)
        "electrolux" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF011E41)
        "drogaria são paulo" in normalized || "drogaria sao paulo" in normalized -> Color(0xFF00A651)
        "pague menos" in normalized || "paguemenos" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF005CA9)
        "netshoes" in normalized -> if (darkTheme) Color(0xFFA78BFA) else Color(0xFF5C2D91)
        "centauro" in normalized -> Color(0xFFE31837)
        "casas bahia" in normalized || "casasbahia" in normalized -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF0033C6)
        "decathlon" in normalized -> if (darkTheme) Color(0xFF38BDF8) else Color(0xFF0082C3)
        "buscapé" in normalized || "buscape" in normalized -> Color(0xFFFFB800)
        else -> {
            val palette = if (darkTheme) {
                listOf(
                    Color(0xFF7DD3FC),
                    Color(0xFFA7F3D0),
                    Color(0xFFFDE68A),
                    Color(0xFFFCA5A5),
                    Color(0xFFC4B5FD),
                    Color(0xFFF9A8D4),
                )
            } else {
                listOf(
                    Color(0xFF0284C7),
                    Color(0xFF059669),
                    Color(0xFFD97706),
                    Color(0xFFDC2626),
                    Color(0xFF7C3AED),
                    Color(0xFFDB2777),
                )
            }
            val index = (normalized.hashCode() and Int.MAX_VALUE) % palette.size
            palette[index]
        }
    }
}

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
        ColorSchemeMode.STATIC_TERRACOTTA -> if (darkTheme) TerracottaDarkColorScheme else TerracottaLightColorScheme
        ColorSchemeMode.STATIC_INDIGO -> if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
        ColorSchemeMode.STATIC_ROSE -> if (darkTheme) RoseDarkColorScheme else RoseLightColorScheme
        ColorSchemeMode.STATIC_OCEAN -> if (darkTheme) OceanDarkColorScheme else OceanLightColorScheme
        ColorSchemeMode.STATIC_AMBER -> if (darkTheme) AmberDarkColorScheme else AmberLightColorScheme
        ColorSchemeMode.STATIC_VIOLET -> if (darkTheme) VioletDarkColorScheme else VioletLightColorScheme
        ColorSchemeMode.STATIC_TEAL -> if (darkTheme) TealDarkColorScheme else TealLightColorScheme
        ColorSchemeMode.STATIC_CRIMSON -> if (darkTheme) CrimsonDarkColorScheme else CrimsonLightColorScheme
        ColorSchemeMode.STATIC_SAGE -> if (darkTheme) SageDarkColorScheme else SageLightColorScheme
        ColorSchemeMode.STATIC_SLATE -> if (darkTheme) SlateDarkColorScheme else SlateLightColorScheme
        ColorSchemeMode.STATIC_SUNSET -> if (darkTheme) SunsetDarkColorScheme else SunsetLightColorScheme
        ColorSchemeMode.STATIC_EMERALD -> if (darkTheme) BuyListDarkColorScheme else BuyListLightColorScheme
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
