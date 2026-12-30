package io.github.parthkinkar.openink.ui

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import io.github.parthkinkar.openink.settings.BackgroundMotion
import io.github.parthkinkar.openink.settings.BackgroundEffect
import io.github.parthkinkar.openink.settings.ThemeMode
import io.github.parthkinkar.openink.settings.ThemeStyle
import kotlin.math.cos
import kotlin.math.sin

internal class BackgroundLight(
    val phase: State<Float>, val motion: BackgroundMotion, val first: Color, val second: Color,
    val everywhere: Boolean, val style: ThemeStyle, val gradient: Boolean,
)

internal val LocalLight = staticCompositionLocalOf<BackgroundLight?> { null }

@Composable
internal fun rememberLight(style: ThemeStyle, mode: ThemeMode, colors: OiColors, dark: Boolean, pure: Boolean): BackgroundLight? {
    val strength = style.backgroundFor(mode)
    val gradient = strength > 0 && !pure
    val particles = style.effect != BackgroundEffect.NONE
    if (!gradient && !particles) return null
    val phase = remember { mutableFloatStateOf(0f) }
    if (particles || (gradient && style.motion != BackgroundMotion.STILL)) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle, style.motionSpeed, particles) {
            val period = when (style.motionSpeed) { 0 -> 38000L; 2 -> 10500L; else -> 21000L }
            // Only decorative effects use this clock. Never throttle ink or gesture input.
            val interval = if (particles) 33L else 50L
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val start = withFrameMillis { it }
                val initial = phase.floatValue
                while (isActive) {
                    delay(interval)
                    val elapsed = withFrameMillis { it } - start
                    phase.floatValue = (initial + (elapsed % period) * 6.2831855f / period) % 6.2831855f
                }
            }
        }
    }
    val amount = (if (strength == 1) .23f else .4f) * if (dark) 1f else .55f
    val first = style.gradientStart?.let { Color(it) }
        ?: style.backgroundColor?.let { androidx.compose.ui.graphics.lerp(Color(it), colors.text, .24f) }
        ?: colors.primary
    val second = when {
        style.gradientEnd != null -> Color(style.gradientEnd)
        style.gradientStart != null || style.backgroundColor != null -> androidx.compose.ui.graphics.lerp(first, colors.textMuted, .32f)
        style.accent != null -> androidx.compose.ui.graphics.lerp(colors.primary, colors.textMuted, .5f)
        mode == ThemeMode.IPADOS -> Color(0xFF47D5C6)
        mode == ThemeMode.MACOS -> Color(0xFFF59F87)
        mode == ThemeMode.ONE_UI_9 -> Color(0xFFB49AFF)
        mode == ThemeMode.AMOLED -> Color(0xFFC79DE9)
        mode == ThemeMode.EDGE -> Color(0xFF509DCF)
        else -> colors.textMuted
    }
    return remember(phase, style, colors, amount, gradient, mode) {
        BackgroundLight(phase, style.motion, first.copy(alpha = amount),
            second.copy(alpha = amount * .85f), style.everywhere, style, gradient)
    }
}

// Read the clock during drawing only. The shaders and notebook content stay cached.
internal fun BackgroundLight.painter(width: Float, height: Float, surface: Boolean): DrawScope.(Float) -> Unit {
    val particles = if (surface || style.effect == BackgroundEffect.NONE) null
        else ParticleField(style.effect, style.shapes, style.effectDensity, first, second)
    if (!gradient) return { alpha -> particles?.draw(this, phase.value, alpha) }
    val radius = if (surface) maxOf(width, height, 1f) * .72f else minOf(width, height).coerceAtLeast(1f) * .92f
    fun pool(c: Color) = Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), Offset.Zero, radius)
    val a = pool(first)
    val b = pool(second)
    return { alpha ->
        val t = if (motion == BackgroundMotion.STILL && particles == null) 0f else phase.value
        val x: Float
        val y: Float
        val u: Float
        val v: Float
        when (motion) {
            BackgroundMotion.STILL -> { x = .22f; y = -.04f; u = .96f; v = .08f }
            BackgroundMotion.DRIFT -> {
                x = .39f - .34f * cos(t); y = .24f + .29f * sin(t * 2)
                u = .68f + .32f * cos(t); v = .42f - .42f * sin(t)
            }
            BackgroundMotion.TIDE -> {
                x = .18f + .14f * sin(t); y = .46f - .52f * cos(t)
                u = .84f + .14f * sin(t * 2); v = .46f - .52f * cos(t + 1.3f)
            }
            BackgroundMotion.ORBIT -> {
                x = .5f + .46f * cos(t); y = .5f + .45f * sin(t)
                u = 1f - x; v = 1f - y
            }
        }
        translate(x * width, y * height) { drawCircle(a, radius, Offset.Zero, alpha) }
        translate(u * width, v * height) { drawCircle(b, radius, Offset.Zero, alpha) }
        particles?.draw(this, t, alpha)
    }
}

@Composable
internal fun Modifier.lightWash(opacity: Float = 1f, surface: Boolean = true): Modifier {
    val light = LocalLight.current ?: return this
    if (surface && (!light.everywhere || !light.gradient) || opacity <= 0f) return this
    return drawWithCache {
        val paint = light.painter(size.width, size.height, surface)
        onDrawBehind { clipRect { paint(opacity * if (surface) .46f else 1f) } }
    }
}
