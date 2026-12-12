package app.tend.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.sp
import app.tend.core.Avatar
import app.tend.core.InsightsOf
import app.tend.core.Period
import app.tend.core.PeriodStats
import app.tend.core.Plant
import app.tend.core.tr
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** "nov. 30. – dec. 6.", "2026. december", "2026": the period in a few words. */
internal fun label(p: Period, day: LocalDate): String {
    val r = p.range(day)
    val loc = app.tend.core.Lang.locale
    return when (p) {
        Period.WEEK -> r.start.format(DateTimeFormatter.ofPattern(tr("MMM d", "MMM d."), loc)) + " – " + r.endInclusive.format(DateTimeFormatter.ofPattern(tr("MMM d", "MMM d."), loc))
        Period.MONTH -> day.format(DateTimeFormatter.ofPattern(tr("MMMM yyyy", "yyyy. MMMM"), loc))
        Period.YEAR -> "${day.year}"
    }
}

/** "this week" / "last week", and so on, for the sentences. */
private fun now(p: Period) = when (p) { Period.WEEK -> tr("this week", "a héten"); Period.MONTH -> tr("this month", "ebben a hónapban"); Period.YEAR -> tr("this year", "idén") }
private fun before(p: Period) = when (p) { Period.WEEK -> tr("last week", "múlt héten"); Period.MONTH -> tr("last month", "múlt hónapban"); Period.YEAR -> tr("last year", "tavaly") }

/** "3,5": a bar's value in hours, in a few characters (the chart says it's hours). */
private fun short(m: Int): String = "%.1f".format(app.tend.core.Lang.locale, m / 60f)

/** A chart's labels under its bars: weekdays, a few day numbers, month initials. */
private fun barLabels(p: Period, day: LocalDate): List<String> {
    val loc = app.tend.core.Lang.locale
    return when (p) {
        Period.WEEK -> p.buckets(day).map { it.start.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, loc).take(3).trimEnd('.') }
        Period.MONTH -> p.buckets(day).map { val d = it.start.dayOfMonth; if (d == 1 || d % 5 == 0) "$d" else "" }
        Period.YEAR -> p.buckets(day).map { it.start.month.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, loc) }
    }
}

/**
 * The overview: a week first (a month or a year a tap away), and back and forth in time. The garden
 * of that stretch, a sentence on how it went against the one before, the numbers, and two charts:
 * the phone down, and the time on the phone.
 */
