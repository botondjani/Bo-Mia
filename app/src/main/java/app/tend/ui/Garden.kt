package app.tend.ui

import app.tend.core.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tend.core.Garden
import app.tend.core.Plant
import app.tend.core.Season
import app.tend.core.SpecialTime
import app.tend.core.Species
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- Drawing the plants ----

private val Stem = Color(0xFF4E8A4A)
private val Leaf = Color(0xFF6BAA5A)
private val Dry = Color(0xFF9C7B57)
private val DryHead = Color(0xFF7D6650)
private val Soil = Color(0xFF8A6446)
private val SoilDark = Color(0xFF6E4E37)

/**
 * One plant, standing on the ground at ([cx], [ground]); [unit] is the cell's width. [growth] (0 to 1)
 * draws it part way up, for one still growing. A wilted one is a dry, bent stalk.
 */
fun DrawScope.drawPlant(species: Species, size: Int, grown: Boolean, cx: Float, ground: Float, unit: Float, growth: Float = 1f) {
    val g = growth.coerceIn(0.05f, 1f)
    val h = unit * (0.34f + 0.11f * size) * g
    val head = unit * (0.11f + 0.025f * size) * (0.4f + 0.6f * g)
    if (!grown) {
        // A dry stalk, bent over, its head hanging.
        val p = Path().apply { moveTo(cx, ground); quadraticTo(cx + h * 0.1f, ground - h * 0.8f, cx + h * 0.42f, ground - h * 0.55f) }
        drawPath(p, Dry, style = Stroke(unit * 0.035f, cap = StrokeCap.Round))
        drawCircle(DryHead, head * 0.55f, Offset(cx + h * 0.45f, ground - h * 0.48f))
        drawLine(Dry, Offset(cx, ground - h * 0.3f), Offset(cx - h * 0.18f, ground - h * 0.22f), unit * 0.03f, StrokeCap.Round)
        return
    }
    fun stem(top: Float = ground - h, color: Color = Stem, bend: Float = 0f) =
        drawPath(Path().apply { moveTo(cx, ground); quadraticTo(cx + bend, (ground + top) / 2, cx, top) }, color, style = Stroke(unit * 0.035f, cap = StrokeCap.Round))
    fun leaf(y: Float, right: Boolean, len: Float = h * 0.28f, color: Color = Leaf) {
        val dir = if (right) 1f else -1f
        rotate(dir * 35f, Offset(cx, y)) { drawOval(color, Offset(cx + if (right) 0f else -len, y - len * 0.18f), Size(len, len * 0.36f)) }
    }
    // White petals get a faint edge, so they show on snow and on a white card.
    val edge = Color(0xFF9AA79E)
    fun petals(c: Offset, n: Int, r: Float, len: Float, w: Float, color: Color, turn: Float = 0f) {
        val light = color.luminance() > 0.8f
        for (i in 0 until n) {
            val a = turn + i * 360f / n
            rotate(a, c) {
                drawOval(color, Offset(c.x - w / 2, c.y - r - len), Size(w, len))
                if (light) drawOval(edge, Offset(c.x - w / 2, c.y - r - len), Size(w, len), style = Stroke(unit * 0.006f))
            }
        }
    }
    val top = Offset(cx, ground - h)
    when (species) {
        Species.DAISY -> {
            stem(); leaf(ground - h * 0.35f, true); leaf(ground - h * 0.55f, false)
            petals(top, 10, head * 0.25f, head * 0.85f, head * 0.42f, Color.White)
            drawCircle(Color(0xFFF2C230), head * 0.38f, top)
        }
        Species.LAVENDER -> {
            for (k in -1..1) {
                val x = cx + k * unit * 0.07f
                val t = ground - h * (if (k == 0) 1f else 0.82f)
                drawLine(Stem, Offset(cx, ground), Offset(x, t), unit * 0.025f, StrokeCap.Round)
                for (j in 0 until 5) drawCircle(Color(0xFF9273C9), head * 0.22f, Offset(x + (if (j % 2 == 0) -1 else 1) * head * 0.12f, t + j * head * 0.28f))
            }
        }
        Species.POPPY -> {
            stem(bend = unit * 0.04f); leaf(ground - h * 0.3f, false)
            for (i in 0 until 4) {
                val a = i * PI.toFloat() / 2 + 0.4f
                drawCircle(Color(0xFFE0452E), head * 0.55f, top + Offset(cos(a) * head * 0.42f, sin(a) * head * 0.42f))
            }
            drawCircle(Color(0xFF2B2522), head * 0.28f, top)
        }
        Species.CACTUS -> {
            val w = unit * (0.1f + 0.025f * size)
            val body = Size(w, h * 0.9f)
            drawRoundRect(Color(0xFF5E9E6B), Offset(cx - w / 2, ground - body.height), body, CornerRadius(w / 2))
            if (size >= 2) {
                drawRoundRect(Color(0xFF5E9E6B), Offset(cx + w * 0.3f, ground - body.height * 0.62f), Size(w * 0.75f, w * 0.38f), CornerRadius(w * 0.2f))
                drawRoundRect(Color(0xFF5E9E6B), Offset(cx + w * 0.75f, ground - body.height * 0.85f), Size(w * 0.38f, body.height * 0.3f), CornerRadius(w * 0.2f))
            }
            if (size >= 3) drawCircle(Color(0xFFF28BB0), w * 0.28f, Offset(cx, ground - body.height))
            for (j in 1..3) drawLine(Color(0xFF8BC79A), Offset(cx - w * 0.15f, ground - body.height * j / 4.2f), Offset(cx - w * 0.05f, ground - body.height * j / 4.2f), unit * 0.012f)
        }
        Species.STRAWBERRY -> {
            for (k in -1..1) drawCircle(Leaf, unit * 0.08f, Offset(cx + k * unit * 0.09f, ground - unit * 0.06f - (if (k == 0) unit * 0.04f else 0f)))
            val berries = size.coerceAtMost(3)
            for (b in 0 until berries) {
                val bx = cx + (b - (berries - 1) / 2f) * unit * 0.12f
                val by = ground - unit * 0.02f
                drawPath(Path().apply { moveTo(bx - head * 0.45f, by - head * 0.6f); quadraticTo(bx, by + head * 0.7f, bx + head * 0.45f, by - head * 0.6f); close() }, Color(0xFFE03C4A))
                drawCircle(Color(0xFF4E8A4A), head * 0.18f, Offset(bx, by - head * 0.62f))
                drawCircle(Color(0xFFFFE08A), head * 0.05f, Offset(bx - head * 0.12f, by - head * 0.25f))
                drawCircle(Color(0xFFFFE08A), head * 0.05f, Offset(bx + head * 0.14f, by - head * 0.1f))
            }
        }
        Species.TULIP -> {
            stem(); leaf(ground - h * 0.25f, true, h * 0.45f); leaf(ground - h * 0.18f, false, h * 0.4f)
            val c = Color(0xFFE5508A)
            drawPath(Path().apply {
                moveTo(top.x - head * 0.6f, top.y - head * 0.5f)
                lineTo(top.x - head * 0.25f, top.y - head * 0.15f); lineTo(top.x, top.y - head * 0.65f); lineTo(top.x + head * 0.25f, top.y - head * 0.15f)
                lineTo(top.x + head * 0.6f, top.y - head * 0.5f)
                quadraticTo(top.x + head * 0.65f, top.y + head * 0.45f, top.x, top.y + head * 0.45f)
                quadraticTo(top.x - head * 0.65f, top.y + head * 0.45f, top.x - head * 0.6f, top.y - head * 0.5f)
                close()
            }, c)
        }
        Species.SUNFLOWER -> {
            val tall = ground - h * 1.15f
            stem(tall); leaf(ground - h * 0.4f, true, h * 0.32f); leaf(ground - h * 0.6f, false, h * 0.3f)
            val c = Offset(cx, tall)
            petals(c, 14, head * 0.4f, head * 0.8f, head * 0.34f, Color(0xFFF5C02B))
            drawCircle(Color(0xFF6E4527), head * 0.52f, c)
            drawCircle(Color(0xFF8A5A33), head * 0.3f, c)
        }
        Species.ASTER -> {
            stem(); leaf(ground - h * 0.4f, true); leaf(ground - h * 0.6f, false)
            petals(top, 16, head * 0.22f, head * 0.75f, head * 0.2f, Color(0xFFA77BD8))
            drawCircle(Color(0xFFF2C230), head * 0.3f, top)
        }
        Species.SNOWDROP -> {
            val tip = Offset(cx + h * 0.22f, ground - h * 0.92f)
            drawPath(Path().apply { moveTo(cx, ground); quadraticTo(cx, ground - h * 1.05f, tip.x, tip.y) }, Stem, style = Stroke(unit * 0.03f, cap = StrokeCap.Round))
            leaf(ground - h * 0.15f, false, h * 0.45f, Color(0xFF7FB38E))
            for (k in -1..1) {
                drawOval(Color.White, Offset(tip.x - head * 0.22f + k * head * 0.22f, tip.y), Size(head * 0.44f, head * 0.95f))
                drawOval(edge, Offset(tip.x - head * 0.22f + k * head * 0.22f, tip.y), Size(head * 0.44f, head * 0.95f), style = Stroke(unit * 0.006f))
            }
            drawCircle(Color(0xFF9CCB8E), head * 0.14f, tip)
        }
        Species.PUMPKIN -> {
            val w = unit * (0.16f + 0.04f * size)
            val ph = w * 0.72f
            drawLine(Stem, Offset(cx, ground - ph), Offset(cx + w * 0.08f, ground - ph - w * 0.22f), unit * 0.04f, StrokeCap.Round)
            drawOval(Leaf, Offset(cx + w * 0.1f, ground - ph - w * 0.3f), Size(w * 0.4f, w * 0.2f))
            for (k in -1..1) drawOval(Color(0xFFE9822E), Offset(cx - w / 2 + k * w * 0.18f, ground - ph), Size(w, ph))
            drawOval(Color(0xFFF29A45), Offset(cx - w * 0.25f, ground - ph), Size(w * 0.5f, ph))
            // At its night, a carved face that glows.
            if (size >= 3 && SpecialTime.HALLOWEEN.on(LocalDate.now())) {
                val face = Color(0xFFFFE27A)
                drawCircle(face, w * 0.07f, Offset(cx - w * 0.15f, ground - ph * 0.6f)); drawCircle(face, w * 0.07f, Offset(cx + w * 0.15f, ground - ph * 0.6f))
                drawArc(face, 10f, 160f, false, Offset(cx - w * 0.2f, ground - ph * 0.55f), Size(w * 0.4f, ph * 0.35f), style = Stroke(w * 0.05f))
            }
        }
        Species.HELLEBORE -> {
            stem(bend = -unit * 0.03f); leaf(ground - h * 0.3f, true, h * 0.35f, Color(0xFF3F7A4C)); leaf(ground - h * 0.25f, false, h * 0.35f, Color(0xFF3F7A4C))
            petals(top, 5, head * 0.1f, head * 0.6f, head * 0.6f, Color(0xFFF6E6EC))
            drawCircle(Color(0xFFCFE08A), head * 0.26f, top)
        }
        Species.ST_JOHNS_WORT -> {
            stem(); leaf(ground - h * 0.4f, true); leaf(ground - h * 0.55f, false)
            petals(top, 5, head * 0.12f, head * 0.6f, head * 0.45f, Color(0xFFF7CB2F), 18f)
            for (i in 0 until 12) {
                val a = i * 2 * PI.toFloat() / 12
                drawLine(Color(0xFFE59A1E), top, top + Offset(cos(a) * head * 0.55f, sin(a) * head * 0.55f), unit * 0.008f)
            }
            drawCircle(Color(0xFFE59A1E), head * 0.14f, top)
        }
    }
}

