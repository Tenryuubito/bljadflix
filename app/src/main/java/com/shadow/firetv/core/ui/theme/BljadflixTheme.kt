package com.shadow.firetv.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shadow.firetv.core.ui.components.isCompactWidth
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

object BljadflixColors {
    val Accent = Color(0xFFD91F26)
    val Background = Color(0xFF0B0D14)
    val Sidebar = Color(0xFF10131C)
    val Surface = Color(0xFF12151F)
    val SurfaceElevated = Color(0xFF1A1E2B)
    val SurfaceFocused = Color(0xFF232838)
    val Border = Color(0xFF2A2F40)
    val TextPrimary = Color(0xFFF2F3F7)
    val TextSecondary = Color(0xFFA9AEC2)
    val TextBody = Color(0xFFC9CCD8)
    val TextMuted = Color(0xFF7D839A)
    val Success = Color(0xFF6FCF97)
    val Highlight = Color(0xFFFFD54F)
    val Error = Color(0xFFFF8A80)
}

private val TvTypography = Typography(
    displaySmall = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 46.sp),
    headlineMedium = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
)

private val PhoneTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
)

private val ColorScheme = darkColorScheme(
    primary = BljadflixColors.Accent,
    onPrimary = Color.White,
    secondary = BljadflixColors.SurfaceFocused,
    onSecondary = BljadflixColors.TextPrimary,
    background = BljadflixColors.Background,
    onBackground = BljadflixColors.TextPrimary,
    surface = BljadflixColors.Surface,
    onSurface = BljadflixColors.TextPrimary,
    surfaceVariant = BljadflixColors.SurfaceElevated,
    onSurfaceVariant = BljadflixColors.TextSecondary,
    inverseSurface = BljadflixColors.TextPrimary,
    inverseOnSurface = BljadflixColors.Background,
    border = BljadflixColors.Border,
    borderVariant = BljadflixColors.TextPrimary,
    error = BljadflixColors.Error
)

@Composable
fun BljadflixTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ColorScheme, typography = if (isCompactWidth()) PhoneTypography else TvTypography, content = content)
}

@Composable
fun ScreenBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BljadflixColors.Background),
        content = content
    )
}
