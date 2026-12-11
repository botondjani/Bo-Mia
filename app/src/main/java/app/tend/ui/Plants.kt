package app.tend.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import app.tend.core.Species
import app.tend.core.SpecialTime
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- The plants: painted with light from the upper left. Each grows into a clump as it gets bigger,
// ---- and no two are quite alike (a seed varies heights, leans and petals).

internal val Soil = Color(0xFF8A6446)
internal val SoilDark = Color(0xFF6E4E37)
private val StemLight = Color(0xFF7DB36A)
private val StemDark = Color(0xFF477A3E)
private val LeafLight = Color(0xFF8FC874)
private val LeafDark = Color(0xFF3F7A3C)
private val Dry = Color(0xFFA2825C)

private fun Color.lighter(f: Float) = lerp(this, Color.White, f)
private fun Color.darker(f: Float) = lerp(this, Color.Black, f)

/** A small, repeatable randomness: the same seed draws the same plant. */
private class Rng(seed: Int) {
    private var s = seed.toLong() * 2654435761L + 97
    fun next(): Float { s = (s * 6364136223846793005L + 1442695040888963407L); return ((s ushr 33) % 10_000) / 10_000f }
    /** A value in -[a]..[a]. */
    fun pm(a: Float) = (next() * 2 - 1) * a
}

/** A round thing lit from the upper left: a berry, a bud, a flower's centre. */
private fun DrawScope.ball(color: Color, r: Float, c: Offset) =
    drawCircle(Brush.radialGradient(listOf(color.lighter(0.35f), color, color.darker(0.28f)), c + Offset(-r * 0.35f, -r * 0.4f), r * 1.5f), r, c)

/** A petal pointing up from (0, 0): narrow at the base, widest past the middle, a rounded tip. */
private fun petalPath(len: Float, w: Float, notch: Boolean = false) = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-w * 0.32f, -len * 0.18f, -w * 0.56f, -len * 0.58f, -w * 0.42f, -len * 0.86f)
    if (notch) { quadraticTo(-w * 0.2f, -len * 1.02f, 0f, -len * 0.93f); quadraticTo(w * 0.2f, -len * 1.02f, w * 0.42f, -len * 0.86f) }
    else quadraticTo(0f, -len * 1.06f, w * 0.42f, -len * 0.86f)
    cubicTo(w * 0.56f, -len * 0.58f, w * 0.32f, -len * 0.18f, 0f, 0f)
    close()
}

/** One petal at [c], turned [deg] (0 = up), deeper at the base and lighter at the tip, with a crease. */
private fun DrawScope.petal(c: Offset, deg: Float, len: Float, w: Float, base: Color, tip: Color, crease: Boolean = true, notch: Boolean = false) =
    withTransform({ translate(c.x, c.y); rotate(deg, Offset.Zero) }) {
        val p = petalPath(len, w, notch)
        drawPath(p, Brush.linearGradient(listOf(base, tip, tip.lighter(0.15f)), Offset(0f, 0f), Offset(0f, -len)))
        // A hairline edge, so overlapping petals (and plants) stay apart.
        drawPath(p, base.darker(0.35f).copy(alpha = 0.16f * base.alpha), style = Stroke(w * 0.035f))
        if (crease) drawLine(base.darker(0.25f).copy(alpha = 0.28f), Offset(0f, -len * 0.12f), Offset(0f, -len * 0.7f), w * 0.07f, StrokeCap.Round)
    }

/**
 * A flower head of [n] petals seen a little from above ([tilt] squashes it), a back ring a shade darker
 * and turned half a step, each petal a touch different; a soft shadow under the front ring.
 */
private fun DrawScope.head(
    c: Offset, n: Int, len: Float, w: Float, base: Color, tip: Color, rng: Rng,
    tilt: Float = 0.8f, turn: Float = 0f, back: Boolean = true, notch: Boolean = false, crease: Boolean = true,
) = withTransform({ scale(1f, tilt, c) }) {
    if (back) for (i in 0 until n) petal(c, turn + (i + 0.5f) * 360f / n + rng.pm(4f), len * (0.9f + rng.pm(0.05f)), w, base.darker(0.12f), tip.darker(0.1f), false, notch)
    for (i in 0 until n) petal(c + Offset(0f, len * 0.05f), turn + i * 360f / n, len, w, Color.Black.copy(alpha = 0.07f), Color.Black.copy(alpha = 0.05f), false, notch)
    for (i in 0 until n) petal(c, turn + i * 360f / n + rng.pm(5f), len * (0.95f + rng.pm(0.06f)), w * (0.95f + rng.pm(0.06f)), base, tip, crease, notch)
}

/** A gently curved stem from the ground to [top], two-toned: the lit side lighter. */
private fun DrawScope.stem(from: Offset, top: Offset, w: Float, bend: Float, dark: Color = StemDark, light: Color = StemLight) {
    val p = Path().apply { moveTo(from.x, from.y); quadraticTo(from.x + bend, (from.y + top.y) / 2, top.x, top.y) }
    drawPath(p, dark, style = Stroke(w, cap = StrokeCap.Round))
    withTransform({ translate(-w * 0.22f, 0f) }) { drawPath(p, light, style = Stroke(w * 0.42f, cap = StrokeCap.Round)) }
}

/** A leaf from [base] towards [deg] (0 = up): pointed, or spoon-shaped ([spoon]), with a midrib. */
private fun DrawScope.leaf(base: Offset, deg: Float, len: Float, w: Float, light: Color = LeafLight, dark: Color = LeafDark, spoon: Boolean = false, serrate: Boolean = false) =
    withTransform({ translate(base.x, base.y); rotate(deg, Offset.Zero) }) {
        val p = Path().apply {
            moveTo(0f, 0f)
            if (spoon) {
                cubicTo(-w * 0.12f, -len * 0.35f, -w * 0.6f, -len * 0.55f, -w * 0.5f, -len * 0.85f)
                quadraticTo(0f, -len * 1.1f, w * 0.5f, -len * 0.85f)
                cubicTo(w * 0.6f, -len * 0.55f, w * 0.12f, -len * 0.35f, 0f, 0f)
            } else if (serrate) {
                quadraticTo(-w * 0.6f, -len * 0.2f, -w * 0.5f, -len * 0.5f)
                for (k in 1..4) { val y = -len * (0.5f + k * 0.11f); lineTo(-w * (0.5f - k * 0.1f) - w * 0.08f, y + len * 0.03f); lineTo(-w * (0.5f - k * 0.1f), y) }
                lineTo(0f, -len)
                for (k in 4 downTo 1) { val y = -len * (0.5f + k * 0.11f); lineTo(w * (0.5f - k * 0.1f), y); lineTo(w * (0.5f - k * 0.1f) + w * 0.08f, y + len * 0.03f) }
                lineTo(w * 0.5f, -len * 0.5f)
                quadraticTo(w * 0.6f, -len * 0.2f, 0f, 0f)
            } else {
                quadraticTo(-w * 0.62f, -len * 0.45f, 0f, -len)
                quadraticTo(w * 0.62f, -len * 0.45f, 0f, 0f)
            }
            close()
        }
        drawPath(p, Brush.linearGradient(listOf(dark, light), Offset(-w * 0.4f, 0f), Offset(w * 0.3f, -len)))
        // The lit edge, and a darker one in shade: a leaf, not a cut-out.
        drawPath(p, dark.darker(0.3f).copy(alpha = 0.3f), style = Stroke(w * 0.05f))
        clipPath(p) { withTransform({ translate(w * 0.06f, 0f) }) { drawPath(p, light.lighter(0.35f).copy(alpha = 0.35f), style = Stroke(w * 0.08f)) } }
        drawLine(dark.darker(0.15f).copy(alpha = 0.55f), Offset(0f, 0f), Offset(0f, -len * 0.86f), w * 0.05f, StrokeCap.Round)
    }

/**
 * One plant, standing on the ground at ([cx], [ground]); [unit] sets its scale (a grown plant of
 * size 4 is about [unit] tall). [growth] (0 to 1) draws it part way, for one still growing; [seed]
 * makes each one its own. A wilted one is dry and bent.
 */
fun DrawScope.drawPlant(species: Species, size: Int, grown: Boolean, cx: Float, ground: Float, unit: Float, growth: Float = 1f, seed: Int = 0, flourish: Boolean = true) =
    if (grown) plantBody(species, size, cx, ground, unit, growth, seed, flourish) else dried(species, size, cx, ground, unit, seed)

private fun DrawScope.plantBody(species: Species, size: Int, cx: Float, ground: Float, unit: Float, growth: Float, seed: Int, flourish: Boolean) {
    val g = growth.coerceIn(0.05f, 1f)
    val rng = Rng(seed * 31 + species.ordinal * 7 + size)
    val h = unit * (0.4f + 0.1f * size) * g
    val r = unit * (0.078f + 0.01f * size) * (0.45f + 0.55f * g) // a flower head's petal length
    val sw = unit * 0.026f
    val at = Offset(cx, ground)
    /** How many heads: one, then a clump. */
    val heads = when (size) { 1, 2 -> 1; 3 -> 2; 4 -> 3; else -> 4 }
    /** Where the heads stand: (x offset, height share), the tallest in the middle. */
    fun spots(n: Int) = (0 until n).map { i ->
        val k = if (n == 1) 0f else (i - (n - 1) / 2f) / ((n - 1) / 2f)
        Offset(k * unit * (0.1f + 0.025f * n) + rng.pm(unit * 0.02f), 1f - kotlin.math.abs(k) * 0.22f + rng.pm(0.05f))
    }
    when (species) {
        Species.DAISY -> {
            val r = r * 1.45f
            val h = h * 0.82f
            // A rosette of spoon-shaped leaves at the foot, then the stems.
            for (i in 0 until 5) leaf(at + Offset(0f, -unit * 0.01f), -70f + i * 35f + rng.pm(8f), unit * (0.13f + 0.02f * size), unit * 0.07f, spoon = true)
            val pink = rng.next() > 0.5f
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.4f, ground - h * s.y)
                stem(at + Offset(s.x * 0.3f, 0f), top, sw, rng.pm(unit * 0.05f))
                head(top, 20, r, r * 0.24f, Color(0xFFECEBE0), if (pink) Color(0xFFFFF0F4) else Color.White, rng, tilt = 0.74f + rng.pm(0.08f), turn = rng.pm(20f), crease = false)
                // Tips blushing pink, like a lawn daisy.
                if (pink) withTransform({ scale(1f, 0.74f, top) }) { for (i in 0 until 20) { val a = i * 2 * PI.toFloat() / 20; drawCircle(Color(0xFFF2A5BC).copy(alpha = 0.45f), r * 0.06f, top + Offset(sin(a) * r * 0.97f, -cos(a) * r * 0.97f)) } }
                // The golden centre: a dome of tiny florets.
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE680), Color(0xFFF2B21C), Color(0xFFC7880E)), top + Offset(-r * 0.1f, -r * 0.12f), r * 0.42f), r * 0.32f, top)
                for (i in 0 until 22) {
                    val a = i * 2.39996f; val d = r * 0.29f * kotlin.math.sqrt(i / 22f)
                    drawCircle(Color(0xFFB8780A).copy(alpha = 0.45f), r * 0.025f, top + Offset(cos(a) * d, sin(a) * d * 0.8f))
                }
            }
            // A bud waiting, once it's a clump.
            if (size >= 2) {
                val b = Offset(cx - unit * 0.12f, ground - h * 0.55f)
                stem(at, b, sw * 0.8f, -unit * 0.04f)
                drawOval(Brush.verticalGradient(listOf(Color.White, Color(0xFFF4C8D6)), b.y - r * 0.4f, b.y), b - Offset(r * 0.16f, r * 0.4f), Size(r * 0.32f, r * 0.42f))
                for (k in -1..1) leaf(b + Offset(0f, r * 0.05f), k * 30f, r * 0.3f, r * 0.14f)
            }
        }
        Species.LAVENDER -> {
            // A grey-green clump of narrow leaves, then the spikes.
            for (i in 0 until 9) leaf(at, -55f + i * 13.5f + rng.pm(4f), unit * (0.16f + rng.pm(0.03f)), unit * 0.03f, Color(0xFFA9C2A0), Color(0xFF5E7C5C))
            val spikes = 2 + size
            for (i in 0 until spikes) {
                val k = (i - (spikes - 1) / 2f) / ((spikes - 1) / 2f)
                val top = Offset(cx + k * unit * 0.16f + rng.pm(unit * 0.015f), ground - h * (1f - kotlin.math.abs(k) * 0.18f + rng.pm(0.04f)))
                stem(at + Offset(k * unit * 0.02f, 0f), top, sw * 0.75f, k * unit * 0.03f, Color(0xFF5E7C5C), Color(0xFF93AE8A))
                // Many small florets along the top of the spike, thinning to the tip, three purples.
                val purples = listOf(Color(0xFF6E4BA8), Color(0xFF8A66C4), Color(0xFFAE90E0))
                val n = 24
                for (j in n - 1 downTo 0) {
                    val t = j / (n - 1f)
                    val y = top.y + t * h * 0.34f
                    val fr = unit * (0.014f + 0.012f * t)
                    val side = if (j % 2 == 0) -1f else 1f
                    val p = Offset(top.x + side * fr * (0.35f + rng.pm(0.15f)), y + rng.pm(fr * 0.15f))
                    drawOval(Brush.radialGradient(listOf(purples[2], purples[(j + i) % 2]), p - Offset(fr * 0.3f, fr * 0.3f), fr * 1.4f), p - Offset(fr * 0.6f, fr * 0.75f), Size(fr * 1.2f, fr * 1.5f))
                    if (j % 3 == 0) drawOval(Color(0xFF5A6E58).copy(alpha = 0.5f), p + Offset(-fr * 0.2f, fr * 0.3f), Size(fr * 0.4f, fr * 0.5f))
                }
                ball(Color(0xFF9B7FD0), r * 0.1f, top - Offset(0f, r * 0.08f))
            }
        }
        Species.POPPY -> {
            leaf(at, -38f, unit * 0.16f, unit * 0.06f, serrate = true); leaf(at, 42f, unit * 0.14f, unit * 0.06f, serrate = true)
            val red = Color(0xFFE5402A)
            spots(when { size >= 5 -> 3; size >= 3 -> 2; else -> 1 }).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.6f, ground - h * s.y)
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 0.8f, rng.pm(unit * 0.07f))
                val pr = r * 1.35f
                // Four broad, papery petals opening into a bowl, each dark at its base.
                head(top, 4, pr, pr * 1.35f, Color(0xFF3A1210), red, rng, tilt = 0.7f, turn = 45f + rng.pm(10f), crease = true)
                // Light catching the edges.
                withTransform({ scale(1f, 0.7f, top) }) { for (i in 0 until 4) { val an = (45f + i * 90f) * PI.toFloat() / 180; drawCircle(Color.White.copy(alpha = 0.12f), pr * 0.22f, top + Offset(sin(an) * pr * 0.72f, -cos(an) * pr * 0.72f)) } }
                // The seed head: a pale green cap with its dark star, ringed by stamens.
                for (i in 0 until 18) { val a = i * 2 * PI.toFloat() / 18; drawCircle(Color(0xFF231817), pr * 0.035f, top + Offset(cos(a) * pr * 0.3f, sin(a) * pr * 0.21f)) }
                ball(Color(0xFF8FA27A), pr * 0.17f, top)
                for (i in 0 until 8) { val a = i * PI.toFloat() / 4; drawLine(Color(0xFF3A2F3E), top, top + Offset(cos(a) * pr * 0.15f, sin(a) * pr * 0.11f), unit * 0.005f, StrokeCap.Round) }
            }
            // A nodding bud.
            if (size >= 2) {
                val b = Offset(cx - unit * 0.13f, ground - h * 0.6f)
                drawPath(Path().apply { moveTo(cx, ground); quadraticTo(cx - unit * 0.16f, ground - h * 0.8f, b.x, b.y) }, StemDark, style = Stroke(sw * 0.7f, cap = StrokeCap.Round))
                drawOval(Brush.linearGradient(listOf(Color(0xFF9DBB7E), Color(0xFF5E8A4C)), b, b + Offset(r * 0.3f, r * 0.5f)), b - Offset(r * 0.16f, 0f), Size(r * 0.32f, r * 0.5f))
            }
        }
        Species.CACTUS -> {
            // A little mound of sand, then the column and its arms, ribbed and spined.
            drawOval(Brush.verticalGradient(listOf(Color(0xFFE8D3A6), Color(0xFFC9A974)), ground - unit * 0.05f, ground + unit * 0.02f), Offset(cx - unit * 0.15f, ground - unit * 0.05f), Size(unit * 0.3f, unit * 0.07f))
            val w = unit * (0.11f + 0.02f * size)
            val bh = h * 0.92f
            val green = Color(0xFF5E9E6B)
            fun pad(x: Float, y: Float, pw: Float, ph: Float) {
                drawRoundRect(Brush.horizontalGradient(listOf(green.lighter(0.3f), green, green.darker(0.35f)), x, x + pw), Offset(x, y), Size(pw, ph), androidx.compose.ui.geometry.CornerRadius(pw / 2))
                for (k in 1..2) drawLine(green.darker(0.4f).copy(alpha = 0.35f), Offset(x + pw * k / 3f, y + pw * 0.3f), Offset(x + pw * k / 3f, y + ph - pw * 0.15f), unit * 0.005f)
                var yy = y + pw * 0.35f
                while (yy < y + ph - pw * 0.2f) { for (k in 1..2) { val p = Offset(x + pw * k / 3f, yy); drawCircle(Color(0xFFF4F1E0), unit * 0.006f, p); drawLine(Color(0xFFF4F1E0), p, p + Offset(unit * 0.012f, -unit * 0.008f), unit * 0.0025f) }; yy += unit * 0.04f }
            }
            if (size >= 2) { pad(cx + w * 0.32f, ground - bh * 0.6f, w * 0.75f, w * 0.38f); pad(cx + w * 0.74f, ground - bh * 0.9f, w * 0.4f, bh * 0.36f) }
            if (size >= 4) { pad(cx - w * 1.05f, ground - bh * 0.48f, w * 0.7f, w * 0.34f); pad(cx - w * 1.1f, ground - bh * 0.72f, w * 0.38f, bh * 0.28f) }
            pad(cx - w / 2, ground - bh, w, bh)
            if (size >= 3) head(Offset(cx, ground - bh + w * 0.05f), 8, w * 0.32f, w * 0.18f, Color(0xFFE86C9A), Color(0xFFFFB3CF), rng, tilt = 0.6f)
            if (size >= 5) head(Offset(cx + w * 0.93f, ground - bh * 0.9f + w * 0.05f), 8, w * 0.26f, w * 0.15f, Color(0xFFE86C9A), Color(0xFFFFB3CF), rng, tilt = 0.6f)
        }
        Species.STRAWBERRY -> {
            // Three-part, toothed leaves on short stalks, white flowers, and red berries with their seeds.
            for (i in 0 until 3 + size / 2) {
                val a = -60f + i * (120f / (2 + size / 2)) + rng.pm(6f)
                val tip = at + Offset(sin(a * PI.toFloat() / 180) * unit * 0.16f, -cos(a * PI.toFloat() / 180) * unit * 0.13f)
                drawLine(StemDark, at, tip, sw * 0.6f, StrokeCap.Round)
                for (k in -1..1) leaf(tip, a + k * 38f, unit * 0.08f, unit * 0.06f, serrate = true)
            }
            if (size >= 2) {
                val f = at + Offset(-unit * 0.1f, -unit * 0.2f)
                drawLine(StemDark, at, f, sw * 0.5f, StrokeCap.Round)
                head(f, 5, r * 0.5f, r * 0.45f, Color(0xFFF6F2E4), Color.White, rng, tilt = 0.85f, back = false, crease = false)
                ball(Color(0xFFF2C230), r * 0.12f, f)
            }
            val berries = size.coerceAtMost(4)
            for (b in 0 until berries) {
                val bx = cx + (b - (berries - 1) / 2f) * unit * 0.1f + unit * 0.03f
                val by = ground - unit * 0.015f - (b % 2) * unit * 0.02f
                val br = r * 0.6f
                val berry = Path().apply { moveTo(bx - br * 0.55f, by - br * 0.75f); cubicTo(bx - br * 0.7f, by + br * 0.1f, bx - br * 0.1f, by + br * 0.65f, bx, by + br * 0.7f); cubicTo(bx + br * 0.1f, by + br * 0.65f, bx + br * 0.7f, by + br * 0.1f, bx + br * 0.55f, by - br * 0.75f); close() }
                drawPath(berry, Brush.radialGradient(listOf(Color(0xFFFF7A70), Color(0xFFE2343F), Color(0xFFA51E2C)), Offset(bx - br * 0.2f, by - br * 0.35f), br * 1.2f))
                drawOval(Color.White.copy(alpha = 0.35f), Offset(bx - br * 0.38f, by - br * 0.6f), Size(br * 0.22f, br * 0.4f))
                for (i in 0 until 8) drawCircle(Color(0xFFFFE08A), br * 0.045f, Offset(bx + br * (((i * 37) % 9) / 9f - 0.45f) * 0.9f, by - br * 0.5f + br * ((i * 53 % 7) / 7f) * 1.0f))
                for (k in -2..2) leaf(Offset(bx, by - br * 0.72f), k * 40f, br * 0.35f, br * 0.2f)
            }
        }
        Species.TULIP -> {
            leaf(at, -16f, h * 0.62f, unit * 0.1f); leaf(at, 22f, h * 0.55f, unit * 0.09f)
            val c = listOf(Color(0xFFE5508A), Color(0xFFE8473C), Color(0xFFF0A93A))[(seed and 0x7fffffff) % 3]
            spots(when { size >= 5 -> 3; size >= 3 -> 2; else -> 1 }).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.2f, ground - h * s.y)
                stem(at, top, sw, rng.pm(unit * 0.03f))
                val hr = r * 1.1f
                // The back petal, then two lit front ones overlapping, a cup.
                petal(top + Offset(0f, hr * 0.3f), 0f, hr * 1.05f, hr * 0.9f, c.darker(0.35f), c.darker(0.15f), false)
                petal(top + Offset(-hr * 0.08f, hr * 0.32f), -14f, hr, hr * 0.85f, c.darker(0.1f), c.lighter(0.25f))
                petal(top + Offset(hr * 0.08f, hr * 0.32f), 14f, hr, hr * 0.85f, c.darker(0.2f), c)
            }
        }
        Species.SUNFLOWER -> {
            val top = Offset(cx + rng.pm(unit * 0.02f), ground - h * 1.12f)
            stem(at, top, sw * 1.4f, rng.pm(unit * 0.04f))
            for ((y, d) in listOf(0.35f to -60f, 0.55f to 55f, 0.72f to -50f)) leaf(Offset(cx, ground - h * y), d, unit * 0.15f, unit * 0.12f, serrate = true)
            val hr = r * 1.15f
            head(top, 20, hr, hr * 0.28f, Color(0xFFE39A12), Color(0xFFFFCF33), rng, tilt = 0.86f, crease = false)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF8A5A33), Color(0xFF4E2F17)), top - Offset(hr * 0.12f, hr * 0.12f), hr * 0.7f), hr * 0.48f, top)
            for (i in 0 until 40) { val a = i * 2.39996f; val d = hr * 0.44f * kotlin.math.sqrt(i / 40f); drawCircle(Color(0xFF2E1A0B).copy(alpha = 0.5f), hr * 0.03f, top + Offset(cos(a) * d, sin(a) * d * 0.86f)) }
            if (size >= 4) {
                val t2 = Offset(cx - unit * 0.14f, ground - h * 0.7f)
                stem(at, t2, sw, -unit * 0.05f)
                head(t2, 16, hr * 0.7f, hr * 0.22f, Color(0xFFE39A12), Color(0xFFFFCF33), rng, tilt = 0.8f, crease = false)
                drawCircle(Color(0xFF5E3A20), hr * 0.32f, t2)
            }
        }
        Species.ASTER -> {
            for (k in -1..1) leaf(Offset(cx, ground - h * (0.3f + 0.15f * (k + 1))), k * 55f + 10f, unit * 0.1f, unit * 0.04f)
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.4f, ground - h * s.y)
                stem(at, top, sw * 0.9f, rng.pm(unit * 0.04f))
                head(top, 22, r * 0.95f, r * 0.16f, Color(0xFF8460C2), Color(0xFFB896E6), rng, tilt = 0.78f, crease = false)
                ball(Color(0xFFF2C230), r * 0.24f, top)
            }
        }
        Species.SNOWDROP -> {
            for (d in listOf(-12f, 14f, -4f)) leaf(at, d, h * 0.62f, unit * 0.05f, Color(0xFFA8CFB2), Color(0xFF5F9A72))
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val tip = Offset(cx + s.x + unit * 0.09f, ground - h * 0.94f * s.y)
                drawPath(Path().apply { moveTo(cx + s.x * 0.3f, ground); quadraticTo(cx + s.x, ground - h * 1.06f * s.y, tip.x, tip.y) }, StemDark, style = Stroke(sw * 0.85f, cap = StrokeCap.Round))
                // A drooping bell: three white tepals, the middle one shorter with its green mark.
                val br = r * 0.95f
                for (d in listOf(155f, 205f)) petal(tip, d, br, br * 0.6f, Color(0xFFE7EEE8), Color.White, false)
                petal(tip, 180f, br * 0.78f, br * 0.52f, Color(0xFFE2EBE4), Color(0xFFF7FAF7), false)
                drawCircle(Color(0xFF7CB37A), br * 0.08f, tip + Offset(0f, br * 0.7f))
                ball(Color(0xFF9CCB8E), br * 0.13f, tip)
            }
        }
        Species.PUMPKIN -> {
            val w = unit * (0.17f + 0.045f * size)
            val ph = w * 0.7f
            leaf(at + Offset(-w * 0.4f, 0f), -70f, w * 0.55f, w * 0.5f, serrate = true)
            drawPath(Path().apply { moveTo(cx + w * 0.5f, ground); quadraticTo(cx + w * 0.9f, ground - w * 0.2f, cx + w * 0.75f, ground - w * 0.45f) }, StemDark, style = Stroke(unit * 0.008f))
            drawLine(Color(0xFF6B5A2E), Offset(cx, ground - ph), Offset(cx + w * 0.06f, ground - ph - w * 0.2f), unit * 0.03f, StrokeCap.Round)
            val orange = Color(0xFFE9822E)
            for (k in listOf(-2, 2, -1, 1, 0)) {
                val x = cx + k * w * 0.12f
                val ow = w * (0.5f - kotlin.math.abs(k) * 0.05f)
                drawOval(Brush.radialGradient(listOf(orange.lighter(if (k == 0) 0.35f else 0.12f), orange, orange.darker(0.32f)), Offset(x - ow * 0.15f, ground - ph * 0.75f), ow), Offset(x - ow / 2, ground - ph), Size(ow, ph))
            }
            if (size >= 3 && SpecialTime.HALLOWEEN.on(LocalDate.now())) {
                val face = Color(0xFFFFE27A)
                drawCircle(face, w * 0.06f, Offset(cx - w * 0.14f, ground - ph * 0.6f)); drawCircle(face, w * 0.06f, Offset(cx + w * 0.14f, ground - ph * 0.6f))
                drawArc(face, 10f, 160f, false, Offset(cx - w * 0.18f, ground - ph * 0.55f), Size(w * 0.36f, ph * 0.35f), style = Stroke(w * 0.045f))
            }
        }
        Species.HELLEBORE -> {
            for (d in listOf(-55f, -20f, 25f, 60f)) leaf(at, d + rng.pm(6f), unit * 0.17f, unit * 0.08f, Color(0xFF5E9A63), Color(0xFF2F6A3E), serrate = true)
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.3f, ground - h * 0.8f * s.y)
                stem(at, top, sw, rng.pm(unit * 0.05f), Color(0xFF6E5A4E), Color(0xFF9B8475))
                head(top, 5, r * 0.85f, r * 0.85f, Color(0xFFE8C9D4), Color(0xFFFBF2F5), rng, tilt = 0.75f, turn = 36f)
                for (i in 0 until 14) { val a = i * 2 * PI.toFloat() / 14; drawCircle(Color(0xFFE6D36A), r * 0.045f, top + Offset(cos(a) * r * 0.22f, sin(a) * r * 0.18f)) }
                ball(Color(0xFFB7CF7A), r * 0.14f, top)
            }
        }
        Species.ST_JOHNS_WORT -> {
            for (y in listOf(0.3f, 0.5f, 0.68f)) for (d in listOf(-62f, 62f)) leaf(Offset(cx, ground - h * y), d, unit * 0.07f, unit * 0.035f)
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.3f, ground - h * s.y)
                stem(at, top, sw * 0.85f, rng.pm(unit * 0.03f))
                head(top, 5, r * 0.75f, r * 0.55f, Color(0xFFF2B51E), Color(0xFFFFDA4A), rng, tilt = 0.8f, turn = 18f, back = false)
                for (i in 0 until 16) { val a = i * 2 * PI.toFloat() / 16; drawLine(Color(0xFFE59A1E), top, top + Offset(cos(a) * r * 0.5f, sin(a) * r * 0.4f), unit * 0.004f); drawCircle(Color(0xFFC77A10), unit * 0.006f, top + Offset(cos(a) * r * 0.5f, sin(a) * r * 0.4f)) }
            }
        }
        Species.CORNFLOWER -> {
            // Narrow grey-green leaves, wiry stems, and the blue heads: a ring of frilled florets round a dark heart.
            for (i in 0 until 5) leaf(at, -48f + i * 24f + rng.pm(5f), unit * (0.13f + rng.pm(0.02f)), unit * 0.024f, Color(0xFFA9C2A4), Color(0xFF54735A))
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.5f, ground - h * s.y)
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 0.75f, rng.pm(unit * 0.06f), Color(0xFF54735A), Color(0xFFA0BB9C))
                leaf(Offset((at.x + top.x) / 2, (at.y + top.y) / 2), if (s.x < 0) -55f else 55f, unit * 0.07f, unit * 0.018f, Color(0xFFA9C2A4), Color(0xFF54735A))
                if (size == 1) bud(top, r * 0.5f, Color(0xFF4A6FD0)) else cornflowerHead(top, r * 1.1f, rng)
            }
        }
        Species.BLUEBELL -> {
            // A rosette of round leaves, then arching stems with nodding bells along their tips.
            for (i in 0 until 5) leaf(at, -60f + i * 30f + rng.pm(6f), unit * 0.1f, unit * 0.06f, spoon = true)
            val stems = when (size) { 1, 2 -> 1; 3, 4 -> 2; else -> 3 }
            for (k in 0 until stems) {
                val kx = if (stems == 1) 0.3f else (k - (stems - 1) / 2f) / ((stems - 1) / 2f)
                val dir = if (kx < 0) -1f else 1f
                val top = Offset(cx + kx * unit * 0.12f + rng.pm(unit * 0.015f), ground - h * (1.02f - kotlin.math.abs(kx) * 0.15f))
                val tip = Offset(top.x + dir * unit * 0.09f, top.y + h * 0.12f)
                val arch = Path().apply { moveTo(at.x, at.y); quadraticTo(at.x + kx * unit * 0.03f, (at.y + top.y) / 2, top.x, top.y); quadraticTo(top.x + dir * unit * 0.06f, top.y - h * 0.04f, tip.x, tip.y) }
                drawPath(arch, StemDark, style = Stroke(sw * 0.8f, cap = StrokeCap.Round))
                withTransform({ translate(-sw * 0.2f, 0f) }) { drawPath(arch, StemLight, style = Stroke(sw * 0.32f, cap = StrokeCap.Round)) }
                // The bells: the biggest at the tip, smaller ones lower down the stem.
                val bells = (size + 1).coerceAtMost(4) - if (k > 0) 1 else 0
                for (b in 0 until bells) {
                    val t = b / bells.toFloat()
                    val p = if (b == 0) tip else Offset(top.x + (at.x - top.x) * t * 0.55f + dir * unit * 0.02f, top.y + (at.y - top.y) * t * 0.55f)
                    val hang = p + Offset(dir * unit * 0.02f, unit * 0.025f)
                    drawLine(StemDark, p, hang, sw * 0.45f, StrokeCap.Round)
                    bell(hang, r * (0.8f - b * 0.08f), dir * (14f - b * 4f))
                }
            }
        }
        Species.ROSE -> {
            // A thorny woody stem, toothed leaflets in threes, and the rose: a bud while small, then open,
            // petals spiralling into the heart. Red, pink or peach.
            val c = listOf(Color(0xFFD7263D), Color(0xFFF07FA0), Color(0xFFF2A07B))[(seed and 0x7fffffff) % 3]
            val n = when (size) { 1, 2 -> 1; 3, 4 -> 2; else -> 3 }
            spots(n).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.3f, ground - h * s.y)
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 1.05f, rng.pm(unit * 0.04f), Color(0xFF3E6534), Color(0xFF739E58))
                for (k in 1..3) {
                    val t = k / 4f
                    val p = Offset(at.x + (top.x - at.x) * t, at.y + (top.y - at.y) * t)
                    val side = if (k % 2 == 0) 1f else -1f
                    drawPath(Path().apply { moveTo(p.x, p.y - sw * 0.7f); lineTo(p.x + side * sw * 1.5f, p.y - sw * 1.3f); lineTo(p.x, p.y + sw * 0.4f); close() }, Color(0xFF8A6A45))
                }
                val node = Offset(at.x + (top.x - at.x) * 0.55f, at.y + (top.y - at.y) * 0.55f)
                val side = if (s.x < 0) -1f else 1f
                for (d in listOf(35f, 70f, 105f)) leaf(node, side * d - side * 30f, unit * 0.09f, unit * 0.055f, Color(0xFF6FA35A), Color(0xFF2E5C2D), serrate = true)
                roseHead(top, r * (if (size == 1) 0.8f else 1.3f), c, open = size >= 2, rng)
            }
            if (size >= 4) {
                val b = Offset(cx - unit * 0.12f, ground - h * 0.62f)
                stem(at, b, sw * 0.8f, -unit * 0.03f, Color(0xFF3E6534), Color(0xFF739E58))
                roseHead(b, r * 0.7f, c, open = false, rng)
            }
        }
        Species.FORGET_ME_NOT -> {
            // Soft oblong leaves low down, then branching stems with sprays of tiny sky-blue flowers, each
            // with a white ring and a yellow eye; pink buds still curled at the tips.
            for (i in 0 until 7) leaf(at, -78f + i * 26f + rng.pm(6f), unit * (0.11f + 0.012f * size), unit * 0.06f, Color(0xFFA6CF92), Color(0xFF3F7445))
            val sprays = (size + 1).coerceIn(2, 6) - if (size == 1) 1 else 0
            val tops = (0 until sprays).map { k ->
                val kx = if (sprays == 1) 0f else (k - (sprays - 1) / 2f) / ((sprays - 1) / 2f)
                kx to Offset(cx + kx * unit * (0.08f + 0.02f * sprays) + rng.pm(unit * 0.015f), ground - h * (0.62f - kotlin.math.abs(kx) * 0.16f + rng.pm(0.04f)))
            }.sortedBy { -it.second.y }
            tops.forEach { (kx, top) ->
                val base = at + Offset(kx * unit * 0.02f, 0f)
                stem(base, top, sw * 0.6f, rng.pm(unit * 0.03f))
                // Small soft leaves up the stem.
                val mid = Offset((base.x + top.x) / 2, (base.y + top.y) / 2)
                leaf(mid, (if (kx < 0) -1f else 1f) * 58f, unit * 0.06f, unit * 0.035f, Color(0xFFA6CF92), Color(0xFF3F7445))
            }
            tops.forEach { (_, top) ->
                val n = 6 + size * 2
                (0 until n).map { j ->
                    val a = j * 2.39996f; val d = unit * (0.034f + 0.006f * size) * kotlin.math.sqrt((j + 0.5f) / n)
                    top + Offset(cos(a) * d * 1.3f, sin(a) * d * 0.78f - unit * 0.012f)
                }.sortedBy { it.y }.forEach { forgetMeNot(it, unit * (0.021f + 0.002f * size), rng) }
                for (j in 0 until 3) drawCircle(Color(0xFFF2A7C3), unit * 0.008f, top + Offset(rng.pm(unit * 0.016f), -unit * (0.04f + j * 0.009f + 0.004f * size)))
            }
        }
        Species.DANDELION -> {
            // A rosette of deep-toothed leaves low to the ground, hollow stems with golden pom-poms; from a
            // bunch up, one has gone to seed: a white clock, and a few seeds drifting off on the air.
            for (i in 0 until 7) leaf(at, -84f + i * 28f + rng.pm(5f), unit * (0.12f + 0.016f * size), unit * 0.055f, Color(0xFF94C774), Color(0xFF3B7A3A), serrate = true)
            spots(heads).sortedBy { -it.y }.forEachIndexed { i, s ->
                val clock = size >= 3 && i == 0
                val top = Offset(cx + s.x * 1.4f, ground - h * s.y * (if (clock) 1.05f else 0.88f))
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 0.62f, rng.pm(unit * 0.05f), Color(0xFF6E9A4E), Color(0xFFC3DDA6))
                if (clock) seedClock(top, r * 1.3f, rng) else if (size == 1) bud(top, r * 0.45f, Color(0xFF8DB55C)) else pomPom(top, r * 1.05f, rng)
            }
            if (size >= 4) for (k in 0 until size - 2) seed(Offset(cx + unit * (0.12f + 0.07f * k) + rng.pm(unit * 0.02f), ground - h * (1.1f + 0.12f * k)), unit * 0.03f, rng.pm(30f))
        }
        Species.FERN -> {
            // Arching fronds from a low crown, the leaflets alternating along each and smaller to the tip;
            // in the middle a fiddlehead still uncurling.
            val fronds = 3 + size
            for (k in 0 until fronds) {
                val t = if (fronds == 1) 0f else k / (fronds - 1f) * 2f - 1f
                frond(at, t * 58f + rng.pm(5f), h * (1.05f - kotlin.math.abs(t) * 0.28f), unit, rng)
            }
            fiddlehead(at, h * (0.35f + 0.03f * size), unit)
        }
        Species.HYDRANGEA -> {
            // Broad toothed leaves in pairs, and the mopheads: round clouds of small four-petal florets,
            // blue, pink or lilac, lighter where the light falls.
            val col = listOf(Color(0xFF7FA6E8), Color(0xFFE59CC6), Color(0xFFB596E0))[(seed and 0x7fffffff) % 3]
            val n = when (size) { 1, 2 -> 1; 3 -> 2; 4 -> 3; else -> 4 }
            val tops = spots(n).sortedBy { -it.y }.map { s -> s to Offset(cx + s.x * 1.6f, ground - h * s.y * 0.72f) }
            tops.forEach { (s, top) ->
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 1.05f, rng.pm(unit * 0.04f), Color(0xFF5A6B3A), Color(0xFF9BB07A))
                val node = Offset(at.x + (top.x - at.x) * 0.5f, at.y + (top.y - at.y) * 0.5f)
                for (side in listOf(-1f, 1f)) leaf(node, side * 60f + rng.pm(6f), unit * 0.14f, unit * 0.095f, Color(0xFF86BB63), Color(0xFF2F5F33), serrate = true)
            }
            for (i in 0 until 5) leaf(at, -76f + i * 38f + rng.pm(6f), unit * 0.15f, unit * 0.1f, Color(0xFF86BB63), Color(0xFF2F5F33), serrate = true)
            tops.forEach { (_, top) -> mophead(top, r * (if (size == 1) 0.85f else 1.2f + 0.04f * size), if (size == 1) lerp(col, Color(0xFFB9D79A), 0.55f) else col, rng) }
        }
        Species.MARIGOLD -> {
            // Pale, slightly fuzzy leaves along branching stems, and the heads: a double ring of orange
            // ray petals round a deeper, darker heart; a curled bud waiting beside them.
            val col = listOf(Color(0xFFF08A1C) to Color(0xFFFFB238), Color(0xFFF2B21C) to Color(0xFFFFD457))[if ((seed and 0x7fffffff) % 3 == 0) 1 else 0]
            for (i in 0 until 7) leaf(at, -80f + i * 26.5f + rng.pm(6f), unit * (0.13f + 0.015f * size), unit * 0.055f, Color(0xFFA9CF86), Color(0xFF4A7A3A))
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.4f, ground - h * 0.88f * s.y)
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 0.9f, rng.pm(unit * 0.05f))
                val mid = Offset((at.x + top.x) / 2, (at.y + top.y) / 2)
                leaf(mid, (if (s.x < 0) -1f else 1f) * 55f, unit * 0.08f, unit * 0.035f, Color(0xFFA9CF86), Color(0xFF4A7A3A))
                val hr = r * 1.15f
                head(top, 18, hr, hr * 0.3f, col.first.darker(0.08f), col.second, rng, tilt = 0.76f, crease = false, notch = true)
                head(top, 13, hr * 0.68f, hr * 0.3f, col.first, col.second.lighter(0.1f), rng, tilt = 0.76f, turn = 8f, back = false, crease = false, notch = true)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFC0661A), Color(0xFF7A3A10)), top - Offset(hr * 0.06f, hr * 0.06f), hr * 0.3f), hr * 0.2f, top)
            }
            if (size >= 2) {
                val b = Offset(cx - unit * 0.13f, ground - h * 0.55f)
                stem(at, b, sw * 0.7f, -unit * 0.03f)
                bud(b, r * 0.42f, col.first)
            }
        }
        Species.IRIS -> {
            // A fan of blue-green swords, and on a straight stem the flower: three standards up, three falls
            // curving down, each fall with its golden beard; a slim furled bud before that.
            for (d in listOf(-22f, -10f, 2f, 13f, 24f)) leaf(at, d + rng.pm(3f), h * (0.78f - kotlin.math.abs(d) * 0.006f), unit * 0.055f, Color(0xFF9CC4AE), Color(0xFF3B6B57))
            val violet = listOf(Color(0xFF5B3FA8) to Color(0xFF9A82E6), Color(0xFF3F5FB8) to Color(0xFF8FA8EE))[if ((seed and 0x7fffffff) % 3 == 0) 1 else 0]
            val n = when (size) { 1, 2, 3 -> 1; 4 -> 2; else -> 3 }
            spots(n).sortedBy { -it.y }.forEachIndexed { i, s ->
                val top = Offset(cx + s.x * 1.1f, ground - h * 1.02f * s.y)
                stem(at + Offset(s.x * 0.15f, 0f), top, sw * 0.9f, rng.pm(unit * 0.015f), Color(0xFF3B6B57), Color(0xFF8DB8A0))
                if (size == 1) {
                    petal(top + Offset(0f, r * 0.5f), 0f, r * 1.1f, r * 0.38f, violet.first, violet.second, false)
                    leaf(top + Offset(0f, r * 0.55f), -14f, r * 0.8f, r * 0.22f, Color(0xFF9CC4AE), Color(0xFF3B6B57))
                } else {
                    val fr = r * (1.05f + 0.05f * size)
                    for (d in listOf(-38f, 0f, 38f)) petal(top, d, fr * 0.95f, fr * 0.55f, violet.first.lighter(0.1f), violet.second.lighter(0.25f), true)
                    for (d in listOf(-125f, 125f, 180f)) {
                        petal(top + Offset(0f, fr * 0.05f), d, fr * 1.05f, fr * 0.7f, violet.first.darker(0.1f), violet.second, true)
                        val a = d * PI.toFloat() / 180
                        drawLine(Color(0xFFF2C230), top + Offset(sin(a) * fr * 0.15f, -cos(a) * fr * 0.15f), top + Offset(sin(a) * fr * 0.5f, -cos(a) * fr * 0.5f), fr * 0.1f, StrokeCap.Round)
                    }
                    ball(violet.first.lighter(0.3f), fr * 0.12f, top)
                }
            }
            if (size >= 3) {
                val b = Offset(cx + unit * 0.1f, ground - h * 0.7f)
                stem(at, b, sw * 0.7f, unit * 0.02f, Color(0xFF3B6B57), Color(0xFF8DB8A0))
                petal(b + Offset(0f, r * 0.4f), 6f, r * 0.85f, r * 0.3f, violet.first, violet.second, false)
            }
        }
        Species.HEATHER -> {
            // A low, rounded mound of woody sprigs with needle-fine leaves, the upper half of each hung
            // with tiny pink-purple bells.
            val bells = listOf(Color(0xFFE9A8D2), Color(0xFFD77FB8), Color(0xFFB9589D))
            val sprigs = 6 + size * 3
            val wide = unit * (0.13f + 0.028f * size)
            // The evergreen mound first, dark at its foot, lit on top.
            drawArc(Brush.verticalGradient(listOf(Color(0xFF6E9A58), Color(0xFF2F5A33)), ground - h * 0.42f, ground), 180f, 180f, true, Offset(cx - wide * 0.9f, ground - h * 0.42f), Size(wide * 1.8f, h * 0.84f))
            (0 until sprigs).map { k ->
                val kx = (k / (sprigs - 1f)) * 2f - 1f
                val tip = Offset(cx + kx * wide + rng.pm(unit * 0.012f), ground - h * 0.66f * (1f - kx * kx * 0.5f) * (0.88f + rng.pm(0.1f)))
                kx to tip
            }.sortedBy { -it.second.y }.forEach { (kx, tip) ->
                val base = at + Offset(kx * wide * 0.45f, 0f)
                drawLine(Color(0xFF4A5A30), base, tip, sw * 0.42f, StrokeCap.Round)
                for (j in 0 until 10) {
                    val t = 0.1f + j * 0.088f
                    val p = Offset(base.x + (tip.x - base.x) * t, base.y + (tip.y - base.y) * t)
                    // Fine needles low down; the bells, both sides, along the top.
                    if (t < 0.5f) { for (side in listOf(-1f, 1f)) drawLine(Color(0xFF5E9A4E), p, p + Offset(side * unit * 0.014f, -unit * 0.01f), unit * 0.005f, StrokeCap.Round) }
                    else for (side in listOf(-1f, 1f)) drawCircle(bells[(j + (if (side < 0) 0 else 1)) % 3], unit * (0.009f + 0.0015f * size), p + Offset(side * unit * 0.01f, 0f))
                }
                drawCircle(bells[0], unit * 0.008f, tip)
            }
        }
        Species.BLEEDING_HEART -> {
            // Soft, deeply cut leaves low down, and arching stems hung with a row of pink hearts, each
            // with a white drop at its point, smaller toward the end of the arch.
            for (i in 0 until 6) leaf(at, -75f + i * 30f + rng.pm(6f), unit * (0.11f + 0.012f * size), unit * 0.06f, Color(0xFFA3CF8E), Color(0xFF3F7445), serrate = true)
            val arches = when (size) { 1, 2 -> 1; 3, 4 -> 2; else -> 3 }
            for (k in 0 until arches) {
                val dir = if (k % 2 == 0) 1f else -1f
                val top = Offset(cx + dir * unit * (0.03f + 0.05f * k), ground - h * (0.85f - 0.14f * k))
                val tip = Offset(top.x + dir * unit * (0.22f - 0.02f * k), top.y + h * 0.22f)
                val arch = Path().apply { moveTo(cx, ground); quadraticTo(cx + dir * unit * 0.01f, top.y + h * 0.1f, top.x, top.y); quadraticTo(top.x + dir * unit * 0.12f, top.y - h * 0.06f, tip.x, tip.y) }
                drawPath(arch, StemDark, style = Stroke(sw * 0.7f, cap = StrokeCap.Round))
                val m = androidx.compose.ui.graphics.PathMeasure().apply { setPath(arch, false) }
                val n = 2 + size.coerceAtMost(3)
                for (j in 0 until n) {
                    val p = m.getPosition(m.length * (0.55f + 0.42f * j / (n - 1).coerceAtLeast(1)))
                    val hr = r * (0.62f - 0.25f * j / n.toFloat()) * (if (size == 1) 0.75f else 1f)
                    val hang = p + Offset(0f, hr * 0.95f)
                    drawLine(StemDark, p, hang - Offset(0f, hr * 0.45f), sw * 0.3f)
                    heart(hang, hr)
                }
            }
        }
        Species.LILY_OF_THE_VALLEY -> {
            // Two broad leaves standing up, and arching stems hung with small white bells, the biggest lowest.
            leaf(at, -12f, h * 0.78f, unit * 0.12f, Color(0xFF8CC874), Color(0xFF2F6A3A)); leaf(at, 16f, h * 0.68f, unit * 0.11f, Color(0xFF8CC874), Color(0xFF2F6A3A))
            val stems = when (size) { 1, 2 -> 1; 3, 4 -> 2; else -> 3 }
            val white = listOf(Color.White, Color(0xFFF3F5EE), Color(0xFFD3DCCB))
            for (k in 0 until stems) {
                val dir = if (k % 2 == 0) 1f else -1f
                val top = Offset(cx + dir * unit * (0.04f + 0.05f * k), ground - h * (0.95f - 0.12f * k))
                val tip = Offset(top.x + dir * unit * 0.1f, top.y + h * 0.1f)
                val arch = Path().apply { moveTo(at.x, at.y); quadraticTo(at.x, (at.y + top.y) / 2, top.x, top.y); quadraticTo(top.x + dir * unit * 0.06f, top.y - h * 0.03f, tip.x, tip.y) }
                drawPath(arch, StemDark, style = Stroke(sw * 0.6f, cap = StrokeCap.Round))
                val bells = (2 + size).coerceAtMost(6) - k
                for (b in 0 until bells) {
                    val t = b / bells.toFloat()
                    val p = Offset(top.x + (tip.x - top.x) * t + dir * unit * 0.01f, top.y + (tip.y - top.y) * t * t - h * 0.01f)
                    val hang = p + Offset(0f, unit * 0.02f)
                    drawLine(StemDark, p, hang, sw * 0.3f, StrokeCap.Round)
                    bell(hang, r * (0.66f - b * 0.05f), dir * 6f, white)
                }
            }
        }
        Species.FIR -> {
            // A little fir: a brown trunk, tiers of needles narrowing to the tip, snow on them in winter, a
            // gold star once it's splendid.
            val trunkH = h * 0.16f
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF9A6B42), Color(0xFF5E3E24)), cx - unit * 0.02f, cx + unit * 0.02f), Offset(cx - unit * 0.02f, ground - trunkH), Size(unit * 0.04f, trunkH))
            val tiers = 2 + size / 2
            val total = h * 1.08f - trunkH
            val baseW = unit * (0.14f + 0.025f * size)
            val snow = app.tend.core.Season.of(LocalDate.now()) == app.tend.core.Season.WINTER
            for (t in 0 until tiers) {
                val k = t / tiers.toFloat()
                val bottom = ground - trunkH - total * k * 0.72f
                val topY = bottom - total * 0.44f
                val half = baseW * (1f - k * 0.55f)
                val tier = Path().apply {
                    moveTo(cx, topY)
                    lineTo(cx + half * 0.55f, bottom - total * 0.16f); lineTo(cx + half * 0.42f, bottom - total * 0.15f)
                    lineTo(cx + half, bottom)
                    quadraticTo(cx, bottom + total * 0.06f, cx - half, bottom)
                    lineTo(cx - half * 0.42f, bottom - total * 0.15f); lineTo(cx - half * 0.55f, bottom - total * 0.16f)
                    close()
                }
                drawPath(tier, Brush.horizontalGradient(listOf(Color(0xFF4F9A62), Color(0xFF2E6A44), Color(0xFF1C4A30)), cx - half, cx + half))
                if (snow) {
                    drawPath(Path().apply { moveTo(cx - half * 0.9f, bottom - total * 0.01f); quadraticTo(cx, bottom + total * 0.035f, cx + half * 0.9f, bottom - total * 0.01f); quadraticTo(cx, bottom - total * 0.05f, cx - half * 0.9f, bottom - total * 0.01f); close() }, Color.White.copy(alpha = 0.92f))
                    drawCircle(Color.White, half * 0.12f, Offset(cx, topY + total * 0.02f))
                }
            }
            if (size >= 5) {
                val st = Offset(cx, ground - trunkH - total * (0.72f * (tiers - 1) / tiers + 0.44f) - unit * 0.01f)
                val star = Path().apply { for (i in 0 until 10) { val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5; val rr = if (i % 2 == 0) unit * 0.035f else unit * 0.015f; val p = st + Offset(cos(a) * rr, sin(a) * rr); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
                drawCircle(Color(0xFFFFE680).copy(alpha = 0.4f), unit * 0.05f, st); drawPath(star, Color(0xFFF2C230))
            }
        }
        Species.MUSHROOM -> {
            // Fairy mushrooms: red caps with white spots on cream stems, each with its little skirt; more as it grows.
            for (d in listOf(-50f, -20f, 25f, 55f)) leaf(at, d + rng.pm(6f), unit * 0.06f, unit * 0.018f)
            val n = when (size) { 1, 2 -> 1; 3 -> 2; 4 -> 3; else -> 4 }
            val xs = listOf(0f, 0.12f, -0.11f, 0.2f); val ks = listOf(1f, 0.68f, 0.6f, 0.48f)
            for (i in (n - 1) downTo 0) {
                val k = ks[i] * (0.62f + 0.08f * size)
                val x = cx + unit * xs[i]
                val sh = unit * 0.3f * k
                val cw = unit * 0.24f * k
                drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFFFFBF0), Color(0xFFE9DFC8)), x - cw * 0.14f, x + cw * 0.14f), Offset(x - cw * 0.12f, ground - sh), Size(cw * 0.24f, sh), androidx.compose.ui.geometry.CornerRadius(cw * 0.1f))
                drawOval(Color(0xFFF4EEDF), Offset(x - cw * 0.2f, ground - sh * 0.62f), Size(cw * 0.4f, cw * 0.1f))
                val cap = Path().apply { moveTo(x - cw * 0.5f, ground - sh); cubicTo(x - cw * 0.5f, ground - sh - cw * 0.62f, x + cw * 0.5f, ground - sh - cw * 0.62f, x + cw * 0.5f, ground - sh); quadraticTo(x, ground - sh + cw * 0.12f, x - cw * 0.5f, ground - sh); close() }
                drawPath(cap, Brush.radialGradient(listOf(Color(0xFFF26450), Color(0xFFD8342C), Color(0xFF9E1B1E)), Offset(x - cw * 0.15f, ground - sh - cw * 0.35f), cw * 0.7f))
                for (j in 0 until 6) {
                    val dx = ((j * 37) % 9 - 4) / 9f * cw * 0.75f
                    val dy = ((j * 53) % 5) / 5f * cw * 0.3f + cw * 0.08f
                    drawOval(Color.White.copy(alpha = 0.95f), Offset(x + dx - cw * 0.04f, ground - sh - dy - cw * 0.03f), Size(cw * 0.08f, cw * 0.06f))
                }
            }
        }
        Species.POINSETTIA -> {
            // Dark green leaves below, and on top the red star of bracts round little yellow-green buds.
            for (d in listOf(-70f, -38f, 38f, 70f)) leaf(at + Offset(0f, -unit * 0.02f), d + rng.pm(5f), unit * 0.13f, unit * 0.065f, Color(0xFF4E8A3E), Color(0xFF24502A))
            val n = when (size) { 1, 2, 3 -> 1; 4 -> 2; else -> 3 }
            spots(n).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.3f, ground - h * 0.85f * s.y)
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 1.1f, rng.pm(unit * 0.04f))
                for (d in listOf(-60f, 60f)) leaf(top + Offset(0f, r * 0.35f), d + rng.pm(6f), r * 1.3f, r * 0.6f, Color(0xFF4E8A3E), Color(0xFF24502A))
                val br = r * (if (size == 1) 0.7f else 1.2f + 0.08f * size)
                val turn = rng.next() * 60f
                withTransform({ scale(1f, 0.74f, top) }) {
                    for (i in 0 until 6) leaf(top, turn + i * 60f, br, br * 0.48f, Color(0xFFEF5A48), Color(0xFF9E1B22))
                    for (i in 0 until 5) leaf(top, turn + 30f + i * 72f, br * 0.68f, br * 0.36f, Color(0xFFF47463), Color(0xFFB3242B))
                }
                for (i in 0 until 5) { val a = i * 1.26f; ball(Color(0xFFC8D45A), r * 0.08f, top + Offset(cos(a) * r * 0.12f, sin(a) * r * 0.09f)) }
            }
        }
        Species.TWINFLOWER -> {
            // Small round leaves creeping low; slender stalks, each forking at the top into two nodding pink
            // bells: always a pair, like the two of you.
            for (i in 0 until 7) leaf(at + Offset(rng.pm(unit * 0.07f), 0f), -84f + i * 28f + rng.pm(6f), unit * 0.065f, unit * 0.05f, Color(0xFF7DB860), Color(0xFF2F6A3A), spoon = true)
            val stalks = when (size) { 1, 2 -> 1; 3, 4 -> 2; else -> 3 }
            val pink = listOf(Color(0xFFFFE0EA), Color(0xFFF4A9C0), Color(0xFFD9778F))
            for (k in 0 until stalks) {
                val kx = if (stalks == 1) 0f else (k - (stalks - 1) / 2f) / ((stalks - 1) / 2f)
                val fork = Offset(cx + kx * unit * 0.11f + rng.pm(unit * 0.01f), ground - h * (0.5f - kotlin.math.abs(kx) * 0.08f))
                stem(at + Offset(kx * unit * 0.02f, 0f), fork, sw * 0.65f, kx * unit * 0.03f)
                for (side in listOf(-1f, 1f)) {
                    val tip = fork + Offset(side * unit * 0.065f, -h * 0.05f)
                    drawPath(Path().apply { moveTo(fork.x, fork.y); quadraticTo(fork.x + side * unit * 0.02f, tip.y - h * 0.04f, tip.x, tip.y) }, StemDark, style = Stroke(sw * 0.5f, cap = StrokeCap.Round))
                    val hang = tip + Offset(side * unit * 0.01f, unit * 0.018f)
                    drawLine(StemDark, tip, hang, sw * 0.4f, StrokeCap.Round)
                    bell(hang, r * (0.62f + 0.03f * size), side * 16f, pink)
                }
            }
        }
        Species.PEONY -> {
            // Big lobed leaves, a sturdy stem, and the bloom: a round ruffled ball of petals (a fat bud at first).
            val c = listOf(Color(0xFFF29BB5), Color(0xFFF7D2DC), Color(0xFFE8697F))[(seed and 0x7fffffff) % 3]
            for (d in listOf(-62f, -30f, 28f, 58f)) for (k in -1..1) leaf(at + Offset(0f, -unit * 0.02f), d + k * 16f + rng.pm(4f), unit * (0.12f - kotlin.math.abs(k) * 0.025f), unit * 0.045f, Color(0xFF5E9A55), Color(0xFF2B5A2C))
            val n = when (size) { 1, 2, 3 -> 1; 4 -> 2; else -> 3 }
            spots(n).sortedBy { -it.y }.forEach { s ->
                val top = Offset(cx + s.x * 1.4f, ground - h * 0.95f * s.y)
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 1.2f, rng.pm(unit * 0.04f))
                // A lobed leaf on the stem, the way peonies hold theirs.
                val mid = Offset((at.x + top.x) / 2, (at.y + top.y) / 2 + h * 0.08f)
                val side = if (s.x < 0) -1f else 1f
                for (k in -1..1) leaf(mid, side * (55f + k * 18f), unit * (0.09f - kotlin.math.abs(k) * 0.02f), unit * 0.04f, Color(0xFF5E9A55), Color(0xFF2B5A2C))
                if (size == 1) {
                    for (d in listOf(-40f, 40f)) leaf(top + Offset(0f, r * 0.2f), d, r * 0.4f, r * 0.2f)
                    ball(c, r * 0.42f, top)
                } else peonyHead(top, r * (1.25f + 0.08f * size), c, rng)
            }
        }
    }
    // Low ones keep their butterfly close.
    if (size >= 5 && flourish) splendid(cx, ground, if (species == Species.STRAWBERRY || species == Species.PUMPKIN || species == Species.HEATHER) unit * 0.32f else h, unit, rng)
}

