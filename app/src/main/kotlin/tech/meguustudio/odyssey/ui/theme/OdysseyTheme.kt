package tech.meguustudio.odyssey.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.serialization.Serializable
import tech.meguustudio.odyssey.R

@Serializable
enum class OdysseyThemePreference {
    SYSTEM,
    DARK,
    LIGHT,
}

@Immutable
data class GrimoirePalette(
    val isDark: Boolean,
    val inkBg: Color,
    val parchmentSurface: Color,
    val vellumCard: Color,
    val vellumElevated: Color,
    val dividerLine: Color,
    val borderSubtle: Color,
    val parchmentText: Color,
    val mutedInk: Color,
    val disabledInk: Color,
    val brassGold: Color,
    val brassMuted: Color,
    val brassTint: Color,
    val onBrass: Color,
    val crimsonHp: Color,
    val crimsonTint: Color,
    val onCrimson: Color,
    val emeraldHeal: Color,
    val emeraldTint: Color,
    val onEmerald: Color,
    val arcaneBlue: Color,
    val arcaneTint: Color,
    val onArcane: Color,
    val amberWarn: Color,
    val amberTint: Color,
    val onAmber: Color,
)

val DarkGrimoirePalette = GrimoirePalette(
    isDark = true,
    inkBg = Color(0xFF14120F),
    parchmentSurface = Color(0xFF1E1B17),
    vellumCard = Color(0xFF28231D),
    vellumElevated = Color(0xFF322C24),
    dividerLine = Color(0xFF3A332A),
    borderSubtle = Color(0xFF4D4438),
    parchmentText = Color(0xFFEDE5D5),
    mutedInk = Color(0xFFA89D8B),
    disabledInk = Color(0xFF756C5E),
    brassGold = Color(0xFFD6AA55),
    brassMuted = Color(0xFFB89149),
    brassTint = Color(0xFF302617),
    onBrass = Color(0xFF1A150E),
    crimsonHp = Color(0xFFE87565),
    crimsonTint = Color(0xFF351D1A),
    onCrimson = Color(0xFF1E0E0C),
    emeraldHeal = Color(0xFF62B082),
    emeraldTint = Color(0xFF1A2D22),
    onEmerald = Color(0xFF0E1B14),
    arcaneBlue = Color(0xFF78A2CC),
    arcaneTint = Color(0xFF1B2633),
    onArcane = Color(0xFF0E1620),
    amberWarn = Color(0xFFE39B4F),
    amberTint = Color(0xFF332415),
    onAmber = Color(0xFF1E1409),
)

val LightGrimoirePalette = GrimoirePalette(
    isDark = false,
    inkBg = Color(0xFFF6F1E7),
    parchmentSurface = Color(0xFFEDE6D8),
    vellumCard = Color(0xFFFCF9F3),
    vellumElevated = Color(0xFFE4DCCB),
    dividerLine = Color(0xFFD6CCB9),
    borderSubtle = Color(0xFFB2A58E),
    parchmentText = Color(0xFF1D1812),
    mutedInk = Color(0xFF52493D),
    disabledInk = Color(0xFF857A6A),
    brassGold = Color(0xFF7D540D),
    brassMuted = Color(0xFF6D4A10),
    brassTint = Color(0xFFF2E7CF),
    onBrass = Color(0xFFFCF9F3),
    crimsonHp = Color(0xFFA63429),
    crimsonTint = Color(0xFFF6E1DE),
    onCrimson = Color(0xFFFCF9F3),
    emeraldHeal = Color(0xFF1F6E47),
    emeraldTint = Color(0xFFDCEEE3),
    onEmerald = Color(0xFFFCF9F3),
    arcaneBlue = Color(0xFF24588A),
    arcaneTint = Color(0xFFDFEAF4),
    onArcane = Color(0xFFFCF9F3),
    amberWarn = Color(0xFF8F4D0B),
    amberTint = Color(0xFFF6E6D3),
    onAmber = Color(0xFFFCF9F3),
)

val LocalGrimoireColors = staticCompositionLocalOf { DarkGrimoirePalette }

object GrimoireTheme {
    val colors: GrimoirePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalGrimoireColors.current
}

object GrimoireColors {
    val InkBg: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.inkBg
    val ParchmentSurface: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.parchmentSurface
    val VellumCard: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.vellumCard
    val VellumElevated: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.vellumElevated
    val DividerLine: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.dividerLine
    val BorderSubtle: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.borderSubtle
    val ParchmentText: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.parchmentText
    val MutedInk: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.mutedInk
    val DisabledInk: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.disabledInk

