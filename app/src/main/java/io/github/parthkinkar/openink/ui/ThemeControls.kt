package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.settings.AppSettings
import io.github.parthkinkar.openink.settings.ThemeMode
import io.github.parthkinkar.openink.settings.ThemeStyle
import io.github.parthkinkar.openink.settings.BackgroundMotion
import io.github.parthkinkar.openink.settings.BackgroundEffect
import io.github.parthkinkar.openink.settings.ShapeMix

private val accents = listOf(
    "Cornflower" to Color(0xFF86AEEC), "Sea glass" to Color(0xFF65BAAC),
    "Olive" to Color(0xFFADB979), "Ochre" to Color(0xFFE2AE5E),
    "Terracotta" to Color(0xFFDD8569), "Rose" to Color(0xFFD789A5),
    "Iris" to Color(0xFFA79ADE),
)

private val backgrounds = listOf(
    "Black" to Color.Black, "Graphite" to Color(0xFF191919), "Pine" to Color(0xFF10291F),
    "Cocoa" to Color(0xFF30221C), "Wine" to Color(0xFF331B27), "Plum" to Color(0xFF281D35),
    "Sand" to Color(0xFFF4E8D1), "Mist" to Color(0xFFE2EEE7),
)

@Composable
private fun ColourRow(
    title: String, value: Int?, fallback: Color, palette: List<Pair<String, Color>> = accents,
    onChange: (Int?) -> Unit,
) {
    val c = Oi.colors
    val accent = value?.let { Color(it) }
    var picking by remember(LocalThemeMode.current, title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = OiType.Label, color = c.text, modifier = Modifier.weight(1f))
            Text(if (accent == null) "Default" else "#%06X".format(accent.toArgb() and 0xffffff),
                style = OiType.Meta, color = c.primary,
                modifier = Modifier.clickable { picking = true }.padding(vertical = 8.dp))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((name, swatch) in listOf("Default" to null) + palette) {
                val selected = accent == swatch
                val fill = swatch ?: c.field
                Box(Modifier.size(44.dp).clip(CircleShape)
                    .selectable(selected, role = Role.RadioButton, onClick = { onChange(swatch?.toArgb()) })
                    .semantics { contentDescription = "$title, $name" },
                    contentAlignment = Alignment.Center) {
                    if (selected) Box(Modifier.size(40.dp).border(1.5.dp, c.text, CircleShape))
                    Box(Modifier.size(31.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                        if (swatch == null) SymIcon(Sym.RestartAlt, size = 18.dp, tint = c.textMuted)
                        else if (selected) SymIcon(Sym.Check, size = 18.dp,
                            tint = if (fill.luminance() > .179f) Color.Black else Color.White)
                    }
                }
            }
            ColorWheelButton(accent ?: fallback, custom = accent != null && palette.none { it.second == accent },
                size = 44.dp, ring = 31.dp) { picking = true }
        }
    }
    if (picking) ColorPickerDialog(initial = accent ?: fallback, title = title,
        onPick = { onChange(it.toArgb()) }, onDismiss = { picking = false })
}

@Composable
internal fun ThemeControls(settings: AppSettings, change: (ThemeStyle) -> Unit) {
    val c = Oi.colors
    val mode = settings.theme
    val style = settings.themeStyle
    val pure = settings.pureBlack && isDarkUi(mode) && mode != ThemeMode.EDGE
    ColourRow("Background colour", style.backgroundColor, c.bg, backgrounds) {
        change(style.copy(backgroundColor = it))
    }
    SettingsInsetRule()
    ColourRow("Button colour", style.buttonColor, c.button) { change(style.copy(buttonColor = it)) }
    SettingsInsetRule()
    ColourRow("Accent colour", style.accent, c.primary) { change(style.copy(accent = it)) }
    if (style.accent != null && Color(style.accent) != c.primary) {
        Text("Accent adjusted for readability.", style = OiType.Meta, color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
    }
    SettingsInsetRule()
    SettingsSegmentedRow("Surface tone", listOf("Original", "Linen", "Slate"), style.tone) {
        change(style.copy(tone = it))
    }
    SettingsInsetRule()
    SettingsSegmentedRow("Gradient intensity", listOf("Plain", "Soft", "Deep"), style.backgroundFor(mode),
        enabled = !pure, hint = if (pure) "Turn off Pure black below to show gradients." else null) {
        change(style.copy(backdrop = it, motion = if (it == 0) BackgroundMotion.STILL else style.motion,
            everywhere = it != 0 && style.everywhere))
    }
    SettingsInsetRule()
    val lit = style.backgroundFor(mode) != 0 && !pure
    if (lit || style.effect != BackgroundEffect.NONE) {
        val light = LocalLight.current
        ColourRow("Gradient start", style.gradientStart, light?.first?.copy(alpha = 1f) ?: c.primary) {
            change(style.copy(gradientStart = it))
        }
        ColourRow("Gradient end", style.gradientEnd, light?.second?.copy(alpha = 1f) ?: c.textMuted) {
            change(style.copy(gradientEnd = it))
        }
    }
    SettingsSegmentedRow("Background motion", BackgroundMotion.entries.map { it.label },
        style.motion.ordinal, enabled = !pure) {
        val motion = BackgroundMotion.entries[it]
        change(style.copy(motion = motion,
            backdrop = if (!lit && motion != BackgroundMotion.STILL) 1 else style.backdrop))
    }
    SettingsInsetRule()
    SettingsSegmentedRow("Background effect", BackgroundEffect.entries.map { it.label }, style.effect.ordinal) {
        change(style.copy(effect = BackgroundEffect.entries[it]))
    }
    if (style.effect == BackgroundEffect.SHAPES) {
        SettingsSegmentedRow("Shapes", ShapeMix.entries.map { it.label }, style.shapes.ordinal) {
            change(style.copy(shapes = ShapeMix.entries[it]))
        }
    }
    if (style.effect != BackgroundEffect.NONE) {
        SettingsSegmentedRow("Density", listOf("Sparse", "Medium", "Dense"), style.effectDensity) {
            change(style.copy(effectDensity = it))
        }
    }
    if (style.effect != BackgroundEffect.NONE || (lit && style.motion != BackgroundMotion.STILL)) {
        SettingsSegmentedRow("Speed", listOf("Slow", "Normal", "Fast"), style.motionSpeed) {
            change(style.copy(motionSpeed = it))
        }
    }
    SettingsInsetRule()
    SettingsSwitchRow("Background everywhere", "Include the notebook desk. Only the gradient extends to cards and bars.",
        style.everywhere, { change(style.copy(everywhere = it, backdrop = if (it && !lit && style.effect == BackgroundEffect.NONE) 1 else style.backdrop)) },
        enabled = !pure || style.effect != BackgroundEffect.NONE)
    SettingsInsetRule()
    SettingsSegmentedRow("Card corners", listOf("Sharp", "Soft", "Round"), style.corners) {
        change(style.copy(corners = it))
    }
    SettingsInsetRule()
    SettingsSwitchRow("Compact library", "Fit more notebooks in each row.", style.compact, { change(style.copy(compact = it)) })
    if (style != ThemeStyle.defaults(mode)) {
        SettingsInsetRule()
        Row(Modifier.fillMaxWidth().clickable { change(ThemeStyle.defaults(mode)) }.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SymIcon(Sym.RestartAlt, size = 18.dp, tint = c.primary)
            Text("Reset ${mode.label} theme", style = OiType.Button, color = c.primary)
        }
    }
}
