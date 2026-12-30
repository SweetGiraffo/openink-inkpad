package io.github.parthkinkar.openink.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import io.github.parthkinkar.openink.settings.ThemeMode

internal val zui: Boolean
    @Composable get() = LocalThemeMode.current == ThemeMode.ZUI

internal object Zui {
    val signal = Color(0xFFFF3B30)
    val amber = Color(0xFFFFC400)
    val success = Color(0xFF34C759)
    val error = Color(0xFFFF453A)
    val active = Color(0x66FFFFFF)
    val pressed = Color(0x33FFFFFF)
    val divider = Color(0x1AFFFFFF)
    val icon = Color(0xB3FFFFFF)
    val glass = Color(0xFF0E0E10)
    val palette = OiColors(
        bg = Color.Black, sidebar = Color(0xFF141417), card = Color(0xFF1C1C1F),
        field = Color(0xFF29292C), desk = Color.Black, outline = Color(0x26FFFFFF),
        text = Color.White, textMuted = Color(0x99FFFFFF), textFaint = Color(0x59FFFFFF),
        primary = Color.White, onPrimary = Color.Black, primarySoft = Color(0xFF37373A),
        onPrimarySoft = Color.White, danger = signal, scrim = Color(0xB3000000),
    )
    val header = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em, fontFeatureSettings = "tnum")
    val section = header.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = .06.em)
    val typography = Typography().run {
        fun TextStyle.system() = copy(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum")
        copy(displayLarge = displayLarge.system(), displayMedium = displayMedium.system(), displaySmall = displaySmall.system(),
            headlineLarge = headlineLarge.system(), headlineMedium = headlineMedium.system(), headlineSmall = headlineSmall.system(),
            titleLarge = header, titleMedium = titleMedium.system(), titleSmall = titleSmall.system(),
            bodyLarge = bodyLarge.system(), bodyMedium = bodyMedium.system(), bodySmall = bodySmall.system(),
            labelLarge = labelLarge.system(), labelMedium = labelMedium.system(), labelSmall = labelSmall.system())
    }
}

@Composable
internal fun Modifier.zuiGlass(shape: Shape, transparency: Int): Modifier {
    val c = Oi.colors
    val fill = (if (c.sidebar == Zui.palette.sidebar) Zui.glass else c.sidebar).translucent(transparency)
    return clip(shape).background(fill).lightWash(fill.alpha)
        .border(1.dp, c.outline.copy(alpha = c.outline.alpha * (fill.alpha / .7f).coerceAtMost(1f)), shape)
}

@Composable
internal fun Modifier.zuiMark(shape: Shape = CircleShape, strength: Float = 1f): Modifier {
    val stroke = if (LocalDarkUi.current) Zui.active else Color.Black.copy(alpha = .4f)
    return border(1.dp, stroke.copy(alpha = stroke.alpha * strength), shape).drawWithContent {
        drawContent()
        drawCircle(Zui.signal.copy(alpha = strength), 2.dp.toPx(), Offset(center.x, size.height - 4.dp.toPx()))
    }
}

@Composable
internal fun ZuiNewButton(onClick: () -> Unit) {
    val c = Oi.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .88f else 1f, tween(if (pressed) 80 else 120), label = "New")
    Box(Modifier.size(72.dp).clip(CircleShape).background(c.bg).border(2.5.dp, c.button, CircleShape)
        .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(58.dp).scale(scale).background(c.button, CircleShape), contentAlignment = Alignment.Center) {
            SymIcon(Sym.Add, size = 28.dp, tint = c.onButton, contentDescription = "New")
        }
    }
}
