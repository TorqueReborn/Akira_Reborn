package com.ghostreborn.akira.ui.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = AkiraPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = AkiraPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = AkiraLogoPink,
    onSecondary = Color.White,
    background = AkiraDarkBackground,
    onBackground = AkiraDarkTextPrimary,
    surface = AkiraDarkSurface,
    onSurface = AkiraDarkTextPrimary,
    surfaceVariant = AkiraDarkSurfaceUnfocused,
    onSurfaceVariant = AkiraDarkTextSecondary,
    outline = AkiraDarkSurfaceBorder,
    outlineVariant = AkiraDarkSurfaceBorderFocused,
)

private val LightColorScheme = lightColorScheme(
    primary = AkiraPrimary,
    onPrimary = Color.White,
    primaryContainer = AkiraAccentSubtle,
    onPrimaryContainer = AkiraPrimaryDark,
    secondary = AkiraLogoPink,
    onSecondary = Color.White,
    background = AkiraBackground,
    onBackground = AkiraTextPrimary,
    surface = AkiraSurface,
    onSurface = AkiraTextPrimary,
    surfaceVariant = AkiraSurfaceUnfocused,
    onSurfaceVariant = AkiraTextSecondary,
    outline = AkiraSurfaceBorder,
    outlineVariant = AkiraSurfaceBorderFocused,
)

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
private fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun AkiraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && supportsDynamicColor() -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