@Composable
fun OverviewScreen(
    avatar: Avatar,
    plants: List<Plant>,
    coins: Int,
    /** Minutes by day: the whole phone, and the picked apps. */
    screen: Map<LocalDate, Int>,
    apps: Map<LocalDate, Int>,
    /** The phone-time goal, minutes a day (null: none). */
    goal: Int? = null,
    /** Open on this day (from today's garden on home: the island swims over and stays put). */
    openDay: LocalDate? = null,
    /** Opened on the week (from the Sunday letter); else on the day, today by default. */
    startWeek: Boolean = false,
    /** The week looked back on (its stats, the Megállító, a card to share). */
    onRecap: (LocalDate) -> Unit = {},
    onShop: () -> Unit,
    onSettings: () -> Unit,
) {
    val today = LocalDate.now()
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    // A single day: its island, then its details (the apps, the strip) instead of the chart.
    var dayMode by rememberSaveable { mutableStateOf(!startWeek) }
    // A day opened from a bar of the week or month (back goes there), not the page's own first view.
    var dayFromBars by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable { mutableStateOf((openDay ?: today).toEpochDay()) }
    var inOrder by rememberSaveable { mutableStateOf(false) }
    val day = LocalDate.ofEpochDay(anchor)
    fun shifted(d: LocalDate, n: Long) = if (dayMode) d.plusDays(n) else period.shift(d, n)
    fun rangeOf(d: LocalDate) = if (dayMode) d..d else period.range(d)
    val range = rangeOf(day)
    val cur = remember(dayMode, period, anchor, plants, screen, apps) { PeriodStats.of(range, plants, screen, apps, today) }
    val prev = remember(dayMode, period, anchor, plants, screen, apps) { PeriodStats.of(rangeOf(shifted(day, -1)), plants, screen, apps, today) }
    // The day to the minute opens out of its strip (and closes back into it).
    val origins = rememberOrigins()
    // A day opened from the week or month: back goes to it.
    androidx.activity.compose.BackHandler(enabled = dayMode && dayFromBars) { dayMode = false; dayFromBars = false }
    // As the page opens (from the tab bar or today's garden): everything but the island swims in from the sides.
    @Composable fun Modifier.swim(fromLeft: Boolean, delayMs: Int = 0) = this.swimIn(fromLeft, delayMs)
    val shown = remember(range, plants) { app.tend.core.Garden.between(plants, range.start, range.endInclusive) }
    // Paging: which way the island (and the chart) slide.
    var direction by remember { mutableStateOf(1) }
    // Like home: the page fits the screen (the chart takes what's left) and only gives a little when pulled.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
    val screenH = maxHeight
    // The island's size, the same for a day and a week: as big as the screen allows without scrolling.
    // What's around it takes about 510 dp (a day's details included), so the page fits without scrolling.
    val islandW = ((screenH - 510.dp) / ISLAND_HEIGHT).coerceIn(150.dp, 244.dp)
    FillLastColumn(
        Space.m, minLast = if (dayMode) 196.dp else 150.dp,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = Space.xs, bottom = Space.m)
            .heightIn(min = screenH - Space.xs - Space.m),
    ) {
        Box(Modifier.swim(fromLeft = true)) { PageHeader(tr("Stats", "Statisztika"), coins, onShop, onSettings) }
        // Day, week, month, year.
        Row(Modifier.fillMaxWidth().swim(fromLeft = false, delayMs = 30).clip(RoundedCornerShape(14.dp)).background(Brand.Card).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf<Pair<Period?, String>>(null to tr("Day", "Nap"), Period.WEEK to tr("Week", "Hét"), Period.MONTH to tr("Month", "Hónap"), Period.YEAR to tr("Year", "Év")).forEach { (p, text) ->
                val on = if (p == null) dayMode else !dayMode && period == p
                Text(
                    text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = if (on) Brand.OnMoss else Brand.Moss,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (on) Brand.Moss else Color.Transparent)
                        .semantics { selected = on }.tappable(role = Role.Tab) { if (p == null) dayMode = true else { dayMode = false; period = p }; dayFromBars = false; anchor = today.toEpochDay() }
                        .heightIn(min = 38.dp).wrapContentHeight(),
                )
            }
        }

        // The garden of the stretch, on its own little stage, with the way back and forth above it; the island
        // slides out to the side and the next one in (a swipe pages too).
        fun page(n: Long) { direction = n.toInt(); anchor = shifted(day, n).toEpochDay() }
        val atEnd = rangeOf(shifted(day, 1)).start > today
        var drag by remember { mutableStateOf(0f) }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(if (Brand.dark) listOf(Color(0xFF1F3A2C), Color(0xFF14241B)) else listOf(Color(0xFFDDEFD6), Color(0xFFF3F8EF))))
                .pointerInput(dayMode, period, anchor) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (drag > 120f) page(-1) else if (drag < -120f && !atEnd) page(1); drag = 0f },
                        onDragCancel = { drag = 0f },
                    ) { _, dx -> drag += dx }
                }
                .padding(top = 4.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Arrow(back = true, enabled = true) { page(-1) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (dayMode) dayLabel(day, today) else label(period, day), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    SeasonLine(minOf(range.endInclusive, today))
                }
                Arrow(back = false, enabled = !atEnd) { page(1) }
            }
            androidx.compose.animation.AnimatedContent(
                targetState = (if (dayMode) null else period) to anchor,
                transitionSpec = {
                    // Another view: into the part that becomes it (or back out of it), like a camera.
                    if (initialState.first != targetState.first) zoom(initialState.first, targetState.first, LocalDate.ofEpochDay(if (level(targetState.first) < level(initialState.first)) targetState.second else initialState.second), ::islandOrigin)
                    else (androidx.compose.animation.slideInHorizontally(tween(320)) { it * direction } + androidx.compose.animation.fadeIn(tween(320))) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(tween(320)) { -it * direction } + androidx.compose.animation.fadeOut(tween(240)))
                },
                label = "island",
            ) { (p, a) ->
                val d = LocalDate.ofEpochDay(a)
                val r = p?.range(d) ?: (d..d)
                when (p) {
                    // A day: its island, the very one on home's card.
                    null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        GardenBed(app.tend.core.Garden.between(plants, d, d), Modifier.width(islandW).sharedGarden(d.toString()), date = d)
                    }
                    // A week: its island (this week's comes over from home's card, as a day's does).
                    Period.WEEK -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        GardenBed(app.tend.core.Garden.between(plants, r.start, r.endInclusive), Modifier.width(islandW).then(if (today in r) Modifier.sharedGarden(today.toString()) else Modifier), date = minOf(r.endInclusive, today))
                    }
                    // A month: an island for each week; a year: one for each month. A tap opens it.
                    else -> {
                        val parts = if (p == Period.MONTH) generateSequence(Period.WEEK.range(r.start)) { w -> Period.WEEK.range(w.start.plusWeeks(1)).takeIf { it.start <= r.endInclusive } }.toList()
                            else (0L until 12L).map { m -> Period.MONTH.range(r.start.plusMonths(m)) }
                        val columns = if (p == Period.MONTH) 3 else 4
                        // Never taller than the week's island: the little islands shrink to fit their rows.
                        val rows = (parts.size + columns - 1) / columns
                        val cellW = ((islandW * ISLAND_HEIGHT + 18.dp) / rows - 22.dp) / ISLAND_HEIGHT
                        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            parts.chunked(columns).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    row.forEach { part ->
                                        val inPart = app.tend.core.Garden.between(plants, part.start, part.endInclusive)
                                        val future = part.start > today
                                        Column(
                                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).graphicsLayer { alpha = if (future) 0.35f else 1f }
                                                .then(if (future) Modifier else Modifier.tappable(label = tr("Open", "Megnyitás")) { period = if (p == Period.MONTH) Period.WEEK else Period.MONTH; anchor = part.start.toEpochDay() }),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            GardenBed(finest(inPart, if (p == Period.MONTH) 10 else 7), Modifier.widthIn(max = cellW), date = minOf(part.endInclusive, today))
                                            Text(
                                                (if (p == Period.MONTH) part.start.dayOfMonth.toString() + "–" + part.endInclusive.dayOfMonth else part.start.month.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, app.tend.core.Lang.locale)) +
                                                    " · ${inPart.count { it.grown }}",
                                                style = MaterialTheme.typography.bodySmall, maxLines = 1,
                                            )
                                        }
                                    }
                                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
            // What grew and phone-down time; beside it, sharing the stretch as a card.
            val context = androidx.compose.ui.platform.LocalContext.current
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(40.dp))
            Text(
                // A day: the phone down and on (its plants are right above).
                if (dayMode) tr("${InsightsOf.hours(cur.phoneDown)} down", "${InsightsOf.hours(cur.phoneDown)} letéve") + (cur.screenPerDay?.let { tr(" · ${InsightsOf.hours(it)} on the phone", " · ${InsightsOf.hours(it)} telefonon") } ?: "")
                else tr("${cur.grown} grown", "${cur.grown} kinőtt") + tr(" · ${InsightsOf.hours(cur.phoneDown)} phone down", " · ${InsightsOf.hours(cur.phoneDown)} telefon nélkül"),
                style = MaterialTheme.typography.labelMedium, color = Brand.Moss, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            val canShare = shown.any { it.grown }
            Box(
                Modifier.size(40.dp).clip(CircleShape).then(if (canShare) Modifier.tappable(label = tr("Share as a picture", "Megosztás képként")) {
                    ShareCard.share(
                        context, avatar,
                        if (dayMode) (if (day == today) tr("My day's garden", "A mai kertem") else tr("My garden that day", "A kertem aznap"))
                        else when (period) { Period.WEEK -> tr("My week's garden", "A heti kertem"); Period.MONTH -> tr("My month's garden", "A havi kertem"); Period.YEAR -> tr("My year's garden", "Az évem kertje") },
                        if (dayMode) dayLabel(day, today) else label(period, day), shown, minOf(range.endInclusive, today),
                        listOfNotNull(
                            "${cur.grown}" to tr("grown", "kinőtt"),
                            InsightsOf.hours(cur.phoneDown) to tr("phone down", "telefon nélkül"),
                            cur.screenPerDay?.let { InsightsOf.hours(it) to if (dayMode) tr("on the phone", "telefonon") else tr("on the phone a day", "telefonon naponta") },
                        ),
                        null,
                    )
                } else Modifier),
                contentAlignment = Alignment.Center,
            ) { Icon(TendIcons.vector("share"), null, tint = if (canShare) Brand.Moss else Brand.Muted.copy(alpha = 0.3f), modifier = Modifier.size(20.dp)) }
            }
            // A week: its look back, with the Megállító and a card to share.
            if (!dayMode && period == Period.WEEK) Text(
                tr("The week, looked back on ›", "A hét visszatekintése ›"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss,
                modifier = Modifier.clip(RoundedCornerShape(50)).tappable(label = tr("The week, looked back on", "A hét visszatekintése")) { onRecap(day) }.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        // Below the island: a day's details, or the collection and the chart; switching zooms like the island.
        androidx.compose.animation.AnimatedContent(
            targetState = dayMode,
            transitionSpec = { zoom(if (initialState) null else period, if (targetState) null else period, day, ::chartOrigin, island = false) },
            modifier = Modifier.fillMaxWidth().swim(fromLeft = false, delayMs = 60),
            label = "below",
        ) { isDay ->
        if (isDay) androidx.compose.animation.AnimatedContent(
            targetState = anchor,
            transitionSpec = {
                (androidx.compose.animation.slideInHorizontally(tween(320)) { it * direction } + androidx.compose.animation.fadeIn(tween(320))) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(tween(320)) { -it * direction } + androidx.compose.animation.fadeOut(tween(240)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "day",
        ) { a -> DayDetails(LocalDate.ofEpochDay(a), plants, onInOrder = { inOrder = true }, modifier = Modifier.fillMaxSize(), origins = origins) }
        else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        // One chart: how long you were on the phone each day (a year: each month's daily average).
        val buckets = remember(period, anchor) { period.buckets(day) }
        val labels = remember(period, anchor) { barLabels(period, day) }
        val todayAt = buckets.indexOfFirst { today in it }
        val screenBars = buckets.map { b ->
            val days = generateSequence(b.start) { it.plusDays(1) }.takeWhile { it <= b.endInclusive }.mapNotNull { screen[it] }.toList()
            if (days.isEmpty()) null else if (period == Period.YEAR) days.sum() / days.size else days.sum()
        }
        // It fills what's left of the screen, and slides with the island when paging.
        Column(Modifier.fillMaxWidth().weight(1f).surface().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (period == Period.YEAR) tr("On the phone, a day, month by month", "Telefonon töltött idő naponta, havonta") else tr("On the phone, day by day", "Telefonon töltött idő naponta"),
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            androidx.compose.animation.AnimatedContent(
                targetState = Triple(period, anchor, screenBars),
                transitionSpec = {
                    // Another view: the chart zooms into the bar that becomes it (or back out), with the island.
                    if (initialState.first != targetState.first) zoom(initialState.first, targetState.first, LocalDate.ofEpochDay(if (level(targetState.first) < level(initialState.first)) targetState.second else initialState.second), ::chartOrigin, island = false)
                    else if (initialState.second == targetState.second) androidx.compose.animation.fadeIn(tween(220)) togetherWith androidx.compose.animation.fadeOut(tween(160))
                    else (androidx.compose.animation.slideInHorizontally(tween(320)) { it * direction } + androidx.compose.animation.fadeIn(tween(320))) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(tween(320)) { -it * direction } + androidx.compose.animation.fadeOut(tween(240)))
                },
                modifier = Modifier.weight(1f),
                label = "chart",
            ) { (p, _, bars) ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // The average, and how it compares with the stretch before (green when it went down).
                    val avg = cur.screenPerDay; val before = prev.screenPerDay
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            avg?.let { tr("Average: ${InsightsOf.hours(it)} a day", "Átlag: napi ${InsightsOf.hours(it)}") } ?: tr("Shows once tend can see screen time.", "Akkor látszik, ha a tend látja a képernyőidőt."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        // The goal, and whether the average stayed under it.
                        if (goal != null && avg != null) Text(
                            tr(" · goal ${InsightsOf.hours(goal)} ", " · cél ${InsightsOf.hours(goal)} ") + if (avg <= goal) "✓" else "✗",
                            style = MaterialTheme.typography.labelMedium, color = if (avg <= goal) Brand.Moss else Brand.Warn,
                        )
                        if (avg != null && before != null && before > 0 && avg != before) {
                            val pct = ((avg - before) * 100f / before).toInt()
                            Text(
                                (if (pct > 0) "  ▲ " else "  ▼ ") + "${kotlin.math.abs(pct)}%", style = MaterialTheme.typography.labelMedium, color = if (pct < 0) Brand.Moss else Brand.Warn,
                                modifier = Modifier.semantics { contentDescription = (if (pct > 0) tr("up ", "nőtt ") else tr("down ", "csökkent ")) + "${kotlin.math.abs(pct)}%" },
                            )
                        }
                    }
                    Bars(
                        bars, labels, todayAt, Brand.Moss, Modifier.weight(1f).padding(top = 6.dp), average = avg, valueLabels = p != Period.MONTH, goal = goal,
                        // A day's bar opens that day; a month's (the year) opens the month.
                        onTap = { i ->
                            val b = buckets.getOrNull(i) ?: return@Bars
                            if (b.start > today) return@Bars
                            if (p == Period.YEAR) { period = Period.MONTH; anchor = b.start.toEpochDay() } else { direction = 1; dayMode = true; dayFromBars = true; anchor = b.start.toEpochDay() }
                        },
                    )
                }
            }
        }
        }
        }
    }
    if (inOrder) ExpandFrom(origins, "day", onClosed = { inOrder = false }, page = true) { close -> DayInOrderPage(day, plants, onBack = close) }
    }
}

