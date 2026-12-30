package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.canvas.FavouritePen
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.canvas.WidthKind
import io.github.parthkinkar.openink.settings.ToolId
import io.github.parthkinkar.openink.settings.ToolbarPosition
import kotlinx.coroutines.launch

internal val LocalStudioRail = compositionLocalOf { false }

internal fun studioGap(height: Float, tools: Int, pinned: Boolean, spacing: Int, size: Int): Int {
    val minimum = 34 * (tools + if (pinned) 8 else 9) + 22
    return if (size == 1 && spacing == 1 && height < minimum + tools + 3) 0 else spacing
}

internal fun studioKeySize(height: Float, tools: Int, pinned: Boolean, spacing: Int, size: Int): Int {
    if (size != 1) return if (size == 0) 34 else 46
    // Six fixed actions, optional drag handle, undo and redo, three rules and outer insets.
    val keys = tools + if (pinned) 8 else 9
    return ((height - 22f - spacing * (tools + 3)) / keys).toInt().coerceIn(34, 44)
}

internal fun studioRailWidth(size: Int) = when (size) { 0 -> 44.dp; 2 -> 58.dp; else -> 52.dp }

@Composable
internal fun BoxScope.StudioRail(
    state: ToolbarState, tools: List<ToolId>, left: Boolean, pinned: Boolean,
    onDock: (ToolbarPosition) -> Unit, navigation: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    val c = Oi.colors
    val design = LocalNoteDesign.current
    val preferredGap = listOf(0, 1, 5)[design.spacing]
    val railWidth = studioRailWidth(design.studioSize)
    val side = if (left) Alignment.CenterStart else Alignment.CenterEnd
    val rail = Modifier.align(side).width(railWidth).fillMaxHeight()
    var target by remember { mutableStateOf<ToolbarPosition?>(null) }
    val tint = c.field.translucent(LocalStyle.current.transparency.tools)
    BoxWithConstraints(if (zui) rail.zuiGlass(androidx.compose.ui.graphics.RectangleShape, LocalStyle.current.transparency.tools)
        else rail.background(tint).lightWash(tint.alpha)) {
        val spacing = studioGap(maxHeight.value, tools.size, pinned, preferredGap, design.studioSize).dp
        val key = studioKeySize(maxHeight.value, tools.size, pinned, spacing.value.toInt(), design.studioSize).dp
        val short = maxHeight < key * 10
        CompositionLocalProvider(LocalStudioRail provides true, LocalBarButtonSize provides key) {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxSize().then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                navigation()
                if (!pinned) DockGrip({ target = it }, onDock)
                BoxWithConstraints(if (short) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center) {
                    val total = tools.size + 2
                    val rules = 6.dp + spacing * 2
                    val slots = if (short) total else ((maxHeight - rules + spacing) / (key + spacing)).toInt().coerceIn(1, total)
                    val height = (key + spacing) * slots + rules - spacing
                    Column(Modifier.height(height).verticalScroll(scroll),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically)) {
                        Toolbar(state, tools, true, Sym.ChevronRight, Sym.ChevronLeft)
                    }
                    if (scroll.canScrollForward) Box(Modifier.align(Alignment.BottomEnd).size(4.dp, 20.dp)
                        .background(c.primary, CircleShape))
                }
                BarDivider(true)
                ClusterButton(Sym.Tune, "Tool settings", on = state.optionsOpen, onClick = state.onToggleOptions)
                ClusterButton(if (left) Sym.ChevronLeft else Sym.ChevronRight, "Minimize toolbar") { state.onCollapse(true) }
                actions()
            }
        }
    }
    val indicator = when (target) {
        ToolbarPosition.LEFT -> Modifier.align(Alignment.CenterStart).width(4.dp).fillMaxHeight()
        ToolbarPosition.RIGHT -> Modifier.align(Alignment.CenterEnd).width(4.dp).fillMaxHeight()
        ToolbarPosition.TOP -> Modifier.align(Alignment.TopCenter).height(4.dp).fillMaxWidth()
        ToolbarPosition.BOTTOM -> Modifier.align(Alignment.BottomCenter).height(4.dp).fillMaxWidth()
        null -> null
    }
    if (indicator != null) Spacer(indicator.background(c.primary))
}

