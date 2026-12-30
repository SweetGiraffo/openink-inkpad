package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectDragGestures
import io.github.parthkinkar.openink.canvas.Tool
import org.json.JSONObject
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.parthkinkar.openink.settings.ToolId
import io.github.parthkinkar.openink.settings.ToolbarPosition
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Fractions of the available travel, so a snapped edge survives rotation and resizing. */
internal data class DockAnchor(val x: Float, val y: Float, val vertical: Boolean? = null) {
    fun toJson() = JSONObject().put("x", x.toDouble()).put("y", y.toDouble()).put("vertical", vertical)

    companion object {
        fun read(json: JSONObject?): DockAnchor? {
            if (json == null) return null
            val x = json.optDouble("x").toFloat()
            val y = json.optDouble("y").toFloat()
            if (!x.isFinite() || !y.isFinite()) return null
            return DockAnchor(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f),
                if (json.has("vertical")) json.optBoolean("vertical") else null)
        }
    }

    fun drop(point: Offset, travel: IntSize, threshold: Float): DockAnchor {
        fun axis(value: Float, range: Int, previous: Float): Float {
            if (range <= 0) return previous
            val edge = minOf(threshold, range * 0.25f)
            return when {
                value <= edge -> 0f
                value >= range - edge -> 1f
                else -> value / range
            }
        }
        val fx = axis(point.x, travel.width, x)
        val fy = axis(point.y, travel.height, y)
        val side = travel.width > 0 && (fx == 0f || fx == 1f)
        val end = travel.height > 0 && (fy == 0f || fy == 1f)
        val orientation = when {
            side && end -> kotlin.math.abs(fx - x) * travel.width > kotlin.math.abs(fy - y) * travel.height
            side -> true
            end -> false
            else -> vertical
        }
        return DockAnchor(fx, fy, orientation)
    }
}

internal const val PinBarsHint = "Hide the six-dot handles and lock the toolbar, pen settings and tabs in place."
internal const val FocMinHint = "Keep just the writing tools on the page. Tap × or press Back to exit."

@Composable
private fun Grip(label: String, modifier: Modifier) {
    val colors = Oi.colors
    Canvas(Modifier.size(BarButtonSize).semantics { contentDescription = label }.then(modifier)) {
        drawCircle(colors.primarySoft.copy(alpha = 1f), 15.dp.toPx())
        for (x in listOf(-1, 1)) for (y in -1..1) {
            drawCircle(colors.onPrimarySoft, 1.7.dp.toPx(),
                center + Offset(x * 3.2.dp.toPx(), y * 5.8.dp.toPx()))
        }
    }
}

internal fun nearestEdge(point: Offset, size: IntSize): ToolbarPosition =
    ToolbarPosition.entries.minBy {
        when (it) {
            ToolbarPosition.TOP -> point.y
            ToolbarPosition.BOTTOM -> size.height - point.y
            ToolbarPosition.LEFT -> point.x
            ToolbarPosition.RIGHT -> size.width - point.x
        }
    }

@Composable
internal fun DockGrip(onTarget: (ToolbarPosition?) -> Unit, onDock: (ToolbarPosition) -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    Grip("Drag toolbar to an edge", Modifier.onGloballyPositioned {
        origin = it.positionInRoot()
        bounds = it.findRootCoordinates().size
    }.pointerInput(bounds) {
        var target: ToolbarPosition? = null
        detectDragGestures(
            onDragCancel = { target = null; onTarget(null) },
            onDragEnd = { target?.let(onDock); target = null; onTarget(null) },
        ) { change, _ ->
            change.consume()
            val point = origin + change.position
            target = nearestEdge(point, bounds)
            onTarget(target)
        }
    })
}

