package io.github.parthkinkar.openink.settings

import org.json.JSONObject

/** Percent of the background that shows through each surface. */
data class Transparency(
    val tools: Int = 0,
    val controls: Int = 0,
    val tabs: Int = 0,
    val panels: Int = 0,
    val cards: Int = 0,
) {
    fun encode() = JSONObject().put("tools", tools).put("controls", controls)
        .put("tabs", tabs).put("panels", panels).put("cards", cards)

    companion object {
        fun decode(json: JSONObject?): Transparency {
            fun percent(key: String) = json?.optInt(key, 0)?.coerceIn(0, 100) ?: 0
            return Transparency(percent("tools"), percent("controls"), percent("tabs"),
                percent("panels"), percent("cards"))
        }
    }
}

enum class BackgroundMotion(val label: String) { STILL("Still"), DRIFT("Drift"), TIDE("Tide"), ORBIT("Orbit") }

enum class BackgroundEffect(val label: String) { NONE("None"), RAIN("Rain"), BUBBLES("Bubbles"), SHAPES("Shapes") }
enum class ShapeMix(val label: String) { MIXED("Mixed"), TRIANGLES("Triangles"), DIAMONDS("Diamonds") }

/** One set of overrides per base theme. A missing value follows that theme's defaults. */
data class ThemeStyle(
    val accent: Int? = null,
    val tone: Int = 0,
    val backdrop: Int? = null,
    val corners: Int = 1,
    val compact: Boolean = false,
    val transparency: Transparency = Transparency(),
    val motion: BackgroundMotion = BackgroundMotion.STILL,
    val motionSpeed: Int = 1,
    val everywhere: Boolean = false,
    val effect: BackgroundEffect = BackgroundEffect.NONE,
    val shapes: ShapeMix = ShapeMix.MIXED,
    val effectDensity: Int = 1,
    val backgroundColor: Int? = null,
    val buttonColor: Int? = null,
    val gradientStart: Int? = null,
    val gradientEnd: Int? = null,
) {
    fun backgroundFor(mode: ThemeMode): Int = backdrop ?: when (mode) {
        ThemeMode.AMOLED, ThemeMode.ONE_UI_9, ThemeMode.MACOS -> 1
        ThemeMode.EDGE, ThemeMode.IPADOS -> 2
        else -> 0
    }

    fun encode() = JSONObject().put("accent", accent).put("tone", tone)
        .put("backgroundColor", backgroundColor).put("buttonColor", buttonColor)
        .put("gradientStart", gradientStart).put("gradientEnd", gradientEnd)
        .put("backdrop", backdrop).put("corners", corners).put("compact", compact)
        .put("transparency", transparency.encode()).put("motion", motion.name)
        .put("speed", motionSpeed).put("everywhere", everywhere)
        .put("effect", effect.name).put("shapes", shapes.name).put("effectDensity", effectDensity).toString()

    companion object {
        private fun JSONObject.opaque(key: String): Int? =
            if (isNull(key)) null else optInt(key, 0) or 0xFF000000.toInt()

        fun defaults(mode: ThemeMode) = when (mode) {
            ThemeMode.ZUI -> ThemeStyle(
                transparency = Transparency(tools = 30, controls = 30, tabs = 30, panels = 20),
            )
            ThemeMode.ONE_UI_9 -> ThemeStyle(
                corners = 2, motion = BackgroundMotion.DRIFT, motionSpeed = 0,
                transparency = Transparency(tools = 7, controls = 7, tabs = 7, panels = 6, cards = 4),
            )
            ThemeMode.IPADOS -> ThemeStyle(
                corners = 2, motion = BackgroundMotion.TIDE, motionSpeed = 0,
                transparency = Transparency(tools = 16, controls = 16, tabs = 18, panels = 20, cards = 10),
            )
            ThemeMode.MACOS -> ThemeStyle(
                compact = true, transparency = Transparency(tools = 5, controls = 5, tabs = 6, panels = 12),
            )
            else -> ThemeStyle()
        }

        fun decode(raw: String?, mode: ThemeMode = ThemeMode.AMOLED): ThemeStyle {
            if (raw.isNullOrBlank()) return defaults(mode)
            return runCatching {
                val o = JSONObject(raw)
                ThemeStyle(
                    accent = o.opaque("accent"),
                    backgroundColor = o.opaque("backgroundColor"), buttonColor = o.opaque("buttonColor"),
                    gradientStart = o.opaque("gradientStart"), gradientEnd = o.opaque("gradientEnd"),
                    tone = o.optInt("tone", 0).coerceIn(0, 2),
                    backdrop = o.optInt("backdrop", -1).takeIf { it in 0..2 },
                    corners = o.optInt("corners", 1).coerceIn(0, 2),
                    compact = o.optBoolean("compact", false),
                    transparency = Transparency.decode(o.optJSONObject("transparency")),
                    motion = BackgroundMotion.entries.firstOrNull { it.name == o.optString("motion") } ?: BackgroundMotion.STILL,
                    motionSpeed = o.optInt("speed", 1).coerceIn(0, 2),
                    everywhere = o.optBoolean("everywhere"),
                    effect = BackgroundEffect.entries.firstOrNull { it.name == o.optString("effect") } ?: BackgroundEffect.NONE,
                    shapes = ShapeMix.entries.firstOrNull { it.name == o.optString("shapes") } ?: ShapeMix.MIXED,
                    effectDensity = o.optInt("effectDensity", 1).coerceIn(0, 2),
                )
            }.getOrDefault(defaults(mode))
        }
    }
}