/** A bleeding-heart flower hanging point down: a pink heart, a white drop below its point. */
private fun DrawScope.heart(c: Offset, r: Float) {
    val shape = Path().apply {
        moveTo(c.x, c.y + r * 0.75f)
        cubicTo(c.x - r * 1.2f, c.y - r * 0.05f, c.x - r * 0.7f, c.y - r * 0.95f, c.x, c.y - r * 0.4f)
        cubicTo(c.x + r * 0.7f, c.y - r * 0.95f, c.x + r * 1.2f, c.y - r * 0.05f, c.x, c.y + r * 0.75f)
        close()
    }
    drawPath(shape, Brush.radialGradient(listOf(Color(0xFFFFB3CC), Color(0xFFE8618C), Color(0xFFB8335E)), c - Offset(r * 0.3f, r * 0.3f), r * 1.4f))
    drawOval(Color.White, Offset(c.x - r * 0.14f, c.y + r * 0.55f), Size(r * 0.28f, r * 0.42f))
}

/** A closed bud: a small ball of [c] held by green sepals. */
private fun DrawScope.bud(at: Offset, r: Float, c: Color) {
    for (d in listOf(-35f, 0f, 35f)) leaf(at + Offset(0f, r * 0.5f), d, r * 1.1f, r * 0.45f)
    ball(c, r * 0.7f, at)
}

