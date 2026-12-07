package app.tend.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tend.core.Bloom
import app.tend.core.Plant
import app.tend.core.Species
import app.tend.core.Tasks
import app.tend.core.tr

/**
 * From outside the app (the widget, the quick settings tile, a notification, a friend planting): the
 * home card's picker in a sheet (what will grow, how long on the 5-minute slider, the seed beside
 * Start). Shown only then. [with] names a friend planting now.
 */
@Composable
fun QuickPlantSheet(
    seeds: List<Species>, chosen: Species, minutes: Int, with: String?,
    onStart: (Species, Int) -> Unit, onDismiss: () -> Unit,
    /** The friend's companion, and the minutes they have left, when they're planting now. */
    withCompanion: String? = null, withLeft: Int? = null,
    /** You're calling them: they're told once yours has started. */
    calling: Boolean = false,
) = PopupSheet(onDismiss = onDismiss) {
    var sp by remember { mutableStateOf(if (chosen in seeds) chosen else seeds.firstOrNull() ?: Species.DAISY) }
    var m by remember { mutableIntStateOf(Tasks.clampTimer(minutes)) }
    // Planting with someone: who, on a soft green card, and what that means for the time.
    if (with != null) Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brand.Leaf).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Face(withCompanion ?: "BO", 48)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tr("Planting with $with", "Együtt ültetsz vele: $with"), style = MaterialTheme.typography.titleMedium, color = Brand.Moss)
            Text(
                when {
                    withLeft != null -> tr("$with has $withLeft min to go: yours starts at about the same, so you finish together.", "$with még $withLeft percig ültet: a tiéd is nagyjából ennyire indul, hogy együtt nőjetek ki.")
                    calling -> tr("$with gets a call once yours has started.", "$with akkor kap hívást, amikor a tiéd elindult.")
                    else -> tr("Planting at the same time,", "Ha egyszerre ültettek,")
                } + tr(" a twinflower grows for both of you, with extra coins.", " mindkettőtöknél ikervirág is nő, plusz érmével.").let { if (withLeft != null || calling) tr(" Together: a twinflower and extra coins for both.", " Együtt: ikervirág és plusz érme mindkettőtöknek.") else it },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    PlantCard(seeds, sp, { sp = it }, null, m, { m = it }, flat = true) { onStart(sp, m) }
}

/**
 * What happened since you last looked: the plant that grew (light and sparkles, the coins), or the one
 * that wilted (gently, and it can be tried again). [more] counts others that ended meanwhile.
 */
@Composable
fun PlantNewsSheet(
    plant: Plant, more: Int, onAgain: () -> Unit, onDismiss: () -> Unit, avatar: app.tend.core.Avatar = app.tend.core.Avatar.BO,
    /** Friends who planted at the same time: a twinflower grew too, and a bonus came. */
    together: Set<String>? = null,
) = PopupSheet(onDismiss = onDismiss, centered = true) {
    val bloom = Bloom.of(plant.minutes)
    Box(Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(20.dp)).background(
        Brush.verticalGradient(if (plant.grown) listOf(Color(0xFFFFF4D6), Color(0xFFE8F4E2)) else listOf(Color(0xFFEDE8E0), Color(0xFFE6E2DA))),
    ), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxHeight(0.96f).aspectRatio(1f).clearAndSetSemantics { contentDescription = "${plant.species.title}, ${bloom.title.lowercase()}" }) {
            if (plant.grown) {
                // A glow behind it, and sparkles round it.
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0B0).copy(alpha = 0.9f), Color.Transparent), center.copy(y = size.height * 0.5f), size.width * 0.5f), size.width * 0.5f, center.copy(y = size.height * 0.5f))
                for (i in 0 until 7) {
                    val a = i * 0.9f + 0.4f
                    val p = Offset(size.width * (0.5f + 0.42f * kotlin.math.cos(a)), size.height * (0.42f + 0.34f * kotlin.math.sin(a)))
                    val r = size.width * (0.018f + (i % 3) * 0.008f)
                    drawPath(Path().apply {
                        moveTo(p.x, p.y - r); quadraticTo(p.x, p.y, p.x + r, p.y); quadraticTo(p.x, p.y, p.x, p.y + r); quadraticTo(p.x, p.y, p.x - r, p.y); quadraticTo(p.x, p.y, p.x, p.y - r); close()
                    }, Color(0xFFF2B51E))
                }
            }
            plantOnIsland(plant.species, bloom.size, size.width, size.height, (plant.start % 1000).toInt(), grown = plant.grown)
        }
        // Bo beside it: hopping for joy, or leaning in, kind about it.
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "joy")
        val joy by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(520), androidx.compose.animation.core.RepeatMode.Reverse), label = "joy")
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 10.dp).graphicsLayer {
            if (plant.grown) translationY = -10.dp.toPx() * joy else rotationZ = -6f
        }) { CharacterView(avatar, app.tend.core.Mood.HAPPY, 58.dp) }
    }
    val name = plant.species.the.replaceFirstChar { it.uppercase() }
    Text(
        if (plant.grown) tr("$name grew!", "$name kinőtt!") else tr("$name wilted", "$name elhervadt"),
        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    Text(
        if (plant.grown) tr("${bloom.title} · ${lengthText(plant.minutes)} with the phone down.", "${bloom.title} · ${lengthText(plant.minutes)} telefon nélkül.")
        else tr("It stopped before its time was up. It happens: it stays in the garden, and the next one can grow.", "Nem telt le az ideje. Előfordul: a kertben marad, a következő kinőhet."),
        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    if (plant.grown) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CoinIcon(16.dp); Spacer(Modifier.width(5.dp))
        Text(tr("+${bloom.coins} coins", "+${bloom.coins} érme"), style = MaterialTheme.typography.titleSmall, color = Brand.Moss)
    }
    if (together != null && plant.grown) Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFF4B6C8).copy(alpha = 0.22f)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpeciesIcon(Species.TWINFLOWER, 40.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            tr("A twinflower grew too: you planted with ${together.joinToString()}. +${app.tend.core.Garden.togetherBonus(plant)} coins", "Ikervirág is nőtt: ${together.joinToString()} veled ültetett. +${app.tend.core.Garden.togetherBonus(plant)} érme"),
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
        )
    }
    if (more > 0) Text(
        tr("And $more more ended while you were away: see the garden.", "Amíg nem voltál itt, még $more ért véget: nézd meg a kertben."),
        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(if (plant.grown) tr("Plant again", "Még egyet") else tr("Not now", "Most nem"), if (plant.grown) onAgain else onDismiss, modifier = Modifier.weight(1f))
        PrimaryButton(if (plant.grown) tr("Lovely", "Szuper") else tr("Plant again", "Újra"), if (plant.grown) onDismiss else onAgain, modifier = Modifier.weight(1f))
    }
}
