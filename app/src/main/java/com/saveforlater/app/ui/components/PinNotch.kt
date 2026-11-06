package com.saveforlater.app.ui.components

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.theme.Neo

/**
 * A tab hanging from the top-right corner of its container, drawn as one smooth shape:
 *  - the bottom-left corner of the block is rounded outwards (convex, radius [corner]);
 *  - where the block meets the top edge (to its left) and the right edge (below it) the outline
 *    curves inwards (concave, radius [fillet]), so the tab flows into the edges instead of
 *    sticking out with a hard corner.
 *
 * The shape's box is ([fillet] + [block]) wide and ([block] + [fillet]) high: the block sits in the
 * top-right [block] x [block] area and the two fillets use the strips to its left and below it.
 */
class PinNotchShape(
    private val block: Dp,
    private val fillet: Dp,
    private val corner: Dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val b = with(density) { block.toPx() }
        val f = with(density) { fillet.toPx() }
        val r = with(density) { corner.toPx() }
        val right = f + b
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(right, 0f)
            lineTo(right, b + f)
            // Concave fillet under the block, joining the right edge to the block's bottom edge.
            arcTo(Rect(right - 2 * f, b, right, b + 2 * f), startAngleDegrees = 0f, sweepAngleDegrees = -90f, forceMoveTo = false)
            lineTo(f + r, b)
            // Convex rounded bottom-left corner of the block.
            arcTo(Rect(f, b - 2 * r, f + 2 * r, b), startAngleDegrees = 90f, sweepAngleDegrees = 90f, forceMoveTo = false)
            lineTo(f, f)
            // Concave fillet left of the block, joining the block's left edge to the top edge.
            arcTo(Rect(-f, 0f, f, 2 * f), startAngleDegrees = 0f, sweepAngleDegrees = -90f, forceMoveTo = false)
            close()
        }
        return Outline.Generic(path)
    }
}

private val NotchBlock = 36.dp
private val NotchFillet = 12.dp
private val NotchCorner = 14.dp

/**
 * Pin marker for pinned saves, placed in the top-right corner of a card's picture. In dark mode its fill
 * is the card's own surface colour; in light mode it is black with a white pin.
 */
@Composable
fun PinNotch(modifier: Modifier = Modifier) {
    val c = Neo.colors
    Box(
        modifier
            .size(NotchBlock + NotchFillet)
            .background(if (c.isDark) c.surface else Color(0xFF111111), PinNotchShape(NotchBlock, NotchFillet, NotchCorner)),
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).size(NotchBlock),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PushPin, s(R.string.pinned), tint = if (c.isDark) c.ink else Color.White, modifier = Modifier.padding(bottom = 2.dp).size(18.dp))
        }
    }
}
