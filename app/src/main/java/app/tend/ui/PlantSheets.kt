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

/** The lengths offered in the quick picker: where each bloom begins (15 minutes for the smallest). */
internal fun quickLengths(): List<Int> = Bloom.entries.map { maxOf(it.from, Tasks.TIMER_MIN) }

/**
 * From outside the app (the widget, the quick settings tile, a notification, a friend planting): what
 * to plant and for how long, both in one tap each, and Start. Shown only then; the home screen has its
 * own card. [with] names a friend planting now.
 */
@Composable
fun QuickPlantSheet(
    seeds: List<Species>, chosen: Species, minutes: Int, with: String?,
    onStart: (Species, Int) -> Unit, onDismiss: () -> Unit,
) = PopupSheet(onDismiss = onDismiss) {
    var sp by remember { mutableStateOf(if (chosen in seeds) chosen else seeds.firstOrNull() ?: Species.DAISY) }
    val lengths = quickLengths()
    var m by remember { mutableIntStateOf(lengths.minBy { kotlin.math.abs(it - minutes) }) }
    val bloom = Bloom.of(m)
    Text(with?.let { tr("Plant with $it", "Ültess vele: $it") } ?: tr("Put the phone down", "Tedd le a telefont"), style = MaterialTheme.typography.headlineSmall)
    // What will grow, as it will look.
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(104.dp).clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF233A2E), Color(0xFF1A2A21)) else listOf(Color(0xFFE6F3FA), Color(0xFFF1F8EC)))),
        ) {
            Crossfade(bloom to sp, label = "quick") { (b, s) ->
                Canvas(Modifier.aspectRatio(1f).clearAndSetSemantics { contentDescription = "${s.title}, ${b.title.lowercase()}" }) { plantOnIsland(s, b.size, size.width, size.height, 3) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(lengthText(m), style = MaterialTheme.typography.headlineMedium, color = Brand.Moss)
            Text("${sp.title} · ${bloom.title.lowercase()}", style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinIcon(14.dp); Spacer(Modifier.width(5.dp))
                Text(tr("+${bloom.coins} coins if it grows", "+${bloom.coins} érme, ha kinő"), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    // How long: one tap, each length where a finer bloom begins.
    Text(tr("How long", "Mennyi ideig"), style = MaterialTheme.typography.labelSmall)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        lengths.forEach { l ->
            val on = l == m
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) Brand.Moss else Brand.Mint.copy(alpha = 0.18f))
                    .semantics { selected = on }
                    .tappable(role = Role.RadioButton, label = lengthText(l)) { m = l }.padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(shortLength(l), style = MaterialTheme.typography.titleSmall, color = if (on) Brand.OnMoss else Brand.Moss, maxLines = 1)
                Text(Bloom.of(l).title.lowercase(), style = MaterialTheme.typography.labelSmall, color = if (on) Brand.OnMoss.copy(alpha = 0.85f) else Brand.Ink.copy(alpha = 0.6f), maxLines = 1)
            }
        }
    }
    // What: the seeds you have, side by side.
    if (seeds.size > 1) {
        Text(tr("What", "Mit"), style = MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            seeds.forEach { s ->
                val on = s == sp
                Column(
                    Modifier.width(76.dp).semantics { selected = on }.tappable(role = Role.RadioButton, label = s.title) { sp = s },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SpeciesIcon(s, 52.dp, Modifier.border(if (on) 3.dp else 0.dp, if (on) Brand.Moss else Color.Transparent, CircleShape))
                    Text(s.title, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = if (on) Brand.Moss else Brand.Ink, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
    }
    Spacer(Modifier.height(2.dp))
    PrimaryButton(tr("Start · ${lengthText(m)}", "Indítás · ${lengthText(m)}"), { onStart(sp, m) })
}

private fun shortLength(m: Int) = when {
    m < 60 -> tr("$m m", "$m p")
    m % 60 == 0 -> tr("${m / 60} h", "${m / 60} ó")
    else -> tr("${m / 60}h ${m % 60}", "${m / 60} ó ${m % 60}")
}

/**
 * What happened since you last looked: the plant that grew (light and sparkles, the coins), or the one
 * that wilted (gently, and it can be tried again). [more] counts others that ended meanwhile.
 */
@Composable
fun PlantNewsSheet(plant: Plant, more: Int, onAgain: () -> Unit, onDismiss: () -> Unit) = PopupSheet(onDismiss = onDismiss, centered = true) {
    val bloom = Bloom.of(plant.minutes)
    Box(Modifier.fillMaxWidth().aspectRatio(1.35f).clip(RoundedCornerShape(24.dp)).background(
        Brush.verticalGradient(if (plant.grown) listOf(Color(0xFFFFF4D6), Color(0xFFE8F4E2)) else listOf(Color(0xFFEDE8E0), Color(0xFFE6E2DA))),
    ), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth(0.72f).aspectRatio(1f).clearAndSetSemantics { contentDescription = "${plant.species.title}, ${bloom.title.lowercase()}" }) {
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
    }
    val name = plant.species.the.replaceFirstChar { it.uppercase() }
    Text(
        if (plant.grown) tr("$name grew!", "$name kinőtt!") else tr("$name wilted", "$name elhervadt"),
        style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    Text(
        if (plant.grown) tr("${bloom.title} · ${lengthText(plant.minutes)} with the phone down.", "${bloom.title} · ${lengthText(plant.minutes)} telefon nélkül.")
        else tr("It stopped before its time was up. It happens: it stays in the garden, and the next one can grow.", "Nem telt le az ideje. Előfordul: a kertben marad, a következő kinőhet."),
        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    if (plant.grown) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CoinIcon(20.dp); Spacer(Modifier.width(6.dp))
        Text(tr("+${bloom.coins} coins", "+${bloom.coins} érme"), style = MaterialTheme.typography.titleMedium, color = Brand.Moss)
    }
    if (more > 0) Text(
        tr("And $more more ended while you were away: see the garden.", "Amíg nem voltál itt, még $more ért véget: nézd meg a kertben."),
        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    PrimaryButton(if (plant.grown) tr("Lovely", "Szuper") else tr("Plant again", "Ültetek újat"), if (plant.grown) onDismiss else onAgain)
    SecondaryButton(if (plant.grown) tr("Plant another", "Ültetek még egyet") else tr("Not now", "Most nem"), if (plant.grown) onAgain else onDismiss)
}
