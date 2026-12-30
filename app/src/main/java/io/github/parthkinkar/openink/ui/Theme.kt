package io.github.parthkinkar.openink.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import io.github.parthkinkar.openink.settings.ThemeStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.R
import io.github.parthkinkar.openink.settings.ThemeMode

/** True when the app UI is dark. The paper stays white either way (document dark mode is separate). */
val LocalDarkUi = staticCompositionLocalOf { false }

/**
 * The 2.0 colour tokens (FigCraft collection "Theme", modes Dark / Light; CLAUDE.md →
 * "UI redesign 2.0"). New UI reads these through [Oi.colors] instead of raw colours.
 */
@Immutable
data class OiColors(
    val bg: Color,
    val sidebar: Color,
    val card: Color,
    val field: Color,
    val desk: Color,
    val outline: Color,
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val onPrimarySoft: Color,
    val danger: Color,
    val scrim: Color,
    private val buttonOverride: Color? = null,
) {
    val button: Color get() = buttonOverride ?: primary
    val onButton: Color get() = buttonOverride?.foreground() ?: onPrimary
}

private fun Color.foreground() = if (luminance() > .179f) Color.Black else Color.White

private val DarkOi = OiColors(
    bg = Color(0xFF101114), sidebar = Color(0xFF16171B), card = Color(0xFF1C1D22), field = Color(0xFF24252C),
    desk = Color(0xFF26272E), outline = Color(0xFF2D2F37),
    text = Color(0xFFEDEEF3), textMuted = Color(0xFF9C9FAD), textFaint = Color(0xFF6C6F7C),
    primary = Color(0xFF8FA3FF), onPrimary = Color(0xFF0D1850), primarySoft = Color(0xFF262F5E), onPrimarySoft = Color(0xFFD9DFFF),
    danger = Color(0xFFFF8A80), scrim = Color(0xA0000000),
)

/** Settings → Pure black: the dark theme on true black (OLED screens switch those pixels off). */
private val BlackOi = DarkOi.copy(
    bg = Color.Black, sidebar = Color.Black, card = Color(0xFF0B0B0D), field = Color(0xFF1A1B1F),
    desk = Color(0xFF17181C), outline = Color(0xFF2A2C33), primarySoft = Color(0xFF1D2550),
)

private val LightOi = OiColors(
    bg = Color(0xFFF3F4F8), sidebar = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF), field = Color(0xFFE9EBF1),
    desk = Color(0xFFE7E9F0), outline = Color(0xFFDCDFE7),
    text = Color(0xFF14151A), textMuted = Color(0xFF5C606E), textFaint = Color(0xFF8B8F9C),
    primary = Color(0xFF3B5BDB), onPrimary = Color.White, primarySoft = Color(0xFFE1E6FF), onPrimarySoft = Color(0xFF1D2E85),
    danger = Color(0xFFC62828), scrim = Color(0x5514151A),
)

/** Soft blue and lilac accents over black, with opaque surfaces for menus over white paper. */
private val OneUiAmoledOi = OiColors(
    bg = Color.Black, sidebar = Color(0xED101116), card = Color(0xFF191A20), field = Color(0xFF252731),
    desk = Color(0xFF111217), outline = Color(0xFF32343F),
    text = Color(0xFFDFE2EC), textMuted = Color(0xFFA8AEBD), textFaint = Color(0xFF868D9E),
    primary = Color(0xFF98B9ED), onPrimary = Color(0xFF152439), primarySoft = Color(0xFF25344D), onPrimarySoft = Color(0xFFC7D9F5),
    danger = Color(0xFFEC929A), scrim = Color(0xAD000000),
)

internal val ipadTheme: Boolean
    @Composable get() = LocalThemeMode.current == ThemeMode.IPADOS

internal val macTheme: Boolean
    @Composable get() = LocalThemeMode.current == ThemeMode.MACOS

private val IpadOi = OneUiAmoledOi.copy(
    bg = Color(0xFF071023), sidebar = Color(0xFF122338), card = Color(0xFF1C3048),
    field = Color(0xFF2A415B), desk = Color(0xFF101E30), outline = Color(0xFF415773),
    text = Color(0xFFF1F6FF), textMuted = Color(0xFFBDCCDF), textFaint = Color(0xFF97AEC9),
    primary = Color(0xFF77C3FF), onPrimary = Color(0xFF00274E),
    primarySoft = Color(0xFF175CA0), onPrimarySoft = Color(0xFFF2FAFF),
)

