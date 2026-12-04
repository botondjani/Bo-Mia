package app.tend.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentHeight
import app.tend.core.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import app.tend.core.Garden
import app.tend.core.Plant
import app.tend.core.Season
import app.tend.core.SpecialTime
import app.tend.core.Species
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A decoration, standing on the ground at ([cx], [ground]); [u] is a garden cell's width. */
fun DrawScope.drawDecor(d: app.tend.core.Decor, cx: Float, ground: Float, u: Float) {
    val wood = Color(0xFFB98552); val woodDark = Color(0xFF8E6237); val stone = Color(0xFFB9BDB8); val stoneDark = Color(0xFF8F948E)
    when (d) {
        app.tend.core.Decor.FENCE -> {
            drawRect(woodDark, Offset(cx - u * 0.45f, ground - u * 0.22f), Size(u * 0.9f, u * 0.04f))
            drawRect(woodDark, Offset(cx - u * 0.45f, ground - u * 0.12f), Size(u * 0.9f, u * 0.04f))
            for (k in 0..4) {
                val x = cx - u * 0.42f + k * u * 0.2f
                drawPath(Path().apply { moveTo(x, ground); lineTo(x, ground - u * 0.3f); lineTo(x + u * 0.04f, ground - u * 0.35f); lineTo(x + u * 0.08f, ground - u * 0.3f); lineTo(x + u * 0.08f, ground); close() }, Color(0xFFF3EEE2))
            }
        }
        app.tend.core.Decor.WATERING_CAN -> {
            val c = Color(0xFF6FA3C8)
            drawRoundRect(c, Offset(cx - u * 0.13f, ground - u * 0.2f), Size(u * 0.26f, u * 0.2f), CornerRadius(u * 0.04f))
            drawLine(c, Offset(cx + u * 0.12f, ground - u * 0.08f), Offset(cx + u * 0.27f, ground - u * 0.24f), u * 0.035f, StrokeCap.Round)
            drawArc(c, 180f, 180f, false, Offset(cx - u * 0.1f, ground - u * 0.3f), Size(u * 0.2f, u * 0.2f), style = Stroke(u * 0.025f))
        }
        app.tend.core.Decor.BENCH -> {
            drawRect(wood, Offset(cx - u * 0.38f, ground - u * 0.2f), Size(u * 0.76f, u * 0.05f))
            drawRect(wood, Offset(cx - u * 0.38f, ground - u * 0.34f), Size(u * 0.76f, u * 0.05f))
            for (x in listOf(-0.34f, 0.3f)) drawRect(woodDark, Offset(cx + u * x, ground - u * 0.34f), Size(u * 0.04f, u * 0.34f))
        }
        app.tend.core.Decor.LANTERN -> {
            drawLine(Color(0xFF3E4A42), Offset(cx, ground), Offset(cx, ground - u * 0.5f), u * 0.025f)
            drawCircle(Color(0xFFFFE08A).copy(alpha = 0.35f), u * 0.12f, Offset(cx, ground - u * 0.56f))
            drawRoundRect(Color(0xFFFFE08A), Offset(cx - u * 0.06f, ground - u * 0.64f), Size(u * 0.12f, u * 0.14f), CornerRadius(u * 0.02f))
            drawRect(Color(0xFF3E4A42), Offset(cx - u * 0.08f, ground - u * 0.67f), Size(u * 0.16f, u * 0.03f))
        }
        app.tend.core.Decor.BIRDHOUSE -> {
            drawLine(woodDark, Offset(cx, ground), Offset(cx, ground - u * 0.35f), u * 0.04f)
            drawRect(wood, Offset(cx - u * 0.1f, ground - u * 0.52f), Size(u * 0.2f, u * 0.18f))
            drawPath(Path().apply { moveTo(cx - u * 0.14f, ground - u * 0.5f); lineTo(cx, ground - u * 0.64f); lineTo(cx + u * 0.14f, ground - u * 0.5f); close() }, Color(0xFFC0532E))
            drawCircle(Color(0xFF4A3424), u * 0.035f, Offset(cx, ground - u * 0.44f))
        }
        app.tend.core.Decor.BIRDBATH -> {
            drawRect(stoneDark, Offset(cx - u * 0.04f, ground - u * 0.25f), Size(u * 0.08f, u * 0.25f))
            drawOval(stone, Offset(cx - u * 0.2f, ground - u * 0.32f), Size(u * 0.4f, u * 0.1f))
            drawOval(Color(0xFF9CCBE3), Offset(cx - u * 0.15f, ground - u * 0.31f), Size(u * 0.3f, u * 0.06f))
            drawCircle(Color(0xFF6E8C9E), u * 0.035f, Offset(cx + u * 0.1f, ground - u * 0.37f))
        }
        app.tend.core.Decor.GNOME -> {
            drawOval(Color(0xFF4F7FBF), Offset(cx - u * 0.1f, ground - u * 0.2f), Size(u * 0.2f, u * 0.2f))
            drawOval(Color.White, Offset(cx - u * 0.08f, ground - u * 0.25f), Size(u * 0.16f, u * 0.12f))
            drawCircle(Color(0xFFF2C9A5), u * 0.05f, Offset(cx, ground - u * 0.27f))
            drawPath(Path().apply { moveTo(cx - u * 0.08f, ground - u * 0.29f); lineTo(cx, ground - u * 0.5f); lineTo(cx + u * 0.08f, ground - u * 0.29f); close() }, Color(0xFFD94A3D))
        }
        app.tend.core.Decor.SCARECROW -> {
            drawLine(woodDark, Offset(cx, ground), Offset(cx, ground - u * 0.62f), u * 0.04f)
            drawLine(woodDark, Offset(cx - u * 0.22f, ground - u * 0.42f), Offset(cx + u * 0.22f, ground - u * 0.42f), u * 0.035f)
            drawRect(Color(0xFF6C8DB5), Offset(cx - u * 0.12f, ground - u * 0.46f), Size(u * 0.24f, u * 0.2f))
            drawCircle(Color(0xFFE8D29A), u * 0.07f, Offset(cx, ground - u * 0.55f))
            drawRect(Color(0xFF8A6A3A), Offset(cx - u * 0.11f, ground - u * 0.64f), Size(u * 0.22f, u * 0.03f))
            drawRect(Color(0xFF8A6A3A), Offset(cx - u * 0.06f, ground - u * 0.7f), Size(u * 0.12f, u * 0.07f))
        }
        app.tend.core.Decor.SNOWMAN -> {
            drawCircle(Color.White, u * 0.13f, Offset(cx, ground - u * 0.13f)); drawCircle(Color(0xFFDCE4E8), u * 0.13f, Offset(cx, ground - u * 0.13f), style = Stroke(u * 0.008f))
            drawCircle(Color.White, u * 0.09f, Offset(cx, ground - u * 0.33f)); drawCircle(Color(0xFFDCE4E8), u * 0.09f, Offset(cx, ground - u * 0.33f), style = Stroke(u * 0.008f))
            drawCircle(Color(0xFF2B2522), u * 0.012f, Offset(cx - u * 0.03f, ground - u * 0.35f)); drawCircle(Color(0xFF2B2522), u * 0.012f, Offset(cx + u * 0.03f, ground - u * 0.35f))
            drawPath(Path().apply { moveTo(cx, ground - u * 0.32f); lineTo(cx + u * 0.08f, ground - u * 0.31f); lineTo(cx, ground - u * 0.3f); close() }, Color(0xFFE9822E))
            drawRect(Color(0xFFD94A3D), Offset(cx - u * 0.09f, ground - u * 0.26f), Size(u * 0.18f, u * 0.03f))
        }
        app.tend.core.Decor.JACK_O_LANTERN -> {
            drawCircle(Color(0xFFFFB347).copy(alpha = 0.3f), u * 0.2f, Offset(cx, ground - u * 0.1f))
            for (k in -1..1) drawOval(Color(0xFFE9822E), Offset(cx - u * 0.12f + k * u * 0.05f, ground - u * 0.2f), Size(u * 0.24f, u * 0.2f))
            val face = Color(0xFFFFE27A)
            drawPath(Path().apply { moveTo(cx - u * 0.08f, ground - u * 0.14f); lineTo(cx - u * 0.04f, ground - u * 0.16f); lineTo(cx - u * 0.05f, ground - u * 0.11f); close() }, face)
            drawPath(Path().apply { moveTo(cx + u * 0.08f, ground - u * 0.14f); lineTo(cx + u * 0.04f, ground - u * 0.16f); lineTo(cx + u * 0.05f, ground - u * 0.11f); close() }, face)
            drawArc(face, 10f, 160f, false, Offset(cx - u * 0.07f, ground - u * 0.11f), Size(u * 0.14f, u * 0.07f), style = Stroke(u * 0.02f))
            drawLine(Color(0xFF4E8A4A), Offset(cx, ground - u * 0.2f), Offset(cx + u * 0.02f, ground - u * 0.25f), u * 0.025f, StrokeCap.Round)
        }
        app.tend.core.Decor.ADVENT_TREE -> {
            drawRect(woodDark, Offset(cx - u * 0.03f, ground - u * 0.08f), Size(u * 0.06f, u * 0.08f))
            for (k in 0..2) {
                val w = u * (0.34f - k * 0.08f); val y = ground - u * (0.08f + k * 0.15f)
                drawPath(Path().apply { moveTo(cx - w / 2, y); lineTo(cx, y - u * 0.22f); lineTo(cx + w / 2, y); close() }, Color(0xFF2F6B45))
            }
            listOf(-0.1f to 0.14f, 0.08f to 0.2f, -0.05f to 0.32f, 0.06f to 0.4f, 0.12f to 0.1f).forEachIndexed { i, (dx, dy) ->
                val col = listOf(Color(0xFFFFD36B), Color(0xFFE85A4F), Color(0xFF8FD3AE))[i % 3]
                drawCircle(col, u * 0.022f, Offset(cx + u * dx, ground - u * dy))
            }
            drawCircle(Color(0xFFFFD36B), u * 0.035f, Offset(cx, ground - u * 0.53f))
        }
        app.tend.core.Decor.FIREFLY_JAR -> {
            drawRoundRect(Color(0xFFDDEFF0).copy(alpha = 0.8f), Offset(cx - u * 0.09f, ground - u * 0.26f), Size(u * 0.18f, u * 0.26f), CornerRadius(u * 0.04f))
            drawRect(Color(0xFF8E6237), Offset(cx - u * 0.08f, ground - u * 0.3f), Size(u * 0.16f, u * 0.04f))
            for ((dx, dy) in listOf(-0.03f to 0.08f, 0.04f to 0.14f, -0.02f to 0.19f)) {
                drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.5f), u * 0.03f, Offset(cx + u * dx, ground - u * dy)); drawCircle(Color(0xFFFFF6C8), u * 0.012f, Offset(cx + u * dx, ground - u * dy))
            }
        }
    }
}

/** A decoration on its own, for the shop. */
@Composable
fun DecorIcon(d: app.tend.core.Decor, size: androidx.compose.ui.unit.Dp) = Canvas(Modifier.size(size).clip(CircleShape).background(Brand.Leaf)) {
    drawDecor(d, this.size.width / 2, this.size.height * 0.84f, this.size.width * 1.1f)
}

/** A seed's look on its own (in the shop and the picker): grown, of a good size, on a little mound. */
@Composable
fun SpeciesIcon(species: Species, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size).clip(CircleShape).background(Brand.Leaf)) {
    val unit = this.size.width
    val ground = this.size.height * 0.86f
    drawOval(Soil, Offset(unit * 0.22f, ground - unit * 0.05f), Size(unit * 0.56f, unit * 0.12f))
    drawPlant(species, 3, true, unit / 2, ground, unit * 1.05f)
}

// ---- The garden ----

/** A season's look on the island: the grass (lit and in shade), and its rim. */
private class Turf(val light: Color, val dark: Color, val rim: Color)

private fun turfOf(s: Season) = when (s) {
    Season.SPRING -> Turf(Color(0xFFB4E08A), Color(0xFF86C463), Color(0xFF5E9E45))
    Season.SUMMER -> Turf(Color(0xFFA3D673), Color(0xFF6FB050), Color(0xFF4C8A38))
    Season.AUTUMN -> Turf(Color(0xFFD9CF7E), Color(0xFFB9A855), Color(0xFF8E7A36))
    Season.WINTER -> Turf(Color(0xFFFFFFFF), Color(0xFFDCE8F0), Color(0xFFB4C8D6))
}

/** The garden's decorations, so every garden picture shows them without passing them through. */
val LocalDecor = androidx.compose.runtime.compositionLocalOf<Set<app.tend.core.Decor>> { emptySet() }

/** Where things stand on the island, as fractions of its width: x, y, and how big (a plant's unit). */
private class Spot(val x: Float, val y: Float, val unit: Float)

/** The island's measures, as fractions of the width. */
private const val ISLAND_CX = 0.5f
private const val ISLAND_CY = 0.44f
private const val ISLAND_RX = 0.44f
private const val ISLAND_RY = 0.2f
private const val ISLAND_DEPTH = 0.12f
private const val ISLAND_HEIGHT = 0.84f

/** Plants spread over the top in a sunflower's spiral (even, never in rows), decorations along the front rim. */
private fun spots(plants: Int, decor: Int): Pair<List<Spot>, List<Spot>> {
    val n = plants.coerceAtLeast(1)
    val area = PI.toFloat() * ISLAND_RX * ISLAND_RY * 0.7f
    val unit = (kotlin.math.sqrt(area / n) * 2.3f).coerceIn(0.1f, 0.34f)
    val p = (0 until plants).map { i ->
        val rr = kotlin.math.sqrt((i + 0.5f) / n) * 0.8f
        val a = i * 2.39996f + 0.7f
        val y = ISLAND_CY + sin(a) * rr * ISLAND_RY
        // Further back, a touch smaller.
        Spot(ISLAND_CX + cos(a) * rr * ISLAND_RX, y, unit * (0.86f + 0.14f * ((y - ISLAND_CY + ISLAND_RY) / (2 * ISLAND_RY))))
    }
    val d = (0 until decor).map { i ->
        val a = (PI / 2).toFloat() + (i - (decor - 1) / 2f) * 0.42f
        Spot(ISLAND_CX + cos(a) * ISLAND_RX * 0.86f, ISLAND_CY + sin(a) * ISLAND_RY * 0.86f, 0.17f)
    }
    return p to d
}

/**
 * The garden: a small round island seen from above at an angle, its grass top lit from the upper left,
 * its sides layered soil and stones tapering below; [plants] spread over it in a spiral, the decorations
 * on the front rim, the season on the grass and in the air. More plants, each a little smaller: the
 * island stays the same. A tap on a plant calls [onTap]. ([minRows] is kept for callers; the island
 * no longer has rows.)
 */
