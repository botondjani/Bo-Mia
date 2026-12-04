package app.tend.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.tend.core.Species
import app.tend.core.SpecialTime
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- The plants, drawn with light from the upper left: shaded stems, leaves, petals and fruit ----

internal val Soil = Color(0xFF8A6446)
internal val SoilDark = Color(0xFF6E4E37)
private val StemLight = Color(0xFF6FA866)
private val StemDark = Color(0xFF3F7440)
private val LeafLight = Color(0xFF8CC46F)
private val LeafDark = Color(0xFF4E8A47)
private val Dry = Color(0xFF9C7B57)
private val DryHead = Color(0xFF7D6650)

private fun Color.lighter(f: Float) = lerp(this, Color.White, f)
private fun Color.darker(f: Float) = lerp(this, Color.Black, f)

/** A round thing lit from the upper left: a berry, a bud, a flower's centre. */
private fun DrawScope.ball(color: Color, r: Float, c: Offset) {
    drawCircle(Brush.radialGradient(listOf(color.lighter(0.35f), color, color.darker(0.25f)), c + Offset(-r * 0.35f, -r * 0.35f), r * 1.5f), r, c)
}

/**
 * One plant, standing on the ground at ([cx], [ground]); [unit] is the cell's width. [growth] (0 to 1)
 * draws it part way up, for one still growing. A wilted one is a dry, bent stalk.
 */
