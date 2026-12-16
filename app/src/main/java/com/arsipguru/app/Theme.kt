package com.arsipguru.app

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

// Palet mengikuti logo: biru cerah + aksen oranye
val Brand = Color(0xFF1D6CFF)
val BrandDark = Color(0xFF0A2E9E)
val BrandSky = Color(0xFF2BC4FF)
val Accent = Color(0xFFFFA11F)
val Navy = Color(0xFF0B1B4D)
val Danger = Color(0xFFEF4444)

private val LightScheme = lightColorScheme(
    primary = Brand, onPrimary = Color.White, secondary = BrandSky,
    primaryContainer = Color(0xFFDDE8FF), onPrimaryContainer = Color(0xFF0A2468),
    background = Color(0xFFF3F7FF), surface = Color.White,
    surfaceVariant = Color(0xFFEAF0FC), onSurface = Navy,
    onSurfaceVariant = Color(0xFF5E6C8C),
    outline = Color(0xFFC5D0E6), outlineVariant = Color(0xFFDFE7F5)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF7DA6FF), onPrimary = Color(0xFF0A1A4A), secondary = BrandSky,
    primaryContainer = Color(0xFF1B3A8F), onPrimaryContainer = Color(0xFFDDE8FF),
    background = Color(0xFF0B1020), surface = Color(0xFF131A30),
    surfaceVariant = Color(0xFF1C2646), onSurface = Color(0xFFE6EBF8),
    onSurfaceVariant = Color(0xFF95A3C4),
    outline = Color(0xFF34436B), outlineVariant = Color(0xFF263256)
)

/**
 * Plus Jakarta Sans dibaca dari assets/fonts/PlusJakartaSans.ttf (font variabel).
 * Jika file belum ada, aplikasi tetap jalan memakai font bawaan.
 */
fun loadFontFamily(ctx: Context): FontFamily {
    val path = "fonts/PlusJakartaSans.ttf"
    // File harus ada DAN valid (bukan halaman error hasil unduhan gagal), jika tidak pakai font bawaan.
    val valid = runCatching { android.graphics.Typeface.createFromAsset(ctx.assets, path) }.isSuccess
    if (!valid) return FontFamily.Default
    return runCatching {
        fun f(w: Int) = Font(
            assetManager = ctx.assets,
            path = path,
            weight = FontWeight(w),
            variationSettings = FontVariation.Settings(FontVariation.weight(w))
        )
        FontFamily(f(400), f(500), f(600), f(700), f(800))
    }.getOrDefault(FontFamily.Default)
}

fun appTypography(ff: FontFamily): Typography {
    val d = Typography()
    return Typography(
        displayLarge = d.displayLarge.copy(fontFamily = ff),
        displayMedium = d.displayMedium.copy(fontFamily = ff),
        displaySmall = d.displaySmall.copy(fontFamily = ff),
        headlineLarge = d.headlineLarge.copy(fontFamily = ff),
        headlineMedium = d.headlineMedium.copy(fontFamily = ff),
        headlineSmall = d.headlineSmall.copy(fontFamily = ff),
        titleLarge = d.titleLarge.copy(fontFamily = ff),
        titleMedium = d.titleMedium.copy(fontFamily = ff),
        titleSmall = d.titleSmall.copy(fontFamily = ff),
        bodyLarge = d.bodyLarge.copy(fontFamily = ff),
        bodyMedium = d.bodyMedium.copy(fontFamily = ff),
        bodySmall = d.bodySmall.copy(fontFamily = ff),
        labelLarge = d.labelLarge.copy(fontFamily = ff),
        labelMedium = d.labelMedium.copy(fontFamily = ff),
        labelSmall = d.labelSmall.copy(fontFamily = ff)
    )
}

@Composable
fun ArsipTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val typography = remember { appTypography(loadFontFamily(ctx)) }
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        typography = typography,
        content = content
    )
}