@Composable
fun GardenBed(plants: List<Plant>, modifier: Modifier = Modifier, date: LocalDate = LocalDate.now(), @Suppress("UNUSED_PARAMETER") minRows: Int = 2, decor: Collection<app.tend.core.Decor> = LocalDecor.current, onTap: ((Plant) -> Unit)? = null) {
    val season = Season.of(date)
    val special = SpecialTime.on(date)
    val shownDecor = decor.sortedBy { it.ordinal }
    val (pSpots, dSpots) = remember(plants.size, shownDecor.size) { spots(plants.size, shownDecor.size) }
    Canvas(
        modifier.fillMaxWidth().aspectRatio(1f / ISLAND_HEIGHT)
            .then(if (onTap != null) Modifier.pointerInput(plants) {
                detectTapGestures { at ->
                    val w = size.width.toFloat()
                    // The plant whose foot is nearest the tap, a little below it.
                    pSpots.withIndex().minByOrNull { (_, s) -> kotlin.math.hypot(s.x * w - at.x, (s.y - s.unit * 0.35f) * w - at.y) }
                        ?.takeIf { (_, s) -> kotlin.math.hypot(s.x * w - at.x, (s.y - s.unit * 0.35f) * w - at.y) < s.unit * w * 0.6f }
                        ?.let { (i, _) -> plants.getOrNull(i)?.let(onTap) }
                }
            } else Modifier)
            .semantics { contentDescription = gardenDescription(plants, decor, season, special) },
    ) {
        val w = size.width
        val cx = ISLAND_CX * w; val cy = ISLAND_CY * w
        val rx = ISLAND_RX * w; val ry = ISLAND_RY * w; val depth = ISLAND_DEPTH * w
        val turf = turfOf(season)
        val top = androidx.compose.ui.geometry.Rect(cx - rx, cy - ry, cx + rx, cy + ry)

        // Its shadow, far below: it floats.
        drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), Offset(cx, cy + ry + depth * 1.9f), rx * 0.6f),
            Offset(cx - rx * 0.6f, cy + ry + depth * 1.65f), Size(rx * 1.2f, ry * 0.5f))

        // The body: soil under the rim, rounding in to a point below.
        val body = Path().apply {
            moveTo(cx - rx, cy)
            cubicTo(cx - rx, cy + ry * 1.1f, cx - rx * 0.8f, cy + ry + depth * 0.5f, cx - rx * 0.62f, cy + ry + depth * 0.7f)
            // The underside: rocks hanging at different depths.
            val drops = listOf(1.0f, 1.2f, 1.1f, 1.4f, 1.55f, 1.35f, 1.45f, 1.2f, 1.25f, 1.0f)
            drops.forEachIndexed { i, d ->
                val x0 = cx - rx * 0.62f + rx * 1.24f * (i / drops.size.toFloat())
                val x1 = cx - rx * 0.62f + rx * 1.24f * ((i + 1) / drops.size.toFloat())
                quadraticTo((x0 + x1) / 2, cy + ry + depth * d * (1f - kotlin.math.abs(i - 4.5f) * 0.05f), x1, cy + ry + depth * (d * 0.9f - kotlin.math.abs(i - 4.5f) * 0.05f))
            }
            cubicTo(cx + rx * 0.8f, cy + ry + depth * 0.5f, cx + rx, cy + ry * 1.1f, cx + rx, cy)
            close()
        }
        drawPath(body, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFA47A52), Color(0xFF7E5A3C), Color(0xFF5A3E28)), cx - rx, cx + rx))
        // Layers of the soil, following the rim's curve, and stones in them; darker lower down, a shadow under the rim.
        clipPath(body) {
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)), cy + ry, cy + ry + depth * 1.6f))
            drawArc(Color.Black.copy(alpha = 0.18f), 0f, 180f, true, Offset(cx - rx, cy - ry + depth * 0.3f), Size(rx * 2, ry * 2))
            for (k in 1..4) {
                val dy = depth * 0.28f * k
                drawArc(Color(0xFF4A321F).copy(alpha = 0.22f), 0f, 180f, false, Offset(cx - rx * (1f - k * 0.08f), cy - ry + dy), Size(rx * 2 * (1f - k * 0.08f), ry * 2), style = Stroke(w * 0.006f))
            }
            for (i in 0 until 12) {
                val t = ((i * 0.618f) % 1f)
                val sx = cx - rx * 0.7f + t * rx * 1.4f
                val sy = cy + ry * 1.05f + depth * (0.15f + ((i * 0.381f) % 1f) * 0.9f)
                val sr = w * (0.008f + (i % 3) * 0.004f)
                drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFB9A48C), Color(0xFF7C6A57)), Offset(sx - sr * 0.4f, sy - sr * 0.4f), sr * 1.6f), Offset(sx - sr, sy - sr * 0.7f), Size(sr * 2, sr * 1.4f))
            }
        }
        // The grass lip over the soil: thick at the front, hanging a little, with blades.
        drawArc(turf.rim, 0f, 180f, true, Offset(cx - rx, cy - ry + depth * 0.18f), Size(rx * 2, ry * 2))
        val bladeColor = if (season == Season.WINTER) Color(0xFFDCE8F0) else turf.rim.darker()
        for (i in 0..30) {
            val a = PI.toFloat() * (i / 30f)
            val bx = cx + cos(a) * rx * 0.995f; val by = cy + sin(a) * ry + depth * 0.18f
            val len = w * (0.012f + ((i * 7) % 5) * 0.003f)
            drawLine(bladeColor, Offset(bx, by - w * 0.004f), Offset(bx + (((i * 13) % 5) - 2) * w * 0.002f, by + len * 0.8f), w * 0.0035f, StrokeCap.Round)
        }
        // The top: lit from the upper left, darker toward the front right, a soft brighter rim at the back.
        drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(turf.light, turf.dark), Offset(cx - rx * 0.35f, cy - ry * 0.55f), rx * 1.25f), top.topLeft, top.size)
        drawArc(Color.White.copy(alpha = 0.35f), 195f, 150f, false, top.topLeft + Offset(w * 0.004f, w * 0.004f), Size(top.width - w * 0.008f, top.height - w * 0.008f), style = Stroke(w * 0.006f))
        // Patches and blades on the grass; snow, leaves or petals by the season.
        clipPath(Path().apply { addOval(top) }) {
            for (i in 0 until 26) {
                val a = i * 2.39996f; val rr = kotlin.math.sqrt((i + 0.5f) / 26f) * 0.95f
                val p = Offset(cx + cos(a) * rr * rx, cy + sin(a) * rr * ry)
                when (season) {
                    Season.WINTER -> drawOval(Color(0xFFC9DAE6).copy(alpha = 0.5f), p - Offset(w * 0.03f, w * 0.006f), Size(w * 0.06f, w * 0.012f))
                    else -> {
                        drawOval(turf.light.copy(alpha = 0.35f), p - Offset(w * 0.03f, w * 0.006f), Size(w * 0.06f, w * 0.012f))
                        drawLine(turf.rim.copy(alpha = 0.6f), p, p + Offset(-w * 0.004f, -w * 0.012f), w * 0.0035f, StrokeCap.Round)
                        drawLine(turf.rim.copy(alpha = 0.6f), p + Offset(w * 0.004f, 0f), p + Offset(w * 0.007f, -w * 0.01f), w * 0.0035f, StrokeCap.Round)
                    }
                }
                if (season == Season.AUTUMN && i % 3 == 0) drawOval(if (i % 2 == 0) Color(0xFFD9822B) else Color(0xFFC0532E), p + Offset(w * 0.02f, 0f), Size(w * 0.016f, w * 0.008f))
                if (season == Season.SPRING && i % 4 == 1) drawCircle(if (i % 2 == 0) Color(0xFFFFF4B8) else Color.White, w * 0.005f, p + Offset(w * 0.025f, w * 0.004f))
                if (season == Season.SUMMER && i % 5 == 2) drawCircle(Color(0xFFFFFFFF), w * 0.004f, p + Offset(w * 0.02f, 0f))
            }
        }
        // Advent: a ring of little lights along the back rim.
        if (special == SpecialTime.ADVENT) for (i in 0..18) {
            val a = PI.toFloat() + PI.toFloat() * (i / 18f)
            val p = Offset(cx + cos(a) * rx * 0.97f, cy + sin(a) * ry * 0.97f - w * 0.012f)
            val col = listOf(Color(0xFFFFD36B), Color(0xFFE85A4F), Color(0xFF8FD3AE))[i % 3]
            drawCircle(col.copy(alpha = 0.3f), w * 0.013f, p); drawCircle(col, w * 0.0055f, p)
        }
        // What stands on it, back to front.
        val things = plants.mapIndexedNotNull { i, p -> pSpots.getOrNull(i)?.let { it to (p as Any) } } +
            shownDecor.mapIndexedNotNull { i, d -> dSpots.getOrNull(i)?.let { it to (d as Any) } }
        if (plants.isEmpty()) {
            // Nothing yet: a little mound with a sprout, waiting.
            drawOval(Soil, Offset(cx - w * 0.05f, cy - w * 0.012f), Size(w * 0.1f, w * 0.03f))
            drawPlant(Species.DAISY, 1, true, cx, cy, w * 0.16f, growth = 0.2f)
        }
        for ((s, thing) in things.sortedBy { it.first.y }) {
            when (thing) {
                is Plant -> drawPlant(thing.species, thing.size, thing.grown, s.x * w, s.y * w, s.unit * w, seed = (thing.start % 100_000).toInt() + plants.indexOf(thing))
                is app.tend.core.Decor -> drawDecor(thing, s.x * w, s.y * w, s.unit * w * 1.3f)
            }
        }
        // The air: snow, fireflies, a dusk tint at pumpkin night.
        when {
            special == SpecialTime.MIDSUMMER -> for (i in 0 until 12) {
                val p = Offset(((i * 59 + 13) % 100) / 100f * w, ((i * 37 + 29) % 100) / 100f * size.height * 0.75f)
                drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.4f), w * 0.012f, p); drawCircle(Color(0xFFFFF6C8), w * 0.0045f, p)
            }
            season == Season.WINTER -> for (i in 0 until 20) {
                val p = Offset(((i * 73 + 11) % 100) / 100f * w, ((i * 41 + 7) % 100) / 100f * size.height * 0.9f)
                drawCircle(Color.White.copy(alpha = 0.9f), w * (0.005f + (i % 3) * 0.0025f), p)
            }
        }
        if (special == SpecialTime.HALLOWEEN) drawOval(Color(0xFF3B2B5C).copy(alpha = 0.12f), top.topLeft, top.size)
    }
}