@Composable
internal fun FloatingPenBar(
    state: ToolbarState,
    tools: List<ToolId>,
    position: ToolbarPosition,
    anchor: DockAnchor?,
    penAnchor: DockAnchor?,
    penOpen: Boolean,
    exitFocus: (() -> Unit)?,
    pinned: Boolean,
    onPenChange: (DockAnchor, Boolean) -> Unit,
    modifier: Modifier,
    onDrop: (DockAnchor) -> Unit,
) {
    val home = anchor ?: when (position) {
        ToolbarPosition.TOP -> DockAnchor(0.5f, 0f)
        ToolbarPosition.BOTTOM -> DockAnchor(0.5f, 1f)
        ToolbarPosition.LEFT -> DockAnchor(0f, 0.5f)
        ToolbarPosition.RIGHT -> DockAnchor(1f, 0.5f)
    }
    val defaultVertical = position == ToolbarPosition.LEFT || position == ToolbarPosition.RIGHT
    val dock = home.copy(vertical = home.vertical ?: defaultVertical)
    val pen = penAnchor ?: DockAnchor(0.5f, if (dock.y < 0.5f) 1f else 0f, false)
    val arrow = when (position) {
        ToolbarPosition.TOP -> Sym.ExpandMore
        ToolbarPosition.BOTTOM -> Sym.ExpandLess
        ToolbarPosition.LEFT -> Sym.ChevronRight
        ToolbarPosition.RIGHT -> Sym.ChevronLeft
    }
    MovableBar(modifier, dock, "Move toolbar", onDrop, pinned) { vertical ->
        CompactPenControls(state, tools, vertical, arrow, exitFocus) {
            onPenChange(pen, !penOpen)
        }
    }
    if (penOpen && (exitFocus != null || (state.tool == Tool.PEN && ToolId.PEN in tools))) {
        val kind = if (state.tool == Tool.PEN) "pen" else "tool"
        MovableBar(modifier, pen, "Move $kind settings", { onPenChange(it, true) }, pinned) { vertical ->
            BarButton(onClick = { onPenChange(pen, false) }, name = "Close $kind settings") {
                SymIcon(Sym.Close, size = 18.dp, tint = Oi.colors.textMuted, contentDescription = "Close $kind settings")
            }
            CurrentToolOptions(state, vertical)
        }
    }
}

@Composable
internal fun MovableBar(
    modifier: Modifier,
    home: DockAnchor,
    label: String,
    onDrop: (DockAnchor) -> Unit,
    pinned: Boolean,
    transparency: Int = LocalStyle.current.transparency.tools,
    controls: @Composable (Boolean) -> Unit,
) {
    val vertical = home.vertical == true
    MovableSurface(modifier, home, label, onDrop, pinned) { offset, grip, frame ->
        FloatingBar(dock = true, transparency = transparency, frame = frame, modifier = offset) {
            if (vertical) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    grip()
                    controls(true)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    grip()
                    controls(false)
                }
            }
        }
    }
}

@Composable
internal fun MovableSurface(
    modifier: Modifier, home: DockAnchor, label: String, onDrop: (DockAnchor) -> Unit, pinned: Boolean,
    content: @Composable (Modifier, @Composable () -> Unit, FrameEdge?) -> Unit,
) {
    val anchor = if (edgeTheme) home.onFrame() else home
    BoxWithConstraints(modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        var measured by remember { mutableStateOf(IntSize.Zero) }
        val travel = IntSize(
            (constraints.maxWidth - measured.width).coerceAtLeast(0),
            (constraints.maxHeight - measured.height).coerceAtLeast(0),
        )
        val origin = Offset(anchor.x * travel.width, anchor.y * travel.height)
        var dragging by remember(travel, anchor, pinned) { mutableStateOf<Offset?>(null) }
        val grip: @Composable () -> Unit = {
            Grip(label, Modifier.pointerInput(travel, anchor) {
                detectDragGestures(
                    onDragCancel = { dragging = null },
                    onDragEnd = {
                        dragging?.let { onDrop(anchor.drop(it, travel, 32.dp.toPx())) }
                        dragging = null
                    },
                ) { change, delta ->
                    change.consume()
                    val next = (dragging ?: origin) + delta
                    dragging = Offset(
                        next.x.coerceIn(0f, travel.width.toFloat()),
                        next.y.coerceIn(0f, travel.height.toFloat()),
                    )
                }
            })
        }
        val offset = Modifier.absoluteOffset {
            val point = dragging ?: origin
            IntOffset(point.x.roundToInt(), point.y.roundToInt())
        }.onSizeChanged { measured = it }
        content(offset, { if (!pinned) grip() }, if (dragging == null) anchor.frameEdge() else null)
    }
}
