package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.settings.*

internal val LocalNoteDesign = staticCompositionLocalOf { NoteDesign() }

internal val NoteDesign.surfaceShape get() = when (bar) {
    BarShape.AUTO -> null
    BarShape.PILL -> CircleShape
    BarShape.SOFT -> RoundedCornerShape(14.dp)
    BarShape.BLOCK -> RoundedCornerShape(5.dp)
}

// A capsule clips the corner controls of a multi-row panel.
internal val NoteDesign.panelShape get() = when (bar) {
    BarShape.AUTO, BarShape.PILL -> RoundedCornerShape(26.dp)
    BarShape.SOFT, BarShape.BLOCK -> requireNotNull(surfaceShape)
}

internal val NoteDesign.keyShape get() =
    if (button == ButtonShape.TILE) RoundedCornerShape(9.dp) else CircleShape

@Composable
internal fun Modifier.noteSurface(radius: Dp, fade: Int, frame: FrameEdge?): Modifier {
    val c = Oi.colors
    if (edgeTheme && frame != null) return frameSurface(frame, c.sidebar.translucent(fade))
    val shape = LocalNoteDesign.current.surfaceShape
    if (shape != null) {
        if (zui) return zuiGlass(shape, fade)
        val fill = c.card.translucent(fade)
        return clip(shape).background(fill).lightWash(fill.alpha)
            .border(1.dp, c.outline.copy(alpha = c.outline.alpha * fill.alpha), shape)
    }
    return frostedPill(radius, fade)
}

@Composable
internal fun Modifier.noteKey(active: Boolean, alpha: Float = 1f): Modifier {
    val design = LocalNoteDesign.current
    val c = Oi.colors
    if (!active) return this
    if (zui && design.button == ButtonShape.AUTO) return zuiMark(design.keyShape, alpha)
    return if (design.button == ButtonShape.FLAT) drawBehind {
        drawLine(c.primary.copy(alpha = alpha), Offset(size.width * .28f, size.height - 3.dp.toPx()),
            Offset(size.width * .72f, size.height - 3.dp.toPx()), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
    } else background(c.primarySoft.copy(alpha = alpha), design.keyShape)
}

@Composable
private fun LayoutChoice(layout: NoteLayout, selected: Boolean, choose: () -> Unit) {
    val c = Oi.colors
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp)
        .clip(shape).background(c.field).border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outline, shape)
        .selectable(selected, role = Role.RadioButton, onClick = choose).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(92.dp, 76.dp).clip(RoundedCornerShape(8.dp)).background(c.bg)) {
            if (layout == NoteLayout.FOLIO) {
                Box(Modifier.padding(4.dp).fillMaxWidth().height(6.dp).background(c.outline, CircleShape))
                Box(Modifier.align(Alignment.TopCenter).padding(top = 13.dp).size(48.dp, 7.dp).background(c.primary, CircleShape))
                Column(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp, top = 16.dp)
                    .background(c.card, CircleShape).padding(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(5) { Box(Modifier.size(9.dp, 4.dp).background(if (it == 2) c.primary else c.textMuted, CircleShape)) }
                }
            } else {
            Column(Modifier.width(12.dp).fillMaxHeight().background(c.card),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                repeat(7) { Box(Modifier.size(5.dp).background(if (it == 1) c.primary else c.textMuted, CircleShape)) }
            }
            Column(Modifier.padding(start = 16.dp, top = 5.dp).background(c.card, RoundedCornerShape(7.dp)).padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row { PenType.entries.forEach { Nib(it, c.primary, false, Modifier.size(10.dp, 21.dp)) } }
                Box(Modifier.size(40.dp, 2.dp).background(c.textMuted))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(0xFFFF8069, 0xFFFFCE58, 0xFF70D6AC, 0xFF6DAAFF, 0xFFBE91FF).forEach {
                        Box(Modifier.size(6.dp).background(Color(it), CircleShape))
                    }
                }
            }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(layout.label, style = OiType.LabelStrong, color = c.text)
            Text(if (layout == NoteLayout.STUDIO) "Dock on any edge and move the pen panel independently." else "Wide tabs, centered tools and a side tray for pens, colours and widths.", style = OiType.Meta, color = c.textMuted)
        }
        if (selected) SymIcon(Sym.Check, tint = c.primary)
    }
}