/** A cornflower head seen a little from above: frilled blue florets round a dark violet heart, on a scaly cup. */
private fun DrawScope.cornflowerHead(c: Offset, r: Float, rng: Rng) {
    drawOval(Brush.verticalGradient(listOf(Color(0xFF9DB59A), Color(0xFF55745A)), c.y, c.y + r * 0.45f), c - Offset(r * 0.22f, -r * 0.05f), Size(r * 0.44f, r * 0.42f))
    withTransform({ scale(1f, 0.8f, c) }) {
        val turn = rng.next() * 40f
        for (i in 0 until 9) withTransform({ rotate(turn + i * 40f + rng.pm(5f), c) }) {
            // A funnel: narrow at the heart, flaring out, its rim cut into teeth.
            val l = r * (0.95f + rng.pm(0.06f))
            val p = Path().apply {
                moveTo(c.x - r * 0.05f, c.y); lineTo(c.x - r * 0.2f, c.y - l * 0.82f)
                for (k in 0..4) { val x = c.x - r * 0.2f + r * 0.1f * k; lineTo(x, c.y - l * (if (k % 2 == 0) 0.82f else 1f)) }
                lineTo(c.x + r * 0.2f, c.y - l * 0.82f); lineTo(c.x + r * 0.05f, c.y); close()
            }
            drawPath(p, Brush.linearGradient(listOf(Color(0xFF2B46A8), Color(0xFF4F7FE6), Color(0xFF9CC0FF)), c, c - Offset(0f, l)))
            drawLine(Color(0xFF223A8E).copy(alpha = 0.35f), c - Offset(0f, l * 0.15f), c - Offset(0f, l * 0.75f), r * 0.03f)
        }
        for (i in 0 until 12) { val a = i * 2 * PI.toFloat() / 12; drawCircle(Color(0xFF3A2878), r * 0.045f, c + Offset(cos(a) * r * 0.2f, sin(a) * r * 0.2f)) }
        ball(Color(0xFF4A3A8E), r * 0.15f, c)
    }
}

