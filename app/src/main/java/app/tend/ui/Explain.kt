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
import app.tend.core.Budget
import app.tend.core.Coins
import app.tend.core.BudgetConfig

/** The rules in force today, as one line: "Balanced · 45 min a day · slower from 22:00". */
fun rulesLine(store: app.tend.data.TendStore): String = listOfNotNull(
    if (store.isPaused) tr("Day off", "Szabadnap") else levelName(store),
    tr("${store.config.freeMinutes} min a day", "napi ${store.config.freeMinutes} perc"),
    when (store.eveningMode) {
        app.tend.core.EveningMode.OFF -> null
        app.tend.core.EveningMode.SLOW -> tr("slower from ${store.eveningFrom}:00", "${store.eveningFrom}:00-tól lassít")
        app.tend.core.EveningMode.LOCK -> tr("closed from ${store.eveningFrom}:00", "${store.eveningFrom}:00-tól zár")
    },
).joinToString(" · ")

private fun levelName(store: app.tend.data.TendStore) = when {
    store.isStrict -> tr("Strict", "Szigorú")
    store.strictLevel == app.tend.core.StrictLevel.EASY -> tr("Easy", "Laza")
    else -> tr("Balanced", "Kiegyensúlyozott")
}

/**
 * How tend protects you today, plainly, one rule a line: the minutes, the pause before an app, the
 * evening and work-hours locks, Bo's peeks, how strict, and a day off. [onChange] opens the settings.
 */
@Composable
fun MinutesDialog(cfg: BudgetConfig, canClose: Boolean = true, onDayOff: (() -> Unit)? = null, onChange: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = androidx.compose.runtime.remember { app.tend.data.TendStore(ctx) }
    val level = if (store.isStrict) app.tend.core.StrictLevel.STRICT else store.strictLevel
    val wait = app.tend.core.Budget.openDelaySeconds(level, 0)
    val peek = app.tend.monitor.Peek.everyMs(level) / 60_000
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("How tend protects you today", "Így véd ma a tend")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                if (store.isPaused) Rule("sun", tr("Day off", "Szabadnap"), tr("Today nothing is paused, locked or counted.", "Ma semmi nem állít meg, nem zár és nem számol."))
                Rule("hourglass", tr("${cfg.freeMinutes} minutes a day", "Napi ${cfg.freeMinutes} perc"),
                    if (canClose) tr("In the apps you picked. At 0 they stay closed until tomorrow. Putting the phone down grows your garden, not your minutes.", "A kiválasztott appokra. Nullánál holnapig zárva maradnak. A letett telefon a kertedet növeli, nem a perceidet.")
                    else tr("At 0 you get a note, but tend can't close the apps without \"display over other apps\".", "Nullánál szólunk, de a „más appok fölött” engedély nélkül a tend nem tudja bezárni őket."))
                Rule("dial", tr("A $wait-second pause", "$wait másodperc szünet"), tr("Before each picked app opens (${Budget.EVENING_EXTRA_SECONDS} s more in the evening). Often that's enough to put it down.", "Minden kiválasztott app megnyitása előtt (este ${Budget.EVENING_EXTRA_SECONDS} mp-cel több). Gyakran ennyi is elég, hogy letedd."))
                when (store.eveningMode) {
                    app.tend.core.EveningMode.OFF -> {}
                    app.tend.core.EveningMode.SLOW -> Rule("moon", tr("Evening from ${store.eveningFrom}:00", "Este ${store.eveningFrom}:00-tól"), tr("A longer, sleepy pause until 5:00.", "Hosszabb, álmos Megállító hajnali 5-ig."))
                    app.tend.core.EveningMode.LOCK -> Rule("moon", tr("Closed from ${store.eveningFrom}:00", "${store.eveningFrom}:00-tól zárva"), tr("The picked apps rest until morning.", "A kiválasztott appok reggelig pihennek."))
                }
                store.lockSchedules.filter { it.on }.forEach { l ->
                    Rule("lock", l.label, tr("${l.from}:00–${l.to}:00: the picked apps are closed.", "${l.from}:00–${l.to}:00: a kiválasztott appok zárva."))
                }
                Rule("friends", tr("Bo peeks in", "Bo benéz"), tr("After $peek minutes in a row in a picked app: a small face at the edge, nothing to tap away.", "$peek perc egyhuzamban egy kiválasztott appban: egy kis arc a képernyő szélén, nem kell elkoppintani."))
                Rule("star", levelName(store), when (level) {
                    app.tend.core.StrictLevel.EASY -> tr("The gentlest: the shortest pause. Out of minutes: 5 more for ${Coins.BORROW} coins, once a day.", "A legszelídebb: a legrövidebb szünet. Ha elfogyott: 5 perc ${Coins.BORROW} érméért, naponta egyszer.")
                    app.tend.core.StrictLevel.BALANCED -> tr("Out of minutes, if it can't wait: 5 more for ${Coins.BORROW} coins, once a day.", "Ha elfogyott és nem várhat: 5 perc ${Coins.BORROW} érméért, naponta egyszer.")
                    app.tend.core.StrictLevel.STRICT -> tr("No way round: no extra minutes, no day off, apps can't be taken off the list.", "Kiskapuk nélkül: nincs plusz perc, nincs szabadnap, appot nem vehetsz le a listáról.")
                })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Got it", "Értem"), color = Brand.Moss) } },
        dismissButton = {
            Row {
                if (onDayOff != null && !store.isStrict && !store.isPaused) TextButton(onClick = { onDismiss(); onDayOff() }) { Text(tr("Day off", "Szabadnap"), color = Brand.Moss) }
                if (onChange != null) TextButton(onClick = { onDismiss(); onChange() }) { Text(tr("Change", "Módosítás"), color = Brand.Moss) }
            }
        },
        containerColor = Brand.Card,
    )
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

@Composable
private fun Para(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)