private fun Color.darker() = androidx.compose.ui.graphics.lerp(this, Color.Black, 0.18f)

/** The garden in words, for screen readers: "Winter garden, Advent. 2 plants · 1 h 10 min · 1 wilted. Daisy 2. Decorations: fence." */
private fun gardenDescription(plants: List<Plant>, decor: Collection<app.tend.core.Decor>, season: Season, special: SpecialTime?): String {
    val head = tr("${season.title} garden", "Kert, ${season.title.lowercase()}") + (special?.let { ", ${it.title}" } ?: "") + ". "
    val body = if (plants.isEmpty()) tr("Nothing planted yet.", "Még nincs ültetve semmi.") else gardenLine(plants) + ". " +
        plants.groupBy { it.species }.entries.joinToString(", ") { (sp, l) -> "${sp.title} ${l.size}" } + "."
    val things = if (decor.isEmpty()) "" else tr(" Decorations: ", " Díszek: ") + decor.sortedBy { it.ordinal }.joinToString(", ") { it.title.lowercase() } + "."
    return head + body + things
}

/** A few words for a stretch of the garden: "4 plants · 95 min · 1 wilted". */
fun gardenLine(plants: List<Plant>): String {
    val s = Garden.summary(plants)
    val wilted = if (s.wilted > 0) tr(" · ${s.wilted} wilted", " · ${s.wilted} elhervadt") else ""
    return tr("${s.grown} plant${if (s.grown == 1) "" else "s"} · ${hours(s.minutes)}", "${s.grown} növény · ${hours(s.minutes)}") + wilted
}

private fun hours(m: Int) = if (m >= 60) tr("${m / 60} h ${m % 60} min", "${m / 60} ó ${m % 60} p") else tr("$m min", "$m perc")

