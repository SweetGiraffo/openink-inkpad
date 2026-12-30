package io.github.parthkinkar.openink.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import io.github.parthkinkar.openink.OpeninkApp
import org.json.JSONObject
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.parthkinkar.openink.model.NotebookKind
import io.github.parthkinkar.openink.model.NotebookMeta
import io.github.parthkinkar.openink.storage.LibraryRepository
import io.github.parthkinkar.openink.storage.SplitStates
import kotlin.math.roundToInt

/** What the switch in both Settings says. */
internal const val TabsHint = "Open two notebooks to show tabs. Drag the grip to move the bar. Tap a tab to switch or hold it for more options."

/** A tab's "Show in library": the notebook the library shows next, in its folder. */
object LibraryJump {
    var show by mutableStateOf<String?>(null)
}

/** What each of the [tabs] has beside it: the other notebook's name, or "Notes" for its side notes. */
internal fun besideNames(tabs: List<NotebookMeta>, library: LibraryRepository.State, splits: SplitStates): Map<String, String> = buildMap {
    for (tab in tabs) {
        val split = splits.get(tab.id)
        if (split.open) put(tab.id, split.other?.takeIf { it != tab.id }?.let(library::notebook)?.run { title.ifBlank { "Untitled" } } ?: "Notes")
    }
}

/** The strip of tabs above the [editor], from two open notebooks on. */
@Composable
fun EditorWithTabs(
    tabs: List<NotebookMeta>,
    currentId: String,
    /** Names of what's beside them, by tab ([besideNames]). */
    beside: Map<String, String>,
    barsPinned: Boolean,
    onPick: (String) -> Unit,
    onClose: (String) -> Unit,
    onCloseOthers: (String) -> Unit,
    onBeside: (String) -> Unit,
    onShowInLibrary: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    editor: @Composable () -> Unit,
) {
    // Holds the preview under a hovering pen, which hangs down over the page.
    StylusPreviewHost {
        val settings = (LocalContext.current.applicationContext as OpeninkApp).settings
        val folio = folioLayout
        var anchor by remember(settings, folio) {
            mutableStateOf(runCatching { DockAnchor.read(JSONObject(if (folio) settings.folioTabs else settings.tabPosition)) }.getOrNull()
                ?: DockAnchor(0.5f, 0f, false))
        }
        val placement = if (edgeTheme) anchor.copy(vertical = false).onFrame() else anchor
        val visible = !LocalNoteDesign.current.hideTopBar && (tabs.size > 1 || (folio && tabs.isNotEmpty()))
        // A docked strip reserves its own row. A freely placed strip floats above the page.
        val fade = LocalStyle.current.transparency.tabs
        val inset = if (edgeTheme) StripHeight else StripHeight + 10.dp
        Box(Modifier.fillMaxSize().background(Oi.colors.bg).lightWash().padding(
            top = if (visible && placement.y == 0f) inset else 0.dp,
            bottom = if (visible && placement.y == 1f) inset else 0.dp,
        )) { editor() }
        if (visible) {
            val maxStrip = if (folio) maxWidth - (if (edgeTheme) 0.dp else 12.dp) - (if (barsPinned) 0.dp else BarButtonSize)
                else (maxWidth * 0.86f - BarButtonSize).coerceAtLeast(180.dp)
            MovableBar(
                if (edgeTheme) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp),
                placement, "Move notebook tabs",
                pinned = barsPinned, transparency = fade,
                onDrop = {
                    anchor = it.copy(vertical = false)
                    if (folio) settings.saveFolioTabs(anchor.toJson().toString()) else settings.saveTabPosition(anchor.toJson().toString())
                },
            ) {
                TabStrip(tabs, currentId, beside, onPick, onClose, onCloseOthers, onBeside, onShowInLibrary, onMove, maxStrip)
            }
        }
    }
}

private val StripHeight = 40.dp
private val MinTab = 160.dp
private val MaxTab = 232.dp
/** Once a tab holds two names. */
private val MinPairTab = 208.dp
private val MaxPairTab = 304.dp