/** How fine a view is: a day 0, a week 1, a month 2, a year 3. */
private fun level(p: Period?) = when (p) { null -> 0; Period.WEEK -> 1; Period.MONTH -> 2; Period.YEAR -> 3 }

/** Where [anchor] sits in the island picture of the coarser view [coarse]: the tile to zoom into. */
private fun islandOrigin(coarse: Period?, anchor: LocalDate): androidx.compose.ui.graphics.TransformOrigin = when (coarse) {
    Period.YEAR -> { val m = anchor.monthValue - 1; androidx.compose.ui.graphics.TransformOrigin((m % 4 + 0.5f) / 4f, (m / 4 + 0.5f) / 3f) }
    Period.MONTH -> {
        val r = Period.MONTH.range(anchor)
        val weeks = generateSequence(Period.WEEK.range(r.start)) { w -> Period.WEEK.range(w.start.plusWeeks(1)).takeIf { it.start <= r.endInclusive } }.toList()
        val i = weeks.indexOfFirst { anchor in it }.coerceAtLeast(0)
        val rows = (weeks.size + 2) / 3
        androidx.compose.ui.graphics.TransformOrigin((i % 3 + 0.5f) / 3f, (i / 3 + 0.5f) / rows)
    }
    Period.WEEK -> androidx.compose.ui.graphics.TransformOrigin((anchor.dayOfWeek.value - 0.5f) / 7f, 0.55f)
    null -> androidx.compose.ui.graphics.TransformOrigin.Center
}

