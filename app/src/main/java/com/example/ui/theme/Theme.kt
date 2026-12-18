package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// --- Brand Color Tokens: Purple, Clean White & Dark Gray ---
val BrandPurple = Color(0xFF6D28D9)       // Primary Violet 700
val BrandPurpleBright = Color(0xFF7C3AED) // Violet 600
val BrandPurpleSoft = Color(0xFFEDE9FE)   // Violet 100
val BrandPurpleLight = Color(0xFFA78BFA)  // Violet 400 (dark primary)
val BrandPurpleDeep = Color(0xFF4C1D95)   // Violet 900

val PureWhite = Color(0xFFFFFFFF)
val SoftCanvas = Color(0xFFF6F5FA)        // Subtle purple-tinted off-white
val SoftSurfaceVariant = Color(0xFFECEAF5)
val OutlineLight = Color(0xFFDCD8EC)

val DarkGray950 = Color(0xFF11131A)
val DarkGray900 = Color(0xFF181B24)
val DarkGray800 = Color(0xFF232734)
val DarkGray700 = Color(0xFF323747)
val DarkGray600 = Color(0xFF4B5563)
val DarkGray400 = Color(0xFF9CA3AF)
val DarkGray200 = Color(0xFFE5E7EB)

// Semantic Market Status Tokens
val TrendRising = Color(0xFF059669)
val TrendRisingSoft = Color(0xFFD1FAE5)
val TrendStable = Color(0xFF2563EB)
val TrendStableSoft = Color(0xFFDBEAFE)
val TrendFalling = Color(0xFFDC2626)
val TrendFallingSoft = Color(0xFFFEE2E2)
val StatusAmber = Color(0xFFD97706)
val StatusAmberSoft = Color(0xFFFEF3C7)
val WhatsAppGreen = Color(0xFF16A34A)

private val LightColorScheme = lightColorScheme(
    primary = BrandPurple,
    onPrimary = PureWhite,
    primaryContainer = BrandPurpleSoft,
    onPrimaryContainer = BrandPurpleDeep,
    secondary = DarkGray800,
    onSecondary = PureWhite,
    secondaryContainer = SoftSurfaceVariant,
    onSecondaryContainer = DarkGray900,
    tertiary = BrandPurpleBright,
    onTertiary = PureWhite,
    background = SoftCanvas,
    onBackground = DarkGray950,
    surface = PureWhite,
    onSurface = DarkGray950,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = DarkGray600,
    outline = OutlineLight,
    outlineVariant = Color(0xFFEAE7F2),
    error = Color(0xFFDC2626),
    onError = PureWhite,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandPurpleLight,
    onPrimary = Color(0xFF1E1038),
    primaryContainer = BrandPurpleDeep,
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF1F1633),
    secondaryContainer = DarkGray700,
    onSecondaryContainer = Color(0xFFF3F4F6),
    tertiary = BrandPurpleBright,
    onTertiary = PureWhite,
    background = DarkGray950,
    onBackground = Color(0xFFF9FAFB),
    surface = DarkGray900,
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = DarkGray800,
    onSurfaceVariant = DarkGray400,
    outline = DarkGray700,
    outlineVariant = Color(0xFF282D3B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

// --- Bundled Local Google Fonts (installed via font-util) ---
val SpaceGroteskFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaSansFont = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp
    )
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GadgetValuerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
