package io.github.parthkinkar.openink.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt
import org.json.JSONObject
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.parthkinkar.openink.R
import io.github.parthkinkar.openink.settings.AppSettings
import io.github.parthkinkar.openink.settings.PenBatteryAlignment
import io.github.parthkinkar.openink.settings.PenBatteryStyle
import io.github.parthkinkar.openink.settings.SettingsRepository

internal const val PenBatteryHint = "Tap the battery on Home or in a notebook for details. Drag it in a notebook when floating bars are unpinned."
private const val PEN_STATUS = "lenovo.intent.action.PEN_BATTERY_CHANGED"

// Lenovo's retained status can include a previous level after disconnecting.
internal fun connectedPenLevel(connection: Int, level: Int): Int? =
    level.takeIf { connection == 2 && it in 0..100 }

internal fun PenBatteryAlignment.anchor(bottom: Boolean): Alignment = when (this) {
    PenBatteryAlignment.LEFT -> if (bottom) Alignment.BottomStart else Alignment.TopStart
    PenBatteryAlignment.CENTER -> if (bottom) Alignment.BottomCenter else Alignment.TopCenter
    PenBatteryAlignment.RIGHT -> if (bottom) Alignment.BottomEnd else Alignment.TopEnd
}

@Composable
internal fun PenBatteryControls(settings: AppSettings, repo: SettingsRepository) {
    val alignment = settings.penBatteryAlignment
    val bottom = settings.penBatteryBottom
    val style = settings.penBatteryStyle
    val pen = rememberPen()
    val percent = pen?.level
    val dock = batteryDock(settings.penBatteryDock)
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
        .height(94.dp).background(Oi.colors.bg, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        .padding(8.dp)) {
        val location = if (dock == null) alignment.anchor(bottom)
            else androidx.compose.ui.BiasAbsoluteAlignment(dock.x * 2 - 1, dock.y * 2 - 1)
        BatteryBadge(style, pen, Modifier.align(location))
    }
    if (dock != null) OiButton("Reset battery position", { repo.setPenBatteryDock(null) },
        modifier = Modifier.padding(horizontal = 20.dp), kind = OiButtonKind.Text)
    SettingsSegmentedRow("Battery position", listOf("Top", "Bottom"), if (bottom) 1 else 0) {
        repo.setPenBatteryBottom(it == 1)
    }
    SettingsSegmentedRow("Alignment", PenBatteryAlignment.entries.map { it.label }, alignment.ordinal) {
        repo.setPenBatteryAlignment(PenBatteryAlignment.entries[it])
    }
    SettingsSegmentedRow("Battery display", PenBatteryStyle.entries.map { it.label }, style.ordinal,
        hint = if (percent == null) "Waiting for a pen reading. The indicator stays hidden until one arrives." else null) {
        repo.setPenBatteryStyle(PenBatteryStyle.entries[it])
    }
}

internal data class ConnectedPen(val level: Int, val moto: Boolean)

internal fun connectedPen(connection: Int, level: Int, name: String?): ConnectedPen? =
    connectedPenLevel(connection, level)?.let { ConnectedPen(it, name?.trim().equals("moto pen pro", ignoreCase = true)) }

@Composable
private fun rememberPen(): ConnectedPen? {
    val context = LocalContext.current
    var pen by remember(context) { mutableStateOf<ConnectedPen?>(null) }
    LifecycleResumeEffect(context) {
        // Keep only the charge and model match, never the address or serial number.
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != PEN_STATUS) return
                pen = runCatching {
                    connectedPen(intent.getIntExtra("connected", -1), intent.getIntExtra("level", -1),
                        intent.getStringExtra("name"))
                }.getOrNull()
            }
        }
        val registered = try {
            // Android delivers the sticky value immediately, then any changes.
            ContextCompat.registerReceiver(context, receiver, IntentFilter(PEN_STATUS), ContextCompat.RECEIVER_EXPORTED)
            true
        } catch (_: SecurityException) {
            false
        }
        onPauseOrDispose {
            if (registered) context.unregisterReceiver(receiver)
            pen = null
        }
    }
    return pen
}

internal fun batteryDock(raw: String?): DockAnchor? =
    raw?.let { runCatching { DockAnchor.read(JSONObject(it)) }.getOrNull() }

@Composable
internal fun PenBatteryIndicator(
    settings: AppSettings, repo: SettingsRepository, edge: Dp, left: Dp, right: Dp,
) {
    val pen = rememberPen() ?: return
    val framed = edgeTheme
    val margin = if (framed) 0.dp else 4.dp
    val dock = batteryDock(settings.penBatteryDock)?.let { if (framed) it.closestBorder() else it }
    var open by remember(pen.moto) { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(margin), contentAlignment = AbsoluteAlignment.TopLeft) {
        var size by remember { mutableStateOf(IntSize.Zero) }
        val travel = IntSize((constraints.maxWidth - size.width).coerceAtLeast(0),
            (constraints.maxHeight - size.height).coerceAtLeast(0))
        val w = travel.width.toFloat()
        val h = travel.height.toFloat()
        val origin = with(androidx.compose.ui.platform.LocalDensity.current) {
            val x = dock?.let { it.x * w } ?: when (settings.penBatteryAlignment) {
                PenBatteryAlignment.LEFT -> (left - margin).toPx()
                PenBatteryAlignment.CENTER -> w / 2
                PenBatteryAlignment.RIGHT -> w - (right - margin).toPx()
            }
            val gap = (edge - margin).toPx()
            val y = dock?.let { it.y * h } ?: if (settings.penBatteryBottom) h - gap else gap
            Offset(x.coerceIn(0f, w), y.coerceIn(0f, h))
        }
        var dragging by remember(origin, travel, settings.barsPinned) { mutableStateOf<Offset?>(null) }
        val move = if (settings.barsPinned) Modifier else Modifier.pointerInput(origin, travel) {
            detectDragGestures(
                onDragCancel = { dragging = null },
                onDragEnd = {
                    dragging?.let {
                        val start = DockAnchor(origin.x / maxOf(1f, w), origin.y / maxOf(1f, h))
                        val saved = start.drop(it, travel, 14.dp.toPx()).copy(vertical = false)
                        repo.setPenBatteryDock(saved.toJson().toString())
                    }
                    dragging = null
                }
            ) { change, delta ->
                change.consume()
                val next = (dragging ?: origin) + delta
                dragging = Offset(next.x.coerceIn(0f, w), next.y.coerceIn(0f, h))
            }
        }
        val attachment = if (!framed || dragging != null) null else dock?.frameEdge() ?: when {
            origin.x == 0f && origin.y == 0f -> FrameEdge.TopLeft
            origin.x == w && origin.y == 0f -> FrameEdge.TopRight
            origin.x == 0f && origin.y == h -> FrameEdge.BottomLeft
            origin.x == w && origin.y == h -> FrameEdge.BottomRight
            origin.x == 0f -> FrameEdge.Left
            origin.x == w -> FrameEdge.Right
            settings.penBatteryBottom -> FrameEdge.Bottom
            else -> FrameEdge.Top
        }
        Box(Modifier.absoluteOffset {
            val p = dragging ?: origin
            IntOffset(p.x.roundToInt(), p.y.roundToInt())
        }.onSizeChanged { size = it }.then(move).then(if (attachment == null) Modifier.clip(CircleShape) else Modifier)
            .clickable(onClickLabel = "Pen details") { open = true }) {
            BatteryBadge(settings.penBatteryStyle, pen, Modifier, attachment)
            PenDetails(pen, open) { open = false }
        }
    }
}

