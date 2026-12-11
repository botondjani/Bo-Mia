package app.tend.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tend.core.Avatar
import app.tend.core.Mood
import app.tend.core.Plant
import app.tend.core.Season
import app.tend.core.Species
import app.tend.core.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What Bo says about a seed, now and then. */
internal fun speciesLine(s: Species): String = when (s) {
    Species.DAISY -> tr("Daisies feel at home anywhere.", "A százszorszép mindenhol otthon van.")
    Species.LAVENDER -> tr("Smell that? Lavender.", "Érzed? Levendulaillat.")
    Species.POPPY -> tr("Poppies like it quiet. Like now.", "A pipacs a csendet szereti. Mint most.")
    Species.TULIP -> tr("Tulips open slowly. No rush.", "A tulipán lassan nyílik. Nincs hova sietni.")
    Species.SUNFLOWER -> tr("The sunflower is looking for the sun.", "A napraforgó a napot keresi.")
    Species.CACTUS -> tr("The cactus isn't in a hurry either.", "A kaktusz sem siet sehová.")
    Species.STRAWBERRY -> tr("Strawberries! I'll save you one.", "Eper! Félreteszek neked egyet.")
    Species.PUMPKIN -> tr("This pumpkin will keep growing.", "Ez a tök még nőni fog.")
    Species.ASTER -> tr("Asters are autumn's last colour.", "Az őszirózsa az ősz utolsó színe.")
    Species.SNOWDROP -> tr("Snowdrops grow even under the snow.", "A hóvirág a hó alatt is nő.")
    Species.HELLEBORE -> tr("Hellebores bloom in winter. Patience.", "A hunyor télen virágzik. Türelem.")
    Species.ST_JOHNS_WORT -> tr("St John's wort loves midsummer.", "Az orbáncfű a nyár közepét szereti.")
    Species.CORNFLOWER -> tr("Cornflowers: the blue of a field in July.", "Búzavirág: egy júliusi mező kékje.")
    Species.BLUEBELL -> tr("Listen. The bells are ringing, very quietly.", "Hallod? Csilingelnek a harangok. Nagyon halkan.")
    Species.ROSE -> tr("A rose takes its time. Worth it.", "A rózsa ráér. Megéri kivárni.")
    Species.PEONY -> tr("A peony! The grandest one in the garden.", "Bazsarózsa! A kert legpompásabbja.")
    Species.FORGET_ME_NOT -> tr("Forget-me-nots. I won't forget this one.", "Nefelejcs. Ezt nem felejtem el.")
    Species.DANDELION -> tr("Make a wish and blow!", "Kívánj valamit, és fújd meg!")
    Species.FERN -> tr("The fern unrolls bit by bit. Like a good day.", "A páfrány apránként bomlik ki. Mint egy jó nap.")
    Species.HYDRANGEA -> tr("A hydrangea: a whole cloud of flowers.", "Hortenzia: egy egész felhőnyi virág.")
    Species.LILY_OF_THE_VALLEY -> tr("Lily of the valley: spring's little bells.", "Gyöngyvirág: a tavasz kis csengői.")
    Species.FIR -> tr("A little fir. In winter it wears snow.", "Kis fenyő. Télen havat visel.")
    Species.MUSHROOM -> tr("A fairy mushroom! Don't eat it, just look.", "Mesegomba! Megenni nem, csak nézni.")
    Species.POINSETTIA -> tr("The poinsettia: Advent's red star.", "Mikulásvirág: advent piros csillaga.")
    Species.TWINFLOWER -> tr("A twinflower: it only grows when you plant together.", "Ikervirág: csak akkor nő, ha együtt ültettek.")
    Species.MARIGOLD -> tr("Marigolds: a little sun on a stem.", "Körömvirág: egy kis nap a száron.")
    Species.IRIS -> tr("An iris stands tall. Straight back, like you.", "Az írisz egyenesen áll. Mint te most.")
    Species.HEATHER -> tr("Heather keeps the hills purple all autumn.", "A hanga egész ősszel lilán tartja a dombokat.")
    Species.BLEEDING_HEART -> tr("A bleeding heart: for the friend you brought along.", "Szívvirág: azért a barátért, akit elhoztál.")
}

