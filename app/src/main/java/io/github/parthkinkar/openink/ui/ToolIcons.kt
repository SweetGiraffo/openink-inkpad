package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import io.github.parthkinkar.openink.canvas.PenType
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val GRID = 24f
private val nibStroke = Stroke(width = 1.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)

// Open barrels, rounded shoulders and a coloured trace at the writing edge.
@Composable
fun PenIcon(type: PenType, outline: Color, ink: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            val nib = Path()
            with(nib) {
                when (type) {
                    PenType.BALLPOINT -> {
                        moveTo(14f, 2.5f); lineTo(7.8f, 8.7f); lineTo(5.6f, 14f)
                        lineTo(10f, 18.4f); lineTo(15.3f, 16.2f); lineTo(21.5f, 10f)
                        moveTo(8f, 9f); lineTo(15f, 16f)
                        moveTo(6.6f, 15.1f); lineTo(4f, 18f); lineTo(6f, 20f); lineTo(8.9f, 17.4f)
                    }
                    PenType.FOUNTAIN -> {
                        moveTo(14f, 2.5f); lineTo(8.7f, 7.8f)
                        cubicTo(6.5f, 10f, 14f, 17.5f, 16.2f, 15.3f); lineTo(21.5f, 10f)
                        moveTo(8.6f, 10.2f); lineTo(4f, 12.7f); lineTo(3f, 21f)
                        lineTo(11.3f, 20f); lineTo(13.8f, 15.4f)
                        moveTo(3f, 21f); lineTo(7.4f, 16.6f)
                        drawCircle(outline, 1.15f, Offset(7.4f, 16.6f))
                    }
                    PenType.CALLIGRAPHY -> {
                        moveTo(14f, 2.5f); lineTo(7.5f, 9f); lineTo(5.5f, 15f)
                        lineTo(9f, 18.5f); lineTo(15f, 16.5f); lineTo(21.5f, 10f)
                        moveTo(11.5f, 5f); lineTo(19f, 12.5f)
                        moveTo(5.5f, 15f); lineTo(2.3f, 19.6f); lineTo(7.6f, 21f); lineTo(9f, 18.5f)
                    }
                    PenType.BRUSH -> {
                        moveTo(14f, 2.5f); lineTo(8f, 8.5f)
                        cubicTo(5.4f, 11f, 7f, 15.7f, 2.4f, 21.6f)
                        cubicTo(8.3f, 17f, 13f, 18.6f, 15.5f, 16f); lineTo(21.5f, 10f)
                        moveTo(8f, 8.5f); lineTo(11.6f, 8.6f); lineTo(11.7f, 12.3f)
                        lineTo(15.4f, 12.4f); lineTo(15.5f, 16f)
                    }
                }
            }
            drawPath(nib, outline, style = nibStroke)
            drawLine(ink, Offset(3f, 22f), Offset(18.5f, 22f), 1.8f, StrokeCap.Round)
        }
    }
}

@Composable
fun HighlighterIcon(outline: Color, ink: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            val marker = Path().apply {
                moveTo(13f, 2f); lineTo(7f, 8f); lineTo(6f, 13f); lineTo(2.4f, 17f)
                lineTo(8.5f, 19.2f); lineTo(11f, 16.6f); lineTo(16f, 15.6f); lineTo(22f, 9.6f)
                moveTo(10.5f, 4.5f); lineTo(19.5f, 12f)
                moveTo(6f, 13f); lineTo(11f, 16.6f)
            }
            drawPath(marker, outline, style = nibStroke)
            drawLine(ink, Offset(3f, 21.6f), Offset(20f, 21.6f), 2.8f, StrokeCap.Round)
        }
    }
}

@Composable
fun EraserIcon(outline: Color, accent: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            val block = Path().apply {
                moveTo(6.8f, 19.5f); lineTo(2.8f, 15.5f)
                quadraticTo(1.5f, 14.2f, 2.8f, 12.9f); lineTo(12.5f, 3.2f)
                quadraticTo(14f, 1.7f, 15.5f, 3.2f); lineTo(19.8f, 7.5f)
                quadraticTo(21.3f, 9f, 19.8f, 10.5f); lineTo(10.8f, 19.5f); close()
            }
            val sleeve = Path().apply {
                moveTo(8.5f, 7.2f); lineTo(14f, 2f); lineTo(21f, 9f); lineTo(15.6f, 14.7f); close()
            }
            drawPath(sleeve, accent.copy(alpha = .48f))
            drawPath(block, outline, style = nibStroke)
            drawLine(outline, Offset(7f, 19.5f), Offset(15f, 19.5f), 2f, StrokeCap.Round)
            drawLine(outline, Offset(19.5f, 19.5f), Offset(21f, 19.5f), 2f, StrokeCap.Round)
        }
    }
}

@Composable
fun LassoIcon(outline: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            // Dashed loop with a little tail, like a rope lasso.
            val dashed = Stroke(width = 1.5f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.6f, 2.2f)))
            drawOval(outline, Offset(3f, 3f), Size(18f, 12.5f), style = dashed)
            val tail = Path().apply {
                moveTo(8.5f, 14.8f)
                cubicTo(7f, 17f, 9.5f, 18.5f, 7.5f, 21.5f)
            }
            drawPath(tail, outline, style = Stroke(width = 1.5f, cap = StrokeCap.Round))
            drawCircle(outline, radius = 1.3f, center = Offset(8.5f, 14.8f))
        }
    }
}

