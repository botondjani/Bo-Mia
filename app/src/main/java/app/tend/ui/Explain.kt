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
import app.tend.core.Coins
import app.tend.core.BudgetConfig

/** Two currencies, kept apart: minutes are for your apps, coins are for the garden. */

@Composable
fun MinutesDialog(cfg: BudgetConfig, canClose: Boolean = true, onDismiss: () -> Unit) = Sheet(tr("Your minutes", "A perceid"), onDismiss) {
    Para(tr("Time in the apps you picked: ${cfg.freeMinutes} min every day. Putting the phone down doesn't add minutes: it grows your garden.", "Ennyi időd van a kiválasztott appokra: naponta ${cfg.freeMinutes} perc. A Telefon le nem ad perceket: a kertedet növeszti."))
    Para(
        if (canClose) tr("At 0, the picked apps stay closed for the rest of the day. Midnight starts a fresh day.", "Nullánál a kiválasztott appok a nap végéig zárva maradnak. Éjfélkor új nap indul.")
        else tr("At 0 you get a notification, but the apps stay open: without \"display over other apps\" tend can't close them. Turn it on in Settings.", "Nullánál értesítést kapsz, de az appok nyitva maradnak: a „megjelenítés más appok fölött” engedély nélkül a tend nem tudja bezárni őket. A Beállításokban kapcsolhatod be."),
    )
    Para(tr("Once a day, if it really can't wait: 5 minutes for ${app.tend.core.Coins.BORROW} coins, from the pause screen (not in strict mode). Otherwise coins never turn into minutes.", "Naponta egyszer, ha tényleg nem várhat: 5 perc ${app.tend.core.Coins.BORROW} érméért, a Megállítóról (Szigorú fokozatban nem). Máskülönben a érméből sosem lesz perc."))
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
