package io.github.parthkinkar.openink.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Drag the ticks under the fixed needle. Tapping jumps to an absolute position. */
@Composable
internal fun ZuiWidthDial(position: Float, value: String, onChange: (Float) -> Unit) {
    val colors = Oi.colors
    val view = LocalView.current
    val current by rememberUpdatedState(position)
    val change by rememberUpdatedState(onChange)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Zui.header.copy(fontSize = 20.sp), color = colors.text)
        Canvas(Modifier.width(152.dp).height(48.dp)
            .progressSemantics(position)
            .semantics {
                contentDescription = "Pen width"
                stateDescription = value
                setProgress { change(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                detectTapGestures { change((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                var cursor = 0f
                detectHorizontalDragGestures(onDragStart = { cursor = current }) { event, dx ->
                    event.consume()
                    val next = (cursor - dx / 640.dp.toPx()).coerceIn(0f, 1f)
                    if (next != cursor) {
                        if (next == 0f || next == 1f || (next * 16).roundToInt() != (cursor * 16).roundToInt()) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                        cursor = next
                        change(next)
                    }
                }
            }) {
            val index = position * 80f
            val nearest = index.roundToInt()
            for (i in maxOf(0, nearest - 9)..minOf(80, nearest + 9)) {
                val x = center.x + (i - index) * 8.dp.toPx()
                val major = i % 5 == 0
                val half = if (major) 7.dp.toPx() else 4.dp.toPx()
                drawLine(if (major) colors.textMuted else colors.textFaint,
                    Offset(x, center.y - half), Offset(x, center.y + half),
                    if (major) 1.5.dp.toPx() else 1.dp.toPx())
            }
            val delta = Offset(0f, 10.dp.toPx())
            drawLine(Zui.signal, center - delta, center + delta, 2.dp.toPx())
        }
    }
}
