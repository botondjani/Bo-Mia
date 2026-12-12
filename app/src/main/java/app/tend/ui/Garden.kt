package app.tend.ui

import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import app.tend.core.line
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
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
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

/** A seed's look on its own (in the shop and the picker): grown, of a good size, on a little mound. */
@Composable
fun SpeciesIcon(species: Species, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    // A picture made once (ahead, at start), not the plant drawn again: pages full of them open smoothly.
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    val bmp = remember(species, px) { PlantIcons.get(species, px, shape = false) }
    androidx.compose.foundation.Image(bmp, null, modifier.size(size).clip(CircleShape).background(Brand.Leaf))
}

/** The shop's tab (0 seeds, 1 special), kept while tend runs. */
object ShopTab { var value by androidx.compose.runtime.mutableIntStateOf(0) }

/** The plant icons as pictures, made once each (by kind, size and whether only its shape shows). */
object PlantIcons {
    private val made = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()

    fun get(species: Species, px: Int, shape: Boolean): androidx.compose.ui.graphics.ImageBitmap =
        // Only a shape depends on the theme (its flat colour).
        made.getOrPut("${species.name}:$px" + if (shape) ":shape:${Brand.dark}" else "") { draw(species, px, shape) }

    /** Made ahead, off the main thread: the sizes the shop and the collection show. */
    fun warm(context: android.content.Context) {
        val d = context.resources.displayMetrics.density
        for (sp in Species.entries) {
            for (size in listOf(32, 44, 52)) get(sp, Math.round(size * d), false)
            get(sp, Math.round(52 * d), true)
        }
    }

    private fun draw(species: Species, px: Int, shape: Boolean): androidx.compose.ui.graphics.ImageBitmap {
        val bmp = androidx.compose.ui.graphics.ImageBitmap(px, px)
        androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
            androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(px.toFloat(), px.toFloat()),
        ) {
            val unit = this.size.width
            val ground = this.size.height * 0.86f
            if (!shape) drawOval(Soil, Offset(unit * 0.22f, ground - unit * 0.05f), Size(unit * 0.56f, unit * 0.12f))
            drawPlant(species, 3, true, unit / 2, ground, unit * (if (species == Species.SUNFLOWER) 0.72f else 0.95f))
            // Not grown yet: its shape only, one flat colour.
            if (shape) drawRect(if (Brand.dark) Color(0xFF3A4A40) else Color(0xFFB9C9BD), blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
        }
        return bmp
    }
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

/** Where things stand on the island, as fractions of its width: x, y, and how big (a plant's unit). */
private class Spot(val x: Float, val y: Float, val unit: Float)

/** The island's measures, as fractions of the width. */
private const val ISLAND_CX = 0.5f
private const val ISLAND_CY = 0.42f
private const val ISLAND_RX = 0.44f
private const val ISLAND_RY = 0.23f
private const val ISLAND_DEPTH = 0.12f
internal const val ISLAND_HEIGHT = 0.86f

/** How tall a plant stands, roughly: what decides who goes to the back. */
private fun tallness(p: Plant): Float = if (!p.grown) 0.6f + p.size * 0.1f else p.size * when (p.species) {
    Species.SUNFLOWER, Species.FIR -> 1.35f
    Species.CACTUS, Species.LAVENDER, Species.IRIS -> 1.1f
    Species.PUMPKIN, Species.STRAWBERRY -> 0.5f
    Species.FORGET_ME_NOT, Species.DANDELION, Species.HEATHER -> 0.7f
    else -> 0.9f
}

/** How much ground it needs around it, as a share of the plant unit: a clump spreads as it grows. */
private fun footprint(p: Plant): Float = if (!p.grown) 0.3f else (0.26f + 0.07f * p.size) * when (p.species) {
    Species.PUMPKIN, Species.PEONY -> 1.3f
    Species.FERN, Species.HYDRANGEA, Species.HEATHER -> 1.25f
    Species.SUNFLOWER, Species.SNOWDROP -> 0.8f
    else -> 1f
}

/**
 * Where each plant stands (in the same order as [plants]).
 * A loose hex grid over the top (seen from above, the top is a circle), the points nearest the middle,
 * centred. The tallest take the spots at the back with the most room, so they hide nothing; the low
 * ones come forward. Then each is eased apart from its neighbours by how much room it needs, so a big
 * clump gets an emptier patch. Every step is fixed by the plants, so the island looks the same each time.
 */
private fun spots(plants: List<Plant>): List<Spot> {
    val n = plants.size.coerceAtLeast(1)
    val r = 0.82f
    fun grid(d: Float) = buildList {
        val rows = (r / (d * 0.866f)).toInt() + 1
        for (j in -rows..rows) for (k in -(r / d).toInt() - 1..(r / d).toInt() + 1) {
            val u = k * d + if (j % 2 != 0) d / 2 else 0f
            val v = j * d * 0.866f
            if (u * u + v * v <= r * r) add(u to v)
        }
    }
    var d = 0.62f
    while (grid(d).size < n) d *= 0.95f
    val picked = grid(d).sortedBy { (u, v) -> u * u + v * v + u * 0.001f + v * 0.0001f }.take(plants.size)
    val mu = picked.map { it.first }.average().toFloat(); val mv = picked.map { it.second }.average().toFloat()
    val pts = picked.mapIndexed { i, (u0, v0) ->
        floatArrayOf(
            u0 - mu + (((i * 7919 + 3) % 100) / 100f - 0.5f) * d * 0.18f,
            v0 - mv + (((i * 104729 + 7) % 100) / 100f - 0.5f) * d * 0.14f,
        )
    }
    // Back and roomy first (fewer neighbours: the edge of the group), for the tallest first.
    fun neighbours(p: FloatArray) = pts.count { q -> q !== p && kotlin.math.hypot(q[0] - p[0], q[1] - p[1]) < d * 1.3f }
    val bySpot = pts.sortedBy { it[1] + 0.06f * neighbours(it) }
    val byHeight = plants.indices.sortedWith(compareByDescending<Int> { tallness(plants[it]) }.thenBy { plants[it].start })
    val at = arrayOfNulls<FloatArray>(plants.size)
    byHeight.forEachIndexed { k, i -> at[i] = bySpot[k].copyOf() }
    // One alone has the island to itself: it can be bigger.
    val unit = if (plants.size == 1) 0.42f else (d * ISLAND_RX * 1.02f).coerceIn(0.1f, 0.3f)
    // Eased apart: each pair at least as far as the room both need (in the top's own measure).
    val room = plants.map { footprint(it) * unit / ISLAND_RX }
    repeat(24) {
        for (i in plants.indices) for (j in i + 1 until plants.size) {
            val a = at[i]!!; val b = at[j]!!
            val dx = b[0] - a[0]; val dy = b[1] - a[1]
            val dist = kotlin.math.hypot(dx, dy).coerceAtLeast(1e-4f)
            val need = room[i] + room[j]
            if (dist < need) {
                // The bigger one moves less.
                val push = (need - dist) * 0.5f
                val wa = room[j] / (room[i] + room[j]); val wb = 1f - wa
                a[0] -= dx / dist * push * wa; a[1] -= dy / dist * push * wa
                b[0] += dx / dist * push * wb; b[1] += dy / dist * push * wb
            }
        }
        // Kept on the top, off the very edge, and never so far back that a tall one leaves the picture.
        for ((i, p) in at.withIndex()) {
            val len = kotlin.math.hypot(p!![0], p[1]); if (len > 0.86f) { p[0] *= 0.86f / len; p[1] *= 0.86f / len }
            p[1] = maxOf(p[1], (unit * tallness(plants[i]) * 0.18f + 0.03f - ISLAND_CY) / ISLAND_RY)
        }
    }
    val p = at.map { it!! }.map { (u, v) ->
        val y = ISLAND_CY + v * ISLAND_RY
        // Further back, a touch smaller.
        Spot(ISLAND_CX + u * ISLAND_RX, y, unit * (0.88f + 0.12f * ((y - ISLAND_CY + ISLAND_RY) / (2 * ISLAND_RY))))
    }
    return p
}

/** Where the shown plants stand, as fractions of the island's width (x, y of the foot): for Bo to walk to. */
internal fun islandSpots(plants: List<Plant>): List<Offset> = spots(finest(plants)).map { Offset(it.x, it.y) }

/** The island's middle, its half-width and half-depth of the top, as fractions of the width. */
internal val IslandTop = floatArrayOf(ISLAND_CX, ISLAND_CY, ISLAND_RX, ISLAND_RY)

/** Draws [block] a little hazed toward [tint] ([f] 0 to 1): things further back, softer, so the near ones stand out. */
private inline fun DrawScope.hazed(f: Float, tint: Color, block: DrawScope.() -> Unit) {
    if (f < 0.01f) { block(); return }
    val paint = androidx.compose.ui.graphics.Paint().apply {
        colorFilter = androidx.compose.ui.graphics.ColorFilter.lighting(Color(1f - f, 1f - f, 1f - f), Color(tint.red * f, tint.green * f, tint.blue * f))
    }
    drawIntoCanvas { it.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), paint) }
    block()
    drawIntoCanvas { it.restore() }
}

