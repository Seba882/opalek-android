package pl.opalek.android.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

private val FallbackLight = lightColorScheme(
    primary = Color(0xFFA04508),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF4B084),
    onPrimaryContainer = Color(0xFF351506),
    secondary = Color(0xFF795944),
    secondaryContainer = Color(0xFFFCE4D6),
    onSecondaryContainer = Color(0xFF332018),
    tertiary = Color(0xFF548235),
    onTertiary = Color(0xFF0D2100),
    error = Color(0xFFC00000),
    background = Color(0xFFFFF8F3),
    surface = Color(0xFFFFF8F3),
    onSurface = Color(0xFF241A15),
    surfaceVariant = Color(0xFFF1E1D7),
    onSurfaceVariant = Color(0xFF56443A),
    surfaceContainer = Color(0xFFF9EDE5),
    surfaceContainerLow = Color(0xFFFFF2E9),
    outlineVariant = Color(0xFFD9C4B8),
)
private val FallbackDark = darkColorScheme(
    primary = Color(0xFFF4B084),
    onPrimary = Color(0xFF4A200A),
    primaryContainer = Color(0xFF632C0F),
    onPrimaryContainer = Color(0xFFFFDDCA),
    secondary = Color(0xFFE7BCA5),
    secondaryContainer = Color(0xFF53392E),
    onSecondaryContainer = Color(0xFFFCE4D6),
    tertiary = Color(0xFFADD489),
    error = Color(0xFFFFB4AA),
    background = Color(0xFF1C130F),
    surface = Color(0xFF1C130F),
    onSurface = Color(0xFFF7E8E0),
    onSurfaceVariant = Color(0xFFD7C1B4),
    surfaceContainer = Color(0xFF2B201B),
    surfaceContainerLow = Color(0xFF251B16),
    outlineVariant = Color(0xFF5A453A),
)

private val OpalekTypography = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
)

@Composable
fun OpalekTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        dark -> FallbackDark
        else -> FallbackLight
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = OpalekTypography,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}

@Composable
fun stockColors(low: Boolean): Pair<Color, Color> = when {
    isSystemInDarkTheme() && low -> Color(0xFF502320) to Color(0xFFFFB4AA)
    isSystemInDarkTheme() -> Color(0xFF26351E) to Color(0xFFB9DC97)
    low -> Color(0xFFFDE5E1) to Color(0xFFA30000)
    else -> Color(0xFFEBF2E1) to Color(0xFF345420)
}
