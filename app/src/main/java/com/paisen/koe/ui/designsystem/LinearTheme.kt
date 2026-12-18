package com.paisen.koe.ui.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Exact color palette from DESIGN.md (linear-app). */
object LinearColors {
    val Canvas = Color(0xFF010102)
    val Surface1 = Color(0xFF0F1011)
    val Surface2 = Color(0xFF141516)
    val Surface3 = Color(0xFF18191A)
    val Surface4 = Color(0xFF191A1B)

    val Hairline = Color(0xFF23252A)
    val HairlineStrong = Color(0xFF34343A)
    val HairlineTertiary = Color(0xFF3E3E44)

    val Ink = Color(0xFFF7F8F8)
    val InkMuted = Color(0xFFD0D6E0)
    val InkSubtle = Color(0xFF8A8F98)
    val InkTertiary = Color(0xFF62666D)

    val Primary = Color(0xFF5E6AD2)
    val PrimaryHover = Color(0xFF828FFF)
    val PrimaryFocus = Color(0xFF5E69D1)
    val OnPrimary = Color(0xFFFFFFFF)

    val Success = Color(0xFF27A644)
    val Error = Color(0xFFE5484D)
    val OverlayScrim = Color(0xCC000000)
}

private val LinearColorScheme = darkColorScheme(
    primary = LinearColors.Primary,
    onPrimary = LinearColors.OnPrimary,
    primaryContainer = LinearColors.Surface2,
    onPrimaryContainer = LinearColors.PrimaryHover,
    secondary = LinearColors.Surface2,
    onSecondary = LinearColors.Ink,
    background = LinearColors.Canvas,
    onBackground = LinearColors.Ink,
    surface = LinearColors.Surface1,
    onSurface = LinearColors.Ink,
    surfaceVariant = LinearColors.Surface2,
    onSurfaceVariant = LinearColors.InkSubtle,
    outline = LinearColors.Hairline,
    outlineVariant = LinearColors.HairlineStrong,
    error = LinearColors.Error,
    onError = LinearColors.OnPrimary,
)

/** Monospace style for latency metrics, triggers, and key chips. */
val LinearMonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 13.sp,
    fontWeight = FontWeight.Normal,
    lineHeight = 19.sp,
    letterSpacing = 0.sp,
)

private val LinearTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 36.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 42.sp,
        letterSpacing = (-1.0).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 24.sp,
        letterSpacing = (-0.05).sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 17.sp,
        letterSpacing = 0.4.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
    ),
)

private val LinearShapes = Shapes(
    extraSmall = RoundedCornerShape(Dimens.radiusXs),
    small = RoundedCornerShape(Dimens.radiusSm),
    medium = RoundedCornerShape(Dimens.radiusMd),
    large = RoundedCornerShape(Dimens.radiusLg),
    extraLarge = RoundedCornerShape(Dimens.radiusXl),
)

/** Root Material 3 theme enforcing Linear dark surfaces, hairline borders, and typography. */
@Composable
fun LinearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LinearColorScheme,
        typography = LinearTypography,
        shapes = LinearShapes,
        content = content,
    )
}