/** A nodding bell, its mouth down (turned [tilt] degrees): violet-blue (or [colors]), lighter at the lip, five flared points. */
private fun DrawScope.bell(top: Offset, r: Float, tilt: Float, colors: List<Color> = listOf(Color(0xFFB7A4F0), Color(0xFF7C62D2), Color(0xFF5A43AE))) = withTransform({ rotate(tilt, top) }) {
    val lip = top.y + r * 1.25f
    val p = Path().apply {
        moveTo(top.x - r * 0.22f, top.y)
        cubicTo(top.x - r * 0.5f, top.y + r * 0.3f, top.x - r * 0.45f, lip - r * 0.35f, top.x - r * 0.62f, lip)
        for (k in 1..4) lineTo(top.x - r * 0.62f + r * 0.31f * k, lip + (if (k % 2 == 1) -r * 0.12f else r * 0.06f))
        cubicTo(top.x + r * 0.45f, lip - r * 0.35f, top.x + r * 0.5f, top.y + r * 0.3f, top.x + r * 0.22f, top.y)
        close()
    }
    drawPath(p, Brush.horizontalGradient(colors, top.x - r * 0.6f, top.x + r * 0.6f))
    drawOval(colors.last().darker(0.3f).copy(alpha = 0.55f), Offset(top.x - r * 0.48f, lip - r * 0.1f), Size(r * 0.96f, r * 0.2f))
    drawLine(Color.White.copy(alpha = 0.35f), Offset(top.x - r * 0.25f, top.y + r * 0.25f), Offset(top.x - r * 0.38f, lip - r * 0.25f), r * 0.07f, StrokeCap.Round)
    ball(Color(0xFF6E9A55), r * 0.16f, top)
}