/** Where [anchor]'s bar stands in the chart of the coarser view [coarse]: the bar to zoom into. */
private fun chartOrigin(coarse: Period?, anchor: LocalDate): androidx.compose.ui.graphics.TransformOrigin = when (coarse) {
    Period.YEAR -> androidx.compose.ui.graphics.TransformOrigin((anchor.monthValue - 0.5f) / 12f, 0.85f)
    Period.MONTH -> androidx.compose.ui.graphics.TransformOrigin((anchor.dayOfMonth - 0.5f) / anchor.lengthOfMonth(), 0.85f)
    Period.WEEK -> androidx.compose.ui.graphics.TransformOrigin((anchor.dayOfWeek.value - 0.5f) / 7f, 0.85f)
    null -> androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.2f)
}

/**
 * From one view to another, like a camera: to a finer one it zooms into the part that becomes it (the
 * old view grows past and fades, the new one grows out of that spot); to a coarser one, back out. How
 * far it zooms is the part's real size ([island]: a month's tile is a quarter, a week's a third).
 * Between a day and its week (one island in the same place) only the plants change: a soft crossfade.
 */
private fun zoom(
    from: Period?, to: Period?, anchor: LocalDate,
    origin: (Period?, LocalDate) -> androidx.compose.ui.graphics.TransformOrigin,
    island: Boolean = true,
): androidx.compose.animation.ContentTransform {
    val inward = level(to) < level(from)
    val coarse = if (inward) from else to
    val o = origin(coarse, anchor)
    val small = when {
        coarse == Period.YEAR -> 0.26f
        coarse == Period.MONTH -> 0.33f
        else -> 0.94f
    }
    val big = 1f / small
    val ease = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val spec = tween<Float>(if (small > 0.9f) 380 else 520, easing = ease)
    // Charts and the parts below: never two on top of each other; the old one goes, the new one comes
    // in after it with a slight zoom from the bar it's about.
    if (!island) return (androidx.compose.animation.fadeIn(tween(280, 130)) + androidx.compose.animation.scaleIn(tween(420, 90, ease), initialScale = if (inward) 0.94f else 1.06f, transformOrigin = o)) togetherWith
        androidx.compose.animation.fadeOut(tween(130))
    // Day and week: the same island, just other plants on it.
    if (small > 0.9f) return (androidx.compose.animation.fadeIn(tween(340, 60)) + androidx.compose.animation.scaleIn(spec, initialScale = 0.97f)) togetherWith
        androidx.compose.animation.fadeOut(tween(220))
    return if (inward) (androidx.compose.animation.scaleIn(spec, initialScale = small, transformOrigin = o) + androidx.compose.animation.fadeIn(tween(300, 120))) togetherWith
        (androidx.compose.animation.scaleOut(spec, targetScale = big, transformOrigin = o) + androidx.compose.animation.fadeOut(tween(300, 40)))
    else (androidx.compose.animation.scaleIn(spec, initialScale = big, transformOrigin = o) + androidx.compose.animation.fadeIn(tween(300, 40))) togetherWith
        (androidx.compose.animation.scaleOut(spec, targetScale = small, transformOrigin = o) + androidx.compose.animation.fadeOut(tween(300, 120)))
}

