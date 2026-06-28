package kz.otar

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.Brush

// ── фермерская палитра (общие акценты) ──
val Pasture     = Color(0xFF4A7C59)
val PastureDark = Color(0xFF3A5F46)
val Ochre       = Color(0xFFC97B3C)
val Sand        = Color(0xFFF4EEE2)
val Cream       = Color(0xFFFBF8F1)
val Bark        = Color(0xFF2E2A24)
val Clay        = Color(0xFF8A7E6D)

// ── тёмные оттенки ──
val DarkBg      = Color(0xFF1A1815)   // фон
val DarkSurface = Color(0xFF252220)   // карточки
val DarkVariant = Color(0xFF332F2B)
val DarkText    = Color(0xFFF0EBE0)   // основной текст
val DarkClay    = Color(0xFFB0A593)   // второстепенный

private val LightColors = lightColorScheme(
    primary = Pasture,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E7DC),
    onPrimaryContainer = PastureDark,
    secondary = Ochre,
    onSecondary = Color.White,
    background = Sand,
    onBackground = Bark,
    surface = Cream,
    onSurface = Bark,
    surfaceVariant = Color(0xFFEDE6D8),
    onSurfaceVariant = Clay,
    outline = Color(0xFFD8CFBE),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FB08C),
    onPrimary = Color(0xFF10210B),
    primaryContainer = PastureDark,
    onPrimaryContainer = Color(0xFFD9E7DC),
    secondary = Color(0xFFE0A56E),
    onSecondary = Color(0xFF231405),
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkVariant,
    onSurfaceVariant = DarkClay,
    outline = Color(0xFF4A453E),
    error = Color(0xFFE57373),
)

private val OtarType = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold,     fontSize = 28.sp, letterSpacing = (-0.5).sp),
    headlineSmall  = TextStyle(fontWeight = FontWeight.Bold,     fontSize = 23.sp, letterSpacing = (-0.3).sp),
    titleLarge     = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium    = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    titleSmall     = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyLarge      = TextStyle(fontWeight = FontWeight.Normal,   fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium     = TextStyle(fontWeight = FontWeight.Normal,   fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge     = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
)

private val OtarShapes = Shapes(
    small  = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large  = RoundedCornerShape(22.dp),
)

@Composable
fun OtarTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography  = OtarType,
        shapes      = OtarShapes,
        content     = content,
    )
}
@Composable
fun headerBrush(): Brush {
    return if (ThemeState.isDark.value) {
        Brush.verticalGradient(listOf(Color(0xFF2A3F30), Color(0xFF1F2E24)))
    } else {
        Brush.verticalGradient(listOf(Pasture, PastureDark))
    }
}