package io.github.parthkinkar.openink.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import io.github.parthkinkar.openink.OpeninkApp
import io.github.parthkinkar.openink.model.TemplateGroup
import io.github.parthkinkar.openink.storage.OwnKind
import kotlin.math.abs
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.canvas.PagePainter
import io.github.parthkinkar.openink.model.PageStyle
import io.github.parthkinkar.openink.model.PageTemplate
import io.github.parthkinkar.openink.model.PaperSize
import kotlin.math.roundToInt

/** Paper colours offered in the template editor. */
internal val PaperColors = listOf(
    Color(0xFFFFFFFF) to "White",
    Color(0xFFFFFBF0) to "Ivory",
    Color(0xFFFFF9DB) to "Yellow",
    Color(0xFFEBFBEE) to "Green",
    Color(0xFFE7F5FF) to "Blue",
    Color(0xFFFFF0F6) to "Pink",
    Color(0xFFF1F3F5) to "Grey",
    Color(0xFF2B2D31) to "Charcoal",
    Color(0xFF000000) to "Black",
)

internal fun ui(size: Float, weight: FontWeight) = TextStyle(fontFamily = InterFamily, fontWeight = weight, fontSize = size.sp)

/** Line colours offered next to the automatic one. */
private val LineColors = listOf(
    Color(0xFFB8BFCC) to "Grey", Color(0xFF9DB7E8) to "Blue", Color(0xFF93CDA3) to "Green",
    Color(0xFFEE9AA0) to "Red", Color(0xFFBFA3E6) to "Purple", Color(0xFF4A4F5C) to "Dark",
)

/** Shortest and longest side of a custom page, in millimetres. */
private const val MIN_MM = 50
private const val MAX_MM = 600

/**
 * The template library: every template in sections, with a live preview and its settings (size,
 * paper and line colours, options, spacing, line width). A window over the editor or the library;
 * nothing changes until an Apply button is pressed. The settings are on the right; in a narrow
 * window (portrait, side by side) they are below.
 *
 * [forCanvas] = editing the infinite canvas: endless patterns only, no size, and a single Apply.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PageStyleEditor(
    initial: PageStyle,
    forCanvas: Boolean,
    onApply: (style: PageStyle, allPages: Boolean) -> Unit,
    /** The page shows an imported PDF page: its size and orientation come from the PDF. */
    pdfPage: Boolean = false,
    /** Replaces the "Page template" / "Canvas template" heading. */
    title: String? = null,
    /** Set = one button with this label instead of the Apply buttons (it calls [onApply] with allPages = true). */
    applyLabel: String? = null,
    onClose: () -> Unit,
) {
    val settings = (LocalContext.current.applicationContext as OpeninkApp).settings
    var style by remember { mutableStateOf(initial) }
    var mine by remember { mutableStateOf(initial.own.isNotEmpty()) }
    BackHandler(onBack = onClose)
    val c = Oi.colors
    fun apply(all: Boolean) {
        // With applyLabel it is only a choice so far (New notebook); it counts once it's created.
        if (applyLabel == null) settings.noteLookUsed(style)
        onApply(style, all)
        onClose()
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.scrim)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        val sideways = maxWidth >= 900.dp
        val width = minOf(if (sideways) 1160.dp else 760.dp, maxWidth - 48.dp)
        val height = maxHeight - 56.dp
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = c.card,
            contentColor = c.text,
            shadowElevation = 20.dp,
            border = BorderStroke(1.dp, c.outline),
            modifier = Modifier
                .size(width, height)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        title ?: if (forCanvas) "Canvas template" else "Page template",
                        style = OiType.DialogTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.width(270.dp)) { SettingsSegmented(listOf("Library", "My templates"), if (mine) 1 else 0, 13f) { mine = it == 1 } }
                    OiIconButton(Sym.Close, "Close", onClose, size = 40.dp, iconSize = 20.dp)
                }
                Divider()
                val buttons: @Composable () -> Unit = {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (forCanvas || applyLabel != null) {
                            OiButton(applyLabel ?: "Apply", { apply(true) })
                        } else {
                            OiButton("Apply to page", { apply(false) }, kind = OiButtonKind.Secondary)
                            OiButton("Apply to all", { apply(true) })
                        }
                    }
                }
                val list: @Composable (Modifier) -> Unit = { m ->
                    if (mine) OwnTemplateList(style, forCanvas, pdfPage, { style = it }, m) else TemplateList(style, forCanvas, { style = it }, m)
                }
                if (sideways) {
                    Row(Modifier.weight(1f)) {
                        list(Modifier.weight(1f).fillMaxHeight())
                        Box(Modifier.width(1.dp).fillMaxHeight().background(c.outline))
                        Column(Modifier.width(388.dp).fillMaxHeight()) {
                            // The preview stays in view while the settings under it scroll.
                            Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp)) { Preview(style, forCanvas, pdfPage) }
                            Divider()
                            Column(
                                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) { StyleSettings(style, forCanvas, pdfPage) { style = it } }
                            Divider()
                            buttons()
                        }
                    }
                } else {
                    list(Modifier.weight(1f).fillMaxWidth())
                    Divider()
                    // As high as the preview; the settings scroll, the templates get the rest.
                    Row(Modifier.fillMaxWidth().height(minOf(340.dp, height * 0.44f))) {
                        Box(Modifier.weight(0.42f).padding(start = 20.dp, top = 20.dp)) { Preview(style, forCanvas, pdfPage) }
                        Column(
                            Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) { StyleSettings(style, forCanvas, pdfPage) { style = it } }
                    }
                    Divider()
                    buttons()
                }
            }
        }
    }
}

/** All templates in their sections, favourites and the last used ones first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateList(current: PageStyle, forCanvas: Boolean, onPick: (PageStyle) -> Unit, modifier: Modifier) {
    val settings = (LocalContext.current.applicationContext as OpeninkApp).settings
    val saved by settings.state.collectAsState()
    // Picking one of these takes a background of the user's own away.
    val style = current.withoutOwn()
    // The last used ones stay where they were when the window opened.
    val recent = remember { saved.recentLooks.filter { it.own.isEmpty() } }
    val favourites = saved.favouriteTemplates
    fun fits(t: PageTemplate) = !forCanvas || t.endless
    // Tiles show the chosen colours; spacing and width stay standard, so the shapes are easy to compare.
    fun shown(t: PageTemplate) = style.copy(template = t, size = PaperSize.A4, customWidth = 0f, customHeight = 0f,
        landscape = !forCanvas && style.width > style.height, density = 5, lineWidth = 3)
    val tile: @Composable (PageTemplate, PageStyle, Boolean, () -> Unit) -> Unit = { t, look, selected, pick ->
        val favourite = t in favourites
        TemplateTile(look, t.label, selected && current.own.isEmpty(), forCanvas, onClick = pick, corner = if ((!selected || current.own.isNotEmpty()) && !favourite) null else ({
            Star(favourite) { settings.setFavouriteTemplate(t, it) }
        }))
    }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        val starred = favourites.filter(::fits)
        val used = recent.filter { fits(it.template) && it.template !in starred }.take(6)
        if (starred.isNotEmpty() || used.isNotEmpty()) {
            TemplateSection(if (starred.isEmpty()) "Recent" else if (used.isEmpty()) "Favourites" else "Favourites and recent") {
                // A template used before comes back the way it was set up; its own section has it plain.
                (starred.map { t -> recent.firstOrNull { it.template == t } ?: shown(t) } + used).forEach { look ->
                    tile(look.template, look.onSizeOf(shown(look.template)), look.template == style.template) {
                        onPick(if (recent.any { it === look }) look.onSizeOf(style) else style.copy(template = look.template))
                    }
                }
            }
        }
        TemplateGroup.entries.forEach { group ->
            val inGroup = PageTemplate.entries.filter { it.group == group && fits(it) }
            if (inGroup.isNotEmpty()) TemplateSection(group.label) {
                inGroup.forEach { t -> tile(t, shown(t), t == style.template) { onPick(style.copy(template = t)) } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TemplateSection(label: String, tiles: @Composable () -> Unit) {
    Section(label) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { tiles() }
    }
}

/** One template: its page on the `desk`, a button in the [corner], and its name. */
@Composable
internal fun TemplateTile(look: PageStyle, label: String, selected: Boolean, forCanvas: Boolean, onClick: () -> Unit, corner: (@Composable () -> Unit)?) {
    val c = Oi.colors
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.width(112.dp).clip(shape).clickable(onClickLabel = label, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(112.dp, 132.dp).clip(shape).background(if (selected) c.primarySoft else c.desk)
                .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outline, shape),
            contentAlignment = Alignment.Center,
        ) {
            StyleThumbnail(look, forCanvas, Modifier.size(92.dp, 114.dp))
            if (corner != null) Box(Modifier.align(Alignment.TopEnd)) { corner() }
        }
        Text(label, style = ui(12.5f, if (selected) FontWeight.SemiBold else FontWeight.Medium), color = if (selected) c.primary else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** On the picked template and on favourites. */
@Composable
private fun Star(favourite: Boolean, onFavourite: (Boolean) -> Unit) {
    val c = Oi.colors
    Box(Modifier.size(40.dp).clickable { onFavourite(!favourite) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(c.card), contentAlignment = Alignment.Center) {
            SymIcon(Sym.Star, size = 17.dp, tint = if (favourite) Color(0xFFF2C94C) else c.textMuted, filled = favourite,
                contentDescription = if (favourite) "Remove from favourites" else "Add to favourites")
        }
    }
}

/** New notebook: the templates used last, and a way to all of them. */
@Composable
internal fun QuickTemplates(style: PageStyle, forCanvas: Boolean, onPick: (PageStyle) -> Unit, onAll: () -> Unit) {
    val c = Oi.colors
    val app = LocalContext.current.applicationContext as OpeninkApp
    val settings = app.settings
    val own = app.templates.state.value
    // The user's own that was used last (or is chosen now), first in the row.
    val mine = if (forCanvas) null else (listOf(style) + settings.state.value.recentLooks).firstOrNull { l -> own.get(l.own)?.let(app.templates::ready) == true }
    val used = remember(forCanvas) { settings.state.value.recentLooks.filter { it.own.isEmpty() && (!forCanvas || it.template.endless) } }
    val templates = remember(forCanvas) {
        val usual = settings.state.value.favouriteTemplates + listOf(PageTemplate.RULED, PageTemplate.GRID, PageTemplate.BLANK, PageTemplate.DOTTED)
        (used.map { it.template } + usual.filter { !forCanvas || it.endless }).distinct().take(4)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mine != null) QuickTile(own.get(mine.own)!!.name, style.own == mine.own, Modifier.weight(1f), { onPick(mine) }) {
            StyleThumbnail(mine, false, Modifier.size(48.dp, 54.dp))
        }
        templates.take(if (mine != null) 3 else 4).forEach { t ->
            // As it was set up last time; one that wasn't used yet takes the colours chosen now.
            val selected = t == style.template && style.own.isEmpty()
            val look = if (selected) style else used.firstOrNull { it.template == t } ?: style.withoutOwn().copy(template = t)
            QuickTile(t.label, selected, Modifier.weight(1f), { onPick(look.onSizeOf(style.withoutOwn())) }) {
                StyleThumbnail(look.copy(density = 1, lineWidth = 3), forCanvas, Modifier.size(48.dp, 54.dp)) // far apart: this small, a grid would be one grey block
            }
        }
        QuickTile("All templates", false, Modifier.weight(1f), onAll) { SymIcon(Sym.GridView, size = 24.dp, tint = c.primary) }
    }
}

@Composable
private fun QuickTile(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, picture: @Composable () -> Unit) {
    val c = Oi.colors
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.fillMaxWidth().height(66.dp).clip(shape).background(if (selected) c.primarySoft else c.desk)
                .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outline, shape),
            contentAlignment = Alignment.Center,
        ) { picture() }
        Text(label, style = ui(11.5f, if (selected) FontWeight.SemiBold else FontWeight.Medium), color = if (selected) c.primary else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Everything that can be set for [style]'s template. */
@Composable
private fun StyleSettings(style: PageStyle, forCanvas: Boolean, pdfPage: Boolean, onChange: (PageStyle) -> Unit) {
    val c = Oi.colors
    if (style.own.isNotEmpty()) {
        val t = (LocalContext.current.applicationContext as OpeninkApp).templates.state.collectAsState().value.get(style.own)
        SizeCard(Sym.Straighten, "Size from your template", "%d × %d mm. A template with a picture or page keeps its size.".format(mm(style.width), mm(style.height)))
        // Only a PDF can be see-through.
        if (t?.kind == OwnKind.PDF) ColorRow("Paper colour", style.paperArgb, PaperColors, automatic = null) { onChange(style.copy(paperArgb = it)) }
        return
    }
    if (pdfPage) SizeCard(Sym.PictureAsPdf, "Size locked to PDF page", "From the PDF: %d × %d mm. PDF pages keep their size; colour and pattern still apply.".format(mm(style.width), mm(style.height)))
    else if (!forCanvas) SizeSettings(style, onChange)

    ColorRow("Paper colour", style.paperArgb, PaperColors, automatic = null) { onChange(style.copy(paperArgb = it)) }
    val template = style.template
    if (template != PageTemplate.BLANK) {
        ColorRow("Line colour", style.lineArgb, LineColors, automatic = Color(PagePainter.mainColor(style.copy(lineArgb = 0)))) { onChange(style.copy(lineArgb = it)) }
    }
    if (template.hasAccent) {
        ColorRow("Accent colour", style.accentArgb, LineColors, automatic = Color(PagePainter.accentColor(style.copy(accentArgb = 0)))) { onChange(style.copy(accentArgb = it)) }
    }
    if (template.hasFill) Section("In the columns") {
        val fills = PageTemplate.entries.filter { it.group == TemplateGroup.BASIC }
        SettingsSegmented(fills.map { if (it == PageTemplate.RULED) "Lines" else if (it == PageTemplate.DOTTED) "Dots" else it.label }, fills.indexOf(style.fill), 13f) {
            onChange(style.copy(fill = fills[it]))
        }
    }
    if (template == PageTemplate.CORNELL) Section("Narrow column") {
        SettingsSegmented(listOf("Left", "Right"), if (style.mirrored) 1 else 0, 13f) { onChange(style.copy(mirrored = it == 1)) }
    }
    if (template.hasWeek) Section("Week starts on") {
        SettingsSegmented(listOf("Monday", "Sunday"), if (style.mondayFirst) 0 else 1, 13f) { onChange(style.copy(mondayFirst = it == 0)) }
    }
    if (template != PageTemplate.BLANK) Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.bg).border(1.dp, c.outline, RoundedCornerShape(16.dp)),
    ) {
        if (template.hasSpacing && !(template.hasFill && style.fill == PageTemplate.BLANK)) {
            SliderRow(
                title = "Line density", hint = "How close together the lines or dots are",
                low = "Sparse", high = "Dense", value = style.density,
                padding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            ) { onChange(style.copy(density = it)) }
            Divider()
        }
        SliderRow(
            title = "Line width", hint = "How bold the lines or dots are",
            low = "Thin", high = "Bold", value = style.lineWidth,
            padding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
        ) { onChange(style.copy(lineWidth = it)) }
    }
}

