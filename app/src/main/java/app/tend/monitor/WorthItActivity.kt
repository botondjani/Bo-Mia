package app.tend.monitor

import app.tend.core.tr

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import app.tend.ui.tappable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tend.core.Mood
import app.tend.data.TendStore
import app.tend.ui.Brand
import app.tend.ui.CharacterView
import app.tend.ui.PopupSheet
import app.tend.ui.PauseLayout
import app.tend.ui.PauseBo
import app.tend.ui.TendIcons
import app.tend.ui.TendTheme

/** One-tap question after a session in a paused app. Feeds the weekly patterns. */
class WorthItActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = TendStore(this)
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val seconds = intent.getLongExtra(EXTRA_SECONDS, 0)
        val minutes = ((seconds + 59) / 60).coerceAtLeast(1)
        val label = runCatching { packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString() }.getOrNull()
        val what = if (minutes == 1L) tr("that minute", "az az egy perc") else tr("those $minutes minutes", "az a $minutes perc")

        // Ignore back presses and scrim taps for a moment: they were meant for the app being closed.
        val shownAt = android.os.SystemClock.uptimeMillis()
        val dismiss = { if (android.os.SystemClock.uptimeMillis() - shownAt > GUARD_MS) finish() }
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = dismiss()
        })
        val worn = store.wornAccessories
        setContent {
            TendTheme {
                androidx.compose.runtime.CompositionLocalProvider(app.tend.ui.LocalAccessories provides worn) {
                PopupSheet(onDismiss = dismiss, centered = true) {
                    PauseLayout(
                        pkg, label, note = tr("$minutes min", "$minutes perc"),
                        figure = { PauseBo(store.avatar, Mood.HAPPY) },
                        title = androidx.compose.ui.text.AnnotatedString(tr("Was $what worth it?", "Megérte $what?")),
                        body = tr("Just for you: it shapes your weekly patterns.", "Csak neked szól: ebből áll össze a heti mintázatod."),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                Triple("face_yes", "Yes", Brand.Mint),
                                Triple("face_meh", "Kind of", Brand.Sunny),
                                Triple("face_no", "Not really", Brand.Coral),
                            ).forEach { (icon, answer, tint) ->
                                // The answer is kept as it is (the patterns count it); only what's shown is translated.
                                val shown = when (answer) { "Yes" -> tr("Yes", "Igen"); "Kind of" -> tr("Kind of", "Valamennyire"); else -> tr("Not really", "Nem igazán") }
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Brand.Card)
                                        .tappable(label = shown) { if (android.os.SystemClock.uptimeMillis() - shownAt > GUARD_MS) { store.logAnswer("worth_it", pkg, answer, seconds); finish() } }
                                        .padding(vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(tint.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { TendIcons.Glyph(icon, 30.dp) }
                                    Text(shown, style = MaterialTheme.typography.labelLarge, color = Brand.Ink, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        private const val GUARD_MS = 1000L
        private const val EXTRA_SECONDS = "seconds"
        fun intent(context: Context, pkg: String, seconds: Long) = Intent(context, WorthItActivity::class.java)
            .putExtra(EXTRA_PKG, pkg)
            .putExtra(EXTRA_SECONDS, seconds)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
    }
}
