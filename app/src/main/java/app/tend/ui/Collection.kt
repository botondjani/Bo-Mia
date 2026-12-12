package app.tend.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tend.core.Collected
import app.tend.core.InsightsOf
import app.tend.core.Plant
import app.tend.core.Species
import app.tend.core.Streak
import app.tend.core.line
import app.tend.core.tr
import java.time.LocalDate

/**
 * Every kind of plant in one place: the ones that grew in your garden (how often, the finest), and
 * the ones still to find as silhouettes, with how to get them. A tap opens one.
 */
@Composable
fun CollectionScreen(plants: List<Plant>, seeds: Set<Species>, onShop: (Species) -> Unit, coins: Int = 0, onSettings: () -> Unit = {}, onBack: () -> Unit) {
    val today = LocalDate.now()
    val all = remember(plants) { Collected.of(plants) }
    val found = Species.entries.filter { all.getValue(it).found }.sortedByDescending { all.getValue(it).grown }
    val missing = Species.entries.filter { !all.getValue(it).found }
    val streak = remember(plants) { Streak.current(plants, today) }
    val best = remember(plants) { Streak.best(plants) }
    var open by rememberSaveable { mutableStateOf<Species?>(null) }
    // A kind opens out of its tile, and closes back into it.
    val origins = rememberOrigins()

    // Like every page: what fits doesn't scroll, it only gives a little when pulled.
    BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
        val screenH = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = Space.xl).heightIn(min = screenH),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs).height(64.dp)) {
                IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
                Spacer(Modifier.width(Space.m))
                Text(tr("Collection", "Gyűjtemény"), style = MaterialTheme.typography.headlineMedium, maxLines = 1, modifier = Modifier.weight(1f).semantics { heading() })
                // As on every page: the coins (back to the shop the collection belongs to) and the gear.
                CoinPill(coins, Modifier.height(40.dp).clip(RoundedCornerShape(50)).tappable(label = tr("Back to the shop", "Vissza a boltba"), onClick = onBack))
                Spacer(Modifier.width(8.dp))
                IconButtonSoft(TendIcons.vector("gear"), tr("Settings", "Beállítások"), onSettings, Modifier.pageOrigin("settings"))
            }
            Hero(found.size, Species.entries.size, found.take(3), streak, best, plants.count { it.grown && !it.species.together })
            if (found.isNotEmpty()) {
                Label(tr("IN YOUR GARDEN · ${found.size}", "A KERTEDBEN · ${found.size}"))
                Grid(found) { sp, m -> Tile(sp, all.getValue(sp), sp in seeds, m.origin(origins, sp)) { open = sp } }
            }
            if (missing.isNotEmpty()) {
                Label(tr("STILL TO FIND · ${missing.size}", "MÉG HIÁNYZIK · ${missing.size}"))
                Grid(missing) { sp, m -> Tile(sp, all.getValue(sp), sp in seeds, m.origin(origins, sp)) { open = sp } }
            }
        }
        open?.let { sp ->
            ExpandFrom(origins, sp, onClosed = { open = null }) { _ ->
                Detail(all.getValue(sp), sp in seeds, sp.forSale(today), onShop = { open = null; onShop(sp) })
            }
        }
    }
}

/** How far the collection is: the count, a bar, the three most grown, and the days in a row. */
@Composable
private fun Hero(found: Int, total: Int, top: List<Species>, streak: Int, best: Int, grown: Int) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF1F3A2C), Color(0xFF16261D)) else listOf(Color(0xFFDDEFD6), Color(0xFFF1F8EC))))
        .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$found", style = MaterialTheme.typography.headlineLarge, color = Brand.Moss)
                Text(" / $total", style = MaterialTheme.typography.titleLarge, color = Brand.Muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            Text(tr("kinds have grown in your garden", "fajta nőtt már a kertedben"), style = MaterialTheme.typography.bodyMedium)
        }
        // The three grown most, overlapping a little.
        Box(Modifier.width(if (top.isEmpty()) 0.dp else (44 + 26 * (top.size - 1)).dp).height(44.dp)) {
            top.forEachIndexed { i, sp -> SpeciesIcon(sp, 44.dp, Modifier.padding(start = (26 * i).dp)) }
        }
    }
    // The bar: grown kinds out of all.
    Canvas(Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics { contentDescription = tr("$found of $total kinds", "$total fajtából $found") }) {
        drawRoundRect(Brand.Mint.copy(alpha = 0.3f), cornerRadius = CornerRadius(size.height / 2))
        drawRoundRect(Brush.horizontalGradient(listOf(Brand.Mint, Brand.Moss)), size = Size(size.width * found / total.coerceAtLeast(1), size.height), cornerRadius = CornerRadius(size.height / 2))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // No run yet: an invitation, not a zero.
        if (streak == 0) Stat("sprout", tr("Today", "Ma"), tr("start a run", "kezdj sorozatot"), Modifier.weight(1f))
        else Stat("sprout", tr("$streak day${if (streak == 1) "" else "s"}", "$streak nap"), tr("in a row", "sorozat"), Modifier.weight(1f))
        Stat("trophy", tr("$best day${if (best == 1) "" else "s"}", "$best nap"), tr("best run", "legjobb"), Modifier.weight(1f))
        Stat("check", "$grown", tr("plants grown", "növény"), Modifier.weight(1f))
    }
}

@Composable
private fun Stat(icon: String, value: String, caption: String, modifier: Modifier) = Column(
    modifier.clip(RoundedCornerShape(16.dp)).background(Brand.Card.copy(alpha = if (Brand.dark) 0.6f else 0.85f)).padding(horizontal = 10.dp, vertical = 8.dp)
        .semantics(mergeDescendants = true) {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TendIcons.Glyph(icon, 14.dp, tint = Brand.Moss)
        Spacer(Modifier.width(5.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = Brand.Moss, maxLines = 1)
    }
    Text(caption, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(top = 4.dp, start = 4.dp).semantics { heading() })

@Composable
private fun Grid(items: List<Species>, tile: @Composable (Species, Modifier) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    items.chunked(3).forEach { row ->
        // Tiles of a row as tall as the tallest (a two-line name).
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** One kind: its picture (a silhouette until it grew), its name, and how often or how to get it. */
@Composable
private fun Tile(sp: Species, c: Collected, owned: Boolean, modifier: Modifier, onOpen: () -> Unit) = Column(
    modifier.surface(radius = 20.dp).tappable(label = sp.title, onClick = onOpen).padding(vertical = 12.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    if (c.found) SpeciesIcon(sp, 52.dp) else Silhouette(sp, 52.dp)
    Text(sp.title, style = MaterialTheme.typography.labelLarge, color = if (c.found) Brand.Ink else Brand.Muted, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(
        // How many of this kind have grown so far, in all.
        if (c.found) tr("${c.grown} grown in all", "Összesen ${c.grown} nőtt") else howToGet(sp, owned, short = true),
        style = MaterialTheme.typography.bodySmall, color = if (c.found) Brand.Moss else Brand.Muted, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

/** How a kind still to find is got, in a few words. */
private fun howToGet(sp: Species, owned: Boolean, short: Boolean): String = when {
    sp.together -> if (short) tr("With a friend", "Barátokkal") else tr("Plant at the same time as a friend: it grows beside your plant.", "Ültess egyszerre egy barátoddal: a növényed mellett nő ki.")
    sp.gift && !owned -> if (short) tr("Invite a friend", "Hívj meg valakit") else tr("Only as a gift: bring a friend to tend, and you both get one to plant, splendid however long it grows. If it wilts, it's gone.", "Csak ajándékba jár: hívj meg egy barátot a tendbe, és mindketten kaptok egyet, ami bármeddig növesztitek, pompás lesz. Ha elhervad, elveszik.")
    sp.gift -> if (short) tr("Gift waiting", "Ajándék vár") else tr("A gift for a friend you brought: plant it whenever you like, it grows splendid. If it wilts, it's gone.", "Ajándék egy meghívott barátért: ültesd el, amikor szeretnéd, pompás lesz. Ha elhervad, elveszik.")
    owned -> if (short) tr("Seed's yours", "Megvan a magja") else tr("You have its seed: pick it the next time you plant.", "Megvan a magja: a következő ültetésnél válaszd ki.")
    sp.price == 0 -> tr("Free", "Ingyenes")
    sp.whenSold != null -> if (short) sp.whenSold!!.replaceFirstChar { it.uppercase() } else tr("Sold: ${sp.whenSold}, ${sp.price} coins.", "Kapható: ${sp.whenSold}, ${sp.price} érme.")
    else -> if (short) tr("${sp.price} coins", "${sp.price} érme") else tr("In the shop, for ${sp.price} coins.", "A boltban, ${sp.price} érméért.")
}

/** A kind not grown yet: its shape only, in the leaf colour. */
@Composable
private fun Silhouette(sp: Species, size: Dp) {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    val bmp = remember(sp, px) { PlantIcons.get(sp, px, shape = true) }
    androidx.compose.foundation.Image(bmp, tr("Not grown yet", "Még nem nőtt"), Modifier.size(size).clip(CircleShape).background(Brand.Leaf))
}

/** Everything drawn so far, as one flat shape. */
private fun DrawScope.shade() = drawRect(if (Brand.dark) Color(0xFF3A4A40) else Color(0xFFB9C9BD), blendMode = BlendMode.SrcAtop)

/** One kind up close: its finest bloom (or its shape), what it is, and what you've grown of it. */
@Composable
private fun Detail(c: Collected, owned: Boolean, forSale: Boolean, onShop: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    val sp = c.species
    Canvas(
        Modifier.fillMaxWidth(0.7f).aspectRatio(1f).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .clearAndSetSemantics { contentDescription = if (c.found) sp.title else tr("${sp.title}, not grown yet", "${sp.title}, még nem nőtt") },
    ) {
        plantOnIsland(sp, (c.finest ?: app.tend.core.Bloom.BUNCH).size, size.width, size.height, 3)
        if (!c.found) shade()
    }
    Text(sp.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(sp.line, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = TextAlign.Center)
    if (c.found) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Fact(tr("Grown", "Nőtt"), "×${c.grown}", Modifier.weight(1f))
            Fact(tr("In all", "Összesen"), InsightsOf.hours(c.minutes), Modifier.weight(1f))
            Fact(tr("Finest", "Legszebb"), c.finest?.title ?: "–", Modifier.weight(1f))
        }
        c.first?.let {
            Text(
                tr("First grew on ", "Először nőtt: ") + it.format(java.time.format.DateTimeFormatter.ofPattern(tr("MMMM d, yyyy", "yyyy. MMMM d."), app.tend.core.Lang.locale)),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
    } else {
        Text(howToGet(sp, owned, short = false), style = MaterialTheme.typography.bodyLarge, color = Brand.Moss, textAlign = TextAlign.Center)
        if (!owned && forSale && sp.price > 0) SecondaryButton(tr("See it in the shop", "Megnézem a boltban"), onShop)
    }
}

@Composable
private fun Fact(title: String, value: String, modifier: Modifier) = Column(
    modifier.surface(radius = 16.dp).padding(vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(value, style = MaterialTheme.typography.titleMedium, color = Brand.Moss, maxLines = 1)
    Text(title, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
}
