package app.tend.ui

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Icon
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tend.core.InsightsOf
import app.tend.core.Plant
import app.tend.core.tr
import app.tend.monitor.DayLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * One day's details, under its island on the stats page: how long on the phone and with it down, the
 * day as a strip from midnight to midnight (a tap opens the day to the minute, [onInOrder]), and every app
 * used 5 minutes or more as small tiles (a tap marks its stretches on the strip). Kept for a month (see [DayLog]).
 */
@Composable
fun DayDetails(date: LocalDate, plants: List<Plant>, onInOrder: () -> Unit, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.m)) {
    val context = LocalContext.current
    val uses by produceState<List<DayLog.Use>?>(null, date) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DayLog.uses(context, date) }
    }
    val today = LocalDate.now()
    val dayPlants = remember(plants, date) { app.tend.core.Garden.between(plants, date, date).filter { !it.species.together }.sortedBy { it.start } }
    val apps = remember(uses) { AppNames(context) }
    // An app tapped in the list: its stretches stand out on the strip.
    var marked by androidx.compose.runtime.saveable.rememberSaveable(date) { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val list = uses
    // The six apps used most, most first; each its colour (the same on the strip).
    val used = remember(list) { list.orEmpty().groupBy { it.pkg }.mapValues { (_, u) -> u.sumOf { it.millis } }.entries.filter { it.value >= 60_000L }.sortedByDescending { it.value }.take(6) }
    val palette = listOf(Color(0xFFE76649), Color(0xFF8EC4E8), Color(0xFFF6B84B), Color(0xFFB9A3E0), Color(0xFFE995B5), Color(0xFF7FC9B5), Color(0xFFD9A066))
    val colorOf = used.mapIndexed { i, e -> e.key to palette[i % palette.size] }.toMap()
    // The apps' names and icons are looked up off the main thread (no stutter as the day slides in).
    val named by produceState(false, used) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { used.forEach { apps.label(it.key); apps.icon(it.key) } }
        value = true
    }
    val onPhone = list?.sumOf { it.millis }?.let { (it / 60_000).toInt() }
    val down = app.tend.core.Garden.summary(dayPlants).minutes
    if (list != null && list.isEmpty() && dayPlants.isEmpty()) Text(
        if (date >= today.minusDays(DayLog.KEEP_DAYS.toLong())) tr("Nothing to show for this day: tend didn't see the phone's use then (usage access was off, or it was before tend kept days).", "Erről a napról nincs mit mutatni: a tend akkor nem látta a telefon használatát (nem volt használati hozzáférés, vagy ez még a napok őrzése előtt volt).")
        else tr("Days are kept for a month; this one's details are gone. Its total stays in the week's chart.", "A napokat egy hónapig őrizzük; ennek a részletei már nincsenek meg. Az összesítése a heti grafikonon megmaradt."),
        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
    else if (list != null) {
        DayStrip(date, list, dayPlants, colorOf, marked, onInOrder)
        // The six apps used most, as six cards (3 and 3) that fill what's left of the screen: each its icon,
        // name and time, on a soft wash of its colour (the same as on the strip). A tap marks it above.
        if (used.isNotEmpty()) Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label(tr("USED MOST", "LEGTÖBBET HASZNÁLT"))
            val six = used.map { it.key to it.value } + List(6 - used.size) { null }
            six.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { item ->
                        if (item == null) Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(Brand.Card.copy(alpha = 0.45f)))
                        else {
                            val (pkg, ms) = item
                            val on = marked == pkg
                            val c = colorOf.getValue(pkg)
                            androidx.compose.foundation.layout.BoxWithConstraints(
                                Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(18.dp))
                                    .background(Brand.Card).background(c.copy(alpha = if (on) 0.26f else 0.1f))
                                    .border(1.5.dp, if (on) c else Color.Transparent, RoundedCornerShape(18.dp))
                                    .tappable(label = tr("Mark it on the day", "Kiemelés a napon")) { marked = if (on) null else pkg }
                                    .clearAndSetSemantics { contentDescription = (if (named) apps.label(pkg) + ", " else "") + InsightsOf.hours((ms / 60_000).toInt()); selected = on }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val name = if (named) apps.label(pkg) else ""
                                val time = InsightsOf.hours((ms / 60_000).toInt())
                                // Tall enough: the icon over the name and time; else side by side.
                                if (maxHeight >= 80.dp) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    AppIcon(if (named) apps.icon(pkg) else null, 32.dp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(name, style = MaterialTheme.typography.labelMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                    Text(time, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                                } else Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(if (named) apps.icon(pkg) else null, 26.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Column {
                                        Text(name, style = MaterialTheme.typography.labelMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(time, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The day in order, as a page of its own: each app from when to when, and each plant. */
@Composable
fun DayInOrderPage(date: LocalDate, plants: List<Plant>, onBack: () -> Unit) {
    val context = LocalContext.current
    val uses by produceState<List<DayLog.Use>?>(null, date) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DayLog.uses(context, date) }
    }
    val dayPlants = remember(plants, date) { app.tend.core.Garden.between(plants, date, date).filter { !it.species.together }.sortedBy { it.start } }
    val apps = remember(uses) { AppNames(context) }
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Brand.Sage).padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs).height(64.dp)) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(Space.m))
            Column {
                Text(tr("The day in order", "A nap menete"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                Text(dayTitle(date, LocalDate.now()), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            InOrder(uses.orEmpty(), dayPlants, apps, ZoneId.systemDefault())
        }
    }
}

/** Minutes short, for a small tile: "45p", "1ó 20p". */
private fun short(m: Int): String = if (m < 60) tr("${m}m", "${m}p") else tr("${m / 60}h ${m % 60}m", "${m / 60}ó ${m % 60}p")

private fun dayTitle(date: LocalDate, today: LocalDate): String =
    (if (date == today) tr("Today", "Ma") + " · " else "") + date.format(DateTimeFormatter.ofPattern(tr("MMMM d", "MMMM d."), app.tend.core.Lang.locale))

/** The day in order: each app stretch of a minute or more, and each plant; the short glances counted at the end. */
@Composable
private fun InOrder(list: List<DayLog.Use>, dayPlants: List<Plant>, apps: AppNames, zone: ZoneId) {
        val fmt = DateTimeFormatter.ofPattern("H:mm")
        fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().format(fmt)
        val rows = (list.filter { it.millis >= 60_000L }.map { Triple(it.start, it as Any, it.end) } +
            dayPlants.map { Triple(it.start, it as Any, it.start + it.minutes * 60_000L) }).sortedBy { it.first }
        Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(horizontal = 14.dp, vertical = 6.dp)) {
            if (rows.isEmpty()) Text(tr("Only short glances today.", "Ma csak rövid pillantások."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(vertical = 12.dp))
            rows.forEachIndexed { i, (start, what, end) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Sage))
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text("${at(start)}–${at(end)}", style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.width(88.dp))
                    when (what) {
                        is DayLog.Use -> {
                            AppIcon(apps.icon(what.pkg), 28.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(apps.label(what.pkg), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(InsightsOf.hours((what.millis / 60_000).toInt()), style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                        }
                        is Plant -> {
                            SpeciesIcon(what.species, 28.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (what.grown) tr("${what.species.title} grew", "${what.species.title} nőtt") else tr("Phone down", "Telefon le"),
                                style = MaterialTheme.typography.bodyLarge, color = Brand.Moss, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                            )
                            Text(InsightsOf.hours(what.minutes), style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
                        }
                    }
                }
            }
            val glances = list.count { it.millis < 60_000L }
            if (glances > 0) Text(
                tr("and $glances short glance${if (glances == 1) "" else "s"} (under a minute)", "és még $glances rövid pillantás (egy percnél rövidebb)"),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(vertical = 10.dp),
            )
        }
}

/** The day from midnight to midnight: each app stretch in its colour (others grey), plants in green. */
@Composable
private fun DayStrip(date: LocalDate, uses: List<DayLog.Use>, plants: List<Plant>, colorOf: Map<String, Color>, marked: String? = null, onOpen: () -> Unit) = Column(
    Modifier.fillMaxWidth().surface(radius = 20.dp).tappable(label = tr("The day in order, to the minute", "A nap menete, percre pontosan"), onClick = onOpen).padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
) {
    val zone = ZoneId.systemDefault()
    val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val span = 86_400_000f
    Canvas(Modifier.fillMaxWidth().height(34.dp).clearAndSetSemantics { contentDescription = tr("The day, hour by hour", "A nap, óráról órára") }) {
        // The track sits in the middle; a marked app's stretches stand taller above and below it.
        val lift = 5.dp.toPx()
        val top = lift; val h = size.height - 2 * lift
        drawRoundRect(Brand.Mint.copy(alpha = 0.16f), Offset(0f, top), Size(size.width, h), CornerRadius(8.dp.toPx()))
        fun x(t: Long) = size.width * ((t - from) / span).coerceIn(0f, 1f)
        fun bar(s: Long, e: Long, c: Color) = drawRect(c, Offset(x(s), top), Size((x(e) - x(s)).coerceAtLeast(1.5f), h))
        plants.forEach { bar(it.start, it.start + it.minutes * 60_000L, if (it.grown) Brand.Moss else Brand.Moss.copy(alpha = 0.35f)) }
        uses.forEach { u -> bar(u.start, u.end, colorOf[u.pkg] ?: Brand.Muted.copy(alpha = 0.6f)) }
        // Every six hours, a thin tick.
        for (k in 1..3) drawLine(Brand.Card, Offset(size.width * k / 4f, top), Offset(size.width * k / 4f, top + h), 1.dp.toPx())
        // The marked app: the same stretches, taller and outlined; the others stay as they are.
        if (marked != null) uses.filter { it.pkg == marked }.forEach { u ->
            val c = colorOf[u.pkg] ?: Brand.Moss
            val w = (x(u.end) - x(u.start)).coerceAtLeast(3.dp.toPx())
            drawRoundRect(c, Offset(x(u.start), 0f), Size(w, size.height), CornerRadius(3.dp.toPx()))
            drawRoundRect(Brand.Ink.copy(alpha = 0.55f), Offset(x(u.start), 0f), Size(w, size.height), CornerRadius(3.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("0", "6", "12", "18").forEachIndexed { i, t ->
            Text(t, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = if (i == 0) TextAlign.Start else TextAlign.Center, modifier = Modifier.weight(1f))
        }
        // A tap opens the day to the minute: said small, at the end.
        Text(tr("to the minute", "percre pontosan"), style = MaterialTheme.typography.labelMedium, color = Brand.Moss)
        Icon(TendIcons.vector("chevron"), null, tint = Brand.Moss, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() })

@Composable
private fun Fact(title: String, value: String, modifier: Modifier) = Column(
    modifier.surface(radius = 16.dp).padding(vertical = 10.dp).semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(value, style = MaterialTheme.typography.titleMedium, color = Brand.Moss, maxLines = 1)
    Text(title, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
}

@Composable
private fun AppIcon(icon: ImageBitmap?, size: androidx.compose.ui.unit.Dp = 36.dp) =
    if (icon != null) Image(icon, null, Modifier.size(size).clip(RoundedCornerShape(size / 4)))
    else Box(Modifier.size(size).clip(CircleShape).background(Brand.Leaf))

/** Apps' names and icons, looked up once each. */
private class AppNames(private val context: android.content.Context) {
    private val labels = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val icons = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<ImageBitmap>>()
    fun label(pkg: String) = labels.getOrPut(pkg) {
        runCatching { context.packageManager.getApplicationInfo(pkg, 0).loadLabel(context.packageManager).toString() }.getOrDefault(
            // An app gone since: the telling part of its name ("com.instagram.android" → "Instagram").
            pkg.split('.').filter { it !in setOf("com", "org", "net", "android", "app", "apps", "mobile", "google") }.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: pkg,
        )
    }
    fun icon(pkg: String): ImageBitmap? = icons.getOrPut(pkg) {
        java.util.Optional.ofNullable(runCatching {
            val d = context.packageManager.getApplicationIcon(pkg)
            android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, 96, 96); d.draw(android.graphics.Canvas(b)) }.asImageBitmap()
        }.getOrNull())
    }.orElse(null)
}