// Trim only the transparent margins at draw time and filter down to the screen density.
@Composable
private fun PenImage(resource: Int, origin: IntOffset, extent: IntSize, modifier: Modifier, label: String?) {
    val image = ImageBitmap.imageResource(resource)
    val painter = remember(image, origin, extent) {
        BitmapPainter(image, origin, extent, filterQuality = FilterQuality.High)
    }
    Image(painter, contentDescription = label, modifier = modifier)
}

@Composable
private fun PenIcon(moto: Boolean) {
    if (!moto) {
        SymIcon(Sym.InkPen, size = 20.dp, tint = Oi.colors.primary)
        return
    }
    // The photo ends mid-barrel. Fade only the barrel into the actual surface,
    // so there is no flat cut or colour seam on translucent or light themes.
    val tip = Modifier.size(15.dp, 32.dp)
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val mask = Brush.verticalGradient(
                0f to Color.Black, .68f to Color.Black,
                .78f to Color.Black.copy(alpha = .88f),
                .92f to Color.Black.copy(alpha = .14f), 1f to Color.Transparent,
            )
            onDrawWithContent {
                drawContent()
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
        }
    PenImage(R.drawable.moto_pen_tip, IntOffset(103, 16), IntSize(164, 354), tip, null)
}

@Composable
internal fun HomePenBattery() {
    val pen = rememberPen() ?: return
    val c = Oi.colors
    var open by remember(pen.moto) { mutableStateOf(false) }
    Box {
        OiPill({ open = !open }, padding = PaddingValues(start = 15.dp, end = 14.dp)) {
            PenIcon(pen.moto)
            Text("${pen.level}%", style = OiType.LabelStrong, color = c.text,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "Pen battery ${pen.level} percent" })
        }
        PenDetails(pen, open) { open = false }
    }
}

@Composable
private fun PenDetails(pen: ConnectedPen, open: Boolean, dismiss: () -> Unit) {
    val c = Oi.colors
    val name = if (pen.moto) "Moto Pen Pro" else "Connected pen"
    OiMenu(open, dismiss, width = 320.dp) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = OiType.Section, color = c.text, modifier = Modifier.weight(1f))
                Text("${pen.level}%", style = OiType.Section, color = c.primary)
            }
            if (pen.moto) {
                PenImage(R.drawable.moto_pen_pro, IntOffset(0, 82), IntSize(600, 48),
                    Modifier.fillMaxWidth().aspectRatio(600f / 48f), name)
            }
            Box(Modifier.fillMaxWidth().height(6.dp).background(c.field, CircleShape)) {
                if (pen.level > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(pen.level / 100f)
                    .background(c.primary, CircleShape))
            }
        }
    }
}

@Composable
private fun BatteryBadge(style: PenBatteryStyle, pen: ConnectedPen?, modifier: Modifier, frame: FrameEdge? = null) {
    val percent = pen?.level
    val c = Oi.colors
    Row(modifier.clearAndSetSemantics {
        contentDescription = if (percent == null) "Pen battery unavailable" else "Pen battery $percent percent"
    }
        .then(if (frame != null) Modifier.frameSurface(frame, c.sidebar.translucent(LocalStyle.current.transparency.tools))
            else Modifier.background(c.card.translucent(LocalStyle.current.transparency.tools), CircleShape))
        .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (style == PenBatteryStyle.PEN) PenIcon(pen?.moto ?: true)
        if (style == PenBatteryStyle.GAUGE || style == PenBatteryStyle.BOTH) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(21.dp, 12.dp).border(1.5.dp, c.textMuted, androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).padding(3.dp)) {
                    if (percent != null && percent > 0) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(percent / 100f).background(c.primary))
                    }
                }
                Spacer(Modifier.padding(start = 1.dp).size(2.dp, 5.dp).background(c.textMuted, CircleShape))
            }
        }
        if (style != PenBatteryStyle.GAUGE) {
            Text(if (percent == null) "—" else "$percent%", style = OiType.Meta, color = c.text)
        }
    }
}