/** A day, as the stats say it: "Today", or "December 4, Thursday". */
private fun dayLabel(d: LocalDate, today: LocalDate): String = when (d) {
    today -> tr("Today", "Ma") + " · " + d.format(DateTimeFormatter.ofPattern(tr("MMMM d", "MMMM d."), app.tend.core.Lang.locale))
    today.minusDays(1) -> tr("Yesterday", "Tegnap") + " · " + d.format(DateTimeFormatter.ofPattern(tr("MMMM d", "MMMM d."), app.tend.core.Lang.locale))
    else -> d.format(DateTimeFormatter.ofPattern(tr("MMMM d, EEEE", "MMMM d., EEEE"), app.tend.core.Lang.locale))
}

@Composable
private fun Arrow(back: Boolean, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).then(if (enabled) Modifier.tappable(label = if (back) tr("Earlier", "Korábbi") else tr("Later", "Későbbi"), onClick = onClick) else Modifier)
        .semantics { contentDescription = if (back) tr("Earlier", "Korábbi") else tr("Later", "Későbbi") },
    contentAlignment = Alignment.Center,
) {
    Icon(TendIcons.vector(if (back) "back" else "chevron"), null, tint = if (enabled) Brand.Ink else Brand.Muted.copy(alpha = 0.3f), modifier = Modifier.size(20.dp))
}