/** Paper size (A3 … Letter, the screen's shape, or any size in millimetres) and which way round it is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SizeSettings(style: PageStyle, onChange: (PageStyle) -> Unit) {
    val c = Oi.colors
    val view = LocalView.current.rootView
    val sideways = style.width > style.height
    // The screen's shape, as wide (or high) as an A4 sheet's short side.
    val short = PaperSize.A4.width
    val long = short * maxOf(view.width, view.height) / minOf(view.width, view.height).coerceAtLeast(1)
    fun custom(w: Float, h: Float) = style.copy(size = PaperSize.CUSTOM, landscape = false, customWidth = w, customHeight = h)
    val isScreen = style.size == PaperSize.CUSTOM && abs(minOf(style.width, style.height) - short) < 1 && abs(maxOf(style.width, style.height) - long) < 1
    // Custom stays picked while its sliders pass a size that has its own name.
    var customPicked by remember { mutableStateOf(false) }
    val isCustom = style.size == PaperSize.CUSTOM && (customPicked || !isScreen)
    Section("Paper size") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperSize.entries.filter { it != PaperSize.CUSTOM }.forEach { size ->
                SizeChip(size.label, style.size == size && !style.hasCustomSize) {
                    onChange(style.copy(size = size, landscape = sideways, customWidth = 0f, customHeight = 0f))
                }
            }
            SizeChip("Fit screen", isScreen && !isCustom) {
                customPicked = false
                onChange(if (sideways) custom(long, short) else custom(short, long))
            }
            SizeChip("Custom", isCustom) {
                customPicked = true
                onChange(custom(style.width, style.height))
            }
        }
        if (isCustom) Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.bg).border(1.dp, c.outline, RoundedCornerShape(16.dp)),
        ) {
            MmRow("Width", style.width) { onChange(custom(it, style.height)) }
            Divider()
            MmRow("Height", style.height) { onChange(custom(style.width, it)) }
        }
        SettingsSegmented(listOf("Portrait", "Landscape"), if (sideways) 1 else 0, 13f) {
            val turn = (it == 1) != sideways
            onChange(
                when {
                    !turn -> style
                    style.size == PaperSize.CUSTOM -> custom(style.height, style.width)
                    else -> style.copy(landscape = it == 1, customWidth = 0f, customHeight = 0f)
                },
            )
        }
    }
}

@Composable
private fun SizeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Oi.colors
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.height(36.dp).clip(shape).background(if (selected) c.primarySoft else c.field)
            .then(if (selected) Modifier.border(1.dp, c.primary, shape) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = ui(13f, if (selected) FontWeight.SemiBold else FontWeight.Medium), color = if (selected) c.onPrimarySoft else c.textMuted) }
}

/** One side of a custom page: a slider in whole millimetres, − and + for the last ones. */
@Composable
private fun MmRow(title: String, pt: Float, onChange: (Float) -> Unit) {
    val c = Oi.colors
    val value = mm(pt)
    fun set(v: Int) = onChange(v.coerceIn(MIN_MM, MAX_MM) / 25.4f * 72f)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = ui(14.5f, FontWeight.SemiBold), color = c.text, modifier = Modifier.weight(1f))
            Text("$value mm", style = ui(12.5f, FontWeight.SemiBold), color = c.textMuted)
        }
        StepSlider(
            fraction = ((value - MIN_MM).toFloat() / (MAX_MM - MIN_MM)).coerceIn(0f, 1f),
            onChange = { set((MIN_MM + it * (MAX_MM - MIN_MM)).roundToInt()) },
            onMinus = { set(value - 1) }, onPlus = { set(value + 1) },
            minusEnabled = value > MIN_MM, plusEnabled = value < MAX_MM,
        )
    }
}

