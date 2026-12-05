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
}

/** What Bo says about the season. */
internal fun seasonLine(s: Season): String = when (s) {
    Season.SPRING -> tr("Everything grows faster in spring.", "Tavasszal minden gyorsabban nő.")
    Season.SUMMER -> tr("Summer: the best time to sit in the grass.", "Nyáron a legjobb a fűben ülni.")
    Season.AUTUMN -> tr("Autumn slows everything down. Us too.", "Ősszel minden lelassul. Mi is.")
    Season.WINTER -> tr("Brr. Cold out, but it's growing.", "Brr. Hideg van, de ez nő.")
}

/**
 * A watering can, tipped toward [facing] (-1 left, 1 right), water drops falling from its rose: [phase]
 * (0 to 1, repeating) moves the drops.
 */
@Composable
internal fun WateringCan(size: Dp, facing: Float, phase: Float, modifier: Modifier = Modifier) = Canvas(modifier.size(size).graphicsLayer { scaleX = facing }) {
    val w = this.size.width
    rotate(28f, Offset(w * 0.45f, w * 0.5f)) {
        // The handle, then the body (painted tin, lit from the upper left), the spout and its rose.
        drawArc(Color(0xFF5E86A8), 200f, 140f, false, Offset(w * 0.22f, w * 0.18f), Size(w * 0.42f, w * 0.36f), style = Stroke(w * 0.06f, cap = StrokeCap.Round))
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFA9CDE6), Color(0xFF6F9CC2), Color(0xFF557FA6)), w * 0.2f, w * 0.66f), Offset(w * 0.2f, w * 0.34f), Size(w * 0.46f, w * 0.4f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
        drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.27f, w * 0.42f), Offset(w * 0.27f, w * 0.64f), w * 0.035f, StrokeCap.Round)
        drawLine(Color(0xFF557FA6), Offset(w * 0.24f, w * 0.68f), Offset(w * 0.04f, w * 0.4f), w * 0.06f, StrokeCap.Round)
        drawOval(Color(0xFF6F9CC2), Offset(w * 0.0f, w * 0.33f), Size(w * 0.1f, w * 0.14f))
    }
    // Drops, falling from the rose (it ends up at the lower left once tipped).
    for (i in 0 until 4) {
        val t = (phase + i * 0.25f) % 1f
        val p = Offset(w * (0.06f - t * 0.06f), w * (0.52f + t * 0.46f))
        drawCircle(Color(0xFF8CC8F0).copy(alpha = 1f - t * 0.6f), w * 0.035f, p)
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
    // Resting: by the sign (empty), or at the front, right of the middle.
    val rest = if (plants.isEmpty()) Offset(cx + rx * 0.3f, cy + ry * 0.35f) else Offset(cx + rx * 0.45f, cy + ry * 0.55f)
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

    val walking = doing == Doing.WALK
    Box(
        Modifier.offset(x = width * x.value - bo / 2, y = width * y.value - bo * 0.92f)
            .graphicsLayer {
                translationY = -bo.toPx() * (0.25f * hop.value + if (walking) 0.05f * kotlin.math.abs(kotlin.math.sin(step * Math.PI.toFloat())) else 0f)
                // Leaning in to smell it.
                rotationZ = if (doing == Doing.SNIFF) facing * 10f else 0f
            }
            .tappable(label = tr("Talk to ${avatar.displayName}", "Beszélgetés: ${avatar.displayName}")) {
                said = line()
                scope.launch { hop.animateTo(1f, tween(150)); hop.animateTo(0f, spring(dampingRatio = 0.4f)) }
            },
    ) {
        CharacterView(avatar, Mood.HAPPY, bo, Modifier.graphicsLayer { scaleX = if (facing < 0) 1f else -1f })
    }
    if (doing == Doing.WATER) WateringCan(
        bo * 0.62f, facing, drip,
        Modifier.offset(x = width * x.value + (if (facing < 0) -bo * 0.95f else bo * 0.33f), y = width * y.value - bo * 0.78f),
    )
    AnimatedVisibility(
        said != null,
        Modifier.offset(x = (width * x.value - 90.dp).coerceIn(0.dp, width - 180.dp), y = width * y.value - bo - 46.dp),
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
