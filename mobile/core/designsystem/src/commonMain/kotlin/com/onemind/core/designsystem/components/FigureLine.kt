package com.onemind.core.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import kotlin.math.roundToInt

/**
 * Lays out one line of [style] in a box of the style's line height, as CSS does. A text line is never
 * shorter than the font itself (ascent + descent, 1.21 em for Inter Tight), so a figure set tighter (the
 * hero's `line-height: 1`) would be 8 dp taller than on the canvas, with its glyphs 4 dp low. The glyphs
 * stay centred and overhang the box. Only for text kept to one line.
 */
fun Modifier.figureLine(style: TextStyle): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val lineHeight =
            when {
                style.lineHeight.isEm -> (style.fontSize.toPx() * style.lineHeight.value).roundToInt()
                style.lineHeight.isSp -> style.lineHeight.roundToPx()
                else -> placeable.height
            }
        val overhang = ((placeable.height - lineHeight) / 2).coerceAtLeast(0)
        layout(placeable.width, placeable.height - 2 * overhang) { placeable.place(0, -overhang) }
    }