/**
 * The garden: a small round island seen from above at an angle, its grass top lit from the upper left,
 * its sides layered soil and stones tapering below; [plants] placed by size (tall ones at the back), the
 * season on the grass and in the air. More plants, each a little smaller: the island stays the same. A
 * tap on a plant calls [onTap].
 */
@Composable
fun GardenBed(plants: List<Plant>, modifier: Modifier = Modifier, date: LocalDate = LocalDate.now(), onTap: ((Plant) -> Unit)? = null) {
    // An island holds [ISLAND_MAX] plants well; beyond that, the finest of them, and "+N" for the rest.
    val shown = remember(plants) { finest(plants) }
    Box(modifier) {
        IslandBed(shown, Modifier, date, onTap)
        if (plants.size > shown.size) Text(
            "+${plants.size - shown.size}", style = MaterialTheme.typography.labelMedium, color = Brand.Moss,
            modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(50)).background(Brand.Card).padding(horizontal = 10.dp, vertical = 4.dp)
                .semantics { contentDescription = tr("${plants.size - shown.size} more plants", "még ${plants.size - shown.size} növény") },
        )
    }
}

/** How many plants an island shows before it gets crowded. */
const val ISLAND_MAX = 12

/** The finest [ISLAND_MAX] plants (grown ones first, the longest), in the order they were planted. */
fun finest(plants: List<Plant>, max: Int = ISLAND_MAX): List<Plant> =
    if (plants.size <= max) plants else plants.sortedWith(compareByDescending<Plant> { it.grown }.thenByDescending { it.minutes }).take(max).sortedBy { it.start }

@Composable
private fun IslandBed(plants: List<Plant>, modifier: Modifier, date: LocalDate, onTap: ((Plant) -> Unit)?) {
    val season = Season.of(date)
    val special = SpecialTime.on(date)
    val pSpots = remember(plants) { spots(plants) }
    val picture = remember(plants, date) { arrayOfNulls<androidx.compose.ui.graphics.ImageBitmap>(1) }
    androidx.compose.foundation.layout.Spacer(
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
            .semantics { contentDescription = gardenDescription(plants, season, special) }
            // Drawn once into a picture and then only shown (scaled): moving, zooming or resizing it in
            // a transition doesn't redraw every plant on every frame. Redrawn when it grows a lot.
            .drawWithCache {
                val w = size.width.toInt().coerceAtLeast(1); val h = size.height.toInt().coerceAtLeast(1)
                val have = picture[0]
                val img = if (have != null && have.width >= w * 0.8f && have.width <= w * 1.6f) have else {
                    val bmp = androidx.compose.ui.graphics.ImageBitmap(w, h)
                    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(bmp), Size(w.toFloat(), h.toFloat())) { drawGarden(plants, date) }
                    picture[0] = bmp
                    bmp
                }
                onDrawBehind { drawImage(img, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium) }
            },
    )
}

