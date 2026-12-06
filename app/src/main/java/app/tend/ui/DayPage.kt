package app.tend.ui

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
 * One day, as a page of its own (the tabs stay below): the day's garden on top, how long on the phone
 * and with it down, the day as a strip from midnight to midnight, every app used 5 minutes or more
 * (a tap marks its stretches on the strip), and the day in order behind a button; and sharing it.
 * Opened from today's garden on home (the garden comes forward and the rest swims in) or a day's bar in
 * the stats. Kept for a month (see [DayLog]).
 */
@Composable
fun DayPage(date: LocalDate, plants: List<Plant>, avatar: app.tend.core.Avatar, onBack: () -> Unit) {
    val context = LocalContext.current
    val uses by produceState<List<DayLog.Use>?>(null, date) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DayLog.uses(context, date) }
    }
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val dayAll = remember(plants, date) { app.tend.core.Garden.between(plants, date, date) }
    val dayPlants = remember(dayAll) { dayAll.filter { !it.species.together }.sortedBy { it.start } }
    val apps = remember(uses) { AppNames(context) }
    var inOrder by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // An app tapped in the list: its stretches stand out on the strip.
    var marked by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler { if (inOrder) inOrder = false else onBack() }
    val list = uses
    // Every app used 5 minutes or more, most first; each its colour (the same on the strip).
    val used = remember(list) { list.orEmpty().groupBy { it.pkg }.mapValues { (_, u) -> u.sumOf { it.millis } }.entries.filter { it.value >= 5 * 60_000L }.sortedByDescending { it.value } }
    val palette = listOf(Color(0xFFE76649), Color(0xFF8EC4E8), Color(0xFFF6B84B), Color(0xFFB9A3E0), Color(0xFFE995B5), Color(0xFF7FC9B5), Color(0xFFD9A066))
    val colorOf = used.mapIndexed { i, e -> e.key to palette[i % palette.size] }.toMap()
    val onPhone = list?.sumOf { it.millis }?.let { (it / 60_000).toInt() }
    val down = app.tend.core.Garden.summary(dayPlants).minutes

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
        val pageH = maxHeight
        val pageW = maxWidth
        if (inOrder) Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs).height(64.dp)) {
                IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza")) { inOrder = false }
                Spacer(Modifier.width(Space.m))
                Column {
                    Text(tr("The day in order", "A nap menete"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(dayTitle(date, today), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
                InOrder(list.orEmpty(), dayPlants, apps, zone)
            }
        } else Column(
            // Like every page: what fits doesn't scroll, it only gives a little when pulled.
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = Space.xs, bottom = Space.m).heightIn(min = pageH - Space.xs - Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            // The same header place as every page: back, the day, and sharing it.
            Row(Modifier.fillMaxWidth().height(64.dp).swimIn(fromLeft = true), verticalAlignment = Alignment.CenterVertically) {
                IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text(date.format(DateTimeFormatter.ofPattern(tr("MMMM d, yyyy", "yyyy. MMMM d."), app.tend.core.Lang.locale)), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        if (date == today) tr("Today", "Ma") else date.format(DateTimeFormatter.ofPattern("EEEE", app.tend.core.Lang.locale)).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.headlineMedium, maxLines = 1, modifier = Modifier.semantics { heading() },
                    )
                }
                if (dayAll.any { it.grown }) IconButtonSoft(TendIcons.vector("share"), tr("Share as a picture", "Megosztás képként")) {
                    ShareCard.share(
                        context, avatar, if (date == today) tr("My day's garden", "A mai kertem") else tr("My garden that day", "A kertem aznap"),
                        dayTitle(date, today), dayAll, date,
                        tr("${dayPlants.count { it.grown }} grown · ${InsightsOf.hours(down)} with the phone down", "${dayPlants.count { it.grown }} növény · ${InsightsOf.hours(down)} telefon nélkül"),
                        onPhone?.takeIf { list.isNotEmpty() }?.let { tr("On the phone ${InsightsOf.hours(it)}", "Telefonon ${InsightsOf.hours(it)}") },
                    )
                }
            }
            // The day's garden: the same as on home, come forward (it doesn't jump).
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF1F3A2C), Color(0xFF14241B)) else listOf(Color(0xFFDDEFD6), Color(0xFFF3F8EF))))
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { GardenBed(dayAll, Modifier.width(minOf(260.dp, pageW * 0.66f)).sharedGarden(date.toString()), date = date) }
            Row(Modifier.swimIn(fromLeft = false, delayMs = 40), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Fact(tr("on the phone", "telefonon"), onPhone?.takeIf { list.isNotEmpty() }?.let { InsightsOf.hours(it) } ?: "–", Modifier.weight(1f))
                Fact(tr("phone down", "telefon nélkül"), InsightsOf.hours(down), Modifier.weight(1f))
                Fact(tr("plants", "növény"), "${dayPlants.count { it.grown }}", Modifier.weight(1f))
            }
            if (list != null && list.isEmpty() && dayPlants.isEmpty()) Text(
                if (date >= today.minusDays(DayLog.KEEP_DAYS.toLong())) tr("Nothing to show for this day: tend didn't see the phone's use then (usage access was off, or it was before tend kept days).", "Erről a napról nincs mit mutatni: a tend akkor nem látta a telefon használatát (nem volt használati hozzáférés, vagy ez még a napok őrzése előtt volt).")
                else tr("Days are kept for a month; this one's details are gone. Its total stays in the chart.", "A napokat egy hónapig őrizzük; ennek a részletei már nincsenek meg. Az összesítése a grafikonon megmaradt."),
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.swimIn(fromLeft = true, delayMs = 80),
            )
            else if (list != null) {
                Box(Modifier.swimIn(fromLeft = true, delayMs = 80)) { DayStrip(date, list, dayPlants, colorOf, marked) }
                if (used.isNotEmpty()) Column(Modifier.swimIn(fromLeft = false, delayMs = 120), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label(tr("USED MOST", "LEGTÖBBET HASZNÁLT"))
                    Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        val most = used.first().value.toFloat()
                        used.forEach { (pkg, ms) ->
                            val on = marked == pkg
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                                    .background(if (on) colorOf.getValue(pkg).copy(alpha = 0.14f) else Color.Transparent)
                                    .tappable(label = tr("Show ${apps.label(pkg)} on the day", "${apps.label(pkg)} a napon")) { marked = if (on) null else pkg }
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(apps.icon(pkg), 32.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(apps.label(pkg), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Canvas(Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp)) {
                                        drawRoundRect(Brand.Mint.copy(alpha = 0.2f), cornerRadius = CornerRadius(size.height))
                                        drawRoundRect(colorOf.getValue(pkg), size = Size(size.width * ms / most, size.height), cornerRadius = CornerRadius(size.height))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(InsightsOf.hours((ms / 60_000).toInt()), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                            }
                        }
                    }
                }
                SecondaryButton(tr("The day in order", "A nap menete"), { inOrder = true }, modifier = Modifier.swimIn(fromLeft = true, delayMs = 160))
            }
        }
    }
}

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
private fun DayStrip(date: LocalDate, uses: List<DayLog.Use>, plants: List<Plant>, colorOf: Map<String, Color>, marked: String? = null) = Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp)) {
    val zone = ZoneId.systemDefault()
    val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val span = 86_400_000f
    Canvas(Modifier.fillMaxWidth().height(28.dp).clearAndSetSemantics { contentDescription = tr("The day, hour by hour", "A nap, óráról órára") }) {
        val r = CornerRadius(8.dp.toPx())
        drawRoundRect(Brand.Mint.copy(alpha = 0.16f), cornerRadius = r)
        fun bar(s: Long, e: Long, c: Color) {
            val x0 = size.width * ((s - from) / span).coerceIn(0f, 1f)
            val x1 = size.width * ((e - from) / span).coerceIn(0f, 1f)
            drawRect(c, Offset(x0, 0f), Size((x1 - x0).coerceAtLeast(1.5f), size.height))
        }
        // One app marked: its stretches stand out, everything else steps back.
        val dim = if (marked != null) 0.18f else 1f
        plants.forEach { bar(it.start, it.start + it.minutes * 60_000L, (if (it.grown) Brand.Moss else Brand.Moss.copy(alpha = 0.35f)).let { c -> c.copy(alpha = c.alpha * dim) }) }
        uses.forEach { u -> if (u.pkg != marked) bar(u.start, u.end, (colorOf[u.pkg] ?: Brand.Muted.copy(alpha = 0.6f)).let { c -> c.copy(alpha = c.alpha * dim) }) }
        if (marked != null) uses.filter { it.pkg == marked }.forEach { u ->
            val c = colorOf[u.pkg] ?: Brand.Moss
            val x0 = size.width * ((u.start - from) / span).coerceIn(0f, 1f)
            val x1 = size.width * ((u.end - from) / span).coerceIn(0f, 1f)
            drawRoundRect(c, Offset(x0, -3.dp.toPx()), Size((x1 - x0).coerceAtLeast(3.dp.toPx()), size.height + 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
        // Every six hours, a thin tick.
        for (h in 1..3) drawLine(Brand.Card, Offset(size.width * h / 4f, 0f), Offset(size.width * h / 4f, size.height), 1.dp.toPx())
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        listOf("0", "6", "12", "18", "24").forEachIndexed { i, t ->
            Text(t, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = if (i == 0) TextAlign.Start else if (i == 4) TextAlign.End else TextAlign.Center, modifier = Modifier.weight(1f))
        }
    }
    if (marked != null) {
        val fmt = DateTimeFormatter.ofPattern("H:mm")
        fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().format(fmt)
        val mine = uses.filter { it.pkg == marked && it.millis >= 60_000L }
        Text(
            mine.joinToString(" · ") { "${at(it.start)}–${at(it.end)}" }.ifEmpty { tr("Only short glances.", "Csak rövid pillantások.") },
            style = MaterialTheme.typography.bodySmall, color = Brand.Ink, modifier = Modifier.padding(top = 8.dp),
        )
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
    private val labels = mutableMapOf<String, String>()
    private val icons = mutableMapOf<String, ImageBitmap?>()
    fun label(pkg: String) = labels.getOrPut(pkg) {
        runCatching { context.packageManager.getApplicationInfo(pkg, 0).loadLabel(context.packageManager).toString() }.getOrDefault(
            // An app gone since: the telling part of its name ("com.instagram.android" → "Instagram").
            pkg.split('.').filter { it !in setOf("com", "org", "net", "android", "app", "apps", "mobile", "google") }.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: pkg,
        )
    }
    fun icon(pkg: String) = icons.getOrPut(pkg) {
        runCatching {
            val d = context.packageManager.getApplicationIcon(pkg)
            android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, 96, 96); d.draw(android.graphics.Canvas(b)) }.asImageBitmap()
        }.getOrNull()
    }
}