@Composable
private fun TabStrip(
    tabs: List<NotebookMeta>,
    currentId: String,
    /** Names of what's beside them, by tab ([besideNames]). */
    beside: Map<String, String>,
    onPick: (String) -> Unit,
    onClose: (String) -> Unit,
    onCloseOthers: (String) -> Unit,
    onBeside: (String) -> Unit,
    onShowInLibrary: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    maxStrip: Dp,
) {
    val c = Oi.colors
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var adding by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.widthIn(max = maxStrip).height(StripHeight)) {
        // As wide as they fit, up to a point; many of them scroll.
        val room = maxWidth - 6.dp - StripHeight
        val tabWidth = if (folioLayout) (room / tabs.size).coerceAtLeast(if (beside.isEmpty()) 132.dp else MinPairTab) else (room / tabs.size).coerceIn(if (beside.isEmpty()) MinTab else MinPairTab, if (beside.isEmpty()) MaxTab else MaxPairTab)
        val tabPx = with(density) { tabWidth.toPx() }
        val roomPx = with(density) { room.toPx() }
        val shownPx = minOf(roomPx, tabPx * tabs.size)
        // The tab on screen is always in view.
        LaunchedEffect(currentId, tabs.size, tabPx, roomPx) {
            val left = tabs.indexOfFirst { it.id == currentId } * tabPx
            withFrameNanos { } // the row has its new width then
            if (left < scroll.value) scroll.animateScrollTo(left.toInt())
            else if (left + tabPx > scroll.value + shownPx) scroll.animateScrollTo((left + tabPx - shownPx).roundToInt())
        }
        Row(
            Modifier.align(Alignment.Center).width(tabWidth * tabs.size + StripHeight + 6.dp)
                .fillMaxHeight().padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f, fill = false).fillMaxHeight().horizontalScroll(scroll)) {
                TabRow(tabs, currentId, beside, scroll, tabPx, shownPx, onPick, onClose, onCloseOthers, onBeside, onShowInLibrary, onMove)
            }
            Box {
                Box(
                    Modifier.size(StripHeight).clip(CircleShape).clickable(role = Role.Button) { adding = true }.hoverName("Open another notebook"),
                    contentAlignment = Alignment.Center,
                ) { SymIcon(Sym.Add, size = 21.dp, tint = c.textMuted, contentDescription = "Open another notebook") }
                if (adding) NotebooksPicker(currentId, onDismiss = { adding = false }, onPick = onPick)
            }
        }
    }
}

