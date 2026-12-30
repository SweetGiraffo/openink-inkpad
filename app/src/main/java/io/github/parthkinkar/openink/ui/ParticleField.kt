package io.github.parthkinkar.openink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import io.github.parthkinkar.openink.settings.BackgroundEffect
import io.github.parthkinkar.openink.settings.ShapeMix
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val Turn = 6.2831855f

/** Whole trips per clock cycle keep the repeat seamless, including at the fastest speed. */
internal fun particleProgress(start: Float, phase: Float, trips: Int): Float =
    (start + phase / Turn * trips) % 1f

internal fun particleCount(effect: BackgroundEffect, areaDp: Float, intensity: Int): Int {
    if (effect == BackgroundEffect.NONE) return 0
    val rain = effect == BackgroundEffect.RAIN
    val factor = when (intensity) { 0 -> .5f; 2 -> 1.75f; else -> 1f }
    return (areaDp * factor / (if (rain) 7300f else 33500f)).roundToInt()
        .coerceIn(if (rain) 22 else 5, if (rain) 350 else 68)
}

/** Seed once per background, never during a frame. Foreground cards only get the light wash. */
internal class ParticleField(
    private val effect: BackgroundEffect,
    private val shapes: ShapeMix,
    private val intensity: Int,
    private val first: Color,
    private val second: Color,
) {
    private class Particle(random: Random) {
        val x = random.nextFloat()
        val start = random.nextFloat()
        val depth = random.nextFloat()
        val angle = random.nextFloat() * Turn
    }

    private val random = Random(571)
    private val points = Array(if (effect == BackgroundEffect.RAIN) 350 else 68) { Particle(random) }
    private val polygon = Path()

    fun draw(scope: DrawScope, phase: Float, opacity: Float) = with(scope) {
        val width = size.width
        val height = size.height
        val count = particleCount(effect, width * height / (density * density), intensity)
        val stroke = Stroke(.95f * density)
        for (i in 0 until count) {
            val p = points[i]
            val depth = p.depth
            val tint = if (i % 3 == 1) second else first
            val ink = tint.copy(alpha = opacity * (.14f + .25f * depth))
            if (effect == BackgroundEffect.RAIN) {
                val length = (8f + 23f * depth) * density
                val t = particleProgress(p.start, phase, 10 + (depth * 13).roundToInt())
                val y = t * (height + 2 * length) - length
                val x = p.x * (width + height * .15f) - y * .15f
                drawLine(ink, Offset(x, y), Offset(x - length * .15f, y + length),
                    (.45f + depth * .85f) * density, StrokeCap.Round)
                continue
            }
            val radius = density * (8f + 30f * depth)
            val t = particleProgress(p.start, phase, if (depth > .7f) 2 else 1)
            val y = height + radius - (height + 2 * radius) * t
            val x = p.x * width + sin(p.angle + phase * 2) * (8 + 18 * depth) * density
            val center = Offset(x, y)
            if (effect == BackgroundEffect.BUBBLES) {
                drawCircle(ink, radius, center, alpha = .19f)
                drawCircle(ink, radius, center, style = stroke)
                val r = radius * .78f
                drawArc(ink, 212f, 52f, false, Offset(x - r, y - r), Size(2 * r, 2 * r), style = stroke)
                drawCircle(ink, radius * .075f, Offset(x - radius * .46f, y - radius * .48f))
            } else {
                val sides = when (shapes) {
                    ShapeMix.TRIANGLES -> 3
                    ShapeMix.DIAMONDS -> 4
                    ShapeMix.MIXED -> when (i % 3) { 0 -> 3; 1 -> 4; else -> 6 }
                }
                polygon.reset()
                for (j in 0 until sides) {
                    val a = Turn * j / sides
                    val dx = sin(a) * radius * if (sides == 4) .76f else 1f
                    val dy = -cos(a) * radius
                    if (j == 0) polygon.moveTo(dx, dy) else polygon.lineTo(dx, dy)
                }
                polygon.close()
                translate(x, y) {
                    rotate((p.angle + phase * if (i % 2 == 0) 1 else -1) * 360f / Turn, Offset.Zero) {
                        drawPath(polygon, ink, alpha = if (i % 4 == 0) .5f else .12f)
                        drawPath(polygon, ink, style = stroke)
                    }
                }
            }
        }
    }
}