private val MacOi = OneUiAmoledOi.copy(
    bg = Color(0xFF17161C), sidebar = Color(0xFF25242B), card = Color(0xFF302F36),
    field = Color(0xFF414049), desk = Color(0xFF1D1C22), outline = Color(0xFF4B4953),
    text = Color(0xFFF1EFF6), textMuted = Color(0xFFCAC7D2), textFaint = Color(0xFFA6A3B0),
    primary = Color(0xFFC2B3FF), onPrimary = Color(0xFF2B1853),
    primarySoft = Color(0xFF5C478E), onPrimarySoft = Color(0xFFF9F5FF),
)

internal val oneUi9: Boolean
    @Composable get() = LocalThemeMode.current == ThemeMode.ONE_UI_9

private val OneUi9Oi = OneUiAmoledOi.copy(
    bg = Color(0xFF080A10), sidebar = Color(0xFF131620), card = Color(0xFF1C202B),
    field = Color(0xFF303644), desk = Color(0xFF0D1018), outline = Color(0xFF373D4B),
    text = Color(0xFFE7EAF2), textMuted = Color(0xFFB2B9C9), textFaint = Color(0xFF939DB0),
    primary = Color(0xFF89B6FF), onPrimary = Color(0xFF09244E),
    primarySoft = Color(0xFF244B81), onPrimarySoft = Color(0xFFDFECFF),
)

private val NothingOi = OiColors(
    bg = Color(0xFF0B0B0B), sidebar = Color(0xFF141414), card = Color(0xFF202020),
    field = Color(0xFF2C2C2C), desk = Color(0xFF111111), outline = Color(0xFF414141),
    text = Color(0xFFF1F0EC), textMuted = Color(0xFFBEBEBA), textFaint = Color(0xFF999996),
    primary = Color(0xFFFF6359), onPrimary = Color(0xFF160404),
    primarySoft = Color(0xFFEAE9E5), onPrimarySoft = Color(0xFF151515),
    danger = Color(0xFFFF847D), scrim = Color(0xB8000000),
)

internal val nothingTheme: Boolean
    @Composable get() = LocalThemeMode.current == ThemeMode.NOTHING

private val EdgeOi = OneUiAmoledOi.copy(
    bg = Color(0xFF0B1728), sidebar = Color(0xFF040B14), card = Color(0xFF122339),
    field = Color(0xFF192D43), desk = Color(0xFF091421), outline = Color(0xFF294159),
    primary = Color(0xFF74CFF4), onPrimary = Color(0xFF052335),
    primarySoft = Color(0xFF103B54), onPrimarySoft = Color(0xFFB0E9FF),
    text = Color(0xFFE0EDF8), textMuted = Color(0xFFA2BDD2),
)

/** Editorial Monochrome theme: pure black/white/grayscale high-contrast UI. */
private val MonochromeOi = OiColors(
    bg = Color.Black, sidebar = Color(0xCC0A0A0C), card = Color(0xC8121214), field = Color(0xB81F1F22),
    desk = Color.Black, outline = Color(0x2AFFFFFF),
    text = Color.White, textMuted = Color(0xFFA8A8A8), textFaint = Color(0xFF6C6C6C),
    primary = Color.White, onPrimary = Color.Black, primarySoft = Color(0xCC28282C), onPrimarySoft = Color.White,
    danger = Color(0xFFE5E5E5), scrim = Color(0xC0000000),
)

val LocalOi = staticCompositionLocalOf { OneUiAmoledOi }
val LocalThemeMode = staticCompositionLocalOf { ThemeMode.AMOLED }

internal val LocalStyle = staticCompositionLocalOf { ThemeStyle() }

internal fun Color.translucent(percent: Int): Color =
    copy(alpha = 1f - percent.coerceIn(0, 100) / 100f)

internal val panelFill: Color
    @Composable get() = Oi.colors.sidebar.translucent(LocalStyle.current.transparency.panels)

internal val cardFill: Color
    @Composable get() = Oi.colors.card.translucent(LocalStyle.current.transparency.cards)

@Composable
internal fun cardRadius(): Dp = when (LocalStyle.current.corners) {
    0 -> 5.dp
    2 -> 24.dp
    else -> if (zui) 12.dp else 14.dp
}