/** The tabs themselves. Holding one lifts it: dragged, it moves; let go in its place, its menu opens. */
@Composable
private fun TabRow(
    tabs: List<NotebookMeta>,
    currentId: String,
    beside: Map<String, String>,
    scroll: ScrollState,
    tabPx: Float,
    shownPx: Float,
    onPick: (String) -> Unit,
    onClose: (String) -> Unit,
    onCloseOthers: (String) -> Unit,
    onBeside: (String) -> Unit,
    onShowInLibrary: (String) -> Unit,
    onMove: (String, Int) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var lifted by remember { mutableStateOf<String?>(null) }
    var moved by remember { mutableStateOf(false) }
    /** Left edge of the lifted tab, and the finger on it, from the row's left edge. */
    var left by remember { mutableFloatStateOf(0f) }
    var finger by remember { mutableFloatStateOf(0f) }
    var menu by remember { mutableStateOf<String?>(null) }
    val width by rememberUpdatedState(tabPx)
    val now by rememberUpdatedState(tabs)
    fun place() = (left / width).roundToInt().coerceIn(0, now.lastIndex)

    val from = tabs.indexOfFirst { it.id == lifted }
    val to = if (from >= 0) place() else -1

    // Dragged to an end of the strip: it scrolls on.
    LaunchedEffect(lifted) {
        if (lifted == null) return@LaunchedEffect
        val edge = with(density) { 36.dp.toPx() }
        val step = with(density) { 9.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val x = finger - scroll.value
            val by = if (!moved) 0f else if (x < edge) -step else if (x > shownPx - edge) step else 0f
            if (by != 0f) {
                val went = scroll.scrollBy(by)
                left += went; finger += went
            }
        }
    }

    Box(Modifier.width(with(density) { (tabPx * tabs.size).toDp() }).fillMaxHeight()) {
        tabs.forEachIndexed { i, notebook ->
            key(notebook.id) {
                val up = lifted == notebook.id
                val at = when {
                    up || from < 0 -> i
                    i in (from + 1)..to -> i - 1
                    i in to..<from -> i + 1
                    else -> i
                }
                // The others make room while one is dragged; after the drop they are already there.
                val x by animateFloatAsState(at * tabPx, if (from < 0) snap() else spring(stiffness = 700f), label = "tab")
                val index by rememberUpdatedState(i)
                Box(
                    Modifier.zIndex(if (up) 1f else 0f).graphicsLayer { translationX = if (up) left else x }
                        .width(with(density) { tabPx.toDp() }).fillMaxHeight()
                        .notebookStylusPreview(notebook, enabled = notebook.id != currentId),
                ) {
                    Tab(
                        notebook, beside[notebook.id], with(density) { tabPx.toDp() }, notebook.id == currentId, up,
                        Modifier.pointerInput(notebook.id) {
                            fun drop(commit: Boolean) {
                                if (commit && !moved) menu = notebook.id
                                if (commit && moved && place() != index) onMove(notebook.id, place())
                                lifted = null
                            }
                            detectDragGesturesAfterLongPress(
                                onDragStart = { p ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    left = index * width; finger = left + p.x; moved = false
                                    lifted = notebook.id
                                },
                                onDragEnd = { drop(true) },
                                onDragCancel = { drop(false) },
                            ) { change, by ->
                                change.consume()
                                finger += by.x
                                left += by.x
                                // A finger held still trembles: that isn't dragging yet.
                                if (kotlin.math.abs(left - index * width) > viewConfiguration.touchSlop) moved = true
                            }
                        },
                        onMenu = { menu = notebook.id },
                        onClick = { if (notebook.id != currentId) onPick(notebook.id) },
                        onClose = { onClose(notebook.id) },
                    )
                    OiMenu(menu == notebook.id, { menu = null }) {
                        val id = notebook.id
                        OiMenuItem("Close", Sym.Close, { menu = null; onClose(id) })
                        OiMenuItem("Close the others", Sym.LayersClear, { menu = null; onCloseOthers(id) })
                        if (id != currentId) OiMenuItem("Open beside this one", Sym.SplitscreenRight, { menu = null; onBeside(id) })
                        OiMenuItem("Show in library", Sym.FolderOpen, { menu = null; onShowInLibrary(id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Tab(
    notebook: NotebookMeta, beside: String?, width: Dp, current: Boolean, lifted: Boolean, drag: Modifier,
    onMenu: () -> Unit, onClick: () -> Unit, onClose: () -> Unit,
) {
    val c = Oi.colors
    val shape = if (macTheme) RoundedCornerShape(8.dp) else RoundedCornerShape(50)
    val tint = if (current) c.onPrimarySoft else c.textMuted
    Row(
        Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 4.dp)
            // The same modifiers lifted or not: another chain would end the touch that lifted it.
            .shadow(if (lifted) 8.dp else 0.dp, shape)
            .clip(shape).background(when {
                current && macTheme -> c.field
                current -> c.primarySoft
                lifted -> c.card
                else -> Color.Transparent
            })
            .then(if (zui && current) Modifier.zuiMark(shape) else Modifier)
            .semantics { selected = current; onLongClick("Menu") { onMenu(); true } }
            .clickable(role = Role.Tab, onClick = onClick)
            .then(drag)
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SymIcon(if (notebook.kind == NotebookKind.CANVAS) Sym.AllInclusive else Sym.Description, size = 16.dp, tint = if (current && macTheme) c.primary else tint, filled = current)
        @Composable
        fun Name(text: String, modifier: Modifier) = Text(
            text, style = aiText(13f, if (current) FontWeight.SemiBold else FontWeight.Medium),
            color = if (current) c.onPrimarySoft else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
        )
        // Side by side: "note 1 | note 2". The second takes half the room at most, the first the rest.
        Row(Modifier.weight(1f), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
            Name(notebook.title.ifBlank { "Untitled" }, Modifier.weight(1f, fill = false))
            if (beside != null) {
                Box(Modifier.width(1.dp).height(14.dp).background(tint))
                Name(beside, Modifier.widthIn(max = (width - 91.dp) / 2))
            }
        }
        Box(
            Modifier.fillMaxHeight().width(34.dp).clickable(role = Role.Button, onClick = onClose).hoverName("Close tab"),
            contentAlignment = Alignment.Center,
        ) { SymIcon(Sym.Close, size = 16.dp, tint = tint, contentDescription = "Close tab") }
    }
}
