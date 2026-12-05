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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
 * One day, opened from its bar in the stats or from today's numbers on home: how long on the phone and
 * with it down, the day as a strip from midnight to midnight, the apps used most, and the day in order
 * (each app from when to when, each plant). Kept for a month (see [DayLog]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(date: LocalDate, plants: List<Plant>, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose, containerColor = Brand.Sage, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
    val context = LocalContext.current
    val uses by produceState<List<DayLog.Use>?>(null, date) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DayLog.uses(context, date) }
    }
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val dayPlants = remember(plants, date) { app.tend.core.Garden.between(plants, date, date).filter { !it.species.together }.sortedBy { it.start } }
    val apps = remember(uses) { AppNames(context) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(
                if (date == today) tr("Today", "Ma") else date.format(DateTimeFormatter.ofPattern("EEEE", app.tend.core.Lang.locale)).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() },
            )
            Text(date.format(DateTimeFormatter.ofPattern(tr("MMMM d, yyyy", "yyyy. MMMM d."), app.tend.core.Lang.locale)), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        }
        val list = uses
        val onPhone = list?.sumOf { it.millis }?.let { (it / 60_000).toInt() }
        val down = app.tend.core.Garden.summary(dayPlants).minutes
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Fact(tr("on the phone", "telefonon"), onPhone?.takeIf { list.isNotEmpty() }?.let { InsightsOf.hours(it) } ?: "–", Modifier.weight(1f))
            Fact(tr("phone down", "telefon nélkül"), InsightsOf.hours(down), Modifier.weight(1f))
            Fact(tr("plants", "növény"), "${dayPlants.count { it.grown }}", Modifier.weight(1f))
        }
        if (list == null) return@Column
        if (list.isEmpty() && dayPlants.isEmpty()) {
            Text(
                if (date >= today.minusDays(DayLog.KEEP_DAYS.toLong())) tr("Nothing to show for this day: tend didn't see the phone's use then (usage access was off, or it was before tend kept days).", "Erről a napról nincs mit mutatni: a tend akkor nem látta a telefon használatát (nem volt használati hozzáférés, vagy ez még a napok őrzése előtt volt).")
                else tr("Days are kept for a month; this one's details are gone. Its total stays in the chart.", "A napokat egy hónapig őrizzük; ennek a részletei már nincsenek meg. Az összesítése a grafikonon megmaradt."),
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
            )
            return@Column
        }
        // The apps used most, each its colour (the same on the strip).
        val top = list.groupBy { it.pkg }.mapValues { (_, u) -> u.sumOf { it.millis } }.entries.sortedByDescending { it.value }.take(5)
        val palette = listOf(Color(0xFFE76649), Color(0xFF8EC4E8), Color(0xFFF6B84B), Color(0xFFB9A3E0), Color(0xFFE995B5))
        val colorOf = top.mapIndexed { i, e -> e.key to palette[i] }.toMap()
        DayStrip(date, list, dayPlants, colorOf)
        if (top.isNotEmpty()) {
            Label(tr("USED MOST", "LEGTÖBBET"))
            Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(horizontal = 14.dp, vertical = 6.dp)) {
                val most = top.first().value.toFloat()
                top.forEach { (pkg, ms) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(apps.icon(pkg))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(apps.label(pkg), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Canvas(Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp)) {
                                drawRoundRect(Brand.Mint.copy(alpha = 0.2f), cornerRadius = CornerRadius(size.height))
                                drawRoundRect(colorOf.getValue(pkg), size = Size(size.width * ms / most, size.height), cornerRadius = CornerRadius(size.height))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(InsightsOf.hours((ms / 60_000).toInt().coerceAtLeast(1)), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                    }
                }
            }
        }
        // The day in order: each app stretch of a minute or more, and each plant.
        Label(tr("THE DAY IN ORDER", "A NAP MENETE"))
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
}

/** The day from midnight to midnight: each app stretch in its colour (others grey), plants in green. */
@Composable
private fun DayStrip(date: LocalDate, uses: List<DayLog.Use>, plants: List<Plant>, colorOf: Map<String, Color>) = Column(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp)) {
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
        plants.forEach { bar(it.start, it.start + it.minutes * 60_000L, if (it.grown) Brand.Moss else Brand.Moss.copy(alpha = 0.35f)) }
        uses.forEach { bar(it.start, it.end, colorOf[it.pkg] ?: Brand.Muted.copy(alpha = 0.6f)) }
        // Every six hours, a thin tick.
        for (h in 1..3) drawLine(Brand.Card, Offset(size.width * h / 4f, 0f), Offset(size.width * h / 4f, size.height), 1.dp.toPx())
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        listOf("0", "6", "12", "18", "24").forEachIndexed { i, t ->
            Text(t, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = if (i == 0) TextAlign.Start else if (i == 4) TextAlign.End else TextAlign.Center, modifier = Modifier.weight(1f))
        }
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