/** The coins, as a small pill. */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) = Row(
    modifier.clip(RoundedCornerShape(50)).background(Brand.Card).padding(horizontal = 10.dp, vertical = 5.dp)
        .clearAndSetSemantics { contentDescription = tr("$coins coins", "$coins érme") },
    verticalAlignment = Alignment.CenterVertically,
) {
    CoinIcon(16.dp)
    Spacer(Modifier.width(5.dp))
    Text("$coins", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
}

/** A coin: gold, with a little sprout stamped on it. */
@Composable
fun CoinIcon(size: androidx.compose.ui.unit.Dp) = Canvas(Modifier.size(size)) {
    val r = this.size.minDimension / 2
    val c = center
    drawCircle(Color(0xFFD9A23A), r, c)
    drawCircle(Color(0xFFF2C452), r * 0.82f, c)
    drawLine(Color(0xFFB07E22), c + Offset(0f, r * 0.45f), c + Offset(0f, -r * 0.15f), r * 0.16f, StrokeCap.Round)
    drawOval(Color(0xFFB07E22), c + Offset(-r * 0.5f, -r * 0.45f), Size(r * 0.5f, r * 0.28f))
    drawOval(Color(0xFFB07E22), c + Offset(0f, -r * 0.55f), Size(r * 0.5f, r * 0.28f))
}

/** The season, and the special time if one is on: "Winter · Advent, 22 more days". */
@Composable
fun SeasonLine(date: LocalDate) {
    val special = SpecialTime.on(date)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(Season.of(date).title, style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
        special?.let {
            Text(" · ${it.title}", style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
            Text(tr(" · ${it.daysLeft(date)} more days", " · még ${it.daysLeft(date)} nap"), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        }
    }
}

/** One thing for sale: what it looks like, its name, when it's sold, and the price or what it is to you. */
@Composable
private fun ShopTile(
    title: String, whenSold: String?, price: Int, coins: Int, owned: Boolean, forSale: Boolean, modifier: Modifier,
    ownedLabel: String = tr("Yours", "Megvan"), onOwned: (() -> Unit)? = null, onBuy: () -> Unit, picture: @Composable () -> Unit,
) = Column(
    modifier.surface(radius = 18.dp).then(if (owned && onOwned != null) Modifier.tappable(label = ownedLabel, onClick = onOwned) else Modifier).padding(horizontal = 6.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    picture()
    Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
    // Only what's seasonal says when; the rest is sold all year.
    whenSold?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center, maxLines = 2) }
    // Tiles side by side are the same height: the price sits at the bottom of both.
    Spacer(Modifier.weight(1f))
    when {
        owned -> Text(ownedLabel, style = MaterialTheme.typography.labelMedium, color = Brand.Moss, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
        !forSale -> Text(tr("Not now", "Most nem"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
        else -> Row(
            Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(50)).background(if (coins >= price) Brand.Moss else Brand.Mint.copy(alpha = 0.3f))
                .clearAndSetSemantics { contentDescription = tr("Buy $title, $price coins", "$title megvétele, $price érme") }
                .tappable(onClick = onBuy).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoinIcon(13.dp)
            Spacer(Modifier.width(4.dp))
            Text("$price", style = MaterialTheme.typography.labelMedium, color = if (coins >= price) Brand.OnMoss else Brand.Moss)
        }
    }
}

/** Tiles three to a row. */
@Composable
private fun <T> TileGrid(items: List<T>, tile: @Composable (T, Modifier) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items.chunked(3).forEach { row ->
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * The shop, in four parts: seeds, things for the garden, things for the companion, and what's
 * special right now (the season's, and a special time's, with how long it lasts).
 */
@Composable
fun ShopScreen(
    avatar: app.tend.core.Avatar, coins: Int,
    seeds: Set<Species>, decor: Set<app.tend.core.Decor>, outfits: Set<app.tend.core.Outfit>, worn: Set<app.tend.core.Outfit>,
    onBuySeed: (Species) -> Boolean, onBuyDecor: (app.tend.core.Decor) -> Boolean, onBuyOutfit: (app.tend.core.Outfit) -> Boolean, onWear: (app.tend.core.Outfit) -> Unit,
    onBack: () -> Unit,
) {
    val today = LocalDate.now()
    var tab by rememberSaveable { mutableStateOf(if (SpecialTime.on(today) != null) 3 else 0) }
    var note by remember { mutableStateOf<String?>(null) }
    fun buy(price: Int, ok: Boolean) { note = if (ok) null else tr("Not enough coins yet: ${price - coins} more.", "Még nincs elég érméd: hiányzik ${price - coins}.") }
    val season = app.tend.core.Season.of(today)
    val special = SpecialTime.on(today)
    @Composable fun OutfitTile(o: app.tend.core.Outfit, m: Modifier) =
        ShopTile(
            o.title, o.whenSold, o.price, coins, o in outfits, o.forSale(today), m,
            ownedLabel = if (o in worn) tr("Wearing", "Rajta van") else tr("Put on", "Felveszi"), onOwned = { onWear(o) },
            onBuy = { buy(o.price, onBuyOutfit(o)) },
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalAccessories provides setOf(o.accessory)) { CharacterView(avatar, app.tend.core.Mood.HAPPY, 52.dp, lightweight = true) }
        }
    // Any mix of seeds, decorations and outfits, as tiles in one grid.
    @Composable fun Tile(item: Any, m: Modifier) = when (item) {
        is Species -> ShopTile(item.title, item.whenSold, item.price, coins, item in seeds, item.forSale(today), m, onBuy = { buy(item.price, onBuySeed(item)) }) { SpeciesIcon(item, 52.dp) }
        is app.tend.core.Decor -> ShopTile(item.title, item.whenSold, item.price, coins, item in decor, item.forSale(today), m, ownedLabel = tr("In the garden", "Kertben"), onBuy = { buy(item.price, onBuyDecor(item)) }) { DecorIcon(item, 52.dp) }
        is app.tend.core.Outfit -> OutfitTile(item, m)
        else -> Unit
    }
    @Composable fun Items(list: List<Any>) = TileGrid(list) { item, m -> Tile(item, m) }
    @Composable fun Seeds(list: List<Species>) = Items(list)
    @Composable fun Decors(list: List<app.tend.core.Decor>) = Items(list)
    @Composable fun Outfits(list: List<app.tend.core.Outfit>) = Items(list)
    // Not owned and on sale now first; then the rest of the year's; owned last.
    fun <T> sorted(list: List<T>, owned: (T) -> Boolean, sale: (T) -> Boolean) = list.sortedBy { if (owned(it)) 2 else if (sale(it)) 0 else 1 }
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(12.dp))
            Text(tr("Shop", "Bolt"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            CoinPill(coins)
        }
        Text(tr("The longer a plant grows, the more coins. What you buy stays yours.", "Minél tovább nő egy növény, annál több érme. Amit veszel, megmarad."), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(tr("Seeds", "Magok"), tr("Garden", "Kert"), avatar.displayName, tr("Special", "Különleges")).forEachIndexed { i, label ->
                Text(
                    label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1,
                    color = if (tab == i) Brand.OnMoss else Brand.Moss,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (tab == i) Brand.Moss else Color.Transparent)
                        .semantics { selected = tab == i }.tappable(role = Role.Tab) { tab = i; note = null }.heightIn(min = 48.dp).wrapContentHeight(),
                )
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Warn, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        when (tab) {
            0 -> Seeds(sorted(Species.entries, { it in seeds }, { it.forSale(today) }))
            1 -> Decors(sorted(app.tend.core.Decor.entries, { it in decor }, { it.forSale(today) }))
            2 -> {
                // The companion as they are now, then what they can wear: tap one you have to put it on or take it off.
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalAccessories provides worn.map { it.accessory }.toSet()) { CharacterView(avatar, app.tend.core.Mood.HAPPY, 88.dp) }
                }
                Outfits(sorted(app.tend.core.Outfit.entries, { it in outfits }, { it.forSale(today) }))
            }
            else -> {
                // What's only now: the special time (and how long it lasts), then the season's.
                if (special != null) {
                    Row(Modifier.fillMaxWidth().surface(radius = 18.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(special.title, style = MaterialTheme.typography.titleMedium, color = Brand.Moss)
                            Text(special.line, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(tr("${special.daysLeft(today)} days left", "még ${special.daysLeft(today)} nap"), style = MaterialTheme.typography.labelMedium, color = Brand.Warn)
                    }
                    Items(Species.entries.filter { it.special == special } + app.tend.core.Decor.entries.filter { it.special == special } + app.tend.core.Outfit.entries.filter { it.special == special })
                } else {
                    val next = SpecialTime.entries.minByOrNull { st -> (1..366).first { st.on(today.plusDays(it.toLong())) } }
                    next?.let { st ->
                        val inDays = (1..366).first { st.on(today.plusDays(it.toLong())) }
                        Text(tr("Next: ${st.title}, in $inDays days.", "Legközelebb: ${st.title}, $inDays nap múlva."), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(tr("THIS SEASON: ${season.title.uppercase()}", "EZ AZ ÉVSZAK: ${season.title.uppercase()}"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 2.dp))
                Items(Species.entries.filter { it.season == season } + app.tend.core.Decor.entries.filter { it.season == season } + app.tend.core.Outfit.entries.filter { it.season == season })
            }
        }
    }
}

/** The plant growing during a session: from a sprout to full size as the minutes pass. */
@Composable
fun GrowingPlant(species: Species, minutes: Int, progress: Float, modifier: Modifier = Modifier) = Canvas(modifier) {
    val unit = size.width
    val ground = size.height * 0.9f
    drawOval(Soil, Offset(unit * 0.18f, ground - unit * 0.06f), Size(unit * 0.64f, unit * 0.14f))
    drawOval(SoilDark, Offset(unit * 0.26f, ground - unit * 0.01f), Size(unit * 0.48f, unit * 0.06f))
    drawPlant(species, Plant(0, minutes, species, true).size, true, unit / 2, ground, unit, growth = 0.3f + 0.7f * progress)
}


/** "45 min", "1 h 30 min", "2 hours": a phone-down length in words. */
private fun lengthText(m: Int) = when {
    m < 60 -> tr("$m min", "$m perc")
    m % 60 == 0 -> tr("${m / 60} h", "${m / 60} óra")
    else -> tr("${m / 60} h ${m % 60} min", "${m / 60} ó ${m % 60} p")
}

/** A plant on a little round of grass, the garden's island in small: the preview and the seed tiles. */
private fun DrawScope.plantOnIsland(sp: Species, size: Int, w: Float, h: Float, seed: Int) {
    val cx = w / 2; val gy = h * 0.8f
    val rx = w * 0.36f; val ry = w * 0.1f
    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent), Offset(cx, gy + ry * 2.2f), rx), Offset(cx - rx * 0.8f, gy + ry * 1.6f), Size(rx * 1.6f, ry * 1.1f))
    drawArc(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFA47A52), Color(0xFF5A3E28)), cx - rx, cx + rx), 0f, 180f, true, Offset(cx - rx, gy - ry + ry * 0.9f), Size(rx * 2, ry * 2))
    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFB4E08A), Color(0xFF6FB050)), Offset(cx - rx * 0.3f, gy - ry * 0.5f), rx * 1.2f), Offset(cx - rx, gy - ry), Size(rx * 2, ry * 2))
    drawPlant(sp, size, true, cx, gy, w * 0.74f, seed = seed)
}