/** A row of colours with the wheel at its end. [automatic] = first an "A" for "automatic" (0). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(label: String, argb: Int, presets: List<Pair<Color, String>>, automatic: Color?, onPick: (Int) -> Unit) {
    val c = Oi.colors
    var picking by remember { mutableStateOf(false) }
    val auto = automatic != null && argb == 0
    val current = if (auto) automatic else Color(argb)
    val preset = presets.firstOrNull { it.first.toArgb() == argb }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label.uppercase(), style = OiType.Caps, color = c.primary, modifier = Modifier.weight(1f))
            Text(if (auto) "Automatic" else preset?.second ?: "Custom colour", style = ui(12.5f, FontWeight.Medium), color = c.textMuted)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (automatic != null) Box(
                Modifier.size(34.dp).clip(CircleShape).background(c.field)
                    .border(if (auto) 2.5.dp else 1.dp, if (auto) c.primary else c.outline, CircleShape).clickable(onClickLabel = "Automatic") { onPick(0) },
                contentAlignment = Alignment.Center,
            ) { Text("A", style = ui(14f, FontWeight.Bold), color = c.text) }
            presets.forEach { (color, name) -> Swatch(color, name, argb == color.toArgb()) { onPick(color.toArgb()) } }
            ColorWheelButton(current, custom = !auto && preset == null, size = 34.dp, ring = 27.dp) { picking = true }
        }
    }
    if (picking) ColorPickerDialog(initial = current.copy(alpha = 1f), title = label, onPick = { onPick(it.toArgb()) }, onDismiss = { picking = false })
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Oi.colors.outline))

@Composable
private fun Section(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label.uppercase(), style = OiType.Caps, color = Oi.colors.primary)
        content()
    }
}

@Composable
private fun SizeCard(sym: String, title: String, text: String) {
    val c = Oi.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.bg).border(1.dp, c.outline, shape).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SymIcon(sym, size = 20.dp, tint = c.primary)
            Text(title, style = ui(15f, FontWeight.SemiBold), color = c.text)
        }
        Text(
            text,
            style = ui(13f, FontWeight.Normal), color = c.textMuted,
        )
    }
}

@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    val c = Oi.colors
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) c.primary else c.outline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) SymIcon(Sym.Check, size = 18.dp, tint = if (color.luminanceIsDark()) Color.White else Color(0xFF14151A), contentDescription = name)
    }
}

/** "Line density 5", a hint, − slider +, and the two end labels. 1–10 in whole steps. */
@Composable
private fun SliderRow(title: String, hint: String, low: String, high: String, value: Int, padding: PaddingValues, onChange: (Int) -> Unit) {
    val c = Oi.colors
    Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = ui(14.5f, FontWeight.SemiBold), color = c.text)
                Text(hint, style = ui(12f, FontWeight.Normal), color = c.textMuted)
            }
            Box(
                Modifier.height(26.dp).clip(RoundedCornerShape(13.dp)).background(c.field).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text("$value", style = ui(12.5f, FontWeight.SemiBold), color = c.text) }
        }
        StepSlider(
            fraction = (value - 1) / 9f,
            onChange = { onChange((1 + it * 9).roundToInt().coerceIn(1, 10)) },
            onMinus = { onChange((value - 1).coerceAtLeast(1)) },
            onPlus = { onChange((value + 1).coerceAtMost(10)) },
            minusEnabled = value > 1, plusEnabled = value < 10, steps = 8,
            minusLabel = low, plusLabel = high,
        )
        Row {
            Text(low, style = ui(11.5f, FontWeight.Medium), color = c.textFaint, modifier = Modifier.weight(1f))
            Text(high, style = ui(11.5f, FontWeight.Medium), color = c.textFaint)
        }
    }
}

