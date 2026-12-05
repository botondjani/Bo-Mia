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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
private val DryDark = Color(0xFF7A6045)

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

/** While a wilted plant is drawn: its heads hang, toward [lean] (-1 left, 1 right). */
private class Droop(val on: Boolean, val lean: Float)
private var droop = Droop(false, 1f)

/** Where a head on a stem from the ground at [ground] ends up: as it is, or (wilted) hung over and down. */
private fun hang(ground: Float, top: Offset): Offset {
    if (!droop.on) return top
    val h = ground - top.y
    return Offset(top.x + droop.lean * h * 0.4f, ground - h * 0.6f)
}

/** Draws a head at [at]: upright, or (wilted) turned down, facing the ground. */
private inline fun DrawScope.bow(at: Offset, block: DrawScope.() -> Unit) =
    if (!droop.on) block() else withTransform({ rotate(droop.lean * 125f, at) }, block)

/** A gently curved stem from the ground to [top], two-toned: the lit side lighter. */
private fun DrawScope.stem(from: Offset, top: Offset, w: Float, bend: Float, dark: Color = StemDark, light: Color = StemLight) {
    // Wilted: up first, then over and down to the hanging head.
    val p = Path().apply {
        moveTo(from.x, from.y)
        if (droop.on) quadraticTo(from.x + (top.x - from.x) * 0.15f + bend * 0.3f, from.y - (from.y - top.y) * 2f, top.x, top.y)
        else quadraticTo(from.x + bend, (from.y + top.y) / 2, top.x, top.y)
    }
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
fun DrawScope.drawPlant(species: Species, size: Int, grown: Boolean, cx: Float, ground: Float, unit: Float, growth: Float = 1f, seed: Int = 0) =
    if (grown) plantBody(species, size, cx, ground, unit, growth, seed, flourish = true) else dried(species, size, cx, ground, unit, seed)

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
                val top = hang(ground, Offset(cx + s.x * 1.4f, ground - h * s.y))
                stem(at + Offset(s.x * 0.3f, 0f), top, sw, rng.pm(unit * 0.05f))
                bow(top) {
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
                val top = hang(ground, Offset(cx + k * unit * 0.16f + rng.pm(unit * 0.015f), ground - h * (1f - kotlin.math.abs(k) * 0.18f + rng.pm(0.04f))))
                stem(at + Offset(k * unit * 0.02f, 0f), top, sw * 0.75f, k * unit * 0.03f, Color(0xFF5E7C5C), Color(0xFF93AE8A))
                bow(top) {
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
        }
        Species.POPPY -> {
            leaf(at, -38f, unit * 0.16f, unit * 0.06f, serrate = true); leaf(at, 42f, unit * 0.14f, unit * 0.06f, serrate = true)
            val red = Color(0xFFE5402A)
            spots(when { size >= 5 -> 3; size >= 3 -> 2; else -> 1 }).sortedBy { -it.y }.forEach { s ->
                val top = hang(ground, Offset(cx + s.x * 1.6f, ground - h * s.y))
                stem(at + Offset(s.x * 0.2f, 0f), top, sw * 0.8f, rng.pm(unit * 0.07f))
                bow(top) {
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
                val top = hang(ground, Offset(cx + s.x * 1.2f, ground - h * s.y))
                stem(at, top, sw, rng.pm(unit * 0.03f))
                bow(top) {
                    val hr = r * 1.1f
                    // The back petal, then two lit front ones overlapping, a cup.
                    petal(top + Offset(0f, hr * 0.3f), 0f, hr * 1.05f, hr * 0.9f, c.darker(0.35f), c.darker(0.15f), false)
                    petal(top + Offset(-hr * 0.08f, hr * 0.32f), -14f, hr, hr * 0.85f, c.darker(0.1f), c.lighter(0.25f))
                    petal(top + Offset(hr * 0.08f, hr * 0.32f), 14f, hr, hr * 0.85f, c.darker(0.2f), c)
                }
            }
        }
        Species.SUNFLOWER -> {
            val top = hang(ground, Offset(cx + rng.pm(unit * 0.02f), ground - h * 1.12f))
            stem(at, top, sw * 1.4f, rng.pm(unit * 0.04f))
            for ((y, d) in listOf(0.35f to -60f, 0.55f to 55f, 0.72f to -50f)) leaf(Offset(cx, ground - h * y), d, unit * 0.15f, unit * 0.12f, serrate = true)
            val hr = r * 1.15f
            bow(top) {
                head(top, 20, hr, hr * 0.28f, Color(0xFFE39A12), Color(0xFFFFCF33), rng, tilt = 0.86f, crease = false)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF8A5A33), Color(0xFF4E2F17)), top - Offset(hr * 0.12f, hr * 0.12f), hr * 0.7f), hr * 0.48f, top)
                for (i in 0 until 40) { val a = i * 2.39996f; val d = hr * 0.44f * kotlin.math.sqrt(i / 40f); drawCircle(Color(0xFF2E1A0B).copy(alpha = 0.5f), hr * 0.03f, top + Offset(cos(a) * d, sin(a) * d * 0.86f)) }
            }
            if (size >= 4) {
                val t2 = hang(ground, Offset(cx - unit * 0.14f, ground - h * 0.7f))
                stem(at, t2, sw, -unit * 0.05f)
                bow(t2) {
                    head(t2, 16, hr * 0.7f, hr * 0.22f, Color(0xFFE39A12), Color(0xFFFFCF33), rng, tilt = 0.8f, crease = false)
                    drawCircle(Color(0xFF5E3A20), hr * 0.32f, t2)
                }
            }
        }
        Species.ASTER -> {
            for (k in -1..1) leaf(Offset(cx, ground - h * (0.3f + 0.15f * (k + 1))), k * 55f + 10f, unit * 0.1f, unit * 0.04f)
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = hang(ground, Offset(cx + s.x * 1.4f, ground - h * s.y))
                stem(at, top, sw * 0.9f, rng.pm(unit * 0.04f))
                bow(top) {
                    head(top, 22, r * 0.95f, r * 0.16f, Color(0xFF8460C2), Color(0xFFB896E6), rng, tilt = 0.78f, crease = false)
                    ball(Color(0xFFF2C230), r * 0.24f, top)
                }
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
                val top = hang(ground, Offset(cx + s.x * 1.3f, ground - h * 0.8f * s.y))
                stem(at, top, sw, rng.pm(unit * 0.05f), Color(0xFF6E5A4E), Color(0xFF9B8475))
                bow(top) {
                    head(top, 5, r * 0.85f, r * 0.85f, Color(0xFFE8C9D4), Color(0xFFFBF2F5), rng, tilt = 0.75f, turn = 36f)
                    for (i in 0 until 14) { val a = i * 2 * PI.toFloat() / 14; drawCircle(Color(0xFFE6D36A), r * 0.045f, top + Offset(cos(a) * r * 0.22f, sin(a) * r * 0.18f)) }
                    ball(Color(0xFFB7CF7A), r * 0.14f, top)
                }
            }
        }
        Species.ST_JOHNS_WORT -> {
            for (y in listOf(0.3f, 0.5f, 0.68f)) for (d in listOf(-62f, 62f)) leaf(Offset(cx, ground - h * y), d, unit * 0.07f, unit * 0.035f)
            spots(heads).sortedBy { -it.y }.forEach { s ->
                val top = hang(ground, Offset(cx + s.x * 1.3f, ground - h * s.y))
                stem(at, top, sw * 0.85f, rng.pm(unit * 0.03f))
                bow(top) {
                    head(top, 5, r * 0.75f, r * 0.55f, Color(0xFFF2B51E), Color(0xFFFFDA4A), rng, tilt = 0.8f, turn = 18f, back = false)
                    for (i in 0 until 16) { val a = i * 2 * PI.toFloat() / 16; drawLine(Color(0xFFE59A1E), top, top + Offset(cos(a) * r * 0.5f, sin(a) * r * 0.4f), unit * 0.004f); drawCircle(Color(0xFFC77A10), unit * 0.006f, top + Offset(cos(a) * r * 0.5f, sin(a) * r * 0.4f)) }
                }
            }
        }
    }
    // Low ones keep their butterfly close.
    if (size >= 5 && flourish) splendid(cx, ground, if (species == Species.STRAWBERRY || species == Species.PUMPKIN) unit * 0.32f else h, unit, rng)
}

