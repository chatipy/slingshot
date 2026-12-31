package com.siteliv.gameslingshot.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.siteliv.gameslingshot.R

val ForestBlack = Color(0xFF050705)
val ForestDeep = Color(0xFF0C120C)
val ForestCard = Color(0xFF1B241B)
val ForestBorder = Color(0xFF2E3B2E)
val ForestAccent = Color(0xFF81C784)
val ForestAccentLight = Color(0xFFA5D6A7)
val CrystalBlue = Color(0xFF42A5F5)
val MedalGold = Color(0xFFFFD54F)
val DangerRed = Color(0xFFEF5350)
val DangerCard = Color(0xFF241B1B)
val TextPrimary = Color(0xFFE3E3E3)
val TextSecondary = Color(0xFFC4C7C5)

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
    Font(R.font.space_grotesk, FontWeight.Black)
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

private val NightForestColorScheme = darkColorScheme(
    primary = ForestAccent,
    onPrimary = ForestDeep,
    primaryContainer = Color(0xFF1E3A20),
    onPrimaryContainer = ForestAccentLight,
    secondary = CrystalBlue,
    onSecondary = Color(0xFF041C32),
    secondaryContainer = Color(0xFF132F4C),
    onSecondaryContainer = Color(0xFFBBDEFB),
    tertiary = MedalGold,
    onTertiary = Color(0xFF291F00),
    background = ForestDeep,
    onBackground = TextPrimary,
    surface = ForestCard,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF222E22),
    onSurfaceVariant = TextSecondary,
    outline = ForestBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerCard,
    onErrorContainer = Color(0xFFFFCDD2)
)

val SlingshotTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Black,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Black,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.2.sp
    )
)

@Composable
fun SlingshotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NightForestColorScheme,
        typography = SlingshotTypography,
        content = content
    )
}