    val BrassGold: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.brassGold
    val BrassMuted: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.brassMuted
    val BrassTint: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.brassTint
    val OnBrass: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.onBrass

    val CrimsonHp: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.crimsonHp
    val CrimsonTint: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.crimsonTint
    val OnCrimson: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.onCrimson

    val EmeraldHeal: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.emeraldHeal
    val EmeraldTint: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.emeraldTint
    val OnEmerald: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.onEmerald

    val ArcaneBlue: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.arcaneBlue
    val ArcaneTint: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.arcaneTint
    val OnArcane: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.onArcane

    val AmberWarn: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.amberWarn
    val AmberTint: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.amberTint
    val OnAmber: Color @Composable @ReadOnlyComposable get() = LocalGrimoireColors.current.onAmber
}

object GrimoireFonts {
    val Literata = FontFamily(
        Font(R.font.literata_regular, FontWeight.Normal),
        Font(R.font.literata_semibold, FontWeight.SemiBold),
        Font(R.font.literata_bold, FontWeight.Bold),
    )

    val Inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )

    val JetBrainsMono = FontFamily(
        Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
        Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
    )
}

object GrimoireTypeTokens {
    val MicroBadge = TextStyle(
        fontFamily = GrimoireFonts.JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum",
    )

    val UiCaption = TextStyle(
        fontFamily = GrimoireFonts.Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp,
    )
}

private fun GrimoirePalette.toColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = brassGold,
        onPrimary = onBrass,
        primaryContainer = brassTint,
        onPrimaryContainer = brassGold,
        secondary = arcaneBlue,
        onSecondary = onArcane,
        secondaryContainer = arcaneTint,
        onSecondaryContainer = arcaneBlue,
        tertiary = emeraldHeal,
        onTertiary = onEmerald,
        tertiaryContainer = emeraldTint,
        onTertiaryContainer = emeraldHeal,
        background = inkBg,
        onBackground = parchmentText,
        surface = parchmentSurface,
        onSurface = parchmentText,
        surfaceVariant = vellumCard,
        onSurfaceVariant = mutedInk,
        surfaceContainerLowest = inkBg,
        surfaceContainerLow = parchmentSurface,
        surfaceContainer = vellumCard,
        surfaceContainerHigh = vellumElevated,
        surfaceContainerHighest = vellumElevated,
        error = crimsonHp,
        onError = onCrimson,
        errorContainer = crimsonTint,
        onErrorContainer = crimsonHp,
        outline = dividerLine,
        outlineVariant = borderSubtle,
    )
} else {
    lightColorScheme(
        primary = brassGold,
        onPrimary = onBrass,
        primaryContainer = brassTint,
        onPrimaryContainer = brassGold,
        secondary = arcaneBlue,
        onSecondary = onArcane,
        secondaryContainer = arcaneTint,
        onSecondaryContainer = arcaneBlue,
        tertiary = emeraldHeal,
        onTertiary = onEmerald,
        tertiaryContainer = emeraldTint,
        onTertiaryContainer = emeraldHeal,
        background = inkBg,
        onBackground = parchmentText,
        surface = parchmentSurface,
        onSurface = parchmentText,
        surfaceVariant = vellumCard,
        onSurfaceVariant = mutedInk,
        surfaceContainerLowest = vellumCard,
        surfaceContainerLow = parchmentSurface,
        surfaceContainer = vellumCard,
        surfaceContainerHigh = vellumElevated,
        surfaceContainerHighest = vellumElevated,
        error = crimsonHp,
        onError = onCrimson,
        errorContainer = crimsonTint,
        onErrorContainer = crimsonHp,
        outline = dividerLine,
        outlineVariant = borderSubtle,
    )
}

private val OdysseyTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = GrimoireFonts.Literata,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = GrimoireFonts.Literata,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = GrimoireFonts.Literata,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = GrimoireFonts.Literata,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = GrimoireFonts.Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = GrimoireFonts.Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = GrimoireFonts.Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = GrimoireFonts.JetBrainsMono,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun OdysseyTheme(
    themePreference: OdysseyThemePreference = OdysseyThemePreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark = when (themePreference) {
        OdysseyThemePreference.SYSTEM -> isSystemInDarkTheme()
        OdysseyThemePreference.DARK -> true
        OdysseyThemePreference.LIGHT -> false
    }
    val palette = if (useDark) DarkGrimoirePalette else LightGrimoirePalette
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalGrimoireColors provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = OdysseyTypography,
            content = content,
        )
    }
}
