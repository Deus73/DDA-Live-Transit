package com.dda.livetransit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = DdaBlue,
    secondary = DdaCyan,
    tertiary = DdaGreen,
    background = DdaDarkBg,
    surface = DdaDarkPanel,
    error = DdaRed,
)

private val LightColors = lightColorScheme(
    primary = DdaBlue,
    secondary = DdaCyan,
    tertiary = DdaGreen,
    background = DdaLightBg,
    error = DdaRed,
)

@Composable
fun DDALiveTransitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
