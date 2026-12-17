package com.professor.wifiplus.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.professor.wifiplus.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Prefs

data class Palette(
    val primary: Color,
    val primarySoft: Color,
    val bg: Color,
    val card: Color,
    val text: Color,
    val sub: Color,
    val line: Color,
    val dark: Boolean,
)

val Green = Color(0xFF22C55E)
val Orange = Color(0xFFF59E0B)
val Red = Color(0xFFEF4444)
val Pink = Color(0xFFEC4899)
val Teal = Color(0xFF14B8A6)
val Blue = Color(0xFF3B82F6)
val Purple = Color(0xFF8B5CF6)

val themeColors = listOf(
    Color(0xFF5B5BF7), Color(0xFF3B82F6), Color(0xFF14B8A6), Color(0xFF22C55E),
    Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFFEF4444),
)
val themeColorNames = listOf("نیلی", "شین", "فیرۆزەیی", "سەوز", "پرتەقاڵی", "پەمەیی", "مۆر", "سوور")

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

val LocalPal = staticCompositionLocalOf {
    Palette(Color(0xFF5B5BF7), Color(0xFFEDEDFE), Color(0xFFF4F5FB), Color.White, Color(0xFF1B1B2F), Color(0xFF5E5E78), Color(0xFFE6E7F0), false)
}

val pal: Palette @Composable get() = LocalPal.current

fun soft(c: Color, dark: Boolean) = if (dark) c.copy(alpha = 0.22f) else c.copy(alpha = 0.12f)

@Composable
fun WifiTheme(content: @Composable () -> Unit) {
    val dark = when (Prefs.darkMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val primary = themeColors.getOrElse(Prefs.themeColor) { themeColors[0] }
    val p = if (dark) Palette(primary, soft(primary, true), Color(0xFF0F1020), Color(0xFF1A1B2E), Color(0xFFF5F5FC), Color(0xFFB4B4CC), Color(0xFF2C2E48), true)
    else Palette(primary, soft(primary, false), Color(0xFFF4F5FB), Color.White, Color(0xFF15152A), Color(0xFF5E5E78), Color(0xFFE6E7F0), false)

    val family = when (Prefs.fontIdx) { 1 -> Vazirmatn; 2 -> FontFamily.Serif; 3 -> FontFamily.Monospace; else -> FontFamily.Default }
    val base = TextStyle(fontFamily = family, color = p.text)
    val typo = Typography(
        headlineLarge = base.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp),
        headlineMedium = base.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
        titleLarge = base.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        titleMedium = base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.copy(fontSize = 15.sp),
        bodyMedium = base.copy(fontSize = 15.sp),
        bodySmall = base.copy(fontSize = 13.sp, color = p.sub, lineHeight = 19.sp),
        labelLarge = base.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        labelSmall = base.copy(fontSize = 11.sp, color = p.sub),
    )
    val scheme = if (dark) darkColorScheme(primary = primary, background = p.bg, surface = p.card, onSurface = p.text, onBackground = p.text)
    else lightColorScheme(primary = primary, background = p.bg, surface = p.card, onSurface = p.text, onBackground = p.text)
    CompositionLocalProvider(LocalPal provides p) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}