/** Bars, one a bucket; [today] stands out; an optional dashed line at [average]. */
@Composable
private fun Bars(values: List<Int?>, labels: List<String>, today: Int, color: Color, modifier: Modifier = Modifier, average: Int? = null, valueLabels: Boolean = false, goal: Int? = null, onTap: ((Int) -> Unit)? = null) = Column(modifier) {
    // Each bar's value over it, short ("3,5 ó", "45 p"), when there's room (a week, a year).
    if (valueLabels) Row(Modifier.fillMaxWidth()) {
        values.forEach { v -> Text(v?.takeIf { it > 0 }?.let { short(it) } ?: "", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = Brand.Ink, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f)) }
    }
    val max = maxOf(values.filterNotNull().maxOrNull() ?: 0, goal ?: 0).coerceAtLeast(1)
    val over = Brand.Coral
    val track = Brand.Mint.copy(alpha = 0.18f)
    Box(Modifier.fillMaxWidth().weight(1f).heightIn(min = 72.dp)) {
    Canvas(
        Modifier.matchParentSize().clearAndSetSemantics {
            contentDescription = values.mapIndexedNotNull { i, v -> v?.takeIf { it > 0 }?.let { "${labels.getOrNull(i).orEmpty()} ${InsightsOf.hours(it)}" } }.joinToString(", ").ifEmpty { tr("No data yet", "Még nincs adat") }
        },
    ) {
        val n = values.size
        val slot = size.width / n
        val w = (slot * 0.62f).coerceAtMost(28.dp.toPx())
        values.forEachIndexed { i, v ->
            val x = i * slot + (slot - w) / 2
            drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
            if (v != null && v > 0) {
                val bh = (size.height * v / max).coerceAtLeast(w)
                // Over the goal: the day's bar in coral.
                val c = if (goal != null && v > goal) over else color
                drawRoundRect(if (i == today || today < 0) c else c.copy(alpha = 0.55f), Offset(x, size.height - bh), Size(w, bh), CornerRadius(w / 2))
            }
        }
        average?.let { avg ->
            val y = size.height - size.height * avg / max
            if (y in 0f..size.height) drawLine(Brand.Ink.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        // The goal: a solid line.
        goal?.let { g ->
            val y = size.height - size.height * g / max
            if (y in 0f..size.height) drawLine(Brand.Moss, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
    // Each bar is a way into its day (or month), with its own label for TalkBack.
    if (onTap != null) Row(Modifier.matchParentSize()) {
        values.indices.forEach { i ->
            Box(Modifier.weight(1f).fillMaxHeight().tappable(label = tr("Open ", "Megnyitás: ") + labels.getOrNull(i).orEmpty()) { onTap(i) })
        }
    }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        labels.forEachIndexed { i, l ->
            Text(l, style = MaterialTheme.typography.bodySmall, color = if (i == today) Brand.Ink else Brand.Muted, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f).wrapContentWidth(unbounded = true))
        }
    }
}

/**
 * Home's card for today: today's island (a little sign while it's still empty), three numbers for the
 * day (the phone down, plants, the phone), and the way into the stats.
 */
@Composable
fun TodayGardenCard(plants: List<Plant>, screen: Map<LocalDate, Int>, modifier: Modifier = Modifier, avatar: app.tend.core.Avatar? = null, onOpenToday: () -> Unit = {}, onOpen: () -> Unit) {
    Column(
    // A tap opens today in detail; "Stats" at the bottom opens the stats page.
    modifier.fillMaxWidth().surface(radius = 24.dp).tappable(label = tr("Today, in detail", "A mai nap részletesen"), onClick = onOpenToday).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val today = LocalDate.now()
    val todays = remember(plants) { app.tend.core.Garden.between(plants, today, today) }
    val s = app.tend.core.Garden.summary(todays)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("TODAY'S GARDEN", "A MAI KERT"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        Text(today.format(DateTimeFormatter.ofPattern(tr("MMM d", "MMM d."), app.tend.core.Lang.locale)), style = MaterialTheme.typography.bodySmall)
    }
    // A touch above the middle: the plants and Bo stand on the island, so its weight sits low.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight / ISLAND_HEIGHT, 340.dp)
        Box(Modifier.width(w)) {
            GardenBed(todays, Modifier.width(w).sharedGarden(today.toString()))
            // Bo lives here: by the sign while it's empty, else among the plants.
            if (avatar != null) {
                var tap by remember { mutableStateOf(0) }
                BoOnIsland(avatar, todays, w, { islandLine(todays, tap++) })
            }
        }
    }
    if (todays.isEmpty()) Text(tr("Still empty. Put the phone down, and the first one grows here.", "Még üres. Tedd le a telefont, és itt nő az első."), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth()) {
        Mini(tr("phone down", "telefon nélkül"), InsightsOf.hours(s.minutes), null, null, true, Modifier.weight(1f))
        Mini(tr("plants", "növény"), "${s.grown}", null, null, true, Modifier.weight(1f))
        Mini(tr("on the phone", "telefonon"), screen[today]?.let { InsightsOf.hours(it) } ?: "–", null, null, false, Modifier.weight(1f))
    }
}
}

@Composable
private fun Mini(title: String, value: String, now: Int?, before: Int?, moreIsBetter: Boolean, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        if (now != null && before != null && now != before && before > 0) {
            val good = (now > before) == moreIsBetter
            Text(if (now > before) " ▲" else " ▼", style = MaterialTheme.typography.labelMedium, color = if (good) Brand.Moss else Brand.Warn)
        }
    }
    Text(title, style = MaterialTheme.typography.bodySmall, maxLines = 1, textAlign = TextAlign.Center)
}