/** A seed's look on its own (in the shop and the picker): grown, of a good size, on a little mound. */
@Composable
fun SpeciesIcon(species: Species, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size).clip(CircleShape).background(Color(0xFFE3EFDC))) {
    val unit = this.size.width
    val ground = this.size.height * 0.86f
    drawOval(Soil, Offset(unit * 0.22f, ground - unit * 0.05f), Size(unit * 0.56f, unit * 0.12f))
    drawPlant(species, 3, true, unit / 2, ground, unit * 1.05f)
}

// ---- The garden ----

/** The ground's colours for a season. */
private fun groundOf(s: Season): Pair<Color, Color> = when (s) {
    Season.SPRING -> Color(0xFFB9DE9A) to Color(0xFFA6D184)
    Season.SUMMER -> Color(0xFF9CCB76) to Color(0xFF8BBE64)
    Season.AUTUMN -> Color(0xFFC9C27E) to Color(0xFFB9AE68)
    Season.WINTER -> Color(0xFFEFF4F7) to Color(0xFFDCE7EE)
}

/** Plants per row in the garden. */
const val GARDEN_COLUMNS = 5

/** A row's height, in cells: room for the tallest sunflower under the bed above. */
private const val ROW = 1.15f

/**
 * The garden: [plants] in rows of [GARDEN_COLUMNS], oldest first, on the season's ground, with what
 * the season and any special time add (a light dusting of snow, autumn leaves, Advent's little lights).
 * [minRows] keeps a few empty beds in view; a tap on a plant calls [onTap].
 */
