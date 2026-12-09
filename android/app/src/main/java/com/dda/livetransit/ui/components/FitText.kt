package com.dda.livetransit.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * Single-line label that shrinks until it fits its slot instead of ellipsising.
 *
 * The bottom bar carries seven tabs on a 360dp screen; the label slot itself is only
 * ~110px (36.7dp) wide, so a long translation — "Biglietti", "Профиль" — is cut off by
 * the default ellipsis. Starting at 10sp and stepping down to 7sp keeps the natural
 * word in every language; below 7sp the ellipsis remains as the safety net.
 *
 * Overflow is read from [androidx.compose.ui.text.TextLayoutResult.hasVisualOverflow]:
 * with `softWrap = false` the width is clamped to the slot, so `didOverflowWidth`
 * stays false even when the line is truncated.
 */
@Composable
fun FitText(text: String, modifier: Modifier = Modifier) {
    var fontSize by remember(text) { mutableStateOf(10.sp) }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        fontSize = fontSize,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && fontSize.value > 7f) {
                fontSize = (fontSize.value - 0.5f).sp
            }
        },
    )
}