private fun mm(pt: Float) = (pt / 72f * 25.4f).roundToInt()

/**
 * Live preview on the `desk`. Pages are drawn at their relative size (A3 big, A7 small) so the size
 * choice is visible, with a badge naming the size; the canvas shows a patch of its pattern.
 */
@Composable
private fun Preview(style: PageStyle, forCanvas: Boolean, pdfPage: Boolean) {
    val c = Oi.colors
    val shape = RoundedCornerShape(if (forCanvas) 14.dp else 16.dp)
    val outline = c.outline.toArgb()
    val picture = ownPicture(style)
    Box(
        Modifier.fillMaxWidth().height(if (forCanvas) 162.dp else 300.dp).clip(shape).background(c.desk).border(1.dp, c.outline, shape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w: Float
            val h: Float
            val scale: Float
            if (forCanvas) {
                // A 240 × 132 dp patch showing about 510 × 280 pt of canvas.
                scale = 132.dp.toPx() / 280f
                w = 240.dp.toPx() / scale
                h = 280f
            } else {
                w = style.width
                h = style.height
                // An A3 sheet's long side fits the preview (either way round); smaller sizes shrink proportionally.
                // Custom sizes can be larger still: those just fit.
                val room = minOf(size.height, size.width) - 16.dp.toPx()
                scale = minOf(room / PaperSize.A3.height, room / maxOf(w, h))
            }
            val left = (size.width - w * scale) / 2
            val top = (size.height - h * scale) / 2
            val radius = (if (forCanvas) 6.dp else 4.dp).toPx()
            drawIntoCanvas { cv ->
                val native = cv.nativeCanvas
                val rect = android.graphics.RectF(left, top, left + w * scale, top + h * scale)
                if (!forCanvas) {
                    native.drawRoundRect(rect, radius, radius, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = style.paperArgb
                        setShadowLayer(8.dp.toPx(), 0f, 6.dp.toPx(), 0x40000000)
                    })
                }
                native.save()
                native.clipPath(android.graphics.Path().apply { addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) })
                native.translate(left, top)
                native.scale(scale, scale)
                native.drawColor(style.paperArgb)
                if (forCanvas) {
                    PagePainter.drawPattern(native, style, android.graphics.RectF(0f, 0f, w, h), scale)
                } else {
                    PagePainter.drawPaper(native, style, pxPerPt = scale, background = pictureBackground(picture, style))
                }
                native.restore()
                native.drawRoundRect(rect, radius, radius, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = android.graphics.Paint.Style.STROKE
                    color = outline
                    strokeWidth = 1.dp.toPx()
                })
            }
        }
        val badge = Modifier.align(Alignment.BottomStart).padding(10.dp).height(26.dp).clip(RoundedCornerShape(13.dp))
        if (forCanvas) {
            Row(
                badge.background(c.primarySoft).padding(start = 8.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                SymIcon(Sym.AllInclusive, size = 14.dp, tint = c.onPrimarySoft)
                Text(
                    "Infinite canvas · ${paperColorName(style.paperArgb).removeSuffix(" colour")} · ${style.template.label}",
                    style = ui(11.5f, FontWeight.SemiBold), color = c.onPrimarySoft, maxLines = 1,
                )
            }
        } else {
            val name = when {
                pdfPage -> "PDF page"
                style.own.isNotEmpty() -> "My template"
                else -> style.sizeLabel
            }
            Box(
                badge.background(c.card).border(1.dp, c.outline, RoundedCornerShape(13.dp)).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$name · ${mm(style.width)} × ${mm(style.height)} mm", style = ui(11.5f, FontWeight.SemiBold), color = c.textMuted, maxLines = 1)
            }
        }
    }
}

