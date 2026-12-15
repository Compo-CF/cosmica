package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Text that never breaks inside a word (PrimeTestLab M-02: "Observato / ry"). Compose only splits a word
 * when that word alone is wider than the line, so this measures the longest word at [style] and, if it
 * would not fit the width it is given, steps the font down (to [minFontSize]) until it does. Normal
 * names keep the full style and wrap at spaces, up to [maxLines].
 */
@Composable
fun WordSafeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    minFontSize: TextUnit = 12.sp,
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val maxPx = constraints.maxWidth
        val fontSize = remember(text, style, maxPx, density) {
            val words = text.split(' ').filter { it.isNotEmpty() }.ifEmpty { listOf(text) }
            fun widest(size: Float) = words.maxOf {
                measurer.measure(it, style.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width
            }
            var size = style.fontSize.value
            while (size > minFontSize.value && widest(size) > maxPx) {
                size -= 0.5f
            }
            size.sp
        }
        Text(
            text, style = style.copy(fontSize = fontSize), color = color,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        )
    }
}