/**
 * The plants standing in front of depth [y] (a fraction of the width, like a spot's), drawn again in
 * their places: over Bo, so a plant nearer than him hides him, as it would.
 */
internal fun DrawScope.drawPlantsInFront(shown: List<Plant>, spotsOf: List<Offset>, units: List<Float>, y: Float) {
    val w = size.width
    val flourishing = shown.firstOrNull { it.grown && it.size >= 5 }
    shown.indices.filter { spotsOf[it].y > y }.sortedBy { spotsOf[it].y }.forEach { i ->
        val p = shown[i]; val s = spotsOf[i]
        drawPlant(p.species, p.size, p.grown, s.x * w, s.y * w, units[i] * w, seed = (p.start % 100_000).toInt() + i, flourish = p === flourishing)
    }
}

/** Where the shown plants stand and how big each is (the unit), for drawing some of them again. */
internal fun islandUnits(shown: List<Plant>): List<Float> = spots(shown).map { it.unit }

/** The garden island itself, on any canvas (the app's screens and the home-screen widgets). */
internal fun DrawScope.drawGarden(plants: List<Plant>, date: LocalDate) {
    val season = Season.of(date)
    val special = SpecialTime.on(date)
    val w = size.width
    val cx = ISLAND_CX * w; val cy = ISLAND_CY * w
    val rx = ISLAND_RX * w; val ry = ISLAND_RY * w; val depth = ISLAND_DEPTH * w
    val turf = turfOf(season)
    val top = androidx.compose.ui.geometry.Rect(cx - rx, cy - ry, cx + rx, cy + ry)

    // Its shadow, far below: it floats.
    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent), Offset(cx, cy + ry + depth * 1.55f), rx * 0.5f),
        Offset(cx - rx * 0.5f, cy + ry + depth * 1.45f), Size(rx, ry * 0.12f))

    // The body: soil under the rim, rounding in to a point below.
    val body = Path().apply {
        moveTo(cx - rx, cy)
        cubicTo(cx - rx, cy + ry * 0.75f, cx - rx * 0.8f, cy + ry + depth * 0.35f, cx - rx * 0.62f, cy + ry + depth * 0.7f)
        // The underside: rocks hanging at different depths.
        val drops = listOf(1.0f, 1.2f, 1.1f, 1.4f, 1.55f, 1.35f, 1.45f, 1.2f, 1.25f, 1.0f)
        drops.forEachIndexed { i, d ->
            val x0 = cx - rx * 0.62f + rx * 1.24f * (i / drops.size.toFloat())
            val x1 = cx - rx * 0.62f + rx * 1.24f * ((i + 1) / drops.size.toFloat())
            quadraticTo((x0 + x1) / 2, cy + ry + depth * d * (1f - kotlin.math.abs(i - 4.5f) * 0.05f), x1, cy + ry + depth * (d * 0.9f - kotlin.math.abs(i - 4.5f) * 0.05f))
        }
        cubicTo(cx + rx * 0.8f, cy + ry + depth * 0.35f, cx + rx, cy + ry * 0.75f, cx + rx, cy)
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
            drawOval(Color.White.copy(alpha = 0.3f), Offset(sx - sr * 0.6f, sy - sr * 0.55f), Size(sr * 0.6f, sr * 0.3f))
        }
        // Grit: specks of lighter and darker earth.
        for (i in 0 until 40) {
            val t = ((i * 0.754877f) % 1f); val q = ((i * 0.569840f) % 1f)
            drawCircle(if (i % 2 == 0) Color(0xFFC4A07A).copy(alpha = 0.5f) else Color(0xFF3E2A1A).copy(alpha = 0.35f), w * 0.0022f, Offset(cx - rx * 0.85f + t * rx * 1.7f, cy + ry * 0.9f + q * depth * 1.4f))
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
    // Over the edge: moss hanging in soft drips, or in winter, snow over the lip and icicles.
    for (i in 0 until 11) {
        val a = PI.toFloat() * (0.08f + 0.84f * i / 10f)
        val bx = cx + cos(a) * rx * 0.97f; val by = cy + sin(a) * ry + depth * 0.2f
        val dl = depth * (0.14f + ((i * 7) % 5) * 0.05f) * sin(a).coerceAtLeast(0.4f)
        val dw = w * (0.014f + (i % 3) * 0.004f)
        if (season == Season.WINTER) {
            drawPath(Path().apply { moveTo(bx - dw * 0.35f, by - w * 0.002f); lineTo(bx, by + dl * 1.1f); lineTo(bx + dw * 0.35f, by - w * 0.002f); close() },
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFF4FAFF), Color(0xFFB8D6EC)), by, by + dl))
        } else {
            val moss = Path().apply {
                moveTo(bx - dw, by - w * 0.004f)
                cubicTo(bx - dw, by + dl * 0.6f, bx - dw * 0.3f, by + dl, bx, by + dl)
                cubicTo(bx + dw * 0.3f, by + dl, bx + dw, by + dl * 0.6f, bx + dw, by - w * 0.004f)
                close()
            }
            drawPath(moss, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(turf.rim, turf.rim.darker().darker()), by, by + dl))
        }
    }
    // The top: lit from the upper left, darker toward the front right, a soft brighter rim at the back.
    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(turf.light, turf.dark), Offset(cx - rx * 0.35f, cy - ry * 0.55f), rx * 1.25f), top.topLeft, top.size)
    drawArc(Color.White.copy(alpha = 0.35f), 195f, 150f, false, top.topLeft + Offset(w * 0.004f, w * 0.004f), Size(top.width - w * 0.008f, top.height - w * 0.008f), style = Stroke(w * 0.006f))
    // Little tufts scattered over the grass (never where the plants stand: a different, uneven scatter),
    // and the season: sparkles of snow, fallen leaves, small flowers.
    clipPath(Path().apply { addOval(top) }) {
        // Fine texture: many short blades in two shades (in winter, faint blue hollows in the snow).
        for (i in 0 until 240) {
            val u = ((i * 0.754877f + 0.13f) % 1f); val v = ((i * 0.569840f + 0.29f) % 1f)
            val p = Offset(cx - rx + u * rx * 2, cy - ry + v * ry * 2)
            if (season == Season.WINTER) { if (i % 4 == 0) drawOval(Color(0xFFB4C8D6).copy(alpha = 0.18f), p, Size(w * 0.02f, w * 0.006f)) }
            else drawLine((if (i % 2 == 0) turf.light else turf.dark).copy(alpha = 0.35f), p, p + Offset((((i * 13) % 5) - 2) * w * 0.0012f, -w * 0.008f), w * 0.0022f, StrokeCap.Round)
        }
        // Shade gathering toward the edge, so the top reads as a gentle dome.
        withTransform({ scale(1f, ry / rx, Offset(cx, cy)) }) {
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.1f), center = Offset(cx, cy), radius = rx), rx, Offset(cx, cy))
        }
        for (i in 0 until 46) {
            val u = ((i * 7919 + 13) % 1000) / 1000f; val v = ((i * 104729 + 71) % 1000) / 1000f
            val p = Offset(cx - rx + u * rx * 2, cy - ry + v * ry * 2)
            val bw = w * 0.0028f
            if (season == Season.WINTER) {
                if (i % 3 == 0) drawCircle(Color.White, w * 0.0035f, p)
            } else {
                val tuft = if (i % 2 == 0) turf.dark else turf.rim
                drawLine(tuft.copy(alpha = 0.55f), p, p + Offset(-w * 0.004f, -w * 0.011f), bw, StrokeCap.Round)
                drawLine(tuft.copy(alpha = 0.55f), p + Offset(w * 0.003f, 0f), p + Offset(w * 0.006f, -w * 0.009f), bw, StrokeCap.Round)
            }
            if (season == Season.AUTUMN && i % 4 == 0) drawOval(if (i % 8 == 0) Color(0xFFD9822B) else Color(0xFFC0532E), p + Offset(w * 0.01f, 0f), Size(w * 0.014f, w * 0.007f))
            if (season == Season.SPRING && i % 5 == 1) drawCircle(if (i % 2 == 0) Color(0xFFFFF4B8) else Color.White, w * 0.0045f, p + Offset(w * 0.01f, 0f))
        }
    }
    // The front edge catching the light.
    drawArc(Color.White.copy(alpha = if (season == Season.WINTER) 0.6f else 0.28f), 15f, 150f, false, top.topLeft, top.size, style = Stroke(w * 0.0035f))
    // What stands on it, back to front; the ones at the back a little hazed.
    val haze = if (season == Season.WINTER) Color(0xFFEFF5FA) else Color(0xFFEEF4E6)
    val things = plants.zip(spots(plants)).map { (p, s) -> s to p }
    if (plants.isEmpty()) {
        // Nothing yet: a little wooden sign in the middle, a sprout painted on it.
        drawSign(cx, cy + ry * 0.15f, w)
    }
    // One butterfly to an island is enough: only the first splendid one has its butterfly and sparkles.
    val flourishing = plants.firstOrNull { it.grown && it.size >= 5 }
    for ((s, thing) in things.sortedBy { it.first.y }) {
        hazed(0.16f * (1f - (s.y - ISLAND_CY + ISLAND_RY) / (2 * ISLAND_RY)).coerceIn(0f, 1f), haze) {
            drawPlant(thing.species, thing.size, thing.grown, s.x * w, s.y * w, s.unit * w, seed = (thing.start % 100_000).toInt() + plants.indexOf(thing), flourish = thing === flourishing)
        }
    }
    // The air: snow, fireflies, a dusk tint at pumpkin night.
    when {
        special == SpecialTime.MIDSUMMER -> for (i in 0 until 12) {
            val p = Offset(((i * 59 + 13) % 100) / 100f * w, ((i * 37 + 29) % 100) / 100f * size.height * 0.75f)
            drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.4f), w * 0.012f, p); drawCircle(Color(0xFFFFF6C8), w * 0.0045f, p)
        }
        season == Season.WINTER -> for (i in 0 until 8) {
            val p = Offset(((i * 73 + 11) % 100) / 100f * w, ((i * 41 + 7) % 100) / 100f * size.height * 0.9f)
            drawCircle(Color.White.copy(alpha = 0.9f), w * (0.005f + (i % 3) * 0.0025f), p)
        }
    }
    if (special == SpecialTime.HALLOWEEN) drawOval(Color(0xFF3B2B5C).copy(alpha = 0.12f), top.topLeft, top.size)
}