/** A small picture of [style] that fits its box (pages keep their shape; the canvas fills the box). */
@Composable
fun StyleThumbnail(style: PageStyle, forCanvas: Boolean, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline.toArgb()
    val picture = ownPicture(style)
    Canvas(modifier) {
        val w = if (forCanvas) 300f else style.width
        val h = if (forCanvas) 300f * size.height / size.width else style.height
        val scale = minOf(size.width / w, size.height / h)
        val left = (size.width - w * scale) / 2
        val top = (size.height - h * scale) / 2
        drawIntoCanvas { c ->
            val native = c.nativeCanvas
            native.save()
            native.translate(left, top)
            native.scale(scale, scale)
            native.clipRect(0f, 0f, w, h)
            native.drawColor(style.paperArgb)
            if (forCanvas) {
                PagePainter.drawPattern(native, style, android.graphics.RectF(0f, 0f, w, h), scale)
            } else {
                PagePainter.drawPaper(native, style, pxPerPt = scale, background = pictureBackground(picture, style))
            }
            native.restore()
            native.drawRect(left, top, left + w * scale, top + h * scale, android.graphics.Paint().apply {
                this.style = android.graphics.Paint.Style.STROKE
                color = outline
                strokeWidth = 1.5f
            })
        }
    }
}

/** "White", "Charcoal", … for a preset paper colour, "Custom colour" otherwise. */
fun paperColorName(argb: Int): String = PaperColors.firstOrNull { it.first.toArgb() == argb }?.second ?: "Custom colour"

private fun Color.luminanceIsDark(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f
