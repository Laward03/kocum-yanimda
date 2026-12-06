package com.example.kocumyanimda.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AcikTema = lightColorScheme(
    primary = Color(0xFF245944),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EBDE),
    onPrimaryContainer = Color(0xFF123629),
    secondary = Color(0xFF56665C),
    background = Color(0xFFEAF1EB),
    onBackground = Color(0xFF222823),
    surface = Color(0xFFFAF8F2),
    onSurface = Color(0xFF222823),
    surfaceContainerHigh = Color(0xFFEEEDE5),
    onSurfaceVariant = Color(0xFF48534B),
    outline = Color(0xFF737E75)
)

private val KoyuTema = darkColorScheme(
    primary = Color(0xFFA4D5B7),
    onPrimary = Color(0xFF103825),
    primaryContainer = Color(0xFF244D39),
    onPrimaryContainer = Color(0xFFC9EDD5),
    secondary = Color(0xFFB8CDBE),
    background = Color(0xFF141915),
    onBackground = Color(0xFFE4E9E2),
    surface = Color(0xFF141915),
    onSurface = Color(0xFFE4E9E2),
    surfaceContainerHigh = Color(0xFF29312B),
    onSurfaceVariant = Color(0xFFC2CBC2),
    outline = Color(0xFF8D998F)
)

@Composable
fun KocumYanımdaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) KoyuTema else AcikTema,
        typography = Typography,
        content = content
    )
}