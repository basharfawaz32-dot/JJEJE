package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * شكل مضلّع مشطوف بزاوية 45 درجة — توقيع بصري مأخوذ من The Finals وValorant.
 */
class ChamferedRectShape(
    private val topStartCut: Dp = 0.dp,
    private val topEndCut: Dp = 14.dp,
    private val bottomEndCut: Dp = 0.dp,
    private val bottomStartCut: Dp = 14.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val maxCut = minOf(w, h) * 0.45f
        val ts = with(density) { topStartCut.toPx() }.coerceAtMost(maxCut)
        val te = with(density) { topEndCut.toPx() }.coerceAtMost(maxCut)
        val be = with(density) { bottomEndCut.toPx() }.coerceAtMost(maxCut)
        val bs = with(density) { bottomStartCut.toPx() }.coerceAtMost(maxCut)

        val (tl, tr, br, bl) = if (layoutDirection == LayoutDirection.Rtl) {
            listOf(te, ts, bs, be)
        } else {
            listOf(ts, te, be, bs)
        }

        val path = Path().apply {
            moveTo(tl, 0f)
            lineTo(w - tr, 0f)
            lineTo(w, tr)
            lineTo(w, h - br)
            lineTo(w - br, h)
            lineTo(bl, h)
            lineTo(0f, h - bl)
            lineTo(0f, tl)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * لوحة بث رياضية مائلة (Slanted Broadcast Plate) للشعارات والشارات والعناوين.
 */
class SlantedPlateShape(
    private val slant: Dp = 10.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val s = with(density) { slant.toPx() }.coerceAtMost(w * 0.25f)
        val path = Path().apply {
            if (layoutDirection == LayoutDirection.Rtl) {
                moveTo(0f, 0f)
                lineTo(w - s, 0f)
                lineTo(w, h)
                lineTo(s, h)
            } else {
                moveTo(s, 0f)
                lineTo(w, 0f)
                lineTo(w - s, h)
                lineTo(0f, h)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * ظل طباعة صناعي صلب بدون ضبابية (Hard Broadcast Offset Shadow) — بديل احترافي عن التوهج النيون.
 */
fun Modifier.hardBroadcastShadow(
    shape: Shape,
    color: Color = Color(0xFF14171D),
    offsetX: Dp = 4.dp,
    offsetY: Dp = 4.dp,
    alpha: Float = 0.22f
): Modifier = this.drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val dx = offsetX.toPx()
    val dy = offsetY.toPx()
    drawContext.canvas.save()
    drawContext.canvas.translate(dx, dy)
    drawOutline(outline = outline, color = color.copy(alpha = alpha))
    drawContext.canvas.restore()
}

/**
 * علامات زوايا هندسية دقيقة على نمط عدسات التصوير التلفزيوني ومعدات القياس.
 */
fun Modifier.tacticalCornerTicks(
    color: Color,
    tickLength: Dp = 8.dp,
    strokeWidth: Dp = 1.5.dp,
    alpha: Float = 0.72f
): Modifier = this.drawWithContent {
    drawContent()
    val len = tickLength.toPx()
    val sw = strokeWidth.toPx()
    val c = color.copy(alpha = alpha)
    val w = size.width
    val h = size.height

    drawLine(c, Offset(0f, 0f), Offset(len, 0f), sw, StrokeCap.Square)
    drawLine(c, Offset(0f, 0f), Offset(0f, len), sw, StrokeCap.Square)

    drawLine(c, Offset(w, 0f), Offset(w - len, 0f), sw, StrokeCap.Square)
    drawLine(c, Offset(w, 0f), Offset(w, len), sw, StrokeCap.Square)

    drawLine(c, Offset(0f, h), Offset(len, h), sw, StrokeCap.Square)
    drawLine(c, Offset(0f, h), Offset(0f, h - len), sw, StrokeCap.Square)

    drawLine(c, Offset(w, h), Offset(w - len, h), sw, StrokeCap.Square)
    drawLine(c, Offset(w, h), Offset(w, h - len), sw, StrokeCap.Square)
}

/**
 * خطوط مائلة صناعية خفيفة (Hazard / Broadcast Stripe Texture).
 */
fun Modifier.tacticalDiagonalHatch(
    color: Color = Color(0xFF14171D),
    alpha: Float = 0.045f,
    stepDp: Dp = 14.dp,
    strokeDp: Dp = 1.dp
): Modifier = this.drawWithContent {
    drawContent()
    val step = stepDp.toPx()
    val sw = strokeDp.toPx()
    val c = color.copy(alpha = alpha)
    var x = -size.height
    while (x < size.width + size.height) {
        drawLine(c, Offset(x, size.height), Offset(x + size.height, 0f), sw)
        x += step
    }
}
