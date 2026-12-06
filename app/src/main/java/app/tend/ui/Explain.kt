package app.tend.ui

import androidx.compose.foundation.layout.size
import app.tend.core.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import app.tend.core.Budget
import app.tend.core.BudgetConfig

/**
 * How tend protects you today, plainly, one rule a line: the minutes, the pause before an app, the night
 * rest, Bo's peeks, Strict mode, and a day off. [onChange] opens the settings.
 */
@Composable
fun MinutesDialog(cfg: BudgetConfig, canClose: Boolean = true, onDayOff: (() -> Unit)? = null, onChange: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = androidx.compose.runtime.remember { app.tend.data.TendStore(ctx) }
    val wait = app.tend.core.Budget.openDelaySeconds(store.effectiveStrict)
    val peek = app.tend.monitor.Peek.EVERY_MS / 60_000
    // A card (it opens out of the line tapped): the title, the rules, and the ways on.
    Column(Modifier.padding(start = 22.dp, end = 14.dp, top = 22.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(tr("How tend protects you today", "Így véd ma a tend"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 8.dp))
        run {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                if (store.isPaused) Rule("sun", tr("Day off", "Szabadnap"), tr("Today nothing is paused, locked or counted.", "Ma semmi nem állít meg, nem zár és nem számol."))
                val base = store.baseConfig
                Rule("hourglass", tr("Up to ${app.tend.core.InsightsOf.hours(base.freeMinutes)} a day", "Legfeljebb napi ${app.tend.core.InsightsOf.hours(base.freeMinutes)}"),
                    if (canClose) tr("For the apps you picked, together. ${app.tend.core.InsightsOf.hours(base.morningMinutes)} open in the morning; the phone down opens more${if (store.isStrict) " (5 to 25 minutes a plant)" else ", minute for minute"}. At 0 they stay closed until more opens.", "A kiválasztott appokra, együtt. Reggel ${app.tend.core.InsightsOf.hours(base.morningMinutes)} nyitva, a letett telefon újabbakat nyit${if (store.isStrict) " (növényenként 5–25 perc)" else ", percre pontosan"}. Nullánál zárva maradnak, amíg újabb nem nyílik.")
                    else tr("At 0 you get a note, but tend can't close the apps without \"display over other apps\".", "Nullánál szólunk, de a „más appok fölött” engedély nélkül a tend nem tudja bezárni őket."))
                Rule("dial", tr("A $wait-second pause", "$wait másodperc szünet"), tr("Before a picked app opens: then \"Not now\" or \"Open\". Often the pause is enough.", "Mielőtt egy kiválasztott app megnyílik: utána „Most nem” vagy „Megnyitás”. Gyakran ennyi is elég."))
                if (store.eveningMode == app.tend.core.EveningMode.LOCK) Rule("moon", tr("Night rest from ${store.eveningFrom}:00", "Éjszakai pihenő ${store.eveningFrom}:00-tól"), tr("The picked apps are closed until 7:00.", "A kiválasztott appok reggel 7-ig zárva."))
                Rule("friends", tr("Bo peeks in", "Bo benéz"), tr("After $peek minutes in a row in a picked app: a small face at the edge.", "$peek perc egyhuzamban egy kiválasztott appban: egy kis arc a képernyő szélén."))
                if (store.isStrict) Rule("star", tr("Strict mode", "Szigorú mód"), tr("10-second pause for every picked app, a break after 15 minutes in a row, 5 to 25 minutes a plant for the phone down, minutes only go down, no day off. Ending it takes a 7-second hold, and it ends at midnight.", "10 mp Megállító minden kiválasztott appnál, 15 perc egyhuzamban után szünet, növényenként 5–25 perc a letett telefonért, a keret csak csökkenhet, nincs szabadnap. Kikapcsolni 7 mp nyomva tartással lehet, és éjfélkor ér véget."))
                Rule("flower", tr("Coins come from plants", "Az érme a növényekből jön"), tr("Put the phone down, and what grows pays. Minutes aren't for sale.", "Tedd le a telefont, és ami kinő, az fizet. Percet nem lehet venni."))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (onDayOff != null && !store.isStrict && !store.isPaused) TextButton(onClick = { onDismiss(); onDayOff() }) { Text(tr("Day off", "Szabadnap"), color = Brand.Moss) }
            if (onChange != null) TextButton(onClick = { onDismiss(); onChange() }) { Text(tr("Change", "Módosítás"), color = Brand.Moss) }
            TextButton(onClick = onDismiss) { Text(tr("Got it", "Értem"), color = Brand.Moss) }
        }
    }
}

/** One rule: an icon, what it is, what it does. */
@Composable
private fun Rule(icon: String, title: String, what: String) = Row(verticalAlignment = Alignment.Top) {
    TendIcons.Badge(icon, 34.dp)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(what, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Sheet(title: String, onDismiss: () -> Unit, body: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { body() } },
    confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Got it", "Értem"), color = Brand.Moss) } },
    containerColor = Brand.Card,
)