@Composable
internal fun StudioCard(state: ToolbarState, tools: List<ToolId>, modifier: Modifier, grip: @Composable () -> Unit, frame: FrameEdge?) = with(state) {
    val c = Oi.colors
    var expanded by remember { mutableStateOf(false) }
    var wheel by remember(tool) { mutableStateOf(false) }
    var favourites by remember { mutableStateOf(false) }
    val marker = tool == Tool.HIGHLIGHTER
    val kind = if (marker) WidthKind.HIGHLIGHTER else penType.kind
    val shape = LocalNoteDesign.current.panelShape
    val saved = penInUse in favouritePens
    val sizing = LocalNoteDesign.current.studioSize
    val compact = sizing == 0 || (sizing == 1 && androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700)
    val preferred = if (expanded) 388.dp else if (compact) 292.dp else if (sizing == 2) 372.dp else 328.dp
    val fill = c.card.translucent(LocalStyle.current.transparency.tools)
    val panel = if (edgeTheme && frame != null) Modifier.frameSurface(frame, fill)
        else if (zui) Modifier.zuiGlass(shape, LocalStyle.current.transparency.tools)
        else Modifier.clip(shape).background(fill).border(1.dp, c.outline, shape)
    Column(modifier.width(preferred).then(panel).verticalScroll(rememberScrollState())
        .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            grip()
            if (!marker) {
                OiIconButton(Sym.Star, if (saved) "Remove favourite" else "Save pen", {
                    onFavouritePens(if (saved) favouritePens - penInUse else FavouritePen.add(favouritePens, penInUse))
                }, size = 40.dp, background = Color.Transparent, tint = if (saved) OiAccent.Star else c.text,
                    filled = saved, enabled = saved || favouritePens.size < FavouritePen.MAX)
                OiIconButton(Sym.InkPen, "Favourite pens", { favourites = !favourites },
                    size = 40.dp, background = Color.Transparent, tint = if (favourites) c.primary else c.text)
            } else Text("Highlighter", style = OiType.LabelStrong, color = c.text)
            Spacer(Modifier.weight(1f))
            OiIconButton(Sym.FitScreen, if (expanded) "Quick settings" else "More settings", { expanded = !expanded },
                size = 40.dp, background = Color.Transparent)
            OiIconButton(Sym.Close, "Close panel", onToggleOptions, size = 34.dp, iconSize = 18.dp)
        }
        if (!marker && favourites) {
            if (favouritePens.isEmpty()) Text("Tap the star to save your current pen.", style = OiType.Meta, color = c.textMuted)
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { FavouritePens(state) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            if (ToolId.PEN in tools || !marker) {
                for (type in listOf(PenType.FOUNTAIN, PenType.CALLIGRAPHY, PenType.BALLPOINT, PenType.BRUSH)) {
                    StudioNib(type, penColor(type).inkAt(night), false, !marker && penType == type) {
                        onPenType(type)
                        onTool(Tool.PEN)
                    }
                }
            }
            if (ToolId.HIGHLIGHTER in tools || marker) {
                StudioNib(PenType.BALLPOINT, highlighterColor.inkAt(night), true, marker) { onTool(Tool.HIGHLIGHTER) }
            }
        }
        CardDivider()
        if (expanded && !marker) {
            PenCardContent(penInUse, onNibAngle, onPenPressure, color, night, palette, paletteId, onColor,
                widths.getValue(kind), { onWidths(kind, it) }, lineStyle, onLineStyle, scribbleToErase,
                onScribbleToErase, holdToStraighten, onHoldToStraighten, penSmoothing, onPenSmoothing)
        } else if (expanded) {
            HighlighterCardContent(color, night, palette, paletteId, onColor, widths.getValue(kind),
                { onWidths(kind, it) }, straightHighlighter, onStraightHighlighter, holdToStraighten, onHoldToStraighten)
        } else {
            WidthBlock("Thickness", kind, widths.getValue(kind), false) { onWidths(kind, it) }
            SwitchRow(if (marker) "Straight lines" else "Hold to straighten",
                on = if (marker) straightHighlighter else holdToStraighten,
                onChange = if (marker) onStraightHighlighter else onHoldToStraighten)
            StudioColours(state) { wheel = true }
        }
    }
    if (wheel) ColorPickerDialog(color.inkAt(night), { onColor(it.pickedAt(night)) }, { wheel = false })
}

@Composable
private fun StudioNib(type: PenType, ink: Color, marker: Boolean, selected: Boolean, choose: () -> Unit) {
    val label = if (marker) "Highlighter" else type.label
    val short = LocalNoteDesign.current.studioSize == 0
    val body = if ((ink.luminance() - Oi.colors.card.luminance()).let { kotlin.math.abs(it) < .07f }) Oi.colors.primary else ink
    Box(Modifier.width(46.dp).height(if (short) 70.dp else 88.dp).selectable(selected, role = Role.RadioButton, onClick = choose)
        .semantics { contentDescription = label }.hoverName(label), contentAlignment = Alignment.BottomCenter) {
        Nib(type, body, marker, Modifier.size(if (short) 30.dp else 36.dp, if (short) { if (selected) 55.dp else 44.dp } else if (selected) 72.dp else 56.dp))
        if (selected) Canvas(Modifier.align(Alignment.TopCenter).size(36.dp, 16.dp)) {
            drawPath(Path().apply {
                moveTo(1f, size.height * .85f)
                cubicTo(size.width * .24f, -size.height * .4f, size.width * .7f, size.height, size.width, size.height * .16f)
            }, body, style = Stroke(if (marker) 5.dp.toPx() else 2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun StudioColours(state: ToolbarState, wheel: () -> Unit) = with(state) {
    val capacity = if (LocalNoteDesign.current.studioSize == 0) 7 else 8
    val pages = remember(palette, capacity) {
        palette.chunked(capacity) + listOf(
            listOf(0xFFCB2828, 0xFFFF941D, 0xFFFFD534, 0xFF32B65B, 0xFF38CEE2, 0xFF247BFA, 0xFF8543EA, 0xFFEB4691),
            listOf(0xFFFEA9A6, 0xFFFFCA8B, 0xFFFFE89D, 0xFFADDFB1, 0xFF9AE1DD, 0xFFA2C4FF, 0xFFC7ADEE, 0xFFF0AFCB)
        ).flatMap { row -> row.map { Color(it) }.chunked(capacity) }
    }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    HorizontalPager(pager, modifier = Modifier.fillMaxWidth()) { i ->
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            for (swatch in pages[i]) {
                ColorDot(swatch.inkAt(night), swatch == color, size = 32.dp, dot = 24.dp) { onColor(swatch) }
            }
            ColorWheelButton(color.inkAt(night), color !in pages[i], 32.dp, 24.dp, wheel)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        pages.indices.forEach { i ->
            Box(Modifier.size(26.dp).selectable(i == pager.currentPage, role = Role.Tab) {
                scope.launch { pager.animateScrollToPage(i) }
            }.semantics { contentDescription = "Palette ${i + 1}" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(7.dp).background(if (i == pager.currentPage) Oi.colors.text else Oi.colors.outline, CircleShape))
            }
        }
    }
}