private fun Color.darker() = androidx.compose.ui.graphics.lerp(this, Color.Black, 0.18f)

/** The garden in words, for screen readers: "Winter garden, Advent. 2 plants · 1 h 10 min · 1 wilted. Daisy 2." */
private fun gardenDescription(plants: List<Plant>, season: Season, special: SpecialTime?): String {
    val head = tr("${season.title} garden", "Kert, ${season.title.lowercase()}") + (special?.let { ", ${it.title}" } ?: "") + ". "
    val body = if (plants.isEmpty()) tr("Nothing planted yet.", "Még nincs ültetve semmi.") else gardenLine(plants) + ". " +
        plants.groupBy { it.species }.entries.joinToString(", ") { (sp, l) -> "${sp.title} ${l.size}" } + "."
    return head + body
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
    val special = SpecialTime.on(date).takeIf { date == LocalDate.now() }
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
    ownedLabel: String = tr("Yours", "Megvan"), onOwned: (() -> Unit)? = null, onBuy: () -> Unit, onOpen: (() -> Unit)? = null, picture: @Composable () -> Unit,
) = Column(
    modifier.surface(radius = 18.dp)
        .then(if (onOpen != null) Modifier.tappable(label = tr("See how it grows", "Hogyan nő"), onClick = onOpen) else if (owned && onOwned != null) Modifier.tappable(label = ownedLabel, onClick = onOwned) else Modifier)
        .padding(horizontal = 4.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
) {
    picture()
    // Small enough that a long name ("Mikulásvirág") stays whole on a narrow tile.
    Text(title, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp, fontSize = 11.sp, lineHeight = 13.sp), textAlign = TextAlign.Center, maxLines = 2)
    // Only what's seasonal says when; the rest is sold all year.
    whenSold?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 12.sp), color = Brand.Muted, textAlign = TextAlign.Center, maxLines = 2) }
    // Tiles side by side are the same height: the price sits at the bottom of both.
    Spacer(Modifier.weight(1f))
    when {
        owned -> Text(ownedLabel, style = MaterialTheme.typography.labelMedium, color = Brand.Moss, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
        !forSale -> Text(tr("Not now", "Most nem"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
        // Not enough coins yet: only the price, faint, no button (the tile opens it, with what's missing).
        coins < price -> Row(
            Modifier.heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = tr("$price coins, ${price - coins} more needed", "$price érme, még ${price - coins} kell") }.padding(horizontal = 10.dp, vertical = 5.dp).graphicsLayer { alpha = 0.5f },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoinIcon(13.dp)
            Spacer(Modifier.width(4.dp))
            Text("$price", style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
        }
        else -> Row(
            Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(50)).background(Brand.Moss)
                .clearAndSetSemantics { contentDescription = tr("Buy $title, $price coins", "$title megvétele, $price érme") }
                .tappable(onClick = onBuy).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoinIcon(13.dp)
            Spacer(Modifier.width(4.dp))
            Text("$price", style = MaterialTheme.typography.labelMedium, color = Brand.OnMoss)
        }
    }
}

/** Tiles [columns] to a row (four in the shop, three where there's more to say). */
@Composable
private fun <T> TileGrid(items: List<T>, columns: Int = 3, tile: @Composable (T, Modifier) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items.chunked(columns).forEach { row ->
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * The shop: seeds sold all year, and what's special (each season's own, and each special time's), with
 * what's on now at the top. Like home, the page fits the screen and only gives a little when pulled.
 */
@Composable
fun ShopScreen(
    avatar: app.tend.core.Avatar, coins: Int,
    seeds: Set<Species>,
    onBuySeed: (Species) -> Boolean,
    /** The collection: every kind, found or still to find. */
    onCollection: () -> Unit = {},
    /** Kinds grown so far, for the collection's row. */
    grownKinds: List<Species> = emptyList(),
    onSettings: () -> Unit,
    /** The coins in the header close the shop (back into them). */
    onClose: (() -> Unit)? = null,
    /** A seed to open as the shop opens (from the collection), out of its tile; [onShown] once it has. */
    show: Species? = null,
    onShown: () -> Unit = {},
) {
    val today = LocalDate.now()
    // Seeds first; what's only now has its own tab, marked. Kept while tend runs: back from the
    // collection (or elsewhere), the shop is on the tab it was left on.
    var tab by ShopTab::value
    // A seed opened: how it grows, bloom by bloom.
    var detail by remember { mutableStateOf<Species?>(null) }
    // It opens out of its tile, and closes back into it.
    val origins = rememberOrigins()
    // Asked for from elsewhere: its tab, then (once its tile is in place) the seed itself.
    androidx.compose.runtime.LaunchedEffect(show) {
        val sp = show ?: return@LaunchedEffect
        tab = if (sp.season != null || sp.special != null) 1 else 0
        androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }
        kotlinx.coroutines.delay(380)
        detail = sp
        onShown()
    }
    val season = app.tend.core.Season.of(today)
    val special = SpecialTime.on(today)
    @Composable fun Items(list: List<Species>) = TileGrid(list, columns = 4) { item, m ->
        ShopTile(item.title, item.whenSold.takeIf { tab == 1 && !item.forSale(today) }, item.price, coins, item in seeds, item.forSale(today), m.origin(origins, item), onBuy = { onBuySeed(item) }, onOpen = { detail = item }) { SpeciesIcon(item, 44.dp) }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
    val screenH = maxHeight
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = Space.xs, bottom = Space.m).heightIn(min = screenH - Space.xs - Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        PageHeader(tr("Shop", "Bolt"), coins, onClose, onSettings)
        // Seeds, and what's special: that one marked, a little gold, with a dot while a special time is on.
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Card).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(tr("Seeds", "Magok"), tr("Special", "Különleges")).forEachIndexed { i, label ->
                val on = tab == i
                val gold = i == 1
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                        .background(if (on) Brand.Moss else if (gold) Color(0xFFF2B51E).copy(alpha = 0.16f) else Color.Transparent)
                        .semantics { selected = on }.tappable(role = Role.Tab) { tab = i }.heightIn(min = 38.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (gold) { Text("✦", style = MaterialTheme.typography.labelMedium, color = if (on) Brand.OnMoss else Color(0xFFC98A0E)); Spacer(Modifier.width(6.dp)) }
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (on) Brand.OnMoss else if (gold) Color(0xFF9A6A08) else Brand.Moss, maxLines = 1)
                    if (gold && special != null && !on) { Spacer(Modifier.width(6.dp)); Box(Modifier.size(7.dp).clip(CircleShape).background(Brand.Coral)) }
                }
            }
        }
        // The collection: every kind in one place (here, by the seeds).
        Row(
            Modifier.fillMaxWidth().pageOrigin("collection").surface(radius = 20.dp).tappable(label = tr("Collection", "Gyűjtemény"), onClick = onCollection).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(if (grownKinds.isEmpty()) 32.dp else (32 + 18 * (minOf(grownKinds.size, 3) - 1)).dp).height(32.dp)) {
                if (grownKinds.isEmpty()) TendIcons.Glyph("book", 22.dp, tint = Brand.Moss)
                grownKinds.takeLast(3).forEachIndexed { i, sp -> SpeciesIcon(sp, 32.dp, Modifier.padding(start = (18 * i).dp)) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Collection", "Gyűjtemény"), style = MaterialTheme.typography.titleSmall)
                Text(tr("${grownKinds.size} of ${Species.entries.size} kinds grown", "${Species.entries.size} fajtából ${grownKinds.size} nőtt már"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            androidx.compose.material3.Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.size(18.dp))
        }
        val special_ = remember(today) { Species.entries.filter { !it.together && !it.gift && (it.season != null || it.special != null) } }
        // Switching tabs: the new one slides in from its side.
        androidx.compose.animation.AnimatedContent(
            tab, label = "shopTab",
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(280)) { it * dir / 3 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220))) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(280)) { -it * dir / 3 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)))
            },
        ) { shownTab ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        when (shownTab) {
            // Sold all year, not yet yours. (Your seeds are where you plant.)
            0 -> {
                Text(tr("The longer a plant grows, the more coins. What you buy stays yours.", "Minél tovább nő egy növény, annál több érme. Amit veszel, megmarad."), style = MaterialTheme.typography.bodySmall)
                val left = Species.entries.filter { it !in seeds && !it.together && !it.gift && it.season == null && it.special == null }
                if (left.isEmpty()) Text(tr("You have every seed sold all year. Look in Special for the season's.", "Minden egész évben kapható magod megvan. A Különleges fülön találod az évszak újdonságait."), style = MaterialTheme.typography.bodyMedium, color = Brand.Moss)
                else Items(left.sortedBy { it.price })
            }
            else -> {
                // On now: the special time (or the next one), its own seeds and the season's, on a card of its own.
                val now = special_.filter { it.forSale(today) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(if (Brand.dark) listOf(Color(0xFF3A2F14), Color(0xFF1F2A1F)) else listOf(Color(0xFFFFF1CC), Color(0xFFEAF4E2))))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("✦ " + (special?.title ?: season.title), style = MaterialTheme.typography.titleMedium, color = Color(0xFF9A6A08))
                            Text(special?.line ?: tr("This season's seeds, only now.", "Az évszak magjai, csak most."), style = MaterialTheme.typography.bodySmall)
                        }
                        val left = special?.daysLeft(today)
                        if (left != null) Text(
                            tr("$left days left", "még $left nap"), style = MaterialTheme.typography.labelMedium, color = Brand.OnMoss,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.Coral).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Items(now.sortedBy { it.price })
                }
                // The rest of the year: what comes when, to look forward to.
                Text(tr("LATER IN THE YEAR", "AZ ÉV TÖBBI RÉSZÉBEN"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(top = 4.dp))
                Items(special_.filter { !it.forSale(today) }.sortedBy { it.price })
            }
        }
        }
        }
    }
    // A seed, as it grows: the bloom it reaches at each length, and buying it.
    detail?.let { sp ->
        ExpandFrom(origins, sp, onClosed = { detail = null }) { close ->
            SpeciesDetail(sp, coins, owned = sp in seeds, forSale = sp.forSale(today), onBuy = { onBuySeed(sp); close() })
        }
    }
    }
}

