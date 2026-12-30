package io.github.parthkinkar.openink.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max
import kotlin.random.Random

internal enum class CoverArt(val label: String, val ground: Int, val text: Int) {
    CLOTH("Bookcloth", 0xff275147.toInt(), 0xffffdda0.toInt()),
    DAWN("Daybreak", 0xfff2c897.toInt(), 0xff4b3130.toInt()),
    ORBIT("Observatory", 0xff14203b.toInt(), 0xffeee0bd.toInt()),
    PAPER("Cut paper", 0xfff4ead6.toInt(), 0xff27282b.toInt()),
    SEA("Indigo", 0xff173e67.toInt(), 0xfff4eddc.toInt()),
    GROVE("Grove", 0xffe4e6d4.toInt(), 0xff213f33.toInt()),
}

internal fun renderCover(art: CoverArt, title: String, photo: Bitmap?, width: Int): Bitmap {
    val result = Bitmap.createBitmap(width, width * 4 / 3, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val random = Random(883)
    with(canvas) {
        scale(width / 300f, width / 300f)
        drawColor(art.ground)
        if (photo != null) {
            val k = max(300f / photo.width, 400f / photo.height)
            val x = (300f - photo.width * k) / 2
            val y = (400f - photo.height * k) / 2
            drawBitmap(photo, null, RectF(x, y, 300f - x, 400f - y), p)
            if (title.isNotBlank()) {
                p.color = 0x99000000.toInt()
                drawRoundRect(27f, 36f, 281f, 147f, 4f, 4f, p)
            }
        } else when (art) {
            CoverArt.CLOTH -> {
                p.color = 0x12ffffff
                p.strokeWidth = .4f
                for (i in 0..300 step 2) drawLine(i.toFloat(), 0f, i.toFloat(), 400f, p)
                for (i in 0..400 step 2) drawLine(0f, i.toFloat(), 300f, i.toFloat(), p)
                p.color = art.text
                p.style = Paint.Style.STROKE
                p.strokeWidth = .9f
                drawRect(28f, 16f, 284f, 384f, p)
                drawRect(32f, 20f, 280f, 380f, p)
                for (i in 0..7) {
                    drawOval(135f, 223f, 177f, 314f, p)
                    rotate(45f, 156f, 268.5f)
                }
            }
            CoverArt.DAWN -> {
                p.color = 0xffd85639.toInt()
                drawCircle(211f, 211f, 58f, p)
                listOf(0xffc47c58, 0xff934f41, 0xff463646, 0xff212435).forEachIndexed { i, color ->
                    p.color = color.toInt()
                    val y = 212f + i * 40
                    val path = Path().apply {
                        moveTo(-10f, y)
                        for (j in 0..12) lineTo(j * 26f, y + random.nextInt(-16, 16) + 37f * kotlin.math.sin(i * 2f + j * .48f))
                        lineTo(310f, 410f); lineTo(-10f, 410f); close()
                    }
                    drawPath(path, p)
                }
            }
            CoverArt.ORBIT -> {
                p.color = art.text
                repeat(110) { drawCircle(random.nextFloat() * 300, 154 + random.nextFloat() * 245, random.nextFloat() * 1.2f, p) }
                p.style = Paint.Style.STROKE
                p.strokeWidth = .65f
                for (i in 1..8) drawCircle(165f, 340f, 23f * i, p)
                p.style = Paint.Style.FILL
                drawCircle(165f, 340f, 32f, p)
                drawCircle(73f, 340f, 10f, p)
                drawCircle(248f, 230f, 15f, p)
            }
            CoverArt.PAPER -> {
                p.color = 0xffe05b33.toInt()
                drawCircle(99f, 269f, 102f, p)
                p.color = 0xff15538b.toInt()
                drawRoundRect(164f, 163f, 276f, 450f, 56f, 56f, p)
                rotate(-24f, 150f, 300f)
                p.color = 0xff282828.toInt()
                drawRect(-40f, 289f, 334f, 332f, p)
                rotate(24f, 150f, 300f)
            }
            CoverArt.SEA -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.4f
                for (i in 0..44) {
                    val y = 197f + i * 5.6f
                    p.color = Color.rgb(97 + i * 3, 155 + i * 2, 185 + i)
                    drawPath(Path().apply {
                        moveTo(-8f, y)
                        cubicTo(90f, y - 167f + i * 5f, 162f, y + 172f - i * 7f, 320f, y - 25f)
                    }, p)
                }
            }
            CoverArt.GROVE -> {
                for (i in 0..7) {
                    save()
                    translate(30f + i * 37, 410f)
                    rotate(random.nextInt(-30, 30).toFloat())
                    p.color = listOf(0xff55775a, 0xff263f36, 0xff839663)[i % 3].toInt()
                    val h = random.nextInt(135, 244).toFloat()
                    p.strokeWidth = 2f
                    drawLine(0f, 0f, 0f, -h, p)
                    for (j in 1..6) {
                        val y = -h * j / 7
                        save()
                        rotate(if (j % 2 == 0) 48f else -48f, 0f, y)
                        drawOval(-11f, y - 56f, 11f, y, p)
                        restore()
                    }
                    restore()
                }
            }
        }
        p.style = Paint.Style.FILL
        p.color = 0x35000000
        drawRect(0f, 0f, 13f, 400f, p)
        p.color = 0x26ffffff
        drawRect(13f, 0f, 15f, 400f, p)
        val type = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (photo == null) art.text else Color.WHITE
            typeface = Typeface.create(if (art == CoverArt.PAPER) "sans-serif" else "serif", Typeface.BOLD)
            textSize = if (title.length < 17) 25f else 19f
        }
        val text = StaticLayout.Builder.obtain(title, 0, title.length, type, 218)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
            .setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build()
        translate(46f, 91f - text.height / 2f)
        text.draw(this)
    }
    return result
}