@Composable
fun GardenBed(plants: List<Plant>, modifier: Modifier = Modifier, date: LocalDate = LocalDate.now(), minRows: Int = 2, onTap: ((Plant) -> Unit)? = null) {
    val season = Season.of(date)
    val special = SpecialTime.on(date)
    val rows = maxOf(minRows, (plants.size + GARDEN_COLUMNS - 1) / GARDEN_COLUMNS)
    val (ground, stripe) = groundOf(season)
    Canvas(
        modifier.fillMaxWidth().aspectRatio(GARDEN_COLUMNS / (rows * ROW + 0.35f)).clip(RoundedCornerShape(24.dp))
            .then(if (onTap != null) Modifier.pointerInput(plants) {
                detectTapGestures { at ->
                    val cell = size.width / GARDEN_COLUMNS
                    val top = cell * 0.35f
                    val c = (at.x / cell).toInt().coerceIn(0, GARDEN_COLUMNS - 1)
                    val r = ((at.y - top) / (cell * ROW)).toInt()
                    plants.getOrNull(r * GARDEN_COLUMNS + c)?.let(onTap)
                }
            } else Modifier),
    ) {
        drawRect(ground)
        val cell = size.width / GARDEN_COLUMNS
        val top = cell * 0.35f
        // Soft stripes, like a mown lawn (or ploughed snow).
        for (r in 0..rows) drawRect(stripe, Offset(0f, top + r * cell * ROW - cell * 0.12f), Size(size.width, cell * 0.24f))
        // The season's own touch on the ground.
        val seed = 7
        for (i in 0 until 26) {
            val x = ((i * 73 + seed * 31) % 100) / 100f * size.width
            val y = ((i * 41 + seed * 17) % 100) / 100f * size.height
            when (season) {
                Season.SPRING -> drawCircle(if (i % 2 == 0) Color(0xFFFFF4B8) else Color.White, cell * 0.018f, Offset(x, y))
                Season.SUMMER -> drawLine(Color(0xFF7CB257), Offset(x, y), Offset(x + cell * 0.02f, y - cell * 0.05f), cell * 0.012f)
                Season.AUTUMN -> drawOval(if (i % 3 == 0) Color(0xFFD9822B) else Color(0xFFC0532E), Offset(x, y), Size(cell * 0.06f, cell * 0.035f))
                Season.WINTER -> drawCircle(Color.White, cell * 0.022f, Offset(x, y))
            }
        }
        // The beds and what grows in them.
        for (r in 0 until rows) for (c in 0 until GARDEN_COLUMNS) {
            val cx = (c + 0.5f) * cell
            val gy = top + (r + 0.78f) * cell * ROW
            drawOval(Soil, Offset(cx - cell * 0.32f, gy - cell * 0.07f), Size(cell * 0.64f, cell * 0.16f))
            drawOval(SoilDark, Offset(cx - cell * 0.26f, gy - cell * 0.02f), Size(cell * 0.52f, cell * 0.07f))
            if (season == Season.WINTER) drawOval(Color.White.copy(alpha = 0.7f), Offset(cx - cell * 0.28f, gy - cell * 0.075f), Size(cell * 0.4f, cell * 0.06f))
            plants.getOrNull(r * GARDEN_COLUMNS + c)?.let { p -> drawPlant(p.species, p.size, p.grown, cx, gy, cell) }
        }
        // A special time over it all.
        when (special) {
            SpecialTime.ADVENT -> {
                // A string of warm little lights along the top.
                val path = Path().apply { moveTo(0f, cell * 0.12f); quadraticTo(size.width / 2, cell * 0.36f, size.width, cell * 0.12f) }
                drawPath(path, Color(0xFF3E5A44), style = Stroke(cell * 0.012f))
                for (i in 1 until 12) {
                    val t = i / 12f
                    val x = t * size.width
                    val y = cell * 0.12f + (cell * 0.24f) * 4 * t * (1 - t) * 0.5f + cell * 0.05f
                    val col = listOf(Color(0xFFFFD36B), Color(0xFFE85A4F), Color(0xFF8FD3AE))[i % 3]
                    drawCircle(col.copy(alpha = 0.35f), cell * 0.05f, Offset(x, y)); drawCircle(col, cell * 0.024f, Offset(x, y))
                }
            }
            SpecialTime.HALLOWEEN -> drawRect(Color(0xFF3B2B5C).copy(alpha = 0.12f))
            SpecialTime.MIDSUMMER -> for (i in 0 until 14) {
                val x = ((i * 59 + 13) % 100) / 100f * size.width
                val y = ((i * 37 + 29) % 100) / 100f * size.height
                drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.4f), cell * 0.05f, Offset(x, y)); drawCircle(Color(0xFFFFF6C8), cell * 0.018f, Offset(x, y))
            }
            null -> Unit
        }
    }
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
    modifier.clip(RoundedCornerShape(50)).background(Brand.Card).padding(horizontal = 10.dp, vertical = 5.dp),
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