/** A rose, a little from above: a closed bud, or open, outer petals cupped round a spiralled heart. */
private fun DrawScope.roseHead(c: Offset, r: Float, col: Color, open: Boolean, rng: Rng) {
    // The sepals behind it.
    for (d in listOf(120f, 180f, 240f)) leaf(c + Offset(0f, r * 0.2f), d, r * 0.55f, r * 0.2f, Color(0xFF6FA35A), Color(0xFF2E5C2D))
    if (!open) {
        val p = Path().apply { moveTo(c.x, c.y - r * 0.75f); cubicTo(c.x + r * 0.5f, c.y - r * 0.3f, c.x + r * 0.4f, c.y + r * 0.35f, c.x, c.y + r * 0.35f); cubicTo(c.x - r * 0.4f, c.y + r * 0.35f, c.x - r * 0.5f, c.y - r * 0.3f, c.x, c.y - r * 0.75f); close() }
        drawPath(p, Brush.linearGradient(listOf(col.lighter(0.25f), col, col.darker(0.3f)), c - Offset(r * 0.4f, r * 0.6f), c + Offset(r * 0.4f, r * 0.3f)))
        drawPath(Path().apply { moveTo(c.x - r * 0.05f, c.y - r * 0.7f); quadraticTo(c.x + r * 0.3f, c.y - r * 0.2f, c.x - r * 0.1f, c.y + r * 0.3f) }, col.darker(0.35f).copy(alpha = 0.6f), style = Stroke(r * 0.05f, cap = StrokeCap.Round))
        for (d in listOf(-30f, 30f)) leaf(c + Offset(0f, r * 0.3f), d, r * 0.6f, r * 0.22f, Color(0xFF6FA35A), Color(0xFF2E5C2D))
        return
    }
    withTransform({ scale(1f, 0.78f, c) }) {
        val turn = rng.next() * 72f
        // Outer petals: broad, cupped, darker at the base.
        for (i in 0 until 5) petal(c + Offset(0f, r * 0.08f), turn + i * 72f, r, r * 1.05f, col.darker(0.3f), col.lighter(0.08f), crease = false)
        for (i in 0 until 5) petal(c, turn + 36f + i * 72f, r * 0.74f, r * 0.85f, col.darker(0.2f), col.lighter(0.15f), crease = false)
        // The cup, and the petals spiralling in.
        drawCircle(Brush.radialGradient(listOf(col.darker(0.1f), col.darker(0.35f)), c, r * 0.45f), r * 0.42f, c)
        for (k in 0 until 4) {
            val rr = r * (0.36f - k * 0.08f)
            drawArc(col.lighter(0.12f + k * 0.05f), turn + k * 70f, 230f, false, c - Offset(rr, rr), Size(rr * 2, rr * 2), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
            drawArc(col.darker(0.4f).copy(alpha = 0.5f), turn + k * 70f + 230f, 60f, false, c - Offset(rr, rr), Size(rr * 2, rr * 2), style = Stroke(r * 0.035f, cap = StrokeCap.Round))
        }
    }
}

/** A peony in full bloom: a round, ruffled ball of petals, paler at the heart, a few stamens peeking out. */
private fun DrawScope.peonyHead(c: Offset, r: Float, col: Color, rng: Rng) = withTransform({ scale(1f, 0.85f, c) }) {
    val turn = rng.next() * 45f
    for (i in 0 until 8) petal(c + Offset(0f, r * 0.1f), turn + i * 45f, r, r * 0.95f, col.darker(0.18f), col.lighter(0.12f), crease = true, notch = true)
    for (i in 0 until 8) petal(c, turn + 22f + i * 45f, r * 0.8f, r * 0.85f, col.darker(0.1f), col.lighter(0.2f), crease = false, notch = true)
    for (i in 0 until 14) {
        val a = rng.next() * 360f
        petal(c + Offset(rng.pm(r * 0.08f), rng.pm(r * 0.08f)), a, r * (0.42f + rng.next() * 0.14f), r * 0.42f, col, col.lighter(0.35f), crease = false, notch = true)
    }
    drawCircle(Brush.radialGradient(listOf(col.lighter(0.55f), Color.Transparent), c, r * 0.4f), r * 0.4f, c)
    for (i in 0 until 7) { val a = i * 0.9f; drawCircle(Color(0xFFF2C94C), r * 0.035f, c + Offset(cos(a) * r * 0.14f, sin(a) * r * 0.12f)) }
}

/** A forget-me-not flower: five round sky-blue petals, a white ring, a yellow eye. */
private fun DrawScope.forgetMeNot(c: Offset, r: Float, rng: Rng) {
    val blue = listOf(Color(0xFF8CC4F2), Color(0xFF6FAEEA), Color(0xFF9FCBF5))[(rng.next() * 3).toInt().coerceIn(0, 2)]
    val turn = rng.pm(36f)
    withTransform({ scale(1f, 0.85f, c) }) {
        for (i in 0 until 5) {
            val a = (turn + i * 72f) * PI.toFloat() / 180
            val p = c + Offset(sin(a) * r * 0.56f, -cos(a) * r * 0.56f)
            drawCircle(Brush.radialGradient(listOf(blue.lighter(0.3f), blue, blue.darker(0.15f)), p - Offset(r * 0.12f, r * 0.15f), r * 0.75f), r * 0.52f, p)
        }
        drawCircle(Color.White, r * 0.3f, c)
        drawCircle(Color(0xFFF5C842), r * 0.17f, c)
    }
}

/** A dandelion head: rings of golden ray florets, the inner ones shorter and deeper, curled sepals under it. */
private fun DrawScope.pomPom(c: Offset, r: Float, rng: Rng) {
    for (side in listOf(-1f, 1f)) drawLine(Color(0xFF6E9A4E), c + Offset(side * r * 0.2f, r * 0.25f), c + Offset(side * r * 0.55f, r * 0.75f), r * 0.07f, StrokeCap.Round)
    withTransform({ scale(1f, 0.82f, c) }) {
        for (ring in 0..2) {
            val len = r * (1f - ring * 0.27f); val n = 24 - ring * 6
            for (j in 0 until n) petal(c, j * 360f / n + ring * 7f + rng.pm(4f), len, len * 0.2f, Color(0xFFE39A0A), if (ring == 0) Color(0xFFFFD84A) else Color(0xFFFFC21E), crease = false, notch = true)
        }
        ball(Color(0xFFF2A90C), r * 0.17f, c)
    }
}

/** A dandelion clock: a white sphere of seeds, each on a fine stalk ending in a soft tuft. */
private fun DrawScope.seedClock(c: Offset, r: Float, rng: Rng) {
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f)), c, r * 1.1f), r * 1.05f, c)
    for (j in 0 until 46) {
        val a = j * 2.39996f
        val d = r * (0.88f + rng.pm(0.07f))
        val tip = c + Offset(cos(a) * d, sin(a) * d)
        drawLine(Color.White.copy(alpha = 0.7f), c, tip, r * 0.018f)
        for (f in -2..2) { val fa = a + f * 0.28f; drawLine(Color.White.copy(alpha = 0.85f), tip, tip + Offset(cos(fa) * r * 0.13f, sin(fa) * r * 0.13f), r * 0.012f, StrokeCap.Round) }
    }
    ball(Color(0xFF9C7B4F), r * 0.12f, c)
}