/** The sheet's content: the bloom picked, its picture, the blooms to pick from, the coins, buying. */
@Composable
internal fun SpeciesDetail(sp: Species, coins: Int, owned: Boolean, forSale: Boolean, onBuy: () -> Unit) {
        // As on the plant card: the minutes on a slider, and the plant as it would grow in them.
        var minutes by rememberSaveable { mutableStateOf(45) }
        val stage = app.tend.core.Bloom.of(minutes)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(sp.title, style = MaterialTheme.typography.headlineSmall)
            Text(sp.line, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center)
            androidx.compose.animation.Crossfade(stage, label = "stage") { b ->
                Canvas(Modifier.fillMaxWidth(0.62f).aspectRatio(1f).clearAndSetSemantics { contentDescription = "${sp.title}, ${b.title.lowercase()}" }) { plantOnIsland(sp, b.size, size.width, size.height, 3) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lengthText(minutes), style = MaterialTheme.typography.titleLarge, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(" · ${stage.title.lowercase()}", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                Spacer(Modifier.width(12.dp))
                CoinIcon(14.dp); Spacer(Modifier.width(4.dp))
                Text("+${stage.coins}", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
            }
            MinutesSlider(minutes, { minutes = it })
            when {
                owned -> Text(tr("It's yours: pick it when you plant.", "Megvan: ültetéskor választhatod."), style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
                !forSale -> Text(sp.whenSold?.let { tr("Sold: $it", "Kapható: $it") } ?: tr("Not sold now", "Most nem kapható"), style = MaterialTheme.typography.bodyMedium)
                coins >= sp.price -> PrimaryButton(tr("Buy · ${sp.price} coins", "Megveszem · ${sp.price} érme"), onBuy)
                else -> Text(tr("${sp.price - coins} more coins needed", "Még ${sp.price - coins} érme kell"), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }



/** "45 min", "1 h 30 min", "2 hours": a phone-down length in words. */
internal fun lengthText(m: Int) = when {
    m < 60 -> tr("$m min", "$m perc")
    m % 60 == 0 -> tr("${m / 60} h", "${m / 60} óra")
    else -> tr("${m / 60} h ${m % 60} min", "${m / 60} ó ${m % 60} p")
}

/** A plant on a little round of grass, the garden's island in small: the preview and the seed tiles. */
internal fun DrawScope.plantOnIsland(sp: Species, size: Int, w: Float, h: Float, seed: Int, growth: Float = 1f, cxFrac: Float = 0.5f, scale: Float = 1f, grown: Boolean = true) {
    val gy = h * 0.72f
    val rx = w * 0.36f; val ry = w * 0.095f; val depth = w * 0.07f
    val cx = w / 2
    // Its shadow, then the soil body (the grass round's lower half, deepened), then the grass on top.
    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent), Offset(cx, gy + ry + depth * 2.1f), rx * 0.7f), Offset(cx - rx * 0.7f, gy + ry + depth * 1.7f), Size(rx * 1.4f, ry * 0.9f))
    val body = Path().apply {
        moveTo(cx - rx, gy)
        cubicTo(cx - rx, gy + ry * 1.3f, cx - rx * 0.45f, gy + ry + depth * 1.3f, cx, gy + ry + depth * 1.35f)
        cubicTo(cx + rx * 0.45f, gy + ry + depth * 1.3f, cx + rx, gy + ry * 1.3f, cx + rx, gy)
        close()
    }
    drawPath(body, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFA47A52), Color(0xFF7E5A3C), Color(0xFF5A3E28)), cx - rx, cx + rx))
    drawArc(Color(0xFF5E9E45), 0f, 180f, true, Offset(cx - rx, gy - ry + ry * 0.35f), Size(rx * 2, ry * 2))
    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFB4E08A), Color(0xFF6FB050)), Offset(cx - rx * 0.3f, gy - ry * 0.5f), rx * 1.2f), Offset(cx - rx, gy - ry), Size(rx * 2, ry * 2))
    // Tall ones a little smaller, so the finest still fits.
    val unit = w * (if (sp == Species.SUNFLOWER) 0.5f else 0.62f) * (if (size >= 5) 0.88f else 1f) * scale
    drawPlant(sp, size, grown, w * cxFrac, gy, unit, growth = growth, seed = seed)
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
    minutes: Int, onMinutes: (Int) -> Unit,
    /** Without its own card: inside a sheet that already is one. */
    flat: Boolean = false,
    /** Minutes it opens in the picked apps when it grows (0: nothing left to open today). */
    unlocks: Int = 0,
    onStart: () -> Unit,
) = Column(Modifier.fillMaxWidth().then(if (flat) Modifier else Modifier.surface(radius = 26.dp).padding(horizontal = 16.dp, vertical = 12.dp)), verticalArrangement = Arrangement.spacedBy(if (flat) 12.dp else 6.dp)) {
    // On home it's a little smaller, so today's garden below has more room.
    val compact = !flat
    val bloom = app.tend.core.Bloom.of(minutes)
    var choosing by rememberSaveable { mutableStateOf(false) }
    val origins = rememberOrigins()
    Row(verticalAlignment = Alignment.CenterVertically) {
        // What will grow, as it will look; a tap to choose another seed.
        Box(
            Modifier.size(if (compact) 92.dp else 116.dp).clip(RoundedCornerShape(if (compact) 20.dp else 24.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF233A2E), Color(0xFF1A2A21)) else listOf(Color(0xFFE6F3FA), Color(0xFFF1F8EC))))
                .tappable(label = tr("Choose a seed", "Mag választása")) { choosing = true },
        ) {
            androidx.compose.animation.Crossfade(app.tend.core.Bloom.of(chosen, minutes) to chosen, label = "preview") { (b, sp) ->
                Canvas(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "${sp.title}, ${b.title.lowercase()}" }) { plantOnIsland(sp, b.size, size.width, size.height, 3) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)) {
            Text(tr("Put the phone down", "Tedd le a telefont"), style = MaterialTheme.typography.bodySmall)
            Text(lengthText(minutes), style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            // A friend's gift: it grows splendid however long.
            Text("${chosen.title} · " + if (chosen.gift) tr("a gift, splendid", "ajándék, pompás") else bloom.title.lowercase(), style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinIcon(14.dp); Spacer(Modifier.width(5.dp))
                Text(
                    if (unlocks > 0) tr("+${bloom.coins} coins · +$unlocks min open", "+${bloom.coins} érme · +$unlocks perc nyílik") else tr("+${bloom.coins} coins if it grows", "+${bloom.coins} érme, ha kinő"),
                    style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
            }
        }
    }
    // How long.
    MinutesSlider(minutes, onMinutes, ends = !compact)
    // The seed, round, beside Start: the same height, Start takes the rest.
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(if (compact) 52.dp else 56.dp).origin(origins, "seeds").clip(CircleShape)
                .tappable(label = tr("Choose a seed", "Mag választása")) { choosing = true }
                .semantics { contentDescription = tr("Seed: ${chosen.title}", "Mag: ${chosen.title}") },
            contentAlignment = Alignment.Center,
        ) {
            // Not the plant itself (that's above): a seed bag, the sign for "choose what to plant".
            Canvas(Modifier.size(46.dp)) {
                val w = size.width; val h = size.height
                val bag = Path().apply {
                    moveTo(w * 0.22f, h * 0.18f); lineTo(w * 0.78f, h * 0.18f)
                    quadraticTo(w * 0.86f, h * 0.55f, w * 0.8f, h * 0.92f); lineTo(w * 0.2f, h * 0.92f)
                    quadraticTo(w * 0.14f, h * 0.55f, w * 0.22f, h * 0.18f); close()
                }
                drawPath(bag, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFE2C38E), Color(0xFFC79A5A)), 0f, w))
                drawLine(Color(0xFF9C7440), Offset(w * 0.2f, h * 0.3f), Offset(w * 0.8f, h * 0.3f), w * 0.05f, StrokeCap.Round)
                // A sprout printed on it.
                drawLine(Brand.Moss, Offset(w * 0.5f, h * 0.8f), Offset(w * 0.5f, h * 0.5f), w * 0.07f, StrokeCap.Round)
                drawOval(Brand.Moss, Offset(w * 0.27f, h * 0.44f), Size(w * 0.24f, h * 0.13f))
                drawOval(Brand.Moss, Offset(w * 0.5f, h * 0.38f), Size(w * 0.24f, h * 0.13f))
            }
        }
        PrimaryButton(tr("Start", "Indítás"), onStart, modifier = Modifier.weight(1f))
    }
    // The seeds open out of the bag, and close back into it.
    if (choosing) ExpandFrom(origins, "seeds", onClosed = { choosing = false }, overPage = true, fromColor = Color(0xFFE2C38E)) { close ->
        SeedSheet(seeds, chosen, bloom, { onPick(it); close() }, onMore?.let { more -> { choosing = false; more() } })
    }
}