/**
 * The garden page: the day, the week, the month or everything; what grew and what wilted; a plant
 * tapped says when and how long. The seed shop is one tap away.
 */
@Composable
fun GardenScreen(plants: List<Plant>, coins: Int, onShop: () -> Unit, onBack: () -> Unit) {
    var span by rememberSaveable { mutableStateOf(1) }
    var picked by remember { mutableStateOf<Plant?>(null) }
    val today = LocalDate.now()
    val from = when (span) { 0 -> today; 1 -> today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)); 2 -> today.withDayOfMonth(1); else -> LocalDate.MIN }
    val shown = plants.filter { it.date() >= from }
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(12.dp))
            Text(tr("Your garden", "A kerted"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            CoinPill(coins)
        }
        SeasonLine(today)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(tr("Today", "Ma"), tr("Week", "Hét"), tr("Month", "Hónap"), tr("All", "Mind")).forEachIndexed { i, label ->
                Text(
                    label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    color = if (span == i) Color.White else Brand.Moss,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (span == i) Brand.Moss else Color.Transparent).tappable { span = i; picked = null }.padding(vertical = 8.dp),
                )
            }
        }
        Text(if (shown.isEmpty()) tr("Nothing planted yet. Put the phone down and something grows.", "Még nincs ültetve semmi. Tedd le a telefont, és nő valami.") else gardenLine(shown), style = MaterialTheme.typography.bodyLarge)
        GardenBed(shown, minRows = 3) { picked = it }
        picked?.let { p ->
            val at = java.time.Instant.ofEpochMilli(p.start).atZone(java.time.ZoneId.systemDefault())
            Row(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                SpeciesIcon(p.species, 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.species.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "%s · %d:%02d · %s".format(at.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern(tr("MMM d", "MMM d."), app.tend.core.Lang.locale)), at.hour, at.minute, hours(p.minutes)) +
                            if (p.grown) "" else tr(" · wilted", " · elhervadt"),
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                    )
                }
            }
        }
        PrimaryButton(tr("Seed shop", "Magbolt"), onShop, modifier = Modifier.fillMaxWidth())
    }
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