/**
 * Home's "phone down" card: what will grow, as it will look (the longer, the finer: a bud, a bunch, a
 * bush, a splendid one) and what it pays; how long, on a slider from 15 minutes to 2 hours; Start.
 * The plant, or its name, opens the seeds to choose another.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PlantCard(
    seeds: List<Species>, chosen: Species, onPick: (Species) -> Unit, onMore: (() -> Unit)?,
    minutes: Int, onMinutes: (Int) -> Unit, onStart: () -> Unit,
) = Column(Modifier.fillMaxWidth().surface(radius = 26.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val bloom = app.tend.core.Bloom.of(minutes)
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        // What will grow, as it will look; a tap to choose another seed.
        Box(
            Modifier.size(116.dp).clip(RoundedCornerShape(24.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF233A2E), Color(0xFF1A2A21)) else listOf(Color(0xFFE6F3FA), Color(0xFFF1F8EC))))
                .tappable(label = tr("Choose a seed", "Mag választása")) { choosing = true },
        ) {
            androidx.compose.animation.Crossfade(bloom to chosen, label = "preview") { (b, sp) ->
                Canvas(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "${sp.title}, ${b.title.lowercase()}" }) { plantOnIsland(sp, b.size, size.width, size.height, 3) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("Put the phone down", "Tedd le a telefont"), style = MaterialTheme.typography.bodySmall)
            Text(lengthText(minutes), style = MaterialTheme.typography.headlineMedium, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            // The seed, as a small button: it opens the others.
            Row(
                Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(50)).background(Brand.Sage)
                    .tappable(label = tr("Choose a seed", "Mag választása")) { choosing = true }.padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${chosen.title} · ${bloom.title.lowercase()}", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.padding(start = 2.dp).size(16.dp).graphicsLayer { rotationZ = 90f })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinIcon(14.dp); Spacer(Modifier.width(5.dp))
                Text(tr("+${bloom.coins} coins if it grows", "+${bloom.coins} érme, ha kinő"), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    // How long.
    Column {
        val range = app.tend.core.Tasks.TIMER_MIN.toFloat()..app.tend.core.Tasks.TIMER_MAX.toFloat()
        androidx.compose.material3.Slider(
            value = minutes.toFloat(),
            onValueChange = { onMinutes(app.tend.core.Tasks.clampTimer(it.toInt())) },
            valueRange = range,
            steps = (app.tend.core.Tasks.TIMER_MAX - app.tend.core.Tasks.TIMER_MIN) / app.tend.core.Tasks.TIMER_STEP - 1,
            modifier = Modifier.semantics { contentDescription = tr("How long", "Mennyi ideig") },
            thumb = {
                Box(Modifier.size(28.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White).padding(5.dp).clip(CircleShape).background(Brand.Moss))
            },
            track = { state ->
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    val f = (state.value - range.start) / (range.endInclusive - range.start)
                    drawRoundRect(Brand.Mint.copy(alpha = 0.28f), cornerRadius = CornerRadius(size.height / 2))
                    drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Brand.Mint, Brand.Moss)), size = Size(size.width * f, size.height), cornerRadius = CornerRadius(size.height / 2))
                }
            },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            Text(lengthText(app.tend.core.Tasks.TIMER_MIN), style = MaterialTheme.typography.bodySmall)
            Text(
                bloom.next?.let { n -> tr("${lengthText(n.from - minutes)} more: ${n.title.lowercase()}", "Még ${lengthText(n.from - minutes)}: ${n.title.lowercase()}") } ?: tr("The finest it gets", "A legszebb, ami nőhet"),
                style = MaterialTheme.typography.labelMedium, color = Brand.Moss, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            Text(lengthText(app.tend.core.Tasks.TIMER_MAX), style = MaterialTheme.typography.bodySmall)
        }
    }
    PrimaryButton(tr("Start", "Indítás"), onStart)
    if (choosing) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { choosing = false }, containerColor = Brand.Sage) {
        SeedSheet(seeds, chosen, bloom, { onPick(it); choosing = false }, onMore?.let { more -> { choosing = false; more() } })
    }
}

/** The seeds to choose from, each as it would grow now; the ones still in the shop below, with their price. */
@Composable
internal fun SeedSheet(seeds: List<Species>, chosen: Species, bloom: app.tend.core.Bloom, onPick: (Species) -> Unit, onShop: (() -> Unit)?) = Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(tr("What will you plant?", "Mit ültetsz?"), style = MaterialTheme.typography.headlineSmall)
    Text(tr("As it would grow now: ${bloom.title.lowercase()}.", "Ahogy most nőne: ${bloom.title.lowercase()}."), style = MaterialTheme.typography.bodySmall)
    val today = LocalDate.now()
    val more = Species.entries.filter { it !in seeds && it.forSale(today) }
    @Composable fun Tile(sp: Species, owned: Boolean, m: Modifier) = Column(
        m.clip(RoundedCornerShape(20.dp)).background(Brand.Card)
            .border(2.dp, if (sp == chosen) Brand.Moss else Color.Transparent, RoundedCornerShape(20.dp))
            .semantics { if (owned) selected = sp == chosen }
            .tappable(role = if (owned) Role.RadioButton else Role.Button, label = if (owned) null else tr("In the shop", "A boltban")) { if (owned) onPick(sp) else onShop?.invoke() }
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { alpha = if (owned) 1f else 0.5f }) { plantOnIsland(sp, bloom.size, size.width, size.height, sp.ordinal) }
        Text(sp.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = if (owned) Brand.Ink else Brand.Muted)
        if (!owned) Row(verticalAlignment = Alignment.CenterVertically) { CoinIcon(12.dp); Spacer(Modifier.width(3.dp)); Text("${sp.price}", style = MaterialTheme.typography.bodySmall) }
    }
    TileGrid(seeds) { sp, m -> Tile(sp, true, m) }
    if (more.isNotEmpty() && onShop != null) {
        Text(tr("IN THE SHOP", "A BOLTBAN"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
        TileGrid(more) { sp, m -> Tile(sp, false, m) }
    }
}
