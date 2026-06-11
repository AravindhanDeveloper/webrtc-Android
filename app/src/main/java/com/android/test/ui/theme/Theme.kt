package com.android.test.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MeetColorScheme = darkColorScheme(
    primary          = MeetBlue,
    onPrimary        = MeetWhite,
    primaryContainer = MeetDarkGrey,
    secondary        = MeetMedGrey,
    onSecondary      = MeetWhite,
    tertiary         = MeetGreen,
    background       = MeetBlack,
    onBackground     = MeetWhite,
    surface          = MeetDarkGrey,
    onSurface        = MeetWhite,
    surfaceVariant   = Color(0xFF2D2F31),
    onSurfaceVariant = MeetLightGrey,
    error            = MeetRed,
    onError          = MeetWhite
)

@Composable
fun TestTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MeetColorScheme,
        typography  = Typography,
        content     = content
    )
}