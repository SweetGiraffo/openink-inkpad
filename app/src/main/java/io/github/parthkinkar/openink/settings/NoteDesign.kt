package io.github.parthkinkar.openink.settings

import org.json.JSONObject

enum class NoteLayout(val label: String, val hint: String, val start: ToolbarPosition = ToolbarPosition.TOP) {
    CLASSIC("Classic", "Full corner controls and a separate tool settings bar."),
    SPLIT("Split", "Compact corners and a separate colour and width strip on the left."),
    INLINE("Inline", "Pen colours share the toolbar. Tap the selected pen or marker for settings."),
    RAIL("Rail", "Tools and history along the side. Tap the active pen or marker for settings.", ToolbarPosition.LEFT),
    STUDIO("Studio", "A full-height sidebar or horizontal toolbar. Tap the active tool to show or hide its panel.", ToolbarPosition.LEFT),
    FOLIO("Folio", "Wide tabs, a centered toolbar and a movable pen tray. Tap a nib twice for settings.");

    val positions: List<ToolbarPosition> get() = ToolbarPosition.entries

    val cardForInk get() = this == INLINE || this == RAIL
}

enum class BarShape(val label: String) { AUTO("Auto"), PILL("Pill"), SOFT("Rounded"), BLOCK("Block") }
enum class ButtonShape(val label: String) { AUTO("Auto"), ROUND("Circle"), TILE("Tile"), FLAT("Line") }
enum class ToolArt(val label: String) { CLASSIC("Classic"), OUTLINE("Outline"), SOLID("Solid"), NIBS("Nibs"), FOLIO("Folio") }

data class NoteDesign(
    val layout: NoteLayout = NoteLayout.CLASSIC,
    val bar: BarShape = BarShape.AUTO,
    val button: ButtonShape = ButtonShape.AUTO,
    val art: ToolArt = ToolArt.CLASSIC,
    val spacing: Int = 1,
    val studioSize: Int = 1,
    val hideTopBar: Boolean = false,
) {
    fun encode() = JSONObject().put("layout", layout.name).put("bar", bar.name)
        .put("button", button.name).put("art", art.name).put("spacing", spacing).put("studioSize", studioSize).put("hideTopBar", hideTopBar).toString()

    companion object {
        fun decode(raw: String?): NoteDesign {
            if (raw == null) return NoteDesign()
            val data = runCatching { JSONObject(raw) }.getOrNull() ?: return NoteDesign()
            return NoteDesign(
                NoteLayout.entries.firstOrNull { it.name == data.optString("layout") } ?: NoteLayout.CLASSIC,
                BarShape.entries.firstOrNull { it.name == data.optString("bar") } ?: BarShape.AUTO,
                ButtonShape.entries.firstOrNull { it.name == data.optString("button") } ?: ButtonShape.AUTO,
                ToolArt.entries.firstOrNull { it.name == data.optString("art") } ?: ToolArt.CLASSIC,
                data.optInt("spacing", 1).coerceIn(0, 2),
                data.optInt("studioSize", 1).coerceIn(0, 2),
                data.optBoolean("hideTopBar", false),
            )
        }
    }
}