/** What Bo says about the season. */
internal fun seasonLine(s: Season): String = when (s) {
    Season.SPRING -> tr("Everything grows faster in spring.", "Tavasszal minden gyorsabban nő.")
    Season.SUMMER -> tr("Summer: the best time to sit in the grass.", "Nyáron a legjobb a fűben ülni.")
    Season.AUTUMN -> tr("Autumn slows everything down. Us too.", "Ősszel minden lelassul. Mi is.")
    Season.WINTER -> tr("Brr. Cold out, but it's growing.", "Brr. Hideg van, de ez nő.")
}

/**
 * A watering can held out toward [facing] (-1 left, 1 right) and tipped forward: the spout points down
 * at the plant, and water falls from its rose in a short arc ([phase], 0 to 1 repeating, moves the drops).
 * The can sits in the upper part; the water falls through the lower part, so give it room below.
 */
@Composable
internal fun WateringCan(size: Dp, facing: Float, phase: Float, modifier: Modifier = Modifier) = Canvas(modifier.size(size).graphicsLayer { scaleX = facing }) {
    val w = this.size.width
    // Drawn facing right: body on the left, spout reaching up and right; then tipped forward.
    val pivot = Offset(w * 0.36f, w * 0.3f)
    val tilt = 52f
    val tipLocal = Offset(w * 0.84f, w * 0.27f)
    rotate(tilt, pivot) {
        // The handle over the back, the body (painted tin, lit from the upper left), a band, the spout and its rose.
        drawArc(Color(0xFF4F7699), 180f, 180f, false, Offset(w * 0.12f, w * 0.1f), Size(w * 0.36f, w * 0.3f), style = Stroke(w * 0.055f, cap = StrokeCap.Round))
        drawRoundRect(
            Brush.horizontalGradient(listOf(Color(0xFFB4D6EE), Color(0xFF79A6CC), Color(0xFF557FA6)), w * 0.1f, w * 0.52f),
            Offset(w * 0.1f, w * 0.22f), Size(w * 0.42f, w * 0.3f), androidx.compose.ui.geometry.CornerRadius(w * 0.07f),
        )
        drawLine(Color(0xFF4F7699).copy(alpha = 0.5f), Offset(w * 0.1f, w * 0.3f), Offset(w * 0.52f, w * 0.3f), w * 0.02f)
        drawLine(Color.White.copy(alpha = 0.5f), Offset(w * 0.16f, w * 0.34f), Offset(w * 0.16f, w * 0.46f), w * 0.03f, StrokeCap.Round)
        val spout = Path().apply {
            moveTo(w * 0.48f, w * 0.44f); lineTo(w * 0.83f, w * 0.255f); lineTo(w * 0.85f, w * 0.29f); lineTo(w * 0.52f, w * 0.5f); close()
        }
        drawPath(spout, Brush.linearGradient(listOf(Color(0xFF79A6CC), Color(0xFF4F7699)), Offset(w * 0.5f, w * 0.45f), Offset(w * 0.85f, w * 0.27f)))
        rotate(-25f, tipLocal) { drawOval(Brush.verticalGradient(listOf(Color(0xFF8DB6D8), Color(0xFF4F7699)), tipLocal.y - w * 0.07f, tipLocal.y + w * 0.07f), tipLocal - Offset(w * 0.03f, w * 0.07f), Size(w * 0.06f, w * 0.14f)) }
    }
    // The rose, where it ends up once tipped; the water leaves it forward and falls.
    val a = Math.toRadians(tilt.toDouble())
    val d = tipLocal - pivot
    val tip = pivot + Offset((d.x * kotlin.math.cos(a) - d.y * kotlin.math.sin(a)).toFloat(), (d.x * kotlin.math.sin(a) + d.y * kotlin.math.cos(a)).toFloat())
    for (stream in 0 until 3) for (i in 0 until 4) {
        val t = (phase + i * 0.25f + stream * 0.12f) % 1f
        val spread = (stream - 1) * w * 0.03f
        val p = tip + Offset(w * 0.02f + spread + t * w * 0.08f, t * t * w * 0.36f + t * w * 0.06f)
        drawOval(Color(0xFF8CC8F0).copy(alpha = 0.95f - t * 0.55f), p - Offset(w * 0.014f, w * 0.022f), Size(w * 0.028f, w * 0.044f))
    }
}

