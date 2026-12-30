package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.settings.LibraryLayout

@Composable
internal fun LibraryLayoutPicker(selected: LibraryLayout, choose: (LibraryLayout) -> Unit) {
    val c = Oi.colors
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Library layout", style = OiType.Label, color = c.text)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (layout in LibraryLayout.entries) {
                val active = selected == layout
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.weight(1f).clip(shape).background(c.field)
                        .border(if (active) 2.dp else 1.dp, if (active) c.primary else c.outline, shape)
                        .selectable(active, role = Role.RadioButton) { choose(layout) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Canvas(Modifier.widthIn(max = 124.dp).fillMaxWidth(.84f).height(62.dp)) {
                        val w = size.width
                        val h = size.height
                        fun tile(x: Float, y: Float, width: Float, height: Float, color: Color) {
                            drawRoundRect(color, Offset(x * w, y * h), Size(width * w, height * h), CornerRadius(3.dp.toPx()))
                        }
                        tile(0f, 0f, 1f, 1f, c.bg)
                        val side = layout == LibraryLayout.CLASSIC
                        val top = layout == LibraryLayout.TOP
                        val mark = if (active) c.primary else c.textMuted
                        if (side) tile(.045f, .07f, .2f, .86f, mark)
                        else if (top) tile(.05f, .07f, .90f, .16f, mark)
                        else tile(.19f, .77f, .62f, .16f, mark)
                        val left = if (side) .29f else .05f
                        val y = if (top) .31f else .07f
                        val step = (.99f - left) / 3
                        tile(left, y, .35f, .08f, c.textMuted)
                        repeat(3) { i ->
                            tile(left + i * step, y + .16f, step - .04f, if (side) .68f else .46f, c.outline)
                        }
                    }
                    Text(layout.label, textAlign = TextAlign.Center, color = if (active) c.primary else c.text, style = OiType.Count)
                }
            }
        }
        Text(selected.hint, style = OiType.Meta, color = c.textMuted)
    }
}

@Composable
internal fun LibraryFrame(
    layout: LibraryLayout,
    navigation: @Composable () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (layout == LibraryLayout.TOP) navigation()
        Row(Modifier.weight(1f).fillMaxWidth(), content = content)
        if (layout == LibraryLayout.BOTTOM) navigation()
    }
}

@Composable
internal fun LibraryNavigation(
    layout: LibraryLayout,
    page: LibraryPage?,
    onPage: (LibraryPage) -> Unit,
    onTags: () -> Unit,
    onSettings: () -> Unit,
    onDrive: () -> Unit,
    search: (@Composable (Modifier) -> Unit)?,
    newButton: @Composable () -> Unit,
) {
    val bottom = layout == LibraryLayout.BOTTOM
    val c = Oi.colors
    val sync = syncLook()
    var more by remember { mutableStateOf(false) }
    val outer = if (edgeTheme && bottom) Modifier else if (bottom) Modifier.navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp)
        else Modifier.background(panelFill).statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().then(outer), contentAlignment = Alignment.Center) {
        val room = maxWidth - if (search != null) 300.dp else 0.dp
        val count = when {
            room >= 500.dp -> 7
            room >= 410.dp -> 5
            room >= 310.dp -> 3
            else -> 2
        }
        val visible = LibraryPage.entries.take(count)
        val labels = room >= 960.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.1f
        val surface = if (edgeTheme && bottom) Modifier.frameSurface(FrameEdge.Bottom)
            .navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp)
        else if (bottom) Modifier.frostedPill(32.dp, LocalStyle.current.transparency.panels)
            .padding(horizontal = 6.dp, vertical = 5.dp) else Modifier.fillMaxWidth()
        Row(surface, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (bottom && search != null) search(Modifier.width(260.dp))
            for (item in visible) {
                val name = when (item) {
                    LibraryPage.NOTEBOOKS -> "Notebooks"
                    LibraryPage.FOLDERS -> "Folders"
                    else -> item.label
                }
                val active = page == item
                val tint = if (active) c.onPrimarySoft else c.textMuted
                Row(Modifier.height(44.dp).clip(if (bottom) CircleShape else RoundedCornerShape(12.dp))
                    .background(if (active) c.primarySoft else Color.Transparent)
                    .selectable(active, role = Role.Tab) { onPage(item) }
                    .hoverName(name).padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SymIcon(item.sym, size = 21.dp, tint = tint, filled = active, contentDescription = if (labels) null else name)
                    if (labels) Text(name, style = OiType.Count, color = tint, maxLines = 1)
                }
            }
            if (!bottom) {
                Spacer(Modifier.weight(1f))
                search?.invoke(Modifier.width(260.dp))
            }
            Box {
                OiIconButton(Sym.MoreHoriz, "More library options", { more = true }, size = 44.dp,
                    background = if (page !in visible) c.primarySoft else Color.Transparent,
                    tint = if (page !in visible) c.onPrimarySoft else c.textMuted)
                OiMenu(more, { more = false }) {
                    for (item in LibraryPage.entries.drop(count)) {
                        OiMenuItem(item.label, item.sym, { more = false; onPage(item) }, selected = page == item)
                    }
                    OiMenuItem("Manage tags", Sym.Sell, { more = false; onTags() })
                    OiMenuItem(sync.title, sync.sym, { more = false; onDrive() }, description = sync.line, iconTint = sync.tint)
                }
            }
            OiIconButton(Sym.Settings, "Settings", onSettings, size = 44.dp, background = Color.Transparent)
            if (!zui) newButton()
        }
    }
}