/** One dandelion seed drifting off: a tiny brown seed, its stalk, and the white parachute. */
private fun DrawScope.seed(c: Offset, len: Float, deg: Float) = withTransform({ rotate(deg, c) }) {
    drawLine(Color.White.copy(alpha = 0.8f), c, c + Offset(0f, len), len * 0.04f)
    drawOval(Color(0xFF8A6A45), Offset(c.x - len * 0.05f, c.y + len), Size(len * 0.1f, len * 0.22f))
    for (f in -3..3) { val fa = (-90f + f * 22f) * PI.toFloat() / 180; drawLine(Color.White, c, c + Offset(cos(fa) * len * 0.32f, sin(fa) * len * 0.32f), len * 0.025f, StrokeCap.Round) }
}

/** A fern frond from [base], leaning [deg]: a curved stalk with paired leaflets, smaller to the tip. */
private fun DrawScope.frond(base: Offset, deg: Float, len: Float, unit: Float, rng: Rng) = withTransform({ rotate(deg, base) }) {
    val side = if (deg < 0) -1f else 1f
    val tip = base + Offset(side * len * 0.32f, -len * 0.86f)
    val rachis = Path().apply { moveTo(base.x, base.y); quadraticTo(base.x - side * len * 0.06f, base.y - len * 0.75f, tip.x, tip.y) }
    val m = androidx.compose.ui.graphics.PathMeasure().apply { setPath(rachis, false) }
    drawPath(rachis, Color(0xFF3F7A3A), style = Stroke(unit * 0.014f, cap = StrokeCap.Round))
    val n = 16
    for (i in 1..n) {
        val f = i / (n + 1f)
        val pos = m.getPosition(m.length * f)
        val tan = m.getTangent(m.length * f)
        val along = kotlin.math.atan2(tan.x, -tan.y) * 180f / PI.toFloat()
        // Longest a third of the way up, tapering to the tip and a little at the foot.
        val size = unit * 0.14f * (if (f < 0.3f) 0.7f + f else 1.15f - f * 1.05f).coerceAtLeast(0.12f) * (0.94f + rng.pm(0.05f))
        for (s in listOf(-1f, 1f)) leaf(pos, along + s * (62f - f * 20f), size, size * 0.5f, Color(0xFFA8D985), Color(0xFF2E6B3A))
    }
}

/** A young fern frond still rolled up: a short stalk ending in a tight green spiral. */
private fun DrawScope.fiddlehead(base: Offset, h: Float, unit: Float) {
    val top = base + Offset(unit * 0.015f, -h)
    drawPath(Path().apply { moveTo(base.x, base.y); quadraticTo(base.x - unit * 0.02f, base.y - h * 0.6f, top.x, top.y) }, Color(0xFF5E9E4A), style = Stroke(unit * 0.016f, cap = StrokeCap.Round))
    val spiral = Path().apply {
        moveTo(top.x, top.y)
        for (k in 0..40) { val t = k / 40f; val a = -PI.toFloat() / 2 + t * 3.4f * PI.toFloat(); val rr = unit * 0.045f * (1f - t * 0.85f); lineTo(top.x + unit * 0.035f + cos(a + PI.toFloat()) * rr, top.y + sin(a + PI.toFloat()) * rr) }
    }
    drawPath(spiral, Color(0xFF6DB04F), style = Stroke(unit * 0.02f, cap = StrokeCap.Round))
    drawPath(spiral, Color(0xFFB9E08E).copy(alpha = 0.6f), style = Stroke(unit * 0.007f, cap = StrokeCap.Round))
}

/** A hydrangea mophead: a dome of four-petal florets, from the back to the front, lit from the top. */
private fun DrawScope.mophead(c: Offset, r: Float, col: Color, rng: Rng) {
    drawCircle(col.darker(0.45f).copy(alpha = 0.16f), r * 0.96f, c + Offset(0f, r * 0.12f))
    val n = 38
    (0 until n).map { j -> val a = j * 2.39996f; val d = r * 0.84f * kotlin.math.sqrt((j + 0.5f) / n); c + Offset(cos(a) * d, sin(a) * d * 0.86f) }
        .sortedBy { it.y }.forEach { p ->
            val shade = ((p.y - (c.y - r)) / (2 * r)).coerceIn(0f, 1f)
            val fc = lerp(col.lighter(0.3f), col.darker(0.18f), shade)
            val fr = r * 0.27f
            val turn = rng.pm(45f)
            for (i in 0 until 4) petal(p, turn + i * 90f, fr, fr * 0.95f, fc.darker(0.06f), fc.lighter(0.18f), crease = false)
            drawCircle(fc.darker(0.35f), fr * 0.12f, p)
        }
}

/** What a splendid one has around it: a butterfly, and a few sparkles. */
private fun DrawScope.splendid(cx: Float, ground: Float, h: Float, unit: Float, rng: Rng) {
    for (i in 0 until 3) {
        val p = Offset(cx + rng.pm(unit * 0.32f), ground - h * (0.35f + rng.next() * 0.75f))
        val sr = unit * (0.018f + rng.next() * 0.014f)
        val star = Path().apply {
            moveTo(p.x, p.y - sr); quadraticTo(p.x, p.y, p.x + sr, p.y); quadraticTo(p.x, p.y, p.x, p.y + sr); quadraticTo(p.x, p.y, p.x - sr, p.y); quadraticTo(p.x, p.y, p.x, p.y - sr); close()
        }
        drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.35f), sr * 1.4f, p)
        drawPath(star, Color(0xFFFFF7D6))
    }
    // A butterfly resting in the air above, wings a little open.
    val b = Offset(cx + unit * 0.24f, ground - h * 0.95f)
    val wing = unit * 0.05f
    for (side in listOf(-1f, 1f)) {
        drawOval(Brush.radialGradient(listOf(Color(0xFFFFD27A), Color(0xFFF08A3E)), b + Offset(side * wing * 0.6f, -wing * 0.3f), wing), Offset(b.x + (if (side < 0) -wing * 1.05f else wing * 0.05f), b.y - wing * 0.85f), Size(wing, wing * 0.95f))
        drawOval(Brush.radialGradient(listOf(Color(0xFFFFE0A0), Color(0xFFE2703A)), b + Offset(side * wing * 0.45f, wing * 0.35f), wing * 0.7f), Offset(b.x + (if (side < 0) -wing * 0.78f else wing * 0.08f), b.y - wing * 0.05f), Size(wing * 0.7f, wing * 0.7f))
        drawCircle(Color(0xFF3A2A1E), wing * 0.09f, b + Offset(side * wing * 0.55f, -wing * 0.45f))
    }
    drawLine(Color(0xFF3A2A1E), b + Offset(0f, -wing * 0.6f), b + Offset(0f, wing * 0.55f), wing * 0.16f, StrokeCap.Round)
}

