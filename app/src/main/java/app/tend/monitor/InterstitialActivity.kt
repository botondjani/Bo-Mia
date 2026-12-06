package app.tend.monitor

import app.tend.core.tr

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import app.tend.ui.PopupSheet
import app.tend.ui.PauseLayout
import app.tend.ui.PauseBo
import app.tend.ui.plantOnIsland
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.text.AnnotatedString
import app.tend.ui.PrimaryButton
import app.tend.ui.SecondaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tend.MainActivity
import app.tend.core.Budget
import app.tend.health.TaskSync
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.tend.core.Mood
import app.tend.core.Taglines
import app.tend.data.TendStore
import app.tend.ui.Brand
import app.tend.ui.Card
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.aspectRatio
import app.tend.ui.TendTheme
import kotlinx.coroutines.delay

/** The delay screen shown when a blocked app is opened. */
class InterstitialActivity : ComponentActivity() {
    private val store by lazy { TendStore(this) }

    /** What the card shows; refreshed once the background sync has run. */
    private var view by mutableStateOf<View?>(null)

    private data class View(
        val label: String, val locked: Boolean, val opensToday: Int, val delaySeconds: Int, val remaining: Int,
        /** The chosen minutes ran out ("Your 5 minutes are up"). */
        val timeUp: Boolean = false,
        /** The night rest is on: only "Not now" and something better. */
        val scheduled: app.tend.core.LockSchedule? = null,
        /** A session runs: every app waits. */
        val focus: Boolean = false,
        /** Which open this is within the last hour (1 = the first): from the third, the wait grows, and it says why. */
        val thisHour: Int = 0,
        /** The minutes chosen last time, for "your 15 minutes are up". */
        val chosen: Int = 0,
    )

    /** How this pause ended: open, not_now, instead or earn. Logged once; it's what the test measures. */
    private var decided = false
    private var pkgName = ""

    private fun decide(what: String) {
        if (decided) return
        decided = true
        store.logAnswer("pause", pkgName, what)
    }

    override fun onResume() {
        super.onResume()
        // Seen: the monitor won't put it up again for this opening, even if Android tells it late.
        shownAt = System.currentTimeMillis()
    }

    override fun onStop() {
        super.onStop()
        // Left without a choice (home key, a call): the app wasn't opened from here.
        if (!isChangingConfigurations) {
            // Left with Home (not "Not now"): the monitor mustn't bring the same pause back as it closes.
            if (!decided && !intent.getBooleanExtra(EXTRA_FOCUS, false)) { leftWithHomePkg = pkgName; leftWithHomeAt = System.currentTimeMillis() }
            decide("left")
            // Never come back with an old countdown: the next open starts a fresh pause.
            finish()
        }
    }

    /** Another app opened while this pause is still up: the pause is for that one now. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra(EXTRA_PKG) == pkgName && intent.getBooleanExtra(EXTRA_FOCUS, false) == this.intent.getBooleanExtra(EXTRA_FOCUS, false)) return
        decide("left")
        // A fresh pause from the start (its own countdown), not this one with another name on it.
        finish()
        startActivity(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: return finish()
        pkgName = pkg
        if (savedInstanceState == null) store.countHealth("shown")
        val label = runCatching { packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString() }.getOrDefault(pkg)
        // An activity on its timer: every app waits; a screen of its own (not a pause: nothing is counted).
        if (intent.getBooleanExtra(EXTRA_FOCUS, false)) {
            decided = true
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = backToIt() })
            val worn = store.wornAccessories
            setContent {
                TendTheme {
                    androidx.compose.runtime.CompositionLocalProvider(app.tend.ui.LocalAccessories provides worn) {
                        PopupSheet(onDismiss = ::backToIt, centered = true) { Focus(pkg, label) }
                    }
                }
            }
            return
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = notNow()
        })
        // Show the card in the very first frame from what we already know...
        val cfg = store.config
        var day = store.today()
        // Locked: the day's minutes are used up.
        val locked = Budget.isLocked(cfg, day)
        val scheduled = store.activeLock(pkg)
        // A scheduled lock isn't an open: it doesn't make the next pause longer.
        val counts = savedInstanceState == null && !locked && scheduled == null
        val earlier = if (counts) store.recordOpen() else 0
        // The first days: the shortest wait, whatever the strictness.
        val delaySeconds = Budget.openDelaySeconds(if (store.gentleDays) app.tend.core.StrictLevel.EASY else store.effectiveStrict, earlier)
        if (counts) day = store.update { it.copy(opensToday = it.opensToday + 1) }
        view = View(
            label, locked, day.opensToday, delaySeconds, Budget.remainingMinutes(cfg, day),
            timeUp = intent.getBooleanExtra(EXTRA_TIME_UP, false),
            thisHour = if (counts) earlier + 1 else 0,
            chosen = store.lastPassMinutes,
            scheduled = scheduled,
        )
        val worn = store.wornAccessories
        setContent {
            TendTheme {
                androidx.compose.runtime.CompositionLocalProvider(app.tend.ui.LocalAccessories provides worn) { view?.let { Sheet(pkg, it) } }
            }
        }
        // ...then catch up quietly: fresh steps or a finished workout may have just earned minutes.
        lifecycleScope.launch {
            withTimeoutOrNull(SYNC_TIMEOUT_MS) { TaskSync.sync(this@InterstitialActivity) }
            val now = store.today()
            view = view?.copy(locked = Budget.isLocked(cfg, now), remaining = Budget.remainingMinutes(cfg, now))
        }
    }

    @Composable
    private fun Sheet(pkg: String, v: View) = PopupSheet(onDismiss = ::notNow, centered = true) {
        when {
            v.scheduled != null -> Scheduled(pkg, v, v.scheduled)
            v.locked -> Locked(pkg, v)
            else -> Delay(pkg, v)
        }
    }

    @Composable
    private fun ColumnScope.Delay(pkg: String, v: View) {
        var left by rememberSaveable { mutableIntStateOf(v.delaySeconds) }
        LaunchedEffect(Unit) { while (left > 0) { delay(1000); left-- } }
        val openFor = { minutes: Int ->
            decide("open_$minutes")
            TaskSync.giveUp(this@InterstitialActivity) // opening a paused app ends a running session: its plant wilts
            store.grantPass(pkg, minutes)
            packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            finish()
        }
        // Simple on purpose: which app, Bo while the wait runs out, one line, and the ways out and in.
        PauseLayout(
            pkg, v.label,
            note = if (v.timeUp) tr("time's up", "lejárt az idő") else tr("${ordinal(v.opensToday)} open today", "ma ${v.opensToday}. megnyitás"),
            figure = { PauseBo(store.avatar, Mood.SCROLLING, progress = if (v.delaySeconds > 0) 1f - left / v.delaySeconds.toFloat() else null) },
            title = app.tend.ui.brandTend(
                if (v.timeUp) { if (v.chosen > 0) tr("You chose ${v.chosen} minutes, and they're up.", "${v.chosen} percet választottál, letelt.") else tr("Those were your minutes. Still worth it?", "Ennyi volt a kért időd. Megéri még?") }
                else Taglines.forOpen(v.opensToday, store.avatar.displayName),
            ),
            fact = "hourglass" to when {
                store.focusStartedAt > 0 -> tr("${v.remaining}\u00A0min left today · opening wilts your plant", "Ma még ${v.remaining}\u00A0perc · a megnyitás elhervasztja a növényed")
                // From the third open within an hour the wait grows: it says so, with why.
                v.thisHour >= 3 && !v.timeUp -> tr("${v.remaining}\u00A0min left · ${ordinal(v.thisHour)} open this hour, so ${v.delaySeconds}\u00A0s", "Ma még ${v.remaining}\u00A0perc · ebben az órában ${v.thisHour}. alkalom, ezért ${v.delaySeconds}\u00A0mp")
                else -> tr("${v.remaining}\u00A0min left today", "Ma még ${v.remaining}\u00A0perced van")
            },
        ) {
            // A friend planting right now: the one suggestion worth a button.
            app.tend.data.Friends.atFire(this@InterstitialActivity).firstOrNull()?.let { f ->
                SecondaryButton(tr("Plant alongside ${f.name}", "Ültess ${f.name} mellé"), {
                    decide("instead")
                    startActivity(Intent(this@InterstitialActivity, MainActivity::class.java).putExtra(app.tend.reminder.RecapReminder.EXTRA_OPEN, app.tend.data.Friends.OPEN_JOIN)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    finish()
                })
            }
            PrimaryButton(notNowLabel(), ::notNow)
            // After the wait, one way in: open until you leave it; its time comes off the day's minutes.
            SecondaryButton(
                if (left > 0) tr("Open ${v.label} · $left", "${v.label} megnyitása · $left") else tr("Open ${v.label}", "${v.label} megnyitása"),
                { openFor(0) }, enabled = left == 0,
            )
        }
    }

    /** The night rest: no way in until morning, only something better or "Not now". */
    @Composable
    private fun ColumnScope.Scheduled(pkg: String, v: View, lock: app.tend.core.LockSchedule) {
        val instead = insteadSuggestion()
        PauseLayout(
            pkg, v.label, note = tr("night rest", "éjszakai pihenő"),
            figure = { PauseBo(store.avatar, Mood.SLEEPING) },
            title = AnnotatedString(tr("Good night! The apps rest until ${"%d:00".format(lock.to)}.", "Jó éjt! ${"%d:00".format(lock.to)}-ig pihennek az appok.")),
            body = if (store.isStrict) tr("Strict mode is on, so it stays this way until morning.", "Szigorú mód van, így reggelig ez marad.")
                else tr("You can change the night rest in tend's settings.", "Az éjszakai pihenőt a tend beállításaiban módosíthatod."),
        ) {
            if (instead != null) PrimaryButton(instead.first, { decide("instead"); instead.second() })
            SecondaryButton(notNowLabel(), ::notNow)
        }
    }

    /** The day's minutes are gone: in again tomorrow. */
    @Composable
    private fun ColumnScope.Locked(pkg: String, v: View) = PauseLayout(
        pkg, v.label, note = tr("out of minutes", "elfogytak a percek"),
        figure = { PauseBo(store.avatar, Mood.TIRED) },
        title = AnnotatedString(if (store.unlockable > 0) tr("That's all that's open now.", "Most ennyi volt nyitva.") else tr("That's all for today.", "Mára ennyi volt.")),
        // More can open with the phone down: minute for minute, up to the day's.
        body = if (store.unlockable > 0) tr("Put the phone down: every minute it rests opens one more (up to ${store.unlockable} today).", "Tedd le a telefont: minden letett perc egy újat nyit (ma még ${store.unlockable}).")
            else tr("Tomorrow starts fresh. Till then, the time can grow something.", "Holnap tiszta lappal indulsz. Addig nőhet belőle valami."),
    ) {
        PrimaryButton(tr("Plant something instead", "Ültess inkább valamit"), {
            decide("instead")
            startActivity(Intent(this@InterstitialActivity, MainActivity::class.java).putExtra(app.tend.reminder.RecapReminder.EXTRA_OPEN, app.tend.reminder.RecapReminder.OPEN_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        })
        SecondaryButton(notNowLabel(), ::notNow)
    }

    private fun notNow() { decide("not_now"); leftWithHomePkg = pkgName; leftWithHomeAt = System.currentTimeMillis(); goHome() }

    /** During an activity: back to it (tend's own screen shows the time left). */
    private fun backToIt() {
        // Home first, tend on top of it: leaving tend again lands on the home screen, not back in the
        // app that was waiting underneath (which would bring this pop-up up a second time).
        startActivities(arrayOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        ))
        finish()
    }

    /**
     * An activity runs on its timer, and another app was opened: it waits too, like all of them.
     * Back to it, or (held for a moment) end the activity and open the app after all.
     */
    @Composable
    private fun ColumnScope.Focus(pkg: String, label: String) {
        val sp = store.focusSpecies
        val total = store.focusTask.target * 60f
        var secs by androidx.compose.runtime.remember { mutableIntStateOf((TaskSync.focusSecondsLeft(store) ?: 0L).toInt()) }
        LaunchedEffect(Unit) { while (true) { delay(5_000); secs = (TaskSync.focusSecondsLeft(store) ?: 0L).toInt(); if (secs <= 0) backToIt() } }
        val left = (secs + 59) / 60
        PauseLayout(
            pkg, label, note = tr("resting", "pihen"),
            // The plant itself, as far as it's grown, and the ring as far as its time has gone.
            figure = {
                val grown = (1f - secs / total).coerceIn(0.4f, 1f)
                app.tend.ui.PauseRound(1f - secs / total) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        plantOnIsland(sp, app.tend.core.Bloom.of(store.focusTask.target).size, size.width, size.height, 3, growth = grown, scale = 1.25f)
                    }
                }
            },
            title = AnnotatedString(tr("${sp.the.replaceFirstChar { it.uppercase() }} is growing: $left min to go.", "${sp.the.replaceFirstChar { it.uppercase() }} nő: még $left perc.")),
            body = tr("Every app rests until then; opening one wilts it. Calls and the clock stay open.", "Addig minden app pihen; ha megnyitsz egyet, elhervad. A hívások és az óra elérhetők."),
        ) {
            PrimaryButton(tr("Back to it", "Vissza hozzá"), ::backToIt)
            app.tend.ui.HoldToConfirm(tr("Hold: it wilts, and $label opens", "Nyomva tartva elhervad, és megnyílik: $label")) {
                app.tend.data.Stats.log(this@InterstitialActivity, "focus_left")
                TaskSync.giveUp(this@InterstitialActivity)
                packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
                finish()
            }
        }
    }

    /**
     * Instead of the app: a friend phone-free at the fire right now (join them), or the next
     * activity, by name and what it brings (to tend, with the activities in view).
     */
    private fun insteadSuggestion(): Pair<String, () -> Unit>? {
        fun open(extra: String) {
            startActivity(Intent(this, MainActivity::class.java).putExtra(app.tend.reminder.RecapReminder.EXTRA_OPEN, extra)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        }
        app.tend.data.Friends.atFire(this).firstOrNull()?.let { f -> return tr("Plant alongside ${f.name}", "Ültess ${f.name} mellé") to { open(app.tend.data.Friends.OPEN_JOIN) } }
        return tr("Put the phone down with ${store.avatar.displayName}", "Tedd le a telefont ${store.avatar.displayName} társaságában") to { open(app.tend.reminder.RecapReminder.OPEN_HOME) }
    }

    /** "Not now", and what it earns while today's coins for it last. */
    private fun notNowLabel() = store.nextNotNowCoins.let { if (it > 0) tr("Not now · +$it coins", "Most nem · +$it érme") else tr("Not now", "Most nem") }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun ordinal(n: Int) = n.toString() + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }

    companion object {
        /** When a pause last came on screen (the monitor runs in the same process and reads it). */
        @Volatile var shownAt = 0L
        /** The app whose pause was last left without a choice (Home), and when. */
        @Volatile var leftWithHomePkg: String? = null
        @Volatile var leftWithHomeAt = 0L

        private const val EXTRA_PKG = "pkg"
        private const val SYNC_TIMEOUT_MS = 3000L
        private const val EXTRA_TIME_UP = "time_up"
        private const val EXTRA_FOCUS = "focus"

        /** Replying to a message: in at once, for this long. */
        private const val REPLY_MINUTES = 2

        fun intent(context: Context, pkg: String, timeUp: Boolean = false, focus: Boolean = false) = Intent(context, InterstitialActivity::class.java)
            .putExtra(EXTRA_PKG, pkg)
            .putExtra(EXTRA_TIME_UP, timeUp)
            .putExtra(EXTRA_FOCUS, focus)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
    }
}
