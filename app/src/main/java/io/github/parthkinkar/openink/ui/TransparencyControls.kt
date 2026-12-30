package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.settings.AppSettings
import io.github.parthkinkar.openink.settings.ThemeStyle
import io.github.parthkinkar.openink.settings.Transparency
import kotlin.math.roundToInt

@Composable
internal fun TransparencyControls(settings: AppSettings, change: (ThemeStyle) -> Unit) {
    val style = settings.themeStyle
    val values = style.transparency
    val c = Oi.colors
    val bar = if (edgeTheme) c.sidebar else c.card
    fun save(value: Transparency) = change(style.copy(transparency = value))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSectionLabel("Transparency", "0% is solid. Higher values show more of the background.") {
            Text("Reset", color = if (values == Transparency()) c.textFaint else c.primary,
                style = OiType.Button, modifier = Modifier
                    .clickable(enabled = values != Transparency()) { save(Transparency()) }
                    .padding(horizontal = 8.dp, vertical = 10.dp))
        }
        SettingsGroup {
            TransparencyRow("Pen and tool bars", Sym.InkPen, bar, values.tools) { save(values.copy(tools = it)) }
            SettingsInsetRule()
            TransparencyRow("Editor controls", Sym.Tune, bar, values.controls) { save(values.copy(controls = it)) }
            SettingsInsetRule()
            TransparencyRow("Notebook tabs", Sym.MenuBook, bar, values.tabs) { save(values.copy(tabs = it)) }
            SettingsInsetRule()
            TransparencyRow("Sidebars and edge panels", Sym.LeftPanelOpen, c.sidebar, values.panels) { save(values.copy(panels = it)) }
            SettingsInsetRule()
            TransparencyRow("Library and settings cards", Sym.GridView, c.card, values.cards) { save(values.copy(cards = it)) }
        }
    }
}

@Composable
private fun TransparencyRow(label: String, icon: String, fill: Color, value: Int, save: (Int) -> Unit) {
    val c = Oi.colors
    // Preview each movement locally, then write a single value when the gesture finishes.
    var preview by remember(LocalThemeMode.current, value) { mutableIntStateOf(value) }
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(c.field)
            .drawBehind {
                val tile = size.width / 6
                for (y in 0..5) for (x in 0..5) {
                    if ((x + y) % 2 == 0) drawRect(c.primary.copy(alpha = .35f),
                        Offset(x * tile, y * tile), Size(tile, tile))
                }
            }.background(fill.translucent(preview)), contentAlignment = Alignment.Center) {
            SymIcon(icon, size = 21.dp, tint = c.text)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = OiType.Label, color = c.text, modifier = Modifier.weight(1f))
                Text("$preview%", style = OiType.Count, color = c.textMuted)
            }
            Slider(
                value = preview.toFloat(), valueRange = 0f..100f,
                onValueChange = { preview = it.roundToInt() },
                onValueChangeFinished = { if (preview != value) save(preview) },
                colors = SliderDefaults.colors(thumbColor = c.primary, activeTrackColor = c.primary, inactiveTrackColor = c.outline),
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = "$label transparency"
                    stateDescription = "$preview%"
                },
            )
        }
    }
}
