package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.canvas.WidthKind
import io.github.parthkinkar.openink.settings.*

internal val folioLayout: Boolean @Composable get() = LocalNoteDesign.current.layout == NoteLayout.FOLIO

internal fun ToolId.inTray() = this in listOf(ToolId.PEN, ToolId.HIGHLIGHTER, ToolId.ERASER, ToolId.TAPE, ToolId.LASER)

@Composable
internal fun FolioTray(
    state: ToolbarState, tools: List<ToolId>, position: DockAnchor?, pinned: Boolean,
    modifier: Modifier, onDrop: (DockAnchor) -> Unit, onTrayInk: (Tool, Color) -> Unit,
) = with(state) {
    val c = Oi.colors
    var wheel by remember(tool) { mutableStateOf(false) }
    var card by remember(tool) { mutableStateOf(false) }
    val anchor = position?.copy(vertical = true) ?: DockAnchor(1f, .5f, true)
    val activeInk = tool == Tool.PEN || tool == Tool.HIGHLIGHTER
    val drawTool = when {
        activeInk -> tool
        ToolId.PEN in tools -> Tool.PEN
        ToolId.HIGHLIGHTER in tools -> Tool.HIGHLIGHTER
        else -> null
    }
    val kind = if (drawTool == Tool.HIGHLIGHTER) WidthKind.HIGHLIGHTER else penType.kind
    val presets = widths.getValue(kind)
    val swatches = remember(palette) {
        (palette + listOf(Color(0xFF22BFAD), Color(0xFFFF862B), Color(0xFF9044CC), Color.White, Color.Black))
            .distinct().take(10)
    }
    MovableBar(modifier, anchor, "Move pen tray", { onDrop(it.copy(vertical = true)) }, pinned) {
        BoxWithConstraints(Modifier.width(74.dp)) {
            val count = tools.count { it.inTray() } + if (ToolId.PEN in tools) 3 else 0
            val row = ((maxHeight - 87.dp) / (count + 7)).coerceIn(32.dp, 44.dp)
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    BarButton(onClick = { if (activeInk) card = !card else onToggleOptions() }, name = "Tool settings") {
                        SymIcon(Sym.Tune, size = 19.dp, tint = c.text, contentDescription = "Tool settings")
                    }
                    if (card && activeInk) InkToolCard(state, true) { card = false }
                }
                for (id in tools.filter { it.inTray() }) {
                    val mode = id.canvasTool() ?: continue
                    val types = if (id == ToolId.PEN) listOf(PenType.FOUNTAIN, PenType.CALLIGRAPHY,
                        PenType.BALLPOINT, PenType.BRUSH) else listOf(penType)
                    for (type in types) {
                        val label = if (id == ToolId.PEN) type.label else id.label
                        val active = mode == tool && (id != ToolId.PEN || type == penType)
                        val ink = when (id) {
                            ToolId.HIGHLIGHTER -> highlighterColor.inkAt(night)
                            ToolId.TAPE -> Color(tape.color or 0xFF000000.toInt())
                            ToolId.LASER -> Color(laser.colorArgb)
                            ToolId.ERASER -> Color(0xFFFF9E9B)
                            else -> penColor(type).inkAt(night)
                        }
                        Box(Modifier.fillMaxWidth().height(row).hoverName(label)
                            .selectable(active, role = Role.RadioButton) {
                                when {
                                    active && activeInk -> card = !card
                                    active -> onToggleOptions()
                                    else -> {
                                        if (id == ToolId.PEN) onPenType(type)
                                        onTool(mode)
                                    }
                                }
                            }.semantics { contentDescription = label }, contentAlignment = Alignment.CenterEnd) {
                            if (active) Box(Modifier.align(Alignment.CenterStart).size(4.dp, 20.dp).background(c.primary, CircleShape))
                            PenProfile(id, type, ink, active)
                        }
                    }
                }
                BarDivider(true)
                val canColour = activeInk || tool == Tool.SHAPE || tool == Tool.TEXT || tool == Tool.LASER || tool == Tool.TAPE
                if (canColour || drawTool != null) {
                    val current = when (tool) {
                        Tool.TEXT -> textColor
                        Tool.LASER -> Color(laser.colorArgb)
                        Tool.TAPE -> Color(tape.color or 0xFF000000.toInt())
                        else -> if (canColour) color else if (drawTool == Tool.HIGHLIGHTER) highlighterColor else penColor(penType)
                    }
                    fun pick(value: Color) {
                        if (!canColour && drawTool != null) {
                            onTrayInk(drawTool, value)
                            return
                        }
                        when (tool) {
                            Tool.TEXT -> onTextColor(value)
                            Tool.LASER -> onLaser(laser.copy(colorArgb = value.toArgb()))
                            Tool.TAPE -> onTape(tape.copy(color = value.toArgb()))
                            else -> onColor(value)
                        }
                    }
                    for (pair in swatches.chunked(2)) {
                        Row {
                            for (swatch in pair) {
                                val shown = if (tool == Tool.LASER || tool == Tool.TAPE) swatch else swatch.inkAt(night)
                                val selected = current == swatch
                                Box(Modifier.size(32.dp, row * .82f).selectable(selected, role = Role.RadioButton) { pick(swatch) }
                                    .semantics { contentDescription = "Ink #%06X".format(shown.toArgb() and 0xFFFFFF) },
                                    contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(23.dp).clip(RoundedCornerShape(5.dp)).background(shown)
                                        .border(1.dp, c.outline, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                                        if (selected) SymIcon(Sym.Check, size = 16.dp,
                                            tint = if (shown.luminance() > .179f) Color.Black else Color.White)
                                    }
                                }
                            }
                        }
                    }
                    val mapInk = tool != Tool.LASER && tool != Tool.TAPE && night
                    ColorWheelButton(current.inkAt(mapInk), current !in swatches, size = 32.dp, ring = 21.dp) { wheel = true }
                    if (wheel) ColorPickerDialog(current.inkAt(mapInk), { pick(it.pickedAt(mapInk)) }, { wheel = false })
                }
                if (drawTool != null) {
                    presets.values.forEachIndexed { index, value ->
                        val selected = index == presets.shown
                        Row(Modifier.width(60.dp).height(row * .85f).clip(CircleShape)
                            .background(if (selected) c.primarySoft else Color.Transparent)
                            .selectable(selected, role = Role.RadioButton) { if (!activeInk) onTool(drawTool); onWidths(kind, presets.pick(index)) }
                            .semantics { contentDescription = "Thickness ${formatPt(value)} pt" },
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically) {
                            val tint = if (selected) c.onPrimarySoft else c.textMuted
                            Canvas(Modifier.size(16.dp)) {
                                drawLine(tint, Offset(3.dp.toPx(), 3.dp.toPx()), Offset(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                                    (1 + index * 2).dp.toPx(), StrokeCap.Round)
                            }
                            Text(formatPt(value), style = OiType.Count.copy(fontSize = 10.sp), color = tint, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PenProfile(id: ToolId, type: PenType, ink: Color, active: Boolean, compact: Boolean = false) {
    val contrast = Oi.colors.text
    Canvas(if (compact) Modifier.size(30.dp, 16.dp) else Modifier.width(if (active) 68.dp else 56.dp).height(24.dp)) {
        scale(size.width / 68f, size.height / 24f, Offset.Zero) {
            val steel = Brush.verticalGradient(listOf(Color(0xFF565962), Color(0xFFDEE0E3), Color(0xFF959AA4), Color(0xFF464852)), 4f, 20f)
            val barrel = Brush.verticalGradient(listOf(Color(0xFF2D3035), Color(0xFF93979E), Color(0xFF575C66), Color(0xFF25272E)), 3f, 21f)
            fun band(x: Float, w: Float, h: Float, colour: Color) {
                drawRect(colour, Offset(x, 12f - h/2), Size(w, h))
                drawRect(Color.White.copy(alpha = .26f), Offset(x, 12f - h/4), Size(w, 2f))
            }
            fun point(body: Path.() -> Unit) = Path().apply { body(); close() }
            if (id == ToolId.TAPE) {
                drawRoundRect(ink, Offset(4f, 4f), Size(64f, 16f), androidx.compose.ui.geometry.CornerRadius(5f))
                for (i in 6..56 step 8) drawLine(contrast.copy(.6f), Offset(i.toFloat(), 19f), Offset(i+9f, 5f), 2f)
                return@scale
            }
            drawRect(barrel, Offset(32f, 4f), Size(38f, 16f))
            band(38f, 7f, 16f, ink)
            band(46f, 1f, 16f, Color.White.copy(.35f))
            val cone = point { moveTo(4f,12f); lineTo(32f,4f); lineTo(32f,20f) }
            when {
                id == ToolId.ERASER -> {
                    drawRoundRect(ink, Offset(7f, 4f), Size(19f,16f), androidx.compose.ui.geometry.CornerRadius(4f))
                    drawRect(steel, Offset(23f,4f), Size(15f,16f))
                }
                id == ToolId.HIGHLIGHTER -> {
                    drawPath(point { moveTo(3f,10f); lineTo(12f,6f); lineTo(19f,6f); lineTo(19f,18f); lineTo(3f,17f) }, ink)
                    drawRect(steel, Offset(14f,5f), Size(18f,14f))
                }
                id == ToolId.LASER -> {
                    drawPath(cone, barrel)
                    drawCircle(ink, 3f, Offset(4f,12f))
                    for (i in 0..3) drawLine(Color.LightGray, Offset(14f+i*4, 10f-i), Offset(14f+i*4, 14f+i), 1.4f)
                }
                type == PenType.FOUNTAIN -> {
                    drawPath(point { moveTo(1f,12f); lineTo(22f,5f); lineTo(32f,8f); lineTo(32f,16f); lineTo(22f,19f) }, steel)
                    drawLine(ink, Offset(2f,12f), Offset(19f,12f), 1.2f)
                    drawCircle(ink, 1.9f, Offset(19f,12f))
                }
                type == PenType.BRUSH -> {
                    drawPath(point { moveTo(1f,10f); cubicTo(13f,14f,19f,1f,32f,7f); lineTo(32f,17f); quadraticTo(16f,22f,1f,10f) }, ink)
                    drawLine(Color.White.copy(.42f), Offset(14f,11f), Offset(30f,8f), 1.4f)
                }
                type == PenType.CALLIGRAPHY -> {
                    drawPath(point { moveTo(5f,8f); lineTo(32f,5f); lineTo(32f,19f); lineTo(10f,16f) }, steel)
                    drawLine(ink, Offset(5f,8f), Offset(10f,16f), 2.5f)
                }
                else -> {
                    drawPath(cone, steel)
                    drawLine(ink, Offset(2f,12f), Offset(10f,12f), 3f, StrokeCap.Round)
                }
            }
        }
    }
}
