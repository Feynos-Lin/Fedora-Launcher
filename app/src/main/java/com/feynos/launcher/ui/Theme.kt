package com.feynos.launcher.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.feynos.launcher.prefs

/** Breeze colour roles (Plasma 6). */
data class Breeze(
    val dark: Boolean,
    val window: Color,
    val view: Color,
    val header: Color,
    val text: Color,
    val dim: Color,
    val accent: Color,
    val border: Color,
    val hover: Color,
)

fun breezeDark(a: Color) = Breeze(
    dark = true,
    window = Color(0xFF202326),
    view = Color(0xFF141618),
    header = Color(0xFF2A2E32),
    text = Color(0xFFFCFCFC),
    dim = Color(0xFFA1A9B1),
    accent = a,
    border = Color(0x26FFFFFF),
    hover = a.copy(alpha = 0.22f),
)

fun breezeLight(a: Color) = Breeze(
    dark = false,
    window = Color(0xFFEFF0F1),
    view = Color(0xFFFFFFFF),
    header = Color(0xFFDEE0E2),
    text = Color(0xFF232629),
    dim = Color(0xFF6E7A86),
    accent = a,
    border = Color(0x26000000),
    hover = a.copy(alpha = 0.18f),
)

val LocalBreeze = staticCompositionLocalOf { breezeDark(Color(0xFF3DAEE9)) }

val accentChoices = listOf(
    0xFF3DAEE9 to "Breeze Blue",
    0xFF51A2DA to "Fedora Blue",
    0xFF3C6EB4 to "Deep Blue",
    0xFF1ABC9C to "Teal",
    0xFF27AE60 to "Green",
    0xFFFDBC4B to "Yellow",
    0xFFF67400 to "Orange",
    0xFFDA4453 to "Red",
    0xFFE93A9A to "Pink",
    0xFF9B59B6 to "Purple",
    0xFF7F8C8D to "Graphite",
)

@Composable
fun BreezeTheme(content: @Composable () -> Unit) {
    val s = prefs
    val sysDark = isSystemInDarkTheme()
    val dark = when (s.themeMode) {
        "light" -> false
        "system" -> sysDark
        else -> true
    }
    val accent = if (s.dynamicAccent && Build.VERSION.SDK_INT >= 31) {
        colorResource(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
    } else Color(s.accentColor)
    val b = if (dark) breezeDark(accent) else breezeLight(accent)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = b.hover,
        onPrimaryContainer = b.text,
        secondary = accent,
        secondaryContainer = b.hover,
        onSecondaryContainer = b.text,
        background = b.view,
        onBackground = b.text,
        surface = b.window,
        onSurface = b.text,
        surfaceVariant = b.header,
        onSurfaceVariant = b.dim,
        surfaceContainer = b.window,
        surfaceContainerHigh = b.window,
        surfaceContainerHighest = b.header,
        surfaceContainerLow = b.window,
        outline = b.dim,
        outlineVariant = b.border,
    )
    CompositionLocalProvider(LocalBreeze provides b) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
