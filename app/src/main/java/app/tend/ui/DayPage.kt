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
 * One day's details, under its island on the stats page: the day as a wide strip over the hours it was
 * used (a tap opens the day to the minute, [onInOrder]), and the six apps used most as small cards (a tap
 * marks its stretches on the strip). Kept for a month (see [DayLog]).
 */
@Composable
fun DayDetails(date: LocalDate, plants: List<Plant>, onInOrder: () -> Unit, modifier: Modifier = Modifier, origins: Origins? = null) = Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.m)) {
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
        // The day takes what's left of the screen; the apps under it stay small.
        DayStrip(date, list, dayPlants, colorOf, marked, onInOrder, Modifier.weight(1f).then(if (origins != null) Modifier.origin(origins, "day") else Modifier))
        // The six apps used most, as six small cards (3 and 3): each its icon, name and time, on a soft
        // wash of its colour (the same as on the strip). A tap marks it above.
        if (used.isNotEmpty()) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label(tr("USED MOST", "LEGTÖBBET HASZNÁLT"))
            val six = used.map { it.key to it.value } + List(6 - used.size) { null }
            six.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().height(48.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { item ->
                        if (item == null) Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Brand.Card.copy(alpha = 0.45f)))
                        else {
                            val (pkg, ms) = item
                            val on = marked == pkg
                            val c = colorOf.getValue(pkg)
                            Row(
                                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                                    .background(Brand.Card).background(c.copy(alpha = if (on) 0.26f else 0.1f))
                                    .border(1.5.dp, if (on) c else Color.Transparent, RoundedCornerShape(14.dp))
                                    .tappable(label = tr("Mark it on the day", "Kiemelés a napon")) { marked = if (on) null else pkg }
                                    .clearAndSetSemantics { contentDescription = (if (named) apps.label(pkg) + ", " else "") + InsightsOf.hours((ms / 60_000).toInt()); selected = on }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(if (named) apps.icon(pkg) else null, 24.dp)
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(if (named) apps.label(pkg) else "", style = MaterialTheme.typography.labelMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(InsightsOf.hours((ms / 60_000).toInt()), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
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
    val apps = remember(date) { AppNames(context) }
    // The day and its apps' names and icons, all off the main thread: nothing stutters as the page opens.
    val uses by produceState<List<DayLog.Use>?>(null, date) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            DayLog.uses(context, date).also { l -> l.map { it.pkg }.distinct().forEach { apps.label(it); apps.icon(it) } }
        }
    }
    val dayPlants = remember(plants, date) { app.tend.core.Garden.between(plants, date, date).filter { !it.species.together }.sortedBy { it.start } }
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Brand.Sage).padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs).heightIn(min = 64.dp)) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(Space.m))
            Column {
                Text(tr("The day in order", "A nap menete"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                Text(dayTitle(date, LocalDate.now()), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            // The list comes once the page has opened (its data meanwhile, off the main thread): the
            // opening itself stays smooth.
            var opened by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(420); opened = true }
            androidx.compose.animation.AnimatedVisibility(opened && uses != null, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220))) {
                uses?.let { InOrder(it, dayPlants, apps, ZoneId.systemDefault()) }
            }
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
        val rows = (worthShowing(list, dayPlants).map { Triple(it.start, it as Any, it.end) } +
            dayPlants.map { Triple(it.start, it as Any, it.start + it.minutes * 60_000L) }).sortedBy { it.first }
        Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(horizontal = 14.dp, vertical = 6.dp)) {
            if (rows.isEmpty()) Text(tr("Only short glances today.", "Ma csak rövid pillantások."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(vertical = 12.dp))
            rows.forEachIndexed { i, (start, what, end) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Sage))
                val time = "${at(start)}–${at(end)}"
                // Beside the name, or over it where there's no room.
                if (!roomy()) Text(time, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    if (roomy()) Text(time, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.width(88.dp))
                    when (what) {
                        is DayLog.Use -> {
                            AppIcon(apps.icon(what.pkg), 28.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(apps.label(what.pkg), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(InsightsOf.hours((what.millis / 60_000).toInt()), style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                        }
                        // A plant, as quietly as an app: its name, and a soft word of how it went.
                        is Plant -> {
                            SpeciesIcon(what.species, 28.dp)
                            Spacer(Modifier.width(10.dp))
                            androidx.compose.foundation.layout.FlowRow(Modifier.weight(1f), itemVerticalAlignment = Alignment.CenterVertically) {
                                FitText(what.species.title + " ", MaterialTheme.typography.bodyLarge)
                                Text(if (what.grown) tr("· grew", "· kinőtt") else tr("· wilted", "· elhervadt"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                            }
                            Text(InsightsOf.hours(what.minutes), style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                        }
                    }
                }
            }
            val glances = list.size - worthShowing(list, dayPlants).size
            if (glances > 0) Text(
                tr("and $glances short glance${if (glances == 1) "" else "s"}", "és még $glances rövid pillantás"),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(vertical = 10.dp),
            )
        }
}

/**
 * The hours the phone was used that day, from the first use (or plant) to the last, so the day is drawn
 * wide: each app stretch in its colour (others grey), plants in green. Whole hours, a step of 1–6 hours
 * between the marks, at least two hours. A little use in the night (under [NIGHT_MIN] minutes before 6)
 * is left out, so it doesn't squeeze the day.
 */
internal fun stripHours(all: List<DayLog.Use>, plants: List<Plant>, dayStart: Long, dayEnd: Long): Triple<Int, Int, Int> {
    val hour = 3_600_000L
    val uses = nightLeftOut(worthShowing(all, plants), dayStart)
    val starts = uses.map { it.start } + plants.map { it.start }
    val ends = uses.map { it.end } + plants.map { it.start + it.minutes * 60_000L }
    if (starts.isEmpty()) return Triple(0, 24, 6)
    var from = (((starts.min() - dayStart) / hour).toInt()).coerceIn(0, 23)
    var to = ((((ends.max().coerceAtMost(dayEnd)) - dayStart + hour - 1) / hour).toInt()).coerceIn(from + 1, 24)
    if (to - from < 2) { to = minOf(24, from + 2); from = to - 2 }
    val step = listOf(1, 2, 3, 4, 6).first { (to - from + it - 1) / it <= 6 }
    from = from / step * step
    to = minOf(24, (to + step - 1) / step * step)
    return Triple(from, to, step)
}

private const val NIGHT_MIN = 15

/**
 * The stretches worth a place on the strip and in the list: a minute or more, and while a plant grew,
 * two minutes or more (a quick look then is no news). Shorter ones are only counted.
 */
internal fun worthShowing(uses: List<DayLog.Use>, plants: List<Plant>): List<DayLog.Use> = uses.filter { u ->
    val during = plants.any { p -> u.start < p.start + p.minutes * 60_000L && u.end > p.start }
    u.millis >= if (during) 120_000L else 60_000L
}

/** The day's uses, without the night's (before 6) when they add up to under [NIGHT_MIN] minutes. */
internal fun nightLeftOut(uses: List<DayLog.Use>, dayStart: Long): List<DayLog.Use> {
    val six = dayStart + 6 * 3_600_000L
    val night = uses.filter { it.start < six }
    return if (night.sumOf { minOf(it.end, six) - it.start } < NIGHT_MIN * 60_000L) uses.filter { it.start >= six } else uses
}

@Composable
private fun DayStrip(date: LocalDate, uses: List<DayLog.Use>, plants: List<Plant>, colorOf: Map<String, Color>, marked: String?, onOpen: () -> Unit, modifier: Modifier) = Column(
    modifier.fillMaxWidth().surface(radius = 20.dp).tappable(label = tr("The day in order, to the minute", "A nap menete, percre pontosan"), onClick = onOpen).padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
) {
    val zone = ZoneId.systemDefault()
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val (fromH, toH, step) = remember(uses, plants) { stripHours(uses, plants, dayStart, date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()) }
    val from = dayStart + fromH * 3_600_000L
    val to = dayStart + toH * 3_600_000L
    val span = (toH - fromH) * 3_600_000f
    // Only what falls in the hours shown.
    val shown = remember(uses, plants, fromH, toH) { worthShowing(uses, plants).filter { it.end > from && it.start < to } }
    // A small title; a tap opens the day to the minute, said small at the end.
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("THROUGH THE DAY", "A NAP MENETE"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f).semantics { heading() })
        Text(tr("to the minute", "percre pontosan"), style = MaterialTheme.typography.labelMedium, color = Brand.Moss)
        Icon(TendIcons.vector("chevron"), null, tint = Brand.Moss, modifier = Modifier.size(14.dp))
    }
    // The strip itself stays slim, in the middle of the card.
    Spacer(Modifier.weight(1f))
    Canvas(Modifier.fillMaxWidth().height(46.dp).clearAndSetSemantics { contentDescription = tr("The day, hour by hour", "A nap, óráról órára") }) {
        // The track sits in the middle; a marked app's stretches stand taller above and below it.
        val lift = 7.dp.toPx()
        val top = lift; val h = size.height - 2 * lift
        drawRoundRect(Brand.Mint.copy(alpha = 0.16f), Offset(0f, top), Size(size.width, h), CornerRadius(10.dp.toPx()))
        fun x(t: Long) = size.width * ((t - from) / span).coerceIn(0f, 1f)
        fun bar(s: Long, e: Long, c: Color) = drawRect(c, Offset(x(s), top), Size((x(e) - x(s)).coerceAtLeast(1.5f), h))
        // The plants stand out: full height, deep green (a wilted one paler), the apps inside the track.
        plants.forEach {
            val s = x(it.start); val w = (x(it.start + it.minutes * 60_000L) - s).coerceAtLeast(3.dp.toPx())
            drawRoundRect(if (it.grown) Brand.Moss else Brand.Moss.copy(alpha = 0.35f), Offset(s, 0f), Size(w, size.height), CornerRadius(4.dp.toPx()))
            if (it.grown && w > 10.dp.toPx()) drawCircle(Brand.Mint, 2.5.dp.toPx(), Offset(s + w / 2, size.height / 2))
        }
        shown.forEach { u -> bar(u.start, u.end, colorOf[u.pkg] ?: Brand.Muted.copy(alpha = 0.6f)) }
        // At each hour mark, a thin line.
        for (hh in fromH + step until toH step step) { val xx = size.width * (hh - fromH) / (toH - fromH); drawLine(Brand.Card, Offset(xx, top), Offset(xx, top + h), 1.dp.toPx()) }
        // The marked app: the same stretches, taller and outlined; the others stay as they are.
        if (marked != null) shown.filter { it.pkg == marked }.forEach { u ->
            val c = colorOf[u.pkg] ?: Brand.Moss
            val w = (x(u.end) - x(u.start)).coerceAtLeast(3.dp.toPx())
            drawRoundRect(c, Offset(x(u.start), 0f), Size(w, size.height), CornerRadius(3.dp.toPx()))
            drawRoundRect(Brand.Ink.copy(alpha = 0.55f), Offset(x(u.start), 0f), Size(w, size.height), CornerRadius(3.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        }
    }
    // The hours under their marks (the ends kept inside).
    val hours = (fromH..toH step step).toList()
    androidx.compose.ui.layout.Layout({ hours.forEach { Text("$it", style = MaterialTheme.typography.bodySmall, color = Brand.Muted) } }, Modifier.fillMaxWidth().padding(top = 4.dp)) { ms, c ->
        val ps = ms.map { it.measure(c.copy(minWidth = 0)) }
        val w = c.maxWidth
        layout(w, ps.maxOf { it.height }) {
            ps.forEachIndexed { i, p -> p.place((w * (hours[i] - fromH) / (toH - fromH) - p.width / 2).coerceIn(0, w - p.width), 0) }
        }
    }
    Spacer(Modifier.weight(1f))
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() })

@Composable
private fun Fact(title: String, value: String, modifier: Modifier) = Column(
    modifier.surface(radius = 16.dp).padding(vertical = 10.dp).semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    FitText(value, MaterialTheme.typography.titleMedium, color = Brand.Moss)
    FitText(title, MaterialTheme.typography.bodySmall, color = Brand.Muted)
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
