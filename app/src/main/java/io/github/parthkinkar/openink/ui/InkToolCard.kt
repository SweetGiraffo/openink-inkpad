package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.canvas.WidthKind

@Composable
internal fun InlineColours(state: ToolbarState, vertical: Boolean) = with(state) {
    val screen = LocalConfiguration.current
    var picking by remember(tool) { mutableStateOf(false) }
    val edit = rememberPaletteEdit(paletteId)
    val swatches: @Composable () -> Unit = {
        PaletteItems(edit, color, onColor, 32.dp, 23.dp, night) {
            ColorWheelButton(color.inkAt(night), color !in palette, size = 34.dp, ring = 24.dp) { picking = true }
        }
    }
    val scroll = rememberScrollState()
    if (vertical) Column(Modifier.heightIn(max = screen.screenHeightDp.dp * .32f).verticalScroll(scroll),
        horizontalAlignment = Alignment.CenterHorizontally) { swatches() }
    else Row(Modifier.widthIn(max = screen.screenWidthDp.dp * .32f).horizontalScroll(scroll),
        verticalAlignment = Alignment.CenterVertically) { swatches() }
    if (picking) ColorPickerDialog(color.inkAt(night), { onColor(it.pickedAt(night)) }, { picking = false })
}

@Composable
internal fun InkToolCard(state: ToolbarState, vertical: Boolean, dismiss: () -> Unit) = with(state) {
    val marker = tool == Tool.HIGHLIGHTER
    val kind = if (marker) WidthKind.HIGHLIGHTER else penType.kind
    val c = Oi.colors
    var wheel by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    ToolSettingsPopup(if (marker) "Highlighter" else penType.label,
        if (marker) Sym.InkHighlighter else Sym.InkPen, vertical, dismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom) {
            if (marker) {
                Nib(penType, color.inkAt(night), true, Modifier.size(38.dp, 66.dp))
                Box(Modifier.padding(bottom = 18.dp).size(96.dp, 14.dp)
                    .background(color.inkAt(night), RoundedCornerShape(3.dp)))
            } else {
                PenType.entries.forEach { type ->
                    val selected = type == penType
                    Box(Modifier.size(56.dp, 76.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (selected) c.primarySoft else Color.Transparent)
                        .selectable(selected, role = Role.RadioButton) { onPenType(type) }
                        .semantics { contentDescription = type.label }.hoverName(type.label),
                        contentAlignment = Alignment.BottomCenter) {
                        Nib(type, penColor(type).inkAt(night), false, Modifier.size(36.dp, if (selected) 70.dp else 57.dp))
                    }
                }
            }
        }
        CardDivider()
        if (!marker && advanced) {
            PenCardContent(penInUse, onNibAngle, onPenPressure, color, night, palette, paletteId, onColor,
                widths.getValue(kind), { onWidths(kind, it) }, lineStyle, onLineStyle, scribbleToErase,
                onScribbleToErase, holdToStraighten, onHoldToStraighten, penSmoothing, onPenSmoothing)
        } else {
            WidthBlock("Thickness", kind, widths.getValue(kind), showPresets = false) { onWidths(kind, it) }
            if (marker) SwitchRow("Straight lines", on = straightHighlighter, onChange = onStraightHighlighter)
            if (!marker || !straightHighlighter) SwitchRow("Hold to straighten", on = holdToStraighten, onChange = onHoldToStraighten)
            CardColours(palette, color, night, onColor, { wheel = true }, edit = paletteId)
            if (!marker) Row(Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PenPill(state, false)
                FavouritePens(state)
            }
        }
        if (!marker) OiButton(if (advanced) "Quick controls" else "More pen settings", { advanced = !advanced }, kind = OiButtonKind.Text)
    }
    if (wheel) ColorPickerDialog(color.inkAt(night), { onColor(it.pickedAt(night)) }, { wheel = false })
}
