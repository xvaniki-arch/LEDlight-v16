package com.personal.ledcontrol.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Eternal Sunset palette matched to user's NetGuard Check reference
val WarmDarkScheme = darkColorScheme(
    primary = Color(0xFFE89B6C),
    onPrimary = Color(0xFF1F120A),
    primaryContainer = Color(0xFF36251C),
    onPrimaryContainer = Color(0xFFFFDDC6),
    background = Color(0xFF120D0B),
    onBackground = Color(0xFFF5EDE7),
    surface = Color(0xFF1A1411),
    onSurface = Color(0xFFF5EDE7),
    surfaceVariant = Color(0xFF251D18),
    onSurfaceVariant = Color(0xFFB6A69B),
    outline = Color(0xFF5A4539),
    outlineVariant = Color(0xFF362A23)
)

val WarmLightScheme = lightColorScheme(
    primary = Color(0xFF9E5A36),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE0CC),
    onPrimaryContainer = Color(0xFF3A1A08),
    background = Color(0xFFF7F2EE),
    onBackground = Color(0xFF201A16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF201A16),
    surfaceVariant = Color(0xFFEEE5DF),
    onSurfaceVariant = Color(0xFF6B5D54),
    outline = Color(0xFFB9AAA0),
    outlineVariant = Color(0xFFDCD1C9)
)

@Composable
fun LedControlTheme(
    useDynamicColor: Boolean = true,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val scheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> WarmDarkScheme
        else -> WarmLightScheme
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
