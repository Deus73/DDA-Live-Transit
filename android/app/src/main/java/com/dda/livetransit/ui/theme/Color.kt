package com.dda.livetransit.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Design tokens for DDA Live Transit.
 *
 * Every colour the UI uses is declared here once. Screens reference these
 * tokens instead of literal hex values so the palette stays consistent and can
 * be tuned in a single place. The values mirror the webapp tokens in
 * `webapp/src/styles.css` where both platforms show the same state.
 */

// Brand palette
val DdaBlue = Color(0xFF1E88E5)
val DdaCyan = Color(0xFF00BCD4)
val DdaGreen = Color(0xFF00E676)
val DdaOrange = Color(0xFFFFB300)
val DdaRed = Color(0xFFFF5252)

// Surfaces
val DdaDarkBg = Color(0xFF071521)
val DdaDarkPanel = Color(0xFF0E2236)
val DdaDarkDeep = Color(0xFF0B1117)
val DdaDarkAlt = Color(0xFF10263A)
val DdaLightBg = Color(0xFFF4F8FC)

// Semantic accents
val DdaError = Color(0xFFD32F2F) // last trip of the day, destructive feedback
val DdaFlexPurple = Color(0xFF6A1B9A) // flex / on-demand services
val DdaLiveBadge = Color(0xFF1B5E20) // LIVE badge background
val DdaMutedText = Color(0xFF9FB3C8) // secondary text on dark surfaces