internal fun OiColors.customized(style: ThemeStyle, dark: Boolean): OiColors {
    val bgColor = style.backgroundColor?.let { Color(it) }
    val palette = if (bgColor == null) this else {
        // Tint neutral surfaces with the selected background so the previous hue doesn't show through.
        val neutral = if (dark) DarkOi else LightOi
        neutral.copy(
            bg = bgColor, desk = bgColor, primary = primary,
            sidebar = lerp(neutral.sidebar, bgColor, .42f),
            card = lerp(neutral.card, bgColor, .3f),
            field = lerp(neutral.field, bgColor, .18f),
            text = bgColor.foreground(),
        )
    }
    val result = palette.withAccent(style, dark)
    val button = style.buttonColor?.let { Color(it) } ?: return result
    return result.copy(buttonOverride = button, primarySoft = button, onPrimarySoft = button.foreground())
}

private fun OiColors.withAccent(style: ThemeStyle, dark: Boolean): OiColors {
    val tone = when (style.tone) {
        1 -> if (dark) Color(0xFF463A2D) else Color(0xFFF4E6CC)
        2 -> if (dark) Color(0xFF1D3848) else Color(0xFFD6E8F7)
        else -> null
    }
    val base = if (tone == null) this else copy(
        bg = if (bg == Color.Black || style.backgroundColor != null) bg else lerp(bg, tone, .32f),
        sidebar = lerp(sidebar, tone, .23f), card = lerp(card, tone, .32f),
        field = lerp(field, tone, .34f), outline = lerp(outline, tone, .28f),
        desk = lerp(desk, tone, .22f), text = lerp(text, tone, .06f),
    )
    val requested = style.accent?.let { Color(it) } ?: if (style.backgroundColor != null) primary else return base
    // Preserve the hue and adjust only colours that would disappear on the controls.
    val surface = base.field.luminance()
    val toward = if (dark) Color.White else Color.Black
    var accent = requested
    for (step in 1..20) {
        val l = accent.luminance()
        if ((maxOf(l, surface) + .05f) / (minOf(l, surface) + .05f) >= 4.5f) break
        accent = lerp(requested, toward, step / 20f)
    }
    return base.copy(
        primary = accent,
        onPrimary = if (accent.luminance() > .179f) Color.Black else Color.White,
        primarySoft = lerp(base.card, accent, if (dark) .22f else .11f),
        onPrimarySoft = lerp(accent, toward, .47f),
    )
}

@Composable
internal fun Modifier.screenBackground(): Modifier = background(Oi.colors.bg).lightWash(surface = false)

@Composable
fun Modifier.oneUiCard(radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(minOf(radius, cardRadius()))
    return clip(shape).background(cardFill).lightWash(cardFill.alpha)
}

@Composable
fun Modifier.frostedPill(radius: Dp = 999.dp, transparency: Int = LocalStyle.current.transparency.tools): Modifier {
    val c = Oi.colors
    val shape = RoundedCornerShape(when {
        macTheme -> minOf(radius, 12.dp)
        ipadTheme -> 40.dp
        nothingTheme -> minOf(radius, 18.dp)
        else -> radius
    })
    if (zui) return zuiGlass(shape, transparency)
    if (ipadTheme || macTheme) {
        val opacity = 1f - transparency / 100f
        val glass = ipadTheme
        val highlight = Color.White.copy(alpha = (if (glass) .14f else .07f) * opacity)
        val rim = Brush.verticalGradient(listOf(
            Color.White.copy(alpha = (if (glass) .35f else .18f) * opacity),
            Color.White.copy(alpha = .045f * opacity), highlight,
        ))
        return clip(shape).background(c.card.translucent(transparency)).lightWash(opacity)
            .background(Brush.verticalGradient(listOf(highlight, Color.Transparent)))
            .border(1.dp, rim, shape)
    }
    if (oneUi9) {
        val opacity = 1f - transparency / 100f
        val sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = .055f * opacity), Color.Transparent))
        return clip(shape).background(c.card.translucent(transparency)).lightWash(opacity)
            .background(sheen).border(1.dp, Color.White.copy(alpha = .115f * opacity), shape)
    }
    return clip(shape).background(c.card.translucent(transparency)).lightWash(1f - transparency / 100f)
        .border(1.dp, c.outline.copy(alpha = c.outline.alpha * (1f - transparency / 100f)), shape)
}

/** Elastic One UI press feedback (0.96f scale-down bounce). */
@Composable
fun Modifier.springScale(pressed: Boolean): Modifier {
    val s by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = if (zui) androidx.compose.animation.core.tween(if (pressed) 80 else 120) else spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "pressScale",
    )
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** Fixed accent colours (not themed): the folder colour presets, the star, tag dots. */
object OiAccent {
    val Star = Color(0xFFFFC53D)
    val DeleteRed = Color(0xFFE5484D)
    val SyncGreen = Color(0xFF3DD68C)
}

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: Int, display: Boolean) = Font(
    R.font.inter_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", if (display) 32f else 14f),
    ),
)