/** How long the phone goes down: 15 minutes to two hours, by 5 minutes, with the ends said under it. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun MinutesSlider(minutes: Int, onMinutes: (Int) -> Unit, ends: Boolean = true) = Column {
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
        if (ends) Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            Text(lengthText(app.tend.core.Tasks.TIMER_MIN), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(lengthText(app.tend.core.Tasks.TIMER_MAX), style = MaterialTheme.typography.bodySmall)
        }
    }

/** The seeds to choose from, each as it would grow now; the ones still in the shop below, with their price. */
@Composable
internal fun SeedSheet(seeds: List<Species>, chosen: Species, bloom: app.tend.core.Bloom, onPick: (Species) -> Unit, onShop: (() -> Unit)?) = Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 22.dp, bottom = 22.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(tr("What will you plant?", "Mit ültetsz?"), style = MaterialTheme.typography.headlineSmall)
    Text(tr("Your seeds, as each would grow now: ${bloom.title.lowercase()}.", "A magjaid, ahogy most nőnének: ${bloom.title.lowercase()}."), style = MaterialTheme.typography.bodySmall)
    // A friend's gift waiting: what it is, and that it can wait.
    if (seeds.any { it.gift }) Text(
        tr("A gift for the friend you brought: the bleeding heart grows splendid however long. If it wilts, it's gone. Planting something else first? It waits.", "Ajándék a meghívott barátért: a Szívvirág bármeddig növeszted, pompás lesz. Ha elhervad, elveszik. Most mást ültetnél? Megvár."),
        style = MaterialTheme.typography.bodySmall, color = Color(0xFF9C2F55),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFFDE3EC)).padding(10.dp),
    )
    // The seeds you have; the chosen one on a soft green, with a tick (no frame).
    TileGrid(seeds.sortedBy { !it.gift }) { sp, m ->
        val on = sp == chosen
        Box(m.clip(RoundedCornerShape(20.dp)).background(if (on) Brand.Picked else Brand.Card).semantics { selected = on }.tappable(role = Role.RadioButton) { onPick(sp) }) {
            Column(Modifier.padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) { plantOnIsland(sp, if (sp.gift) app.tend.core.Bloom.SPLENDID.size else bloom.size, size.width, size.height, sp.ordinal) }
                Text(sp.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = if (on) Brand.Moss else Brand.Ink)
            }
            if (sp.gift) Text(
                tr("Gift", "Ajándék"), style = MaterialTheme.typography.labelSmall, color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFD9467A)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
            if (on) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp).clip(CircleShape).background(Brand.Moss), contentAlignment = Alignment.Center) {
                Icon(TendIcons.vector("check"), null, tint = Brand.OnMoss, modifier = Modifier.size(14.dp))
            }
        }
    }
    // More seeds: the shop.
    if (onShop != null) SecondaryButton(tr("Visit the shop", "Bolt megnyitása"), onShop, modifier = Modifier.padding(top = 4.dp))
}

