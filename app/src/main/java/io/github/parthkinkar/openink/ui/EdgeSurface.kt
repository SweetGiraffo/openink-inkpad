package io.github.parthkinkar.openink.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.settings.ThemeMode

internal val edgeTheme: Boolean
    @Composable get() = LocalThemeMode.current == ThemeMode.EDGE

/** The two axes that touch the frame. A null axis floats clear of that pair of edges. */
internal enum class FrameEdge(val left: Boolean? = null, val top: Boolean? = null) {
    Top(top = true), Bottom(top = false), Left(left = true), Right(left = false),
    TopLeft(true, true), TopRight(false, true), BottomLeft(true, false), BottomRight(false, false)
}

internal fun DockAnchor.frameEdge(): FrameEdge? = when {
    y == 0f -> when (x) { 0f -> FrameEdge.TopLeft; 1f -> FrameEdge.TopRight; else -> FrameEdge.Top }
    y == 1f -> when (x) { 0f -> FrameEdge.BottomLeft; 1f -> FrameEdge.BottomRight; else -> FrameEdge.Bottom }
    x == 0f -> FrameEdge.Left
    x == 1f -> FrameEdge.Right
    else -> null
}

/** Project free positions only for Edge, preserving the other themes' stored fractions. */
internal fun DockAnchor.onFrame(): DockAnchor {
    fun end(value: Float) = if (value < .5f) 0f else 1f
    return if (vertical == true) copy(x = end(x)) else copy(y = end(y))
}

internal fun DockAnchor.closestBorder(): DockAnchor {
    val across = minOf(x, 1f - x)
    val down = minOf(y, 1f - y)
    return copy(vertical = across < down).onFrame()
}

/** Square against the frame, convex on the exposed corners, concave at each join.
 * Draw the small returns outside the control so its hit targets stay unchanged. */
@Composable
internal fun Modifier.frameSurface(edge: FrameEdge, color: androidx.compose.ui.graphics.Color = panelFill): Modifier {
    val light = LocalLight.current?.takeIf { it.everywhere && it.gradient }
    return drawWithCache {
        val w = size.width
        val h = size.height
        val r = minOf(26.dp.toPx(), w / 2, h / 2)
        val join = minOf(r, 14.dp.toPx())
        fun radius(left: Boolean, top: Boolean) =
            if (edge.left == left || edge.top == top) CornerRadius.Zero else CornerRadius(r)
        val outline = Path().apply {
            addRoundRect(RoundRect(0f, 0f, w, h, radius(true, true), radius(false, true),
                radius(false, false), radius(true, false)))
        }
        val joins = Path()
        fun corner(left: Boolean, top: Boolean) {
            val alongSide = edge.left == left
            if (alongSide == (edge.top == top)) return
            val x = if (left) 0f else w
            val y = if (top) 0f else h
            val dx = if (left == alongSide) join else -join
            val dy = if (top == alongSide) -join else join
            joins.moveTo(x, y)
            joins.lineTo(x + dx, y)
            joins.cubicTo(x + dx * .45f, y, x, y + dy * .45f, x, y + dy)
            joins.close()
        }
        corner(true, true)
        corner(false, true)
        corner(false, false)
        corner(true, false)
        val paint = light?.painter(w, h, true)
        onDrawBehind {
            drawPath(outline, color)
            drawPath(joins, color)
            if (paint != null) clipPath(outline) { paint(.46f * color.alpha) }
        }
    }
}
