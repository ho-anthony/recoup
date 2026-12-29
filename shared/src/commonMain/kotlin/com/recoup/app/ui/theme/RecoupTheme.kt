package com.recoup.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recoup.app.domain.model.ThemeMode

/**
 * Semantic color palette for Recoup's modern stationery / coupon-book aesthetic:
 * - Default Light ("Paper"): warm off-white dotted notebook paper, crisp slate-navy ink,
 *   soft pastel washi tape & pill accents, understated teal-emerald REDEEMED stamps.
 * - Dark ("Night Desk"): soft chalkboard/charcoal paper with softer cream ink.
 */
@Immutable
data class RecoupColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val subtleSurface: Color,
    val cardBorder: Color,
    val divider: Color,
    val dotGrid: Color,
    val gold: Color,
    val goldSoft: Color,
    val sapphire: Color,
    val emerald: Color,
    val emeraldSoft: Color,
    val amber: Color,
    val coral: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val emeraldContainer: Color,
    val amberContainer: Color,
    val coralContainer: Color,
    val goldContainer: Color,
    val sapphireContainer: Color,
    val washiMint: Color,
    val washiLavender: Color,
    val washiPeach: Color,
    val washiButter: Color,
)

val LightRecoupColors = RecoupColors(
    isDark = false,
    background = Color(0xFFF7F5F0),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFECE4),
    subtleSurface = Color(0xFFF2EFE8),
    cardBorder = Color(0xFFE0DBD0),
    divider = Color(0xFFE6E1D7),
    dotGrid = Color(0xFFDFDBD0),
    gold = Color(0xFFD4A23A),
    goldSoft = Color(0xFFE4B956),
    sapphire = Color(0xFF2D4059),
    emerald = Color(0xFF2E856E),
    emeraldSoft = Color(0xFF47A087),
    amber = Color(0xFFC47A2C),
    coral = Color(0xFFD45E52),
    textPrimary = Color(0xFF1F2B3D),
    textSecondary = Color(0xFF556375),
    textMuted = Color(0xFF83909F),
    emeraldContainer = Color(0xFFE5F3EE),
    amberContainer = Color(0xFFFDF1E1),
    coralContainer = Color(0xFFFCE9E6),
    goldContainer = Color(0xFFFDF5DF),
    sapphireContainer = Color(0xFFE7EDF4),
    washiMint = Color(0xFFC8E4DA),
    washiLavender = Color(0xFFD3D8EE),
    washiPeach = Color(0xFFF3D8CF),
    washiButter = Color(0xFFF5E7BA),
)

val DarkRecoupColors = RecoupColors(
    isDark = true,
    background = Color(0xFF1A1E24),
    surface = Color(0xFF232830),
    surfaceVariant = Color(0xFF2C323C),
    subtleSurface = Color(0xFF262C35),
    cardBorder = Color(0xFF39414E),
    divider = Color(0xFF313844),
    dotGrid = Color(0xFF2D333D),
    gold = Color(0xFFE2B857),
    goldSoft = Color(0xFFEDD07E),
    sapphire = Color(0xFF8DA6C7),
    emerald = Color(0xFF5BB89A),
    emeraldSoft = Color(0xFF7BCBAE),
    amber = Color(0xFFE29D54),
    coral = Color(0xFFE57F74),
    textPrimary = Color(0xFFF2EFEA),
    textSecondary = Color(0xFFB5BCC7),
    textMuted = Color(0xFF7E8794),
    emeraldContainer = Color(0xFF1E3630),
    amberContainer = Color(0xFF3A2C1D),
    coralContainer = Color(0xFF3B2423),
    goldContainer = Color(0xFF38301E),
    sapphireContainer = Color(0xFF253142),
    washiMint = Color(0xFF3D645B),
    washiLavender = Color(0xFF474E6E),
    washiPeach = Color(0xFF6B4B45),
    washiButter = Color(0xFF665836),
)

val LocalRecoupColors = staticCompositionLocalOf { LightRecoupColors }