fun DrawScope.drawPlant(species: Species, size: Int, grown: Boolean, cx: Float, ground: Float, unit: Float, growth: Float = 1f) {
    val g = growth.coerceIn(0.05f, 1f)
    val h = unit * (0.34f + 0.11f * size) * g
    val head = unit * (0.11f + 0.025f * size) * (0.4f + 0.6f * g)
    // A soft shadow where it stands.
    drawOval(Color.Black.copy(alpha = 0.13f), Offset(cx - unit * 0.17f, ground - unit * 0.035f), Size(unit * 0.34f, unit * 0.07f))
    if (!grown) {
        // A dry stalk, bent over, its head hanging.
        val p = Path().apply { moveTo(cx, ground); quadraticTo(cx + h * 0.1f, ground - h * 0.8f, cx + h * 0.42f, ground - h * 0.55f) }
        drawPath(p, Dry.darker(0.15f), style = Stroke(unit * 0.04f, cap = StrokeCap.Round))
        drawPath(p, Dry, style = Stroke(unit * 0.022f, cap = StrokeCap.Round))
        ball(DryHead, head * 0.55f, Offset(cx + h * 0.45f, ground - h * 0.48f))
        drawLine(Dry, Offset(cx, ground - h * 0.3f), Offset(cx - h * 0.18f, ground - h * 0.22f), unit * 0.03f, StrokeCap.Round)
        return
    }
    val sw = unit * 0.04f
    fun stem(top: Float = ground - h, bend: Float = 0f, w: Float = sw) {
        val p = Path().apply { moveTo(cx, ground); quadraticTo(cx + bend, (ground + top) / 2, cx, top) }
        drawPath(p, StemDark, style = Stroke(w, cap = StrokeCap.Round))
        // The lit side.
        withTransform({ translate(-w * 0.22f, 0f) }) { drawPath(p, StemLight, style = Stroke(w * 0.45f, cap = StrokeCap.Round)) }
    }
    /** A pointed leaf from the stem, lighter at the tip, with a midrib. */
    fun leaf(y: Float, right: Boolean, len: Float = h * 0.3f, light: Color = LeafLight, dark: Color = LeafDark, tilt: Float = 32f) {
        val dir = if (right) 1f else -1f
        val base = Offset(cx, y)
        rotate(-dir * tilt, base) {
            val tip = Offset(cx + dir * len, y)
            val p = Path().apply {
                moveTo(base.x, base.y)
                quadraticTo(cx + dir * len * 0.5f, y - len * 0.34f, tip.x, tip.y)
                quadraticTo(cx + dir * len * 0.5f, y + len * 0.26f, base.x, base.y)
                close()
            }
            drawPath(p, Brush.linearGradient(listOf(dark, light), base, tip))
            drawLine(dark.darker(0.1f).copy(alpha = 0.7f), base, Offset(cx + dir * len * 0.85f, y - len * 0.02f), unit * 0.006f, StrokeCap.Round)
        }
    }
    /**
     * A ring of petals seen a little from above (squashed), the back ring darker and turned half a
     * step, each petal deeper at its base and lighter at its tip.
     */
    fun bloom(c: Offset, n: Int, r: Float, len: Float, w: Float, color: Color, turn: Float = 0f, back: Boolean = true, tilt: Float = 0.78f) {
        withTransform({ scale(1f, tilt, c) }) {
            fun ring(col: Color, at: Float, l: Float) {
                for (i in 0 until n) rotate(at + i * 360f / n, c) {
                    val topLeft = Offset(c.x - w / 2, c.y - r - l)
                    drawOval(Brush.verticalGradient(listOf(col.lighter(0.25f), col, col.darker(0.12f)), topLeft.y, c.y - r), topLeft, Size(w, l))
                    if (col.luminance() > 0.8f) drawOval(Color(0xFF9AA79E).copy(alpha = 0.7f), topLeft, Size(w, l), style = Stroke(unit * 0.005f))
                }
            }
            if (back) ring(color.darker(0.14f), turn + 180f / n, len * 0.92f)
            ring(color, turn, len)
        }
    }
    val top = Offset(cx, ground - h)
    when (species) {
        Species.DAISY -> {
            stem(); leaf(ground - h * 0.32f, true); leaf(ground - h * 0.52f, false)
            bloom(top, 11, head * 0.25f, head * 0.85f, head * 0.38f, Color.White)
            ball(Color(0xFFF2C230), head * 0.36f, top)
        }
        Species.LAVENDER -> {
            for (k in -1..1) {
                val x = cx + k * unit * 0.075f
                val t = ground - h * (if (k == 0) 1f else 0.82f)
                drawLine(StemDark, Offset(cx, ground), Offset(x, t + head * 0.4f), unit * 0.026f, StrokeCap.Round)
                for (j in 5 downTo 0) ball(Color(0xFF8E6CC8), head * (0.2f - j * 0.012f), Offset(x + (if (j % 2 == 0) -1 else 1) * head * 0.11f, t + j * head * 0.27f))
            }
            leaf(ground - h * 0.12f, true, h * 0.3f); leaf(ground - h * 0.1f, false, h * 0.28f)
        }
        Species.POPPY -> {
            stem(bend = unit * 0.04f); leaf(ground - h * 0.3f, false)
            // A cup: two back petals darker, two front ones lit.
            val red = Color(0xFFE0452E)
            for ((i, a) in listOf(-2.3f, -0.85f).withIndex()) ball(red.darker(0.15f + i * 0.03f), head * 0.55f, top + Offset(cos(a) * head * 0.42f, sin(a) * head * 0.36f))
            drawCircle(Color(0xFF2B2522), head * 0.26f, top)
            for (a in listOf(2.4f, 0.75f)) ball(red, head * 0.55f, top + Offset(cos(a) * head * 0.44f, sin(a) * head * 0.3f))
            // The dark heart on top, with a ring of stamens.
            ball(Color(0xFF3A302C), head * 0.2f, top - Offset(0f, head * 0.12f))
            for (i in 0 until 8) { val an = i * PI.toFloat() / 4; drawCircle(Color(0xFF2B2522), head * 0.045f, top - Offset(0f, head * 0.12f) + Offset(cos(an) * head * 0.28f, sin(an) * head * 0.2f)) }
        }
        Species.CACTUS -> {
            val w = unit * (0.1f + 0.025f * size)
            val bh = h * 0.9f
            val green = Color(0xFF5E9E6B)
            fun pad(x: Float, y: Float, pw: Float, ph: Float) = drawRoundRect(
                Brush.horizontalGradient(listOf(green.lighter(0.25f), green, green.darker(0.3f)), x, x + pw), Offset(x, y), Size(pw, ph), androidx.compose.ui.geometry.CornerRadius(pw / 2),
            )
            if (size >= 2) {
                pad(cx + w * 0.3f, ground - bh * 0.62f, w * 0.75f, w * 0.38f)
                pad(cx + w * 0.72f, ground - bh * 0.88f, w * 0.4f, bh * 0.34f)
            }
            pad(cx - w / 2, ground - bh, w, bh)
            for (k in -1..1) drawLine(green.darker(0.35f).copy(alpha = 0.5f), Offset(cx + k * w * 0.22f, ground - bh * 0.92f), Offset(cx + k * w * 0.22f, ground - bh * 0.06f), unit * 0.006f)
            for (j in 1..4) drawCircle(Color(0xFFE8F2D8), unit * 0.006f, Offset(cx - w * 0.22f + (j % 2) * w * 0.44f, ground - bh * j / 5f))
            if (size >= 3) bloom(Offset(cx, ground - bh), 6, w * 0.06f, w * 0.26f, w * 0.18f, Color(0xFFF28BB0), back = false)
        }
        Species.STRAWBERRY -> {
            for (k in listOf(-1, 1, 0)) leaf(ground - unit * 0.03f, k > 0 || (k == 0), unit * 0.16f, tilt = if (k == 0) 70f else 18f)
            val berries = size.coerceAtMost(3)
            for (b in 0 until berries) {
                val bx = cx + (b - (berries - 1) / 2f) * unit * 0.12f
                val by = ground - unit * 0.02f
                val berry = Path().apply { moveTo(bx - head * 0.45f, by - head * 0.6f); quadraticTo(bx, by + head * 0.75f, bx + head * 0.45f, by - head * 0.6f); close() }
                drawPath(berry, Brush.radialGradient(listOf(Color(0xFFF2626C), Color(0xFFE03C4A), Color(0xFFB02634)), Offset(bx - head * 0.15f, by - head * 0.4f), head * 0.9f))
                for ((dx, dy) in listOf(-0.15f to 0.35f, 0.14f to 0.2f, 0f to 0.05f, -0.2f to 0.1f, 0.2f to 0.42f)) drawCircle(Color(0xFFFFE08A), head * 0.04f, Offset(bx + head * dx, by - head * dy))
                for (k in -1..1) drawLine(LeafDark, Offset(bx, by - head * 0.6f), Offset(bx + k * head * 0.28f, by - head * 0.72f), unit * 0.012f, StrokeCap.Round)
            }
        }
        Species.TULIP -> {
            stem(); leaf(ground - h * 0.22f, true, h * 0.48f, tilt = 55f); leaf(ground - h * 0.15f, false, h * 0.42f, tilt = 58f)
            val c = Color(0xFFE5508A)
            // The back petal, then the two lit front ones overlapping in the middle.
            drawPath(Path().apply { moveTo(top.x - head * 0.35f, top.y + head * 0.2f); lineTo(top.x, top.y - head * 0.7f); lineTo(top.x + head * 0.35f, top.y + head * 0.2f); close() }, c.darker(0.2f))
            for (side in listOf(-1f, 1f)) drawPath(Path().apply {
                moveTo(top.x + side * head * 0.62f, top.y - head * 0.5f)
                quadraticTo(top.x + side * head * 0.68f, top.y + head * 0.45f, top.x, top.y + head * 0.48f)
                quadraticTo(top.x - side * head * 0.15f, top.y - head * 0.1f, top.x + side * head * 0.62f, top.y - head * 0.5f)
                close()
            }, Brush.horizontalGradient(if (side < 0) listOf(c.lighter(0.3f), c) else listOf(c, c.darker(0.18f)), top.x - head * 0.7f, top.x + head * 0.7f))
        }
        Species.SUNFLOWER -> {
            val tall = ground - h * 1.05f
            stem(tall, w = sw * 1.2f); leaf(ground - h * 0.38f, true, h * 0.34f); leaf(ground - h * 0.6f, false, h * 0.32f)
            val c = Offset(cx, tall)
            bloom(c, 15, head * 0.42f, head * 0.78f, head * 0.32f, Color(0xFFF5C02B), tilt = 0.85f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF8A5A33), Color(0xFF5E3A20)), c - Offset(head * 0.12f, head * 0.12f), head * 0.6f), head * 0.5f, c)
            for (i in 0 until 10) {
                val a = i * 2.4f
                drawCircle(Color(0xFF3E2614).copy(alpha = 0.55f), head * 0.035f, c + Offset(cos(a) * head * 0.04f * i, sin(a) * head * 0.04f * i))
            }
        }
        Species.ASTER -> {
            stem(); leaf(ground - h * 0.4f, true); leaf(ground - h * 0.6f, false)
            bloom(top, 18, head * 0.22f, head * 0.75f, head * 0.17f, Color(0xFFA77BD8))
            ball(Color(0xFFF2C230), head * 0.28f, top)
        }
        Species.SNOWDROP -> {
            val tip = Offset(cx + h * 0.22f, ground - h * 0.92f)
            val p = Path().apply { moveTo(cx, ground); quadraticTo(cx, ground - h * 1.05f, tip.x, tip.y) }
            drawPath(p, StemDark, style = Stroke(unit * 0.032f, cap = StrokeCap.Round))
            leaf(ground - h * 0.1f, false, h * 0.48f, Color(0xFF9CCBA6), Color(0xFF5F9A72), tilt = 62f)
            leaf(ground - h * 0.08f, true, h * 0.36f, Color(0xFF9CCBA6), Color(0xFF5F9A72), tilt = 68f)
            for (k in listOf(-1, 1, 0)) {
                val o = Offset(tip.x - head * 0.22f + k * head * 0.2f, tip.y)
                drawOval(Brush.horizontalGradient(listOf(Color.White, Color(0xFFDCE6E0)), o.x, o.x + head * 0.44f), o, Size(head * 0.44f, head * 0.95f))
                drawOval(Color(0xFF9AA79E).copy(alpha = 0.7f), o, Size(head * 0.44f, head * 0.95f), style = Stroke(unit * 0.005f))
            }
            ball(Color(0xFF9CCB8E), head * 0.14f, tip)
        }
        Species.PUMPKIN -> {
            val w = unit * (0.16f + 0.04f * size)
            val ph = w * 0.72f
            leaf(ground - ph * 0.2f, false, w * 0.55f, tilt = 10f)
            drawLine(StemDark, Offset(cx, ground - ph), Offset(cx + w * 0.08f, ground - ph - w * 0.22f), unit * 0.04f, StrokeCap.Round)
            val orange = Color(0xFFE9822E)
            for (k in listOf(-1, 1, 0)) {
                val x = cx - w / 2 + k * w * 0.2f
                drawOval(Brush.radialGradient(listOf(orange.lighter(if (k == 0) 0.3f else 0.12f), orange, orange.darker(0.3f)), Offset(x + w * 0.35f, ground - ph * 0.7f), w * 0.8f), Offset(x, ground - ph), Size(w, ph))
            }
            if (size >= 3 && SpecialTime.HALLOWEEN.on(LocalDate.now())) {
                val face = Color(0xFFFFE27A)
                drawCircle(face, w * 0.07f, Offset(cx - w * 0.15f, ground - ph * 0.6f)); drawCircle(face, w * 0.07f, Offset(cx + w * 0.15f, ground - ph * 0.6f))
                drawArc(face, 10f, 160f, false, Offset(cx - w * 0.2f, ground - ph * 0.55f), Size(w * 0.4f, ph * 0.35f), style = Stroke(w * 0.05f))
            }
        }
        Species.HELLEBORE -> {
            stem(bend = -unit * 0.03f)
            leaf(ground - h * 0.3f, true, h * 0.36f, Color(0xFF5E9A63), Color(0xFF2F6A3E)); leaf(ground - h * 0.24f, false, h * 0.36f, Color(0xFF5E9A63), Color(0xFF2F6A3E))
            bloom(top, 5, head * 0.1f, head * 0.6f, head * 0.6f, Color(0xFFF6E6EC))
            ball(Color(0xFFCFE08A), head * 0.24f, top)
        }
        Species.ST_JOHNS_WORT -> {
            stem(); leaf(ground - h * 0.4f, true); leaf(ground - h * 0.55f, false)
            bloom(top, 5, head * 0.12f, head * 0.6f, head * 0.45f, Color(0xFFF7CB2F), 18f)
            for (i in 0 until 12) {
                val a = i * 2 * PI.toFloat() / 12
                drawLine(Color(0xFFE59A1E), top, top + Offset(cos(a) * head * 0.55f, sin(a) * head * 0.45f), unit * 0.008f)
            }
            ball(Color(0xFFE59A1E), head * 0.14f, top)
        }
    }
}