/** What the flowers were, for the few petals that fell: the species' own colour, gone dry. */
private fun petalColor(species: Species) = when (species) {
    Species.DAISY, Species.SNOWDROP -> Color(0xFFF2EEE2)
    Species.LAVENDER, Species.ASTER -> Color(0xFF8A66C4)
    Species.POPPY, Species.STRAWBERRY -> Color(0xFFE5402A)
    Species.TULIP, Species.HELLEBORE -> Color(0xFFE5508A)
    Species.SUNFLOWER, Species.ST_JOHNS_WORT -> Color(0xFFF2B51E)
    Species.PUMPKIN -> Color(0xFFE9822E)
    Species.CACTUS -> Color(0xFF5E9E6B)
    Species.CORNFLOWER, Species.BLUEBELL -> Color(0xFF5B7FD8)
    Species.ROSE -> Color(0xFFD7263D)
    Species.PEONY -> Color(0xFFF29BB5)
    Species.TWINFLOWER -> Color(0xFFF4B6C8)
    Species.LILY_OF_THE_VALLEY -> Color(0xFFF2F2E6)
    Species.FORGET_ME_NOT -> Color(0xFF7DB8EE)
    Species.DANDELION -> Color(0xFFF2C21E)
    Species.FERN -> Color(0xFF5E9E6B)
    Species.HYDRANGEA -> Color(0xFF8FA6E0)
    Species.FIR -> Color(0xFF5E8A5A)
    Species.MUSHROOM -> Color(0xFFD8402F)
    Species.POINSETTIA -> Color(0xFFD8342C)
    Species.MARIGOLD -> Color(0xFFF08A1C)
    Species.IRIS -> Color(0xFF7A5CC8)
    Species.HEATHER -> Color(0xFFC86AA8)
    Species.BLEEDING_HEART -> Color(0xFFE8618C)
}.let { lerp(it, Dry, 0.5f) }

// The dry palette, lit from the upper left like everything else.
private val Straw = Color(0xFFD8B987)
private val Tan = Color(0xFFAE8A5C)
private val Bark = Color(0xFF6B4D32)

/** Draws [path] as a dry stalk, tapering from [w0] at its start to [w1] at its end: dark, with a straw-lit edge. */
private fun DrawScope.tapered(path: Path, w0: Float, w1: Float) {
    val m = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
    val n = 64
    val pts = (0..n).map { m.getPosition(m.length * it / n) }
    for (pass in 0..1) for (i in 0 until n) {
        val w = w0 + (w1 - w0) * (i + 0.5f) / n
        if (pass == 0) drawLine(Bark, pts[i], pts[i + 1], w, StrokeCap.Round)
        else drawLine(Straw, pts[i] - Offset(w * 0.22f, 0f), pts[i + 1] - Offset(w * 0.22f, 0f), w * 0.36f, StrokeCap.Round)
    }
}

/** A dry stalk from [from] to [to] through [via], tapering. */
private fun DrawScope.dryStalk(from: Offset, via: Offset, to: Offset, w: Float) =
    tapered(Path().apply { moveTo(from.x, from.y); quadraticTo(via.x, via.y, to.x, to.y) }, w, w * 0.45f)

/** A dry leaf hanging from [base] toward [side] (-1 left, 1 right): narrow, drooping, its tip curled, straw to brown. */
private fun DrawScope.curledLeaf(base: Offset, side: Float, len: Float, w: Float) {
    val tip = base + Offset(side * len * 0.85f, len * 0.6f)
    val curl = tip + Offset(-side * len * 0.12f, -len * 0.05f)
    val p = Path().apply {
        moveTo(base.x, base.y)
        cubicTo(base.x + side * len * 0.45f, base.y - w * 1.1f, base.x + side * len * 0.9f, base.y + len * 0.1f, tip.x, tip.y)
        quadraticTo(tip.x + side * len * 0.04f, tip.y - len * 0.1f, curl.x, curl.y)
        cubicTo(base.x + side * len * 0.62f, base.y + len * 0.22f, base.x + side * len * 0.3f, base.y + w * 0.45f, base.x, base.y)
        close()
    }
    drawPath(p, Brush.linearGradient(listOf(Straw, Tan, Bark), base, tip))
    drawPath(p, Bark.copy(alpha = 0.3f), style = Stroke(w * 0.07f))
    drawPath(Path().apply { moveTo(base.x, base.y); quadraticTo(base.x + side * len * 0.55f, base.y - w * 0.2f, tip.x - side * len * 0.06f, tip.y - len * 0.1f) }, Bark.copy(alpha = 0.45f), style = Stroke(w * 0.06f, cap = StrokeCap.Round))
}

/** A spent bud on a side stalk: a small brown cup, a few dry bracts sticking up. */
private fun DrawScope.spentBud(at: Offset, r: Float) {
    for (d in listOf(-28f, 0f, 28f)) withTransform({ rotate(d, at) }) {
        drawPath(Path().apply { moveTo(at.x - r * 0.25f, at.y); quadraticTo(at.x, at.y - r * 1.9f, at.x + r * 0.25f, at.y); close() }, Brush.verticalGradient(listOf(Straw, Tan), at.y - r * 1.8f, at.y))
    }
    drawOval(Brush.radialGradient(listOf(Tan, Bark), at + Offset(-r * 0.3f, -r * 0.2f), r * 1.2f), at - Offset(r * 0.6f, r * 0.35f), Size(r * 1.2f, r * 0.95f))
}

/**
 * A wilted plant, the same for every seed: a dry stalk that rose and bowed over, its spent flower
 * hanging, papery petals drooping from it; a side stalk or two (one snapped on bigger ones), curled
 * leaves, a tuft of dry grass at the foot, and a few petals fallen in the colour it would have had.
 * The longer it was meant to grow, the taller and fuller it stands. [seed] varies the lean and the rest.
 */
private fun DrawScope.dried(species: Species, size: Int, cx: Float, ground: Float, unit: Float, seed: Int) {
    val rng = Rng(seed * 17 + species.ordinal + 3)
    val lean = if (rng.next() > 0.5f) 1f else -1f
    val h = unit * (0.36f + 0.09f * size)
    val sw = unit * (0.016f + 0.002f * size)
    val at = Offset(cx, ground)

    // A tuft of dry grass behind it.
    for (i in 0 until 11) {
        val a = (-66f + i * 13f + rng.pm(5f)) * PI.toFloat() / 180
        val len = unit * (0.05f + rng.next() * 0.06f)
        val from = at + Offset(rng.pm(unit * 0.035f), 0f)
        val to = from + Offset(sin(a) * len, -cos(a) * len)
        val blade = Path().apply {
            moveTo(from.x - sw * 0.45f, from.y)
            quadraticTo(from.x + sin(a) * len * 0.3f, to.y + len * 0.35f, to.x + sin(a) * len * 0.3f, to.y + len * 0.15f)
            quadraticTo(from.x + sin(a) * len * 0.3f + sw * 0.5f, to.y + len * 0.4f, from.x + sw * 0.45f, from.y)
            close()
        }
        drawPath(blade, if (i % 3 == 0) Bark.copy(alpha = 0.8f) else if (i % 2 == 0) Tan else Straw)
    }

    // Side stalks, shorter; on a bigger one, one snapped and hanging.
    val sides = 1 + size / 2
    for (k in 0 until sides) {
        val side = if (k % 2 == 0) -lean else lean
        val sh = h * (0.42f + 0.1f * k + rng.pm(0.04f))
        val foot = at + Offset(side * unit * 0.01f, 0f)
        if (k == 1 && size >= 3) {
            val knee = Offset(cx + side * unit * 0.06f, ground - sh * 0.78f)
            dryStalk(foot, Offset(cx + side * unit * 0.01f, ground - sh * 0.4f), knee, sw * 0.75f)
            val end = knee + Offset(side * unit * 0.07f, sh * 0.3f)
            dryStalk(knee, knee + Offset(side * unit * 0.05f, -unit * 0.005f), end, sw * 0.65f)
            spentBud(end, unit * 0.022f)
        } else {
            val tip = Offset(cx + side * unit * (0.08f + 0.03f * k), ground - sh)
            dryStalk(foot, Offset(cx + side * unit * 0.005f, ground - sh * 0.55f), tip, sw * 0.75f)
            withTransform({ rotate(side * 24f, tip) }) { spentBud(tip, unit * 0.026f) }
        }
        if (k == 0) curledLeaf(Offset(cx + side * unit * 0.012f, ground - sh * 0.45f), side, unit * 0.075f, unit * 0.02f)
    }

    // The main stalk: up, over at the top, and down to the hanging head.
    // It bows a little differently each time: how far over, how low the head hangs.
    val over = unit * (0.12f + rng.next() * 0.08f)
    val drop = h * (0.18f + rng.next() * 0.14f)
    val crest = Offset(cx + lean * over * 0.45f, ground - h)
    val hangAt = Offset(cx + lean * over, ground - h + drop)
    val stalk = Path().apply {
        moveTo(at.x, at.y)
        cubicTo(cx - lean * unit * 0.03f, ground - h * 0.45f, cx - lean * unit * 0.005f, ground - h * 0.95f, crest.x, crest.y)
        cubicTo(crest.x + lean * over * 0.35f, crest.y - h * 0.015f, hangAt.x + lean * over * 0.1f, crest.y + drop * 0.25f, hangAt.x, hangAt.y)
    }
    tapered(stalk, sw * 1.15f, sw * 0.5f)
    curledLeaf(Offset(cx - lean * unit * 0.014f, ground - h * 0.32f), -lean, unit * 0.11f, unit * 0.026f)
    curledLeaf(Offset(cx - lean * unit * 0.01f, ground - h * 0.6f), lean, unit * 0.09f, unit * 0.022f)

    // The head, hanging: a brown seed-cup, its petals papery and drooping round it, two already gone.
    val pr = unit * (0.058f + 0.007f * size)
    withTransform({ rotate(lean * 165f, hangAt) }) {
        val head = hangAt + Offset(0f, -pr * 0.15f)
        val pc = lerp(petalColor(species), Straw, 0.45f)
        for ((i, d) in listOf(-48f, -24f, 2f, 26f, 50f).withIndex()) {
            if (i == 1 && size >= 2) continue // one fallen
            petal(head, d + rng.pm(6f), pr * (0.9f + rng.pm(0.12f)), pr * 0.42f, Tan, pc, crease = true)
        }
        drawOval(Brush.radialGradient(listOf(Tan, Bark), head + Offset(-pr * 0.15f, -pr * 0.1f), pr * 0.5f), head - Offset(pr * 0.32f, pr * 0.22f), Size(pr * 0.64f, pr * 0.5f))
        for (i in 0 until 6) drawCircle(Color(0xFF4A3322).copy(alpha = 0.55f), pr * 0.045f, head + Offset(((i * 37) % 7 - 3) * pr * 0.07f, ((i * 53) % 5 - 2) * pr * 0.06f))
    }

    // Fallen at its foot: a few petals in the colour it would have had, a curled leaf.
    val fall = lerp(petalColor(species), Straw, 0.25f)
    for (i in 0 until 2 + size / 2) {
        val p = Offset(cx + lean * unit * (0.1f + rng.next() * 0.1f) * (if (i % 2 == 0) 1f else -0.5f), ground + rng.pm(unit * 0.012f))
        val pl = unit * (0.024f + rng.next() * 0.01f)
        withTransform({ rotate(rng.pm(70f), p) }) {
            drawOval(Brush.linearGradient(listOf(fall, fall.darker(0.2f)), p - Offset(pl, 0f), p + Offset(pl, 0f)), p - Offset(pl, pl * 0.32f), Size(pl * 2, pl * 0.64f))
        }
    }
    curledLeaf(Offset(cx - lean * unit * 0.14f, ground - unit * 0.02f), -lean, unit * 0.06f, unit * 0.018f)
}
