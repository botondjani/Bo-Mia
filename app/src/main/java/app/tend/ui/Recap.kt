package app.tend.ui

import app.tend.core.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.tween
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tend.core.Avatar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.asImageBitmap
import app.tend.core.Mood
import app.tend.core.Recap

@Composable
fun RecapScreen(
    avatar: Avatar,
    recap: Recap,
    /** What grew today (and wilted). */
    plants: List<app.tend.core.Plant> = emptyList(),
    reminderHour: Int?,
    onReminder: (Boolean) -> Unit,
    onGoodNight: () -> Unit,
) = Column(
    Modifier.fillMaxSize().background(Brand.Sage).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(tr("TONIGHT'S RECAP", "A MA ESTI ÖSSZEFOGLALÓ"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
    Text(
        if (recap.gotBackMinutes > 0) tr("You got back ${duration(recap.gotBackMinutes)}", "Ennyit nyertél vissza: ${duration(recap.gotBackMinutes)}") else tr("Today used it all", "A mai nap mindet elvitte"),
        style = MaterialTheme.typography.headlineLarge,
    )
    Text(
        if (recap.tonightCoins > 0) tr("Minutes you could have scrolled, and didn't. +${recap.tonightCoins} coins at midnight.", "Percek, amiket elgörgethettél volna, de nem tetted. Éjfélkor +${recap.tonightCoins} érme.")
        else tr("That happens. Tomorrow's a fresh start.", "Előfordul. Holnap tiszta lappal indulunk."),
        style = MaterialTheme.typography.bodyLarge, color = Brand.Muted,
    )

    // Tonight's harvest: what grew today, and Bo by it.
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("TODAY'S GARDEN", "A MAI KERT"), style = MaterialTheme.typography.labelSmall)
                Text(
                    if (plants.isEmpty()) tr("Nothing planted today. Tomorrow, maybe?", "Ma nem ültettél semmit. Holnap talán?")
                    else gardenLine(plants) + tr(" · +${app.tend.core.Garden.summary(plants).minutes} coins", " · +${app.tend.core.Garden.summary(plants).minutes} érme"),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            CharacterView(avatar, Mood.SLEEPY, 64.dp, lightweight = true)
        }
        if (plants.isNotEmpty()) GardenBed(plants, minRows = 1)
    }

    if (recap.worthItAnswers > 0) Card {
        Text(tr("WORTH IT? TODAY", "MEGÉRTE? MA"), style = MaterialTheme.typography.labelSmall)
        Text(
            if (recap.notWorthIt == 0) tr("Every scroll you rated felt worth it. Nice.", "Minden görgetés, amit értékeltél, megérte. Szép.")
            else tr("${recap.notWorthIt} of ${recap.worthItAnswers} scrolls didn't feel worth it.", "${recap.worthItAnswers} görgetésből ${recap.notWorthIt} nem érte meg.") +
                (recap.notWorthAfterHour?.let { tr(" All of them after ${hour(it)}.", " Mind ${hour(it)} után.") } ?: ""),
            style = MaterialTheme.typography.bodyLarge,
        )
    }

    if (reminderHour != null) Card {
        Text(tr("A nudge tomorrow evening?", "Szóljunk holnap este?"), style = MaterialTheme.typography.titleMedium)
        Text(tr("${avatar.displayName} can send one quiet note at ${hour(reminderHour)} when the recap is ready.", "${avatar.displayName} küld egy halk üzenetet ${hour(reminderHour)}-kor, amikor kész az összefoglaló."), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            ChipButton(tr("Yes, remind me", "Igen, szólj"), { onReminder(true) })
            ChipButton(tr("No thanks", "Köszi, nem"), { onReminder(false) }, filled = false)
        }
    }
    Spacer(Modifier.weight(1f))
    PrimaryButton(tr("Good night, ${avatar.displayName}", "Jó éjt, ${avatar.displayName}"), onGoodNight, modifier = Modifier.fillMaxWidth())
}

/**
 * After "Good night": the companion asleep, and what it means: the paused apps rest until 7:00. A
 * tap ends it.
 */
@Composable
fun SleepScreen(avatar: Avatar, onDone: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(7000); onDone() }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1C2B47), Color(0xFF2B4A4A))))
            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDone)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CharacterView(avatar, Mood.SLEEPING, 180.dp)
        Text(tr("Good night", "Jó éjt"), style = MaterialTheme.typography.headlineMedium, color = Color(0xFFF3EBC8))
        Text(
            tr("Your paused apps rest until 7:00. Only \"Not now\" until then.", "A kiválasztott appjaid 7:00-ig pihennek. Addig csak „Most nem” van."),
            style = MaterialTheme.typography.bodyLarge, color = Color(0xFFF3EBC8).copy(alpha = 0.8f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

private fun duration(minutes: Int) = app.tend.core.InsightsOf.hours(minutes)

private fun hour(h: Int) = if (app.tend.core.Lang.hu) "$h:00" else when {
    h == 0 -> "midnight"
    h < 12 -> "$h am"
    h == 12 -> "noon"
    else -> "${h - 12} pm"
}