/** A small wooden sign on a post: what an empty island shows. */
private fun DrawScope.drawSign(cx: Float, ground: Float, w: Float) {
    val wood = Color(0xFFC9955C); val woodDark = Color(0xFF8C5E33)
    val postW = w * 0.022f; val postH = w * 0.16f
    drawOval(Color.Black.copy(alpha = 0.12f), Offset(cx - w * 0.05f, ground - w * 0.008f), Size(w * 0.1f, w * 0.018f))
    drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(wood, woodDark), cx - postW / 2, cx + postW / 2), Offset(cx - postW / 2, ground - postH), Size(postW, postH), CornerRadius(postW * 0.3f))
    val bw = w * 0.2f; val bh = w * 0.11f
    val top = ground - postH - bh * 0.55f
    drawRoundRect(Color.Black.copy(alpha = 0.12f), Offset(cx - bw / 2 + w * 0.004f, top + w * 0.006f), Size(bw, bh), CornerRadius(w * 0.014f))
    drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFE6B57A), wood), top, top + bh), Offset(cx - bw / 2, top), Size(bw, bh), CornerRadius(w * 0.014f))
    // The grain, and two nails.
    for (k in 1..2) drawLine(woodDark.copy(alpha = 0.25f), Offset(cx - bw * 0.44f, top + bh * k / 3f), Offset(cx + bw * 0.44f, top + bh * k / 3f), w * 0.0025f)
    for (dx in listOf(-0.4f, 0.4f)) drawCircle(woodDark, w * 0.004f, Offset(cx + bw * dx, top + bh * 0.2f))
    // A sprout painted on it.
    val s = Offset(cx, top + bh * 0.78f)
    drawLine(Color(0xFF3F7A3C), s, s - Offset(0f, bh * 0.42f), w * 0.006f, StrokeCap.Round)
    drawOval(Color(0xFF4E8A47), Offset(s.x - bh * 0.3f, s.y - bh * 0.5f), Size(bh * 0.3f, bh * 0.16f))
    drawOval(Color(0xFF4E8A47), Offset(s.x, s.y - bh * 0.58f), Size(bh * 0.3f, bh * 0.16f))
}