/** The seed shop: every seed, what it costs, and when it's sold; the daisy is everyone's. */
@Composable
fun SeedShopScreen(owned: Set<Species>, coins: Int, onBuy: (Species) -> Boolean, onBack: () -> Unit) {
    val today = LocalDate.now()
    var note by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(12.dp))
            Text(tr("Seed shop", "Magbolt"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            CoinPill(coins)
        }
        Text(tr("A coin for every minute your plants grow. A seed, once bought, is yours to plant any time.", "Minden perc, amíg a növényed nő, egy érmét ér. A megvett mag a tiéd, bármikor ültetheted."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        SpecialTime.on(today)?.let { s ->
            Text("${s.title}: ${s.line}", style = MaterialTheme.typography.bodyMedium, color = Brand.Moss)
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Coral) }
        // Now on sale first, then the rest of the year's.
        Species.entries.sortedBy { if (it in owned) 2 else if (it.forSale(today)) 0 else 1 }.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { s ->
                    val mine = s in owned
                    val sale = s.forSale(today)
                    Column(
                        Modifier.weight(1f).surface(radius = 20.dp).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SpeciesIcon(s, 72.dp)
                        Text(s.title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, maxLines = 1)
                        Text(s.whenSold ?: tr("All year", "Egész évben"), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = Brand.Muted, maxLines = 1)
                        when {
                            mine -> Text(tr("Yours", "Megvan"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss, modifier = Modifier.padding(vertical = 6.dp))
                            !sale -> Text(tr("Not now", "Most nem kapható"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted, modifier = Modifier.padding(vertical = 6.dp))
                            else -> Row(
                                Modifier.clip(RoundedCornerShape(50)).background(if (coins >= s.price) Brand.Moss else Brand.Mint.copy(alpha = 0.4f))
                                    .tappable { if (!onBuy(s)) note = tr("Not enough coins yet: ${s.price - coins} more.", "Még nincs elég érméd: hiányzik ${s.price - coins}.") else note = null }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CoinIcon(14.dp)
                                Spacer(Modifier.width(5.dp))
                                Text("${s.price}", style = MaterialTheme.typography.labelLarge, color = if (coins >= s.price) Color.White else Brand.Moss)
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** The seeds to plant, in a row: the chosen one ringed. */
@Composable
fun SeedPicker(seeds: List<Species>, chosen: Species, onPick: (Species) -> Unit) = Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    seeds.forEach { s ->
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(if (s == chosen) Brand.Mint.copy(alpha = 0.35f) else Color.Transparent)
                .border(2.dp, if (s == chosen) Brand.Moss else Color.Transparent, RoundedCornerShape(16.dp))
                .tappable { onPick(s) }.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SpeciesIcon(s, 44.dp)
            Text(s.title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 13.sp), maxLines = 2, minLines = 2, modifier = Modifier.width(76.dp), textAlign = TextAlign.Center)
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
    drawPlant(species, Plant(0, minutes, species, true).size, true, unit / 2, ground, unit, growth = 0.15f + 0.85f * progress)
}

/** Home's garden card: today's plants (or a word on what to do), the coins, and the way in. */
@Composable
fun TodayGardenCard(today: List<Plant>, coins: Int, onOpen: () -> Unit) = Column(
    Modifier.fillMaxWidth().surface(radius = 24.dp).tappable(onClick = onOpen).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("TODAY'S GARDEN", "A MAI KERT"), style = MaterialTheme.typography.labelSmall)
            Text(if (today.isEmpty()) tr("Nothing yet: put the phone down to plant one.", "Még semmi: tedd le a telefont, és ültess egyet.") else gardenLine(today), style = MaterialTheme.typography.bodyMedium)
        }
        CoinPill(coins)
    }
    GardenBed(today, minRows = 1)
    Text(tr("The whole garden →", "Az egész kert →"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
}