/** What a splendid one has around it: a butterfly, and a few sparkles. */
private fun DrawScope.splendid(cx: Float, ground: Float, h: Float, unit: Float, rng: Rng) {
    for (i in 0 until 5) {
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

/** Dry: colour drained to straw and brown, a little darker. */
private val DryFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
    0.42f, 0.36f, 0.08f, 0f, 18f,
    0.32f, 0.36f, 0.07f, 0f, 8f,
    0.20f, 0.24f, 0.05f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)))

/** What the flowers were, for the petals that fell: the species' own colour, gone dry. */
private fun petalColor(species: Species) = when (species) {
    Species.DAISY, Species.SNOWDROP -> Color(0xFFF2EEE2)
    Species.LAVENDER, Species.ASTER -> Color(0xFF8A66C4)
    Species.POPPY, Species.STRAWBERRY -> Color(0xFFE5402A)
    Species.TULIP, Species.HELLEBORE -> Color(0xFFE5508A)
    Species.SUNFLOWER, Species.ST_JOHNS_WORT -> Color(0xFFF2B51E)
    Species.PUMPKIN -> Color(0xFFE9822E)
    Species.CACTUS -> Color(0xFF5E9E6B)
}.let { lerp(it, Dry, 0.55f) }

/**
 * A wilted plant: the same plant (so you still see what it was), dried to straw and brown, a little
 * shrunk, its heads hanging over to one side, without its butterfly; petals and a curled leaf fallen at its foot.
 */
