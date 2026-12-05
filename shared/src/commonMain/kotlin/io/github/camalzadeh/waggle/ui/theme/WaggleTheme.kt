package io.github.camalzadeh.waggle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "Night Hive": the hero look, a dark comb lit by glowing honey. */
private val NightHive = darkColorScheme(
    primary = HiveColors.Honey,
    onPrimary = Color(0xFF2A1A05),
    primaryContainer = Color(0xFF4A3212),
    onPrimaryContainer = HiveColors.Wax,
    secondary = HiveColors.Pollen,
    onSecondary = Color(0xFF2A2205),
    secondaryContainer = Color(0xFF3B3110),
    onSecondaryContainer = Color(0xFFFFEFB0),
    tertiary = Color(0xFFA88BFF),
    onTertiary = Color(0xFF1C0B55),
    tertiaryContainer = Color(0xFF34237A),
    onTertiaryContainer = Color(0xFFE6DDFF),
    background = Color(0xFF100B07),
    onBackground = Color(0xFFF7E9C8),
    surface = Color(0xFF140E09),
    onSurface = Color(0xFFF7E9C8),
    surfaceVariant = Color(0xFF2A1F14),
    onSurfaceVariant = Color(0xFFCDB894),
    surfaceTint = HiveColors.Honey,
    surfaceDim = Color(0xFF100B07),
    surfaceBright = Color(0xFF3A2D20),
    surfaceContainerLowest = Color(0xFF0B0704),
    surfaceContainerLow = Color(0xFF17110B),
    surfaceContainer = Color(0xFF1D150E),
    surfaceContainerHigh = Color(0xFF261C12),
    surfaceContainerHighest = Color(0xFF322517),
    outline = Color(0xFF7A6140),
    outlineVariant = Color(0xFF3D2F1F),
    error = HiveColors.Sting,
    onError = Color.White,
    errorContainer = Color(0xFF5C1A1C),
    onErrorContainer = Color(0xFFFFDAD7),
    inverseSurface = HiveColors.Wax,
    inverseOnSurface = HiveColors.Comb,
    inversePrimary = HiveColors.HoneyDeep,
    scrim = Color.Black,
)

/** "Meadow": a sunny wax-cream daytime look. */
private val Meadow = lightColorScheme(
    primary = Color(0xFFB56F00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0A3),
    onPrimaryContainer = Color(0xFF3B2606),
    secondary = Color(0xFF7A6200),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEA9E),
    onSecondaryContainer = Color(0xFF261E00),
    tertiary = HiveColors.Royal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6DDFF),
    onTertiaryContainer = Color(0xFF22105F),
    background = Color(0xFFFFF8E6),
    onBackground = Color(0xFF3A2612),
    surface = Color(0xFFFFFBF0),
    onSurface = Color(0xFF3A2612),
    surfaceVariant = Color(0xFFF6E7C1),
    onSurfaceVariant = Color(0xFF6B5434),
    surfaceTint = Color(0xFFB56F00),
    surfaceDim = Color(0xFFEDDFC0),
    surfaceBright = Color(0xFFFFFBF0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF6E0),
    surfaceContainer = Color(0xFFFCEFD2),
    surfaceContainerHigh = Color(0xFFF8E8C6),
    surfaceContainerHighest = Color(0xFFF3E0B9),
    outline = Color(0xFFB79B6B),
    outlineVariant = Color(0xFFE2CE9F),
    error = Color(0xFFC62F35),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD7),
    onErrorContainer = Color(0xFF410004),
    inverseSurface = Color(0xFF2B1D10),
    inverseOnSurface = HiveColors.Wax,
    inversePrimary = HiveColors.Honey,
    scrim = Color.Black,
)

private val base = Typography()

/** Friendly, slightly rounded-feeling type: heavy titles, airy labels. */
private val WaggleTypography = Typography(
    displayLarge = base.displayLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    displayMedium = base.displayMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(letterSpacing = 0.2.sp),
    bodyMedium = base.bodyMedium.copy(letterSpacing = 0.15.sp),
    bodySmall = base.bodySmall.copy(letterSpacing = 0.2.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
)

private val WaggleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Waggle's Material 3 theme. Dark "Night Hive" is the signature look; light "Meadow" follows
 * the system setting.
 */
@Composable
fun WaggleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NightHive else Meadow,
        typography = WaggleTypography,
        shapes = WaggleShapes,
        content = content,
    )
}