/** A short sample of a line style, for the line-style menu and button. */
@Composable
fun LineStyleSample(style: io.github.parthkinkar.openink.canvas.LineStyle, color: Color, modifier: Modifier = Modifier, width: Dp = 56.dp) {
    Canvas(modifier.size(width = width, height = 16.dp)) {
        val w = 2.5.dp.toPx()
        val effect = when (style) {
            io.github.parthkinkar.openink.canvas.LineStyle.SOLID -> null
            io.github.parthkinkar.openink.canvas.LineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 2))
            io.github.parthkinkar.openink.canvas.LineStyle.LONG_DASH -> PathEffect.dashPathEffect(floatArrayOf(w * 7, w * 3))
            io.github.parthkinkar.openink.canvas.LineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(0.01f, w * 2.2f))
        }
        drawLine(
            color, Offset(w, center.y), Offset(this.size.width - w, center.y),
            strokeWidth = w, cap = StrokeCap.Round, pathEffect = effect,
        )
    }
}

/** Eraser size choice: a dashed-feel circle outline whose size matches the eraser. */
@Composable
fun EraserSizeIcon(diameterFraction: Float, color: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        drawCircle(
            color = color,
            radius = this.size.minDimension / 2 * diameterFraction,
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}

/** Laser pointer: a slim pointer pen and the glowing dot it casts, in the laser colour. */
@Composable
fun LaserIcon(outline: Color, beam: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            // The dot, with a soft halo, at the bottom-left.
            drawCircle(beam.copy(alpha = 0.3f), radius = 3.6f, center = Offset(4.5f, 19.5f))
            drawCircle(beam, radius = 2f, center = Offset(4.5f, 19.5f))
            rotate(-45f, pivot = Offset(12f, 12f)) {
                val line = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                // Pointer body and its button.
                drawRoundRect(outline, Offset(9.5f, 10.2f), Size(12f, 3.6f), CornerRadius(1.8f), style = line)
                drawLine(outline, Offset(14.5f, 10.2f), Offset(16.5f, 10.2f), strokeWidth = 2.2f, cap = StrokeCap.Round)
                // Short beam from the tip towards the dot.
                drawLine(beam.copy(alpha = 0.7f), Offset(5f, 12f), Offset(8f, 12f), strokeWidth = 1.3f, cap = StrokeCap.Round)
            }
        }
    }
}

/** Sticky note: a square note in its fill colour with the bottom-right corner folded up. */
@Composable
fun StickyIcon(outline: Color, fill: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            val line = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val note = Path().apply {
                moveTo(4f, 4f); lineTo(20f, 4f); lineTo(20f, 14.5f); lineTo(14.5f, 20f); lineTo(4f, 20f); close()
            }
            drawPath(note, fill.copy(alpha = 0.85f))
            drawPath(note, outline, style = line)
            val flap = Path().apply { moveTo(14.5f, 20f); lineTo(14.5f, 14.5f); lineTo(20f, 14.5f) }
            drawPath(flap, outline, style = line)
        }
    }
}

/** Straight edge: a ruler at 45° with tick marks. */
@Composable
fun StraightEdgeIcon(outline: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            rotate(-45f, pivot = Offset(12f, 12f)) {
                val line = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawRoundRect(outline, Offset(2f, 8.5f), Size(20f, 7f), CornerRadius(1.2f), style = line)
                for (i in 0..4) {
                    val x = 5.5f + i * 3.25f
                    drawLine(outline, Offset(x, 8.5f), Offset(x, if (i % 2 == 0) 12.5f else 11f), strokeWidth = 1.3f, cap = StrokeCap.Round)
                }
            }
        }
    }
}

/** Protractor: a half circle with degree ticks and its centre. */
@Composable
fun ProtractorIcon(outline: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            val line = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val arc = Path().apply {
                moveTo(2.5f, 18f)
                arcTo(androidx.compose.ui.geometry.Rect(2.5f, 8.5f, 21.5f, 27.5f), 180f, 180f, false)
                close()
            }
            drawPath(arc, outline, style = line)
            for (i in 1..5) {
                val a = Math.toRadians(i * 30.0)
                val c = kotlin.math.cos(a).toFloat()
                val s = kotlin.math.sin(a).toFloat()
                drawLine(outline, Offset(12f + c * 9.5f, 18f - s * 9.5f), Offset(12f + c * 7f, 18f - s * 7f), strokeWidth = 1.3f, cap = StrokeCap.Round)
            }
            drawCircle(outline, radius = 1.2f, center = Offset(12f, 18f))
        }
    }
}

/** Set square: a right triangle with a triangular hole and ticks along its base. */
@Composable
fun TriangleIcon(outline: Color, modifier: Modifier = Modifier, size: Dp = 23.dp) {
    Canvas(modifier.size(size)) {
        onGrid {
            val line = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val outer = Path().apply { moveTo(3.5f, 20.5f); lineTo(20.5f, 20.5f); lineTo(20.5f, 3.5f); close() }
            drawPath(outer, outline, style = line)
            val hole = Path().apply { moveTo(12f, 17.5f); lineTo(17.5f, 17.5f); lineTo(17.5f, 12f); close() }
            drawPath(hole, outline, style = Stroke(width = 1.2f, join = StrokeJoin.Round))
            for (i in 0..3) {
                val x = 6.5f + i * 3.2f
                drawLine(outline, Offset(x, 20.5f), Offset(x, 18.8f), strokeWidth = 1.2f, cap = StrokeCap.Round)
            }
        }
    }
}

/** Lets icon code use a 24×24 coordinate grid at any icon size. */
private inline fun DrawScope.onGrid(block: DrawScope.() -> Unit) {
    val s = size.minDimension / GRID
    scale(s, pivot = Offset.Zero) { block() }
}
