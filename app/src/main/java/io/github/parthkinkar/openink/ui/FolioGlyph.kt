package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.settings.ToolId

/** Thin drawing and document symbols for the Folio command bar. */
@Composable
internal fun FolioGlyph(id: ToolId, tint: Color): Boolean {
    if (id.inTray() && id != ToolId.PEN || id == ToolId.LASSO) return false
    Canvas(Modifier.size(22.dp)) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            val stroke = Stroke(1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(x: Int, y: Int, u: Int, v: Int) {
                drawLine(tint, Offset(x.toFloat(), y.toFloat()), Offset(u.toFloat(), v.toFloat()), 1.55f, StrokeCap.Round)
            }
            fun frame(x: Float, y: Float, w: Float, h: Float) {
                drawRoundRect(tint, Offset(x,y), Size(w,h), CornerRadius(2f), style = stroke)
            }
            when (id) {
                ToolId.PEN -> {
                    drawPath(Path().apply {
                        moveTo(8f,14f); lineTo(18f,3f); quadraticTo(22f,1f,21f,6f)
                        lineTo(11f,17f); close()
                        moveTo(8f,14f); cubicTo(3f,13f,6f,19f,2f,21f)
                        quadraticTo(10f,22f,11f,17f)
                    }, tint, style = stroke)
                    line(11,11,14,14)
                }
                ToolId.TEXT -> {
                    frame(2f,4f,20f,16f)
                    line(8,16,12,8); line(12,8,16,16); line(10,13,14,13)
                }
                ToolId.IMAGE -> {
                    frame(2f,4f,20f,16f)
                    drawCircle(tint, 1.9f, Offset(8f,9f))
                    drawPath(Path().apply {
                        moveTo(3f,17f); lineTo(8f,13f); lineTo(11f,15f); lineTo(16f,10f)
                        lineTo(21f,15f); lineTo(21f,19f); lineTo(3f,19f); close()
                    }, tint)
                }
                ToolId.TABLE -> {
                    frame(2f,4f,20f,16f)
                    line(2,9,22,9); line(2,14,22,14); line(12,4,12,20)
                }
                ToolId.STICKY -> {
                    drawPath(Path().apply {
                        moveTo(4f,4f); lineTo(20f,4f); lineTo(20f,17f); lineTo(11f,17f)
                        lineTo(6f,21f); lineTo(6f,17f); lineTo(4f,17f); close()
                    }, tint, style = stroke)
                    line(8,9,16,9); line(8,12,14,12)
                }
                ToolId.RULER -> {
                    frame(1.5f,7f,21f,10f)
                    for (i in 0..5) line(5 + i*3,7,5 + i*3,if (i%2 == 0) 12 else 10)
                }
                ToolId.CLIPBOARD -> {
                    frame(7f,7f,14f,14f)
                    drawPath(Path().apply { moveTo(16f,4f); lineTo(16f,2f); lineTo(2f,2f)
                        lineTo(2f,16f); lineTo(4f,16f) }, tint, style = stroke)
                }
                ToolId.SHAPE -> {
                    frame(3f,3f,12f,12f)
                    drawCircle(tint, 6f, Offset(15f,15f), style = stroke)
                }
                ToolId.SPACE -> {
                    line(4,3,20,3); line(4,21,20,21); line(12,6,12,18)
                    line(9,9,12,6); line(12,6,15,9); line(9,15,12,18); line(12,18,15,15)
                }
                else -> Unit
            }
        }
    }
    return true
}
