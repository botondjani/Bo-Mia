package app.tend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tend.core.Answer
import app.tend.core.InsightsOf
import app.tend.core.PauseEffect
import app.tend.core.Period
import app.tend.core.PeriodStats
import app.tend.core.Plant
import app.tend.core.tr
import java.time.LocalDate

/**
 * The week, looked back on (each weekend, and from the stats): its garden, what grew and the phone down
 * against the week before, the phone a day, and what the Megállító did — how often it stopped an app,
 * and how often that app then stayed closed. Shared as a card, without apps or minutes per app.
 */
@Composable
fun WeekRecapSheet(
    week: LocalDate, plants: List<Plant>, screen: Map<LocalDate, Int>, apps: Map<LocalDate, Int>, answers: List<Answer>,
    avatar: app.tend.core.Avatar, onDismiss: () -> Unit,
) = PopupSheet(onDismiss = onDismiss, centered = true) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val today = LocalDate.now()
    val range = Period.WEEK.range(week)
    val last = Period.WEEK.range(week.minusWeeks(1))
    val cur = remember(week, plants) { PeriodStats.of(range, plants, screen, apps, today) }
    val prev = remember(week, plants) { PeriodStats.of(last, plants, screen, apps, today) }
    val pause = remember(week, answers) { PauseEffect.of(answers, range) }
    val pausePrev = remember(week, answers) { PauseEffect.of(answers, last) }
    val inWeek = remember(week, plants) { app.tend.core.Garden.between(plants, range.start, range.endInclusive) }
    val h = InsightsOf::hours
    val dates = label(Period.WEEK, week)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(tr("YOUR WEEK", "A HETED"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        Text(dates, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        GardenBed(inWeek, Modifier.width(220.dp), date = minOf(range.endInclusive, today))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(tr("grown", "kinőtt"), "${cur.grown}", change(cur.grown, prev.grown, true), Modifier.weight(1f))
            Tile(tr("phone down", "telefon nélkül"), h(cur.phoneDown), change(cur.phoneDown, prev.phoneDown, true), Modifier.weight(1f))
            Tile(tr("on the phone a day", "telefonon naponta"), cur.screenPerDay?.let { h(it) } ?: "–", cur.screenPerDay?.let { a -> prev.screenPerDay?.let { b -> change(a, b, false) } }, Modifier.weight(1f))
        }
        // The Megállító: how often it stopped an app, and how often you then let it be.
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brand.Leaf).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(tr("THE PAUSE", "A MEGÁLLÍTÓ"), style = MaterialTheme.typography.labelSmall, color = Brand.Moss)
            val share = pause.share
            if (pause.shown == 0 || share == null) Text(tr("It didn't need to stop you this week.", "A héten nem kellett megállítania."), style = MaterialTheme.typography.bodyMedium)
            else {
                Text(
                    tr("${pause.kept} of ${pause.kept + pause.opened} times you didn't open the app", "${pause.kept + pause.opened} alkalomból ${app.tend.core.HuNum.szor(pause.kept)} nem nyitottad meg az appot"),
                    style = MaterialTheme.typography.titleMedium, color = Brand.Moss,
                )
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Brand.Card)) {
                    Box(Modifier.fillMaxWidth(share / 100f).height(10.dp).clip(RoundedCornerShape(50)).background(Brand.Moss))
                }
                Text(
                    "$share%" + (pausePrev.share?.let { tr(" · last week $it%", " · múlt héten $it%") } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
        }
        Text(boLine(cur, prev, pause), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Brand.Ink)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(tr("Close", "Bezárás"), onDismiss, modifier = Modifier.weight(1f))
            PrimaryButton(tr("Share", "Megosztás"), {
                ShareCard.share(
                    context, avatar, tr("My week", "A hetem"), dates, inWeek, minOf(range.endInclusive, today),
                    listOfNotNull(
                        "${cur.grown}" to tr("grown", "kinőtt"),
                        h(cur.phoneDown) to tr("phone down", "telefon nélkül"),
                        pause.share?.let { "$it%" to tr("kept closed", "zárva maradt") } ?: cur.screenPerDay?.let { h(it) to tr("on the phone a day", "telefonon naponta") },
                    ),
                    pause.share?.let { tr("After the pause, I left the app ${pause.kept} of ${pause.kept + pause.opened} times", "A Megállító után ${app.tend.core.HuNum.ból(pause.kept + pause.opened)} ${app.tend.core.HuNum.szor(pause.kept)} nem nyitottam meg") },
                )
            }, modifier = Modifier.weight(1f))
        }
    }
}

/** One number of the week, and how it went against the week before (▲/▼, coloured by good or not). */
@Composable
private fun Tile(title: String, value: String, change: Pair<String, Boolean>?, modifier: Modifier) = Column(
    modifier.clip(RoundedCornerShape(16.dp)).background(Brand.Card).padding(vertical = 10.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    Text(title, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center, maxLines = 2)
    change?.let { (t, good) -> Text(t, style = MaterialTheme.typography.labelSmall, color = if (good) Brand.Moss else Brand.Warn) }
}

/** "▲ 20%" against last week, and whether that's good ([moreIsBetter]); null when nothing to compare. */
private fun change(now: Int, before: Int, moreIsBetter: Boolean): Pair<String, Boolean>? {
    if (before <= 0 || now == before) return null
    val pct = kotlin.math.abs(now - before) * 100 / before
    return (if (now > before) "▲ $pct%" else "▼ $pct%") to ((now > before) == moreIsBetter)
}

/** What Bo says of the week. */
private fun boLine(cur: PeriodStats, prev: PeriodStats, pause: PauseEffect): String = when {
    (pause.share ?: 0) >= 70 -> tr("Most times the pause came, you let the app be. That's the real win.", "A legtöbbször, amikor megállított, hagytad az appot. Ez az igazi győzelem.")
    cur.phoneDown > prev.phoneDown && prev.phoneDown > 0 -> tr("More time with the phone down than last week. Lovely!", "Több idő telefon nélkül, mint múlt héten. Szép!")
    cur.grown > 0 -> tr("Your garden grew this week. Let's keep it going.", "A héten nőtt a kerted. Csináljuk így tovább.")
    else -> tr("A new week, a fresh start. One small plant is enough.", "Új hét, új kezdet. Egy kis növény is elég.")
}