/**
 * A picture for a notification, 2:1: a soft sky, and in the middle [sp] on its little round as it grew
 * ([size]) or wilted.
 */
fun plantPicture(context: android.content.Context, sp: Species, size: Int, grown: Boolean, px: Int = 720): android.graphics.Bitmap {
    val h = px / 2
    val bmp = android.graphics.Bitmap.createBitmap(px, h, android.graphics.Bitmap.Config.ARGB_8888)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(context), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(android.graphics.Canvas(bmp)), Size(px.toFloat(), h.toFloat()),
    ) {
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(if (grown) listOf(Color(0xFFFFF4D6), Color(0xFFE8F4E2)) else listOf(Color(0xFFEDE8E0), Color(0xFFE2DDD4))))
        withTransform({ translate(left = (px - h) / 2f) }) { plantOnIsland(sp, size, h.toFloat(), h.toFloat(), 3, grown = grown) }
    }
    return bmp
}

/** The garden island as a bitmap [px] wide, for the home-screen widget. */
fun gardenBitmap(context: android.content.Context, plants: List<Plant>, date: LocalDate, px: Int): android.graphics.Bitmap {
    val h = (px * ISLAND_HEIGHT).toInt()
    val bmp = android.graphics.Bitmap.createBitmap(px, h, android.graphics.Bitmap.Config.ARGB_8888)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(context), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(android.graphics.Canvas(bmp)), Size(px.toFloat(), h.toFloat()),
    ) { drawGarden(finest(plants), date) }
    return bmp
}