private val LightMaterialColorScheme = lightColorScheme(
    primary = LightRecoupColors.sapphire,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LightRecoupColors.sapphireContainer,
    onPrimaryContainer = LightRecoupColors.textPrimary,
    secondary = LightRecoupColors.emerald,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = LightRecoupColors.emeraldContainer,
    onSecondaryContainer = Color(0xFF1B5243),
    tertiary = LightRecoupColors.gold,
    onTertiary = Color(0xFF2B2007),
    tertiaryContainer = LightRecoupColors.goldContainer,
    onTertiaryContainer = Color(0xFF6D4F0C),
    background = LightRecoupColors.background,
    onBackground = LightRecoupColors.textPrimary,
    surface = LightRecoupColors.surface,
    onSurface = LightRecoupColors.textPrimary,
    surfaceVariant = LightRecoupColors.surfaceVariant,
    onSurfaceVariant = LightRecoupColors.textSecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F7F3),
    surfaceContainer = LightRecoupColors.surface,
    surfaceContainerHigh = LightRecoupColors.subtleSurface,
    surfaceContainerHighest = LightRecoupColors.surfaceVariant,
    outline = LightRecoupColors.cardBorder,
    outlineVariant = LightRecoupColors.divider,
    error = LightRecoupColors.coral,
    onError = Color(0xFFFFFFFF),
    errorContainer = LightRecoupColors.coralContainer,
    onErrorContainer = Color(0xFF8C3128),
)

private val DarkMaterialColorScheme = darkColorScheme(
    primary = DarkRecoupColors.gold,
    onPrimary = Color(0xFF1E170A),
    primaryContainer = DarkRecoupColors.goldContainer,
    onPrimaryContainer = DarkRecoupColors.goldSoft,
    secondary = DarkRecoupColors.emerald,
    onSecondary = Color(0xFF0E231D),
    secondaryContainer = DarkRecoupColors.emeraldContainer,
    onSecondaryContainer = DarkRecoupColors.emeraldSoft,
    tertiary = DarkRecoupColors.sapphire,
    onTertiary = Color(0xFF111B29),
    tertiaryContainer = DarkRecoupColors.sapphireContainer,
    onTertiaryContainer = Color(0xFFD5E2F2),
    background = DarkRecoupColors.background,
    onBackground = DarkRecoupColors.textPrimary,
    surface = DarkRecoupColors.surface,
    onSurface = DarkRecoupColors.textPrimary,
    surfaceVariant = DarkRecoupColors.surfaceVariant,
    onSurfaceVariant = DarkRecoupColors.textSecondary,
    surfaceContainerLowest = Color(0xFF15181E),
    surfaceContainerLow = Color(0xFF1E2229),
    surfaceContainer = DarkRecoupColors.surface,
    surfaceContainerHigh = DarkRecoupColors.subtleSurface,
    surfaceContainerHighest = DarkRecoupColors.surfaceVariant,
    outline = DarkRecoupColors.cardBorder,
    outlineVariant = DarkRecoupColors.divider,
    error = DarkRecoupColors.coral,
    onError = Color(0xFFFFFFFF),
    errorContainer = DarkRecoupColors.coralContainer,
    onErrorContainer = Color(0xFFF6C2BC),
)

val RecoupTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.9).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.7).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.45).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.45).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.45.sp,
    ),
)

val RecoupShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

/**
 * Convenience accessor for Recoup's semantic theme tokens inside any Composable.
 */
object RecoupTheme {
    val colors: RecoupColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRecoupColors.current
}

/**
 * Root theme wrapper supporting paper-first [ThemeMode.LIGHT], Night Desk [ThemeMode.DARK],
 * and [ThemeMode.SYSTEM].
 */
@Composable
fun RecoupTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val recoupColors = if (isDark) DarkRecoupColors else LightRecoupColors
    val materialColors = if (isDark) DarkMaterialColorScheme else LightMaterialColorScheme

    CompositionLocalProvider(LocalRecoupColors provides recoupColors) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = RecoupTypography,
            shapes = RecoupShapes,
            content = content,
        )
    }
}