// Round the matrix dots and keep enough space between them at tablet title sizes.
@OptIn(ExperimentalTextApi::class)
private val DotFamily = FontFamily(Font(
    R.font.doto_variable, weight = FontWeight.Bold,
    variationSettings = FontVariation.Settings(FontVariation.weight(780), FontVariation.Setting("ROND", 100f)),
))

/** Inter for body copy and controls. */
val InterFamily = FontFamily(listOf(400, 500, 600, 700).map { inter(it, display = false) })

/** Inter's display cut (optical size 32): screen and section titles. */
val InterDisplayFamily = FontFamily(listOf(500, 600, 700).map { inter(it, display = true) })

@OptIn(ExperimentalTextApi::class)
private fun symbols(fill: Float) = FontFamily(
    Font(R.font.material_symbols_rounded, variationSettings = FontVariation.Settings(FontVariation.Setting("FILL", fill))),
)

/** Material Symbols Rounded, outline and filled. Drawn with [SymIcon]. */
val SymbolsOutline = symbols(0f)
val SymbolsFilled = symbols(1f)

/** The 2.0 text styles (sizes in sp = the design's dp at the default font scale). */
object OiType {
    val ScreenTitle: TextStyle
        @Composable get() = if (zui) Zui.header else TextStyle(fontFamily = if (nothingTheme) DotFamily else InterDisplayFamily, fontWeight = if (oneUi9) FontWeight.SemiBold else FontWeight.Bold,
            fontSize = when { oneUi9 -> 36.sp; ipadTheme -> 34.sp; macTheme -> 24.sp; else -> 30.sp },
            letterSpacing = if (oneUi9 || ipadTheme || macTheme) (-0.035).em else (-0.01).em)
    val DialogTitle: TextStyle
        @Composable get() = if (zui) Zui.header else TextStyle(fontFamily = if (nothingTheme) DotFamily else InterDisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
    private val defaultSection = TextStyle(fontFamily = InterDisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    val Section: TextStyle @Composable get() = if (zui) Zui.header else defaultSection
    val Brand: TextStyle
        @Composable get() = if (zui) Zui.header else TextStyle(fontFamily = if (nothingTheme) DotFamily else InterDisplayFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.01).em)
    private val defaultLabel = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    val Label: TextStyle @Composable get() = if (zui) defaultLabel.copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum") else defaultLabel
    private val defaultLabelStrong = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    val LabelStrong: TextStyle @Composable get() = if (zui) defaultLabelStrong.copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum") else defaultLabelStrong
    private val defaultBody = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 14.5.sp)
    val Body: TextStyle @Composable get() = if (zui) defaultBody.copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum") else defaultBody
    private val defaultButton = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
    val Button: TextStyle @Composable get() = if (zui) defaultButton.copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum") else defaultButton
    private val defaultCardTitle = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
    val CardTitle: TextStyle @Composable get() = if (zui) defaultCardTitle.copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum") else defaultCardTitle
    private val defaultMeta = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 12.5.sp)
    val Meta: TextStyle @Composable get() = if (zui) defaultMeta.copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum") else defaultMeta
    val Count: TextStyle
        @Composable get() = if (zui) Zui.section.copy(letterSpacing = 0.em) else TextStyle(fontFamily = if (nothingTheme) FontFamily.Monospace else InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    val Caps: TextStyle
        @Composable get() = if (zui) Zui.section else TextStyle(fontFamily = if (nothingTheme) FontFamily.Monospace else InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.08.em)
}

/** Shortcut: `Oi.colors.text`. */
object Oi {
    val colors: OiColors @Composable get() = LocalOi.current
}