@Composable
internal fun NoteStyleControls(design: NoteDesign, change: (NoteDesign) -> Unit) {
    val c = Oi.colors
    SettingsSegmentedRow("Notes layout", NoteLayout.entries.take(4).map { it.label },
        design.layout.ordinal, hint = design.layout.hint) { change(design.copy(layout = NoteLayout.entries[it])) }
    for (option in listOf(NoteLayout.STUDIO, NoteLayout.FOLIO)) {
        LayoutChoice(option, design.layout == option) { change(design.copy(layout = option)) }
    }
    if (design.layout == NoteLayout.STUDIO) {
        SettingsSegmentedRow("Studio size", listOf("Small", "Auto", "Large"), design.studioSize) {
            change(design.copy(studioSize = it))
        }
    }
    SettingsSwitchRow(title = "Hide top bar", hint = "Hide tabs, corner controls and top-docked tools. Tap the down arrow to restore them.",
        checked = design.hideTopBar, onChange = { change(design.copy(hideTopBar = it)) })
    CompositionLocalProvider(LocalNoteDesign provides design) {
        Box(Modifier.fillMaxWidth().background(c.bg).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.noteSurface(26.dp, 0, null).horizontalScroll(rememberScrollState()).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp * design.spacing), verticalAlignment = Alignment.CenterVertically) {
                listOf(ToolId.PEN, ToolId.HIGHLIGHTER, ToolId.ERASER, ToolId.LASSO).forEach { id ->
                    val selected = id == ToolId.PEN
                    val tint = if (selected && design.button != ButtonShape.FLAT) c.onPrimarySoft else c.text
                    Box(Modifier.size(40.dp).noteKey(selected), contentAlignment = Alignment.Center) {
                        if (!AlternateToolIcon(id, tint, PenType.FOUNTAIN, c.primary)) {
                            when (id) {
                                ToolId.PEN -> PenTypeIcon(PenType.FOUNTAIN, tint, c.primary)
                                ToolId.HIGHLIGHTER -> HighlighterIcon(tint, Color(0xFFF4C64F))
                                ToolId.ERASER -> EraserIcon(tint, Color(0xFFF08CA0))
                                else -> LassoIcon(tint)
                            }
                        }
                    }
                }
                if (design.layout == NoteLayout.INLINE) {
                    BarDivider(false)
                    listOf(c.text, c.primary, Color(0xFFFF8567)).forEach { Box(Modifier.size(18.dp).background(it, CircleShape)) }
                }
            }
        }
    }
    SettingsSegmentedRow("Toolbar shape", BarShape.entries.map { it.label }, design.bar.ordinal) {
        change(design.copy(bar = BarShape.entries[it]))
    }
    SettingsSegmentedRow("Selected button", ButtonShape.entries.map { it.label }, design.button.ordinal) {
        change(design.copy(button = ButtonShape.entries[it]))
    }
    SettingsSegmentedRow("Tool icons", ToolArt.entries.map { it.label }, design.art.ordinal) {
        change(design.copy(art = ToolArt.entries[it]))
    }
    SettingsSegmentedRow("Button spacing", listOf("Tight", "Default", "Wide"), design.spacing) {
        change(design.copy(spacing = it))
    }
}

@Composable
internal fun AlternateToolIcon(id: ToolId, tint: Color, type: PenType, ink: Color): Boolean {
    val art = LocalNoteDesign.current.art
    if (art == ToolArt.FOLIO) {
        if (!id.inTray()) return FolioGlyph(id, tint)
        PenProfile(id, type, if (id == ToolId.ERASER) Color(0xFFFF9E9B) else ink, active = false, compact = true)
        return true
    }
    if (art == ToolArt.CLASSIC) return false
    if (art == ToolArt.NIBS) {
        if (id != ToolId.PEN && id != ToolId.HIGHLIGHTER) return false
        Nib(type, ink, id == ToolId.HIGHLIGHTER, Modifier.size(24.dp, 32.dp))
        return true
    }
    val sym = when (id) {
        ToolId.PEN -> Sym.InkPen
        ToolId.HIGHLIGHTER -> Sym.InkHighlighter
        ToolId.ERASER -> Sym.InkEraser
        ToolId.LASSO -> Sym.LassoSelect
        ToolId.RULER -> Sym.Straighten
        ToolId.STICKY -> Sym.StickyNote2
        ToolId.TEXT -> Sym.TextFields
        ToolId.SHAPE -> Sym.Category
        ToolId.CLIPBOARD -> Sym.ContentPaste
        ToolId.TABLE -> Sym.TableChart
        ToolId.SPACE -> Sym.Expand
        ToolId.IMAGE -> Sym.AddPhotoAlternate
        ToolId.TAPE, ToolId.LASER -> return false
    }
    SymIcon(sym, size = 23.dp, tint = tint, filled = art == ToolArt.SOLID)
    return true
}

@Composable
internal fun Nib(type: PenType, ink: Color, marker: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.width / 32f, size.height / 56f, Offset.Zero) {
            val steel = Brush.horizontalGradient(listOf(Color(0xFF777B87), Color(0xFFF2F3F6), Color(0xFF858B94)), 7f, 25f)
            val enamel = Brush.horizontalGradient(listOf(Color.Black.copy(.32f), Color.White.copy(.28f), Color.Transparent, Color.Black.copy(.36f)), 7f, 25f)
            fun path(block: Path.() -> Unit) = Path().apply { block(); close() }
            val tip = path {
                moveTo(10f, 32f)
                when {
                    marker -> { lineTo(9f, 12f); lineTo(23f, 5f); lineTo(23f, 32f) }
                    type == PenType.FOUNTAIN -> { lineTo(7f, 21f); lineTo(16f, 1f); lineTo(25f, 21f) }
                    type == PenType.CALLIGRAPHY -> { lineTo(10f, 9f); lineTo(22f, 3f) }
                    type == PenType.BRUSH -> { cubicTo(3f, 23f, 18f, 14f, 16f, 1f); cubicTo(23f, 12f, 27f, 25f, 22f, 32f) }
                    else -> { lineTo(14f, 12f); lineTo(18f, 12f) }
                }
                lineTo(22f, 32f)
            }
            if (marker || type == PenType.BRUSH) {
                drawPath(tip, ink)
                drawPath(tip, enamel)
            } else {
                drawPath(tip, steel)
                if (type == PenType.FOUNTAIN) {
                    drawLine(ink, Offset(16f, 3f), Offset(16f, 20f), 1.2f)
                    drawCircle(ink, 1.9f, Offset(16f, 20f))
                } else if (type == PenType.BALLPOINT) drawLine(ink, Offset(16f, 6f), Offset(16f, 13f), 3f)
                else drawLine(ink, Offset(10f, 9f), Offset(22f, 3f), 3f)
            }
            drawRect(steel, Offset(8f, 30f), Size(16f, 26f))
            drawRect(ink, Offset(7f, 35f), Size(18f, 21f))
            drawRect(enamel, Offset(7f, 35f), Size(18f, 21f))
        }
    }
}