private fun DrawScope.dried(species: Species, size: Int, cx: Float, ground: Float, unit: Float, seed: Int) {
    val rng = Rng(seed * 17 + species.ordinal + 3)
    val lean = if (rng.next() > 0.5f) 1f else -1f
    val foot = Offset(cx, ground)
    val paint = androidx.compose.ui.graphics.Paint().apply { colorFilter = DryFilter }
    drawIntoCanvas { it.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, drawContext.size), paint) }
    droop = Droop(true, lean)
    try {
        withTransform({ rotate(lean * (6f + rng.next() * 6f), foot); scale(0.95f, 0.82f, foot) }) {
            plantBody(species, size, cx, ground, unit, 1f, seed, flourish = false)
        }
    } finally { droop = Droop(false, 1f) }
    drawIntoCanvas { it.restore() }
    // Fallen at its foot: petals of its colour, gone dry, and a curled leaf.
    val pc = petalColor(species)
    for (i in 0 until 3 + size) {
        val p = Offset(cx + lean * unit * 0.06f + rng.pm(unit * 0.2f), ground + rng.pm(unit * 0.02f))
        val pl = unit * (0.03f + rng.next() * 0.02f)
        withTransform({ rotate(rng.pm(80f), p) }) {
            drawOval(Brush.linearGradient(listOf(pc, pc.darker(0.25f)), p - Offset(pl, 0f), p + Offset(pl, 0f)), p - Offset(pl, pl * 0.35f), Size(pl * 2, pl * 0.7f))
        }
    }
    leaf(Offset(cx - lean * unit * 0.1f, ground + unit * 0.005f), lean * -100f, unit * 0.08f, unit * 0.04f, Dry, DryDark)
}