private fun scheme(dark: Boolean, c: OiColors) = if (dark) darkColorScheme(
    primary = c.primary, onPrimary = c.onPrimary,
    primaryContainer = c.primarySoft, onPrimaryContainer = c.onPrimarySoft,
    secondaryContainer = Color(0xFF3A3D4B),
    background = c.bg, onBackground = c.text,
    surface = c.card, onSurface = c.text, onSurfaceVariant = c.textMuted,
    surfaceContainerLowest = c.bg, surfaceContainerLow = c.sidebar, surfaceContainer = c.card,
    surfaceContainerHigh = c.field, surfaceContainerHighest = c.field,
    outline = c.textFaint, outlineVariant = c.outline, error = c.danger,
) else lightColorScheme(
    primary = c.primary, onPrimary = c.onPrimary,
    primaryContainer = c.primarySoft, onPrimaryContainer = c.onPrimarySoft,
    secondaryContainer = Color(0xFFE2E4F2),
    // Neutral surfaces from our tokens (Material's defaults are lavender-tinted): the editor's desk, bars and menus.
    background = c.bg, onBackground = c.text,
    surface = c.card, onSurface = c.text, onSurfaceVariant = c.textMuted, surfaceVariant = c.field,
    surfaceContainerLowest = c.card, surfaceContainerLow = c.bg, surfaceContainer = c.card,
    surfaceContainerHigh = c.field, surfaceContainerHighest = Color(0xFFE1E4EB),
    outline = c.textFaint, outlineVariant = c.outline,
    error = c.danger,
)

/** Material's text styles in Inter, so older screens match the new font too. */
private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = InterDisplayFamily),
        displayMedium = displayMedium.copy(fontFamily = InterDisplayFamily),
        displaySmall = displaySmall.copy(fontFamily = InterDisplayFamily),
        headlineLarge = headlineLarge.copy(fontFamily = InterDisplayFamily),
        headlineMedium = headlineMedium.copy(fontFamily = InterDisplayFamily),
        headlineSmall = headlineSmall.copy(fontFamily = InterDisplayFamily),
        titleLarge = titleLarge.copy(fontFamily = InterFamily),
        titleMedium = titleMedium.copy(fontFamily = InterFamily),
        titleSmall = titleSmall.copy(fontFamily = InterFamily),
        bodyLarge = bodyLarge.copy(fontFamily = InterFamily),
        bodyMedium = bodyMedium.copy(fontFamily = InterFamily),
        bodySmall = bodySmall.copy(fontFamily = InterFamily),
        labelLarge = labelLarge.copy(fontFamily = InterFamily),
        labelMedium = labelMedium.copy(fontFamily = InterFamily),
        labelSmall = labelSmall.copy(fontFamily = InterFamily),
    )
}

@Composable
fun isDarkUi(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED, ThemeMode.MONO, ThemeMode.EDGE, ThemeMode.NOTHING, ThemeMode.ONE_UI_9,
    ThemeMode.IPADOS, ThemeMode.MACOS, ThemeMode.ZUI -> true
}

@Composable
fun InkpadTheme(
    dark: Boolean,
    black: Boolean = false,
    mode: ThemeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
    style: ThemeStyle = ThemeStyle.defaults(mode),
    content: @Composable () -> Unit
) {
    val base = when (mode) {
        ThemeMode.ZUI -> Zui.palette
        ThemeMode.IPADOS -> IpadOi
        ThemeMode.MACOS -> MacOi
        ThemeMode.ONE_UI_9 -> OneUi9Oi
        ThemeMode.NOTHING -> NothingOi
        ThemeMode.EDGE -> EdgeOi
        ThemeMode.MONO -> MonochromeOi
        ThemeMode.AMOLED -> OneUiAmoledOi
        else -> if (!dark) LightOi else if (black) OneUiAmoledOi else DarkOi
    }
    val pure = black && dark && mode != ThemeMode.EDGE
    val surfaceDark = style.backgroundColor?.let { Color(it).luminance() <= .179f } ?: dark
    val colors = base.customized(style, surfaceDark)
    CompositionLocalProvider(LocalDarkUi provides surfaceDark, LocalOi provides colors, LocalThemeMode provides mode,
        LocalStyle provides style, LocalLight provides rememberLight(style, mode, colors, surfaceDark, pure)) {
        val scheme = scheme(surfaceDark, colors)
        // Preserve the content's composition identity (including the current screen) across theme changes.
        val isZui = mode == ThemeMode.ZUI
        val palette = if (isZui) scheme.copy(
                secondary = colors.primary, onSecondary = colors.onPrimary,
                secondaryContainer = colors.primarySoft, onSecondaryContainer = colors.onPrimarySoft,
                tertiary = colors.primary, onTertiary = colors.onPrimary,
                tertiaryContainer = colors.primarySoft, onTertiaryContainer = colors.onPrimarySoft,
                surfaceVariant = colors.field, surfaceTint = Color.Transparent, error = Zui.error,
                inversePrimary = colors.onPrimary, inverseSurface = colors.text, inverseOnSurface = colors.bg,
            ) else scheme
        MaterialTheme(colorScheme = palette, typography = if (isZui) Zui.typography else AppTypography, content = content)
    }
}