/** What Bo is doing on the island. */
private enum class Doing { IDLE, WALK, SNIFF, WATER }

/**
 * Bo on the island of [plants] ([widthPx] wide, the island's own width): sitting by the sign while
 * it's empty; otherwise wandering now and then to one of the plants to smell it or (a grown one)
 * water it, and back. A tap: he hops and says [line]. Drawn over the island, so he's never behind a plant.
 */
@Composable
fun BoOnIsland(avatar: Avatar, plants: List<Plant>, width: Dp, line: () -> String, modifier: Modifier = Modifier) = Box(modifier) {
    val spots = remember(plants) { islandSpots(plants) }
    val shown = remember(plants) { finest(plants) }
    val (cx, cy, rx, ry) = IslandTop.toList()
    val bo = width * 0.17f
    // Resting: by the sign (empty), or right at the front, right of the middle (in front of the plants).
    val rest = if (plants.isEmpty()) Offset(cx + rx * 0.3f, cy + ry * 0.35f) else Offset(cx + rx * 0.4f, cy + ry * 0.78f)
    val x = remember { Animatable(rest.x) }
    val y = remember { Animatable(rest.y) }
    var facing by remember { mutableStateOf(-1f) }
    var doing by remember { mutableStateOf(Doing.IDLE) }
    var said by remember { mutableStateOf<String?>(null) }
    val hop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val t = rememberInfiniteTransition(label = "bo")
    val step by t.animateFloat(0f, 1f, infiniteRepeatable(tween(360, easing = LinearEasing)), label = "step")
    val drip by t.animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "drip")

    suspend fun walkTo(to: Offset) {
        facing = if (to.x < x.value) -1f else 1f
        doing = Doing.WALK
        val ms = (kotlin.math.hypot(to.x - x.value, (to.y - y.value) * 2f) * 6000).toInt().coerceIn(500, 2600)
        scope.launch { y.animateTo(to.y, tween(ms, easing = FastOutSlowInEasing)) }
        x.animateTo(to.x, tween(ms, easing = FastOutSlowInEasing))
        doing = Doing.IDLE
    }
    LaunchedEffect(spots) {
        if (spots.isEmpty()) { x.snapTo(rest.x); y.snapTo(rest.y); return@LaunchedEffect }
        var k = 0
        while (true) {
            delay(5000L + (k * 1777L) % 4000L)
            // Mostly the grown ones; a wilted one gets a visit too, now and then.
            val grown = spots.indices.filter { shown.getOrNull(it)?.grown == true }
            val pool = if (grown.isNotEmpty() && k % 3 != 2) grown else spots.indices.toList()
            val i = pool[(k * 5 + 1) % pool.size]
            val s = spots[i]
            // Beside the plant, on the side with more room, a touch in front of it.
            val side = if (s.x > cx) -1f else 1f
            walkTo(Offset((s.x + side * 0.13f).coerceIn(cx - rx * 0.8f, cx + rx * 0.8f), s.y + 0.02f))
            facing = -side
            doing = if (shown.getOrNull(i)?.grown == true && k % 2 == 0) Doing.WATER else Doing.SNIFF
            delay(2600)
            doing = Doing.IDLE
            delay(900)
            walkTo(rest)
            facing = -1f
            k++
        }
    }
    LaunchedEffect(said) { if (said != null) { delay(4000); said = null } }
    // Now and then, while he's standing about: a little happy dance (hops and a sway, a note rising),
    // or a butterfly comes down and sits on his head a moment, then flies off.
    val dance = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }
    val wings by t.animateFloat(0f, 1f, infiniteRepeatable(tween(240, easing = LinearEasing)), label = "wings")
    LaunchedEffect(Unit) {
        var k = 0
        while (true) {
            delay(16_000L + (k * 5_311L) % 12_000L)
            if (doing != Doing.IDLE || hop.value != 0f) { k++; continue }
            if (k % 2 == 0) {
                scope.launch { dance.snapTo(0f); dance.animateTo(1f, tween(1300, easing = LinearEasing)); dance.snapTo(0f) }
                repeat(3) { hop.animateTo(0.55f, tween(150)); hop.animateTo(0f, tween(180)) }
            } else {
                fly.snapTo(0f); fly.animateTo(1f, tween(1700, easing = FastOutSlowInEasing))
                delay(3200)
                fly.animateTo(2f, tween(1500, easing = FastOutSlowInEasing)); fly.snapTo(0f)
            }
            k++
        }
    }

    val walking = doing == Doing.WALK
    Box(
        Modifier.offset(x = width * x.value - bo / 2, y = width * y.value - bo * 0.92f)
            .graphicsLayer {
                translationY = -bo.toPx() * (0.25f * hop.value + if (walking) 0.05f * kotlin.math.abs(kotlin.math.sin(step * Math.PI.toFloat())) else 0f)
                // Leaning in to smell it; swaying when he dances.
                rotationZ = (if (doing == Doing.SNIFF) facing * 10f else 0f) + 12f * kotlin.math.sin(dance.value * 4f * Math.PI.toFloat())
            }
            .tappable(label = tr("Talk to ${avatar.displayName}", "Beszélgetés: ${avatar.displayName}")) {
                said = line()
                scope.launch { hop.animateTo(1f, tween(150)); hop.animateTo(0f, spring(dampingRatio = 0.4f)) }
            },
    ) {
        CharacterView(avatar, Mood.HAPPY, bo, Modifier.graphicsLayer { scaleX = if (facing < 0) 1f else -1f })
    }
    // The dance's note, rising and fading.
    if (dance.value > 0f) Text(
        "♪", style = MaterialTheme.typography.titleMedium, color = Brand.Moss,
        modifier = Modifier.offset(x = width * x.value + bo * 0.3f, y = width * y.value - bo * 1.2f)
            .graphicsLayer { translationY = -bo.toPx() * 0.6f * dance.value; alpha = 1f - dance.value },
    )
    // The butterfly: in from the upper right, down onto his head, then off to the upper left.
    if (fly.value > 0f) {
        val head = Offset(width.value * x.value, width.value * y.value - bo.value * 0.98f)
        val p = fly.value
        val (from, to, q) = if (p <= 1f) Triple(Offset(head.x + bo.value * 1.7f, head.y - bo.value * 1.5f), head, p) else Triple(head, Offset(head.x - bo.value * 1.9f, head.y - bo.value * 1.7f), p - 1f)
        val wobble = if (p <= 1f) kotlin.math.sin(q * 3f * Math.PI.toFloat()) * bo.value * 0.18f * (1f - q) else kotlin.math.sin(q * 3f * Math.PI.toFloat()) * bo.value * 0.18f
        val bs = bo * 0.34f
        // Resting on his head, the wings beat slowly; flying, fast.
        Butterfly(bs, if (p == 1f) wings * 0.3f else wings, Modifier.offset(
            x = (from.x + (to.x - from.x) * q).dp - bs / 2,
            y = (from.y + (to.y - from.y) * q + wobble).dp - bs / 2,
        ))
    }
    if (doing == Doing.WATER) WateringCan(
        bo * 0.72f, facing, drip,
        Modifier.offset(x = width * x.value + (if (facing < 0) -bo * 0.95f else bo * 0.23f), y = width * y.value - bo * 0.72f),
    )
    // The plants nearer than he stands, drawn again over him: he walks behind them, not over them.
    if (shown.isNotEmpty()) {
        val units = remember(shown) { islandUnits(shown) }
        androidx.compose.foundation.Canvas(Modifier.size(width, width * ISLAND_HEIGHT)) { drawPlantsInFront(shown, spots, units, y.value + 0.01f) }
    }
    AnimatedVisibility(
        said != null,
        Modifier.offset(x = (width * x.value - 90.dp).coerceIn(0.dp, (width - 180.dp).coerceAtLeast(0.dp)), y = width * y.value - bo - 46.dp),
        enter = fadeIn() + scaleIn(initialScale = 0.85f), exit = fadeOut(),
    ) {
        Text(
            said.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Brand.Ink, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 180.dp).shadow(4.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Brand.Sage)
                .padding(horizontal = 10.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Bo's line about today's island, when tapped: what's there, the season, a seed's own. */
internal fun islandLine(plants: List<Plant>, tap: Int, date: LocalDate = LocalDate.now()): String {
    if (plants.isEmpty()) return listOf(
        tr("Shall we plant something?", "Ültessünk valamit?"),
        tr("I kept a spot by the sign.", "Foglaltam helyet a tábla mellett."),
        seasonLine(Season.of(date)),
    )[tap % 3]
    val grown = plants.count { it.grown }
    return listOf(
        if (grown == 0) tr("The next one will grow. I'm sure.", "A következő kinő. Biztos vagyok benne.")
        else tr("$grown grown today!", "Ma már $grown nőtt ki!"),
        speciesLine(plants[tap % plants.size].species),
        seasonLine(Season.of(date)),
        if (plants.any { !it.grown }) tr("I like the wilted one too.", "Az elhervadtat is szeretem.") else tr("I watered them all.", "Mindet megöntöztem."),
    )[tap % 4]
}

/** A small butterfly seen from the front, its wings beating ([flap] going round 0..1). */
@Composable
internal fun Butterfly(size: Dp, flap: Float, modifier: Modifier = Modifier) = androidx.compose.foundation.Canvas(modifier.size(size)) {
    val w = this.size.width
    val c = center
    // The wings close toward the body and open again.
    val open = 0.3f + 0.7f * kotlin.math.abs(kotlin.math.cos(flap * Math.PI.toFloat()))
    withTransform({ scale(open, 1f, c) }) {
        for (side in listOf(-1f, 1f)) {
            val upper = Offset(if (side < 0) c.x - w * 0.47f else c.x + w * 0.03f, c.y - w * 0.4f)
            drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFFFD27A), Color(0xFFF08A3E)), upper + Offset(w * 0.22f, w * 0.22f), w * 0.3f), upper, Size(w * 0.44f, w * 0.44f))
            val lower = Offset(if (side < 0) c.x - w * 0.36f else c.x + w * 0.05f, c.y - w * 0.02f)
            drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFFFE0A0), Color(0xFFE2703A)), lower + Offset(w * 0.15f, w * 0.15f), w * 0.22f), lower, Size(w * 0.31f, w * 0.31f))
            drawCircle(Color(0xFF3A2A1E), w * 0.04f, upper + Offset(w * 0.22f, w * 0.18f))
        }
    }
    drawLine(Color(0xFF3A2A1E), c + Offset(0f, -w * 0.3f), c + Offset(0f, w * 0.28f), w * 0.08f, androidx.compose.ui.graphics.StrokeCap.Round)
    for (side in listOf(-1f, 1f)) drawLine(Color(0xFF3A2A1E), c + Offset(0f, -w * 0.28f), c + Offset(side * w * 0.12f, -w * 0.46f), w * 0.03f, androidx.compose.ui.graphics.StrokeCap.Round)
}
