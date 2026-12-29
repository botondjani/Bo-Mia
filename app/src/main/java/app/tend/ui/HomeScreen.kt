package app.tend.ui

import app.tend.core.tr

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.material3.minimumInteractiveComponentSize
import app.tend.core.Avatar
import app.tend.core.Budget
import app.tend.core.BudgetConfig
import app.tend.core.DayState
import app.tend.core.Moods
import app.tend.core.TaskDef
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    avatar: Avatar,
    cfg: BudgetConfig,
    day: DayState,
    isEvening: Boolean,
    permissions: Permissions,
    focusSecondsLeft: Long?,
    onShareCrash: (() -> Unit)?,
    onFixPermissions: () -> Unit,
    onStartFocus: (TaskDef) -> Unit,
    onOpenSettings: () -> Unit,
    /** A day off from all rules (one day), and the rules' settings. */
    onDayOff: () -> Unit = {},
    onChangeRules: () -> Unit = {},
    /** The seeds to plant, the one chosen, and choosing one. */
    seeds: List<app.tend.core.Species> = listOf(app.tend.core.Species.DAISY),
    seed: app.tend.core.Species = app.tend.core.Species.DAISY,
    onSeed: (app.tend.core.Species) -> Unit = {},
    /** Every plant, the screen time and the picked apps' time by day: for the week's card. */
    garden: List<app.tend.core.Plant> = emptyList(),
    screenDays: Map<java.time.LocalDate, Int> = emptyMap(),
    appDays: Map<java.time.LocalDate, Int> = emptyMap(),
    coins: Int = 0,
    onOpenGarden: () -> Unit = {},
    /** The shop, for more seeds (from the seed picker). */
    onOpenShop: (() -> Unit)? = null,
    /** Logged days, for the week's chart (today is drawn live from [day]). */
    history: List<app.tend.core.DaySummary> = emptyList(),
    /** On a break until then (epoch ms); in the past = none. */
    pausedUntil: Long = 0,
    onResume: () -> Unit = {},
    /** The settings were rearranged and that hasn't been said yet; [onSettingsMoved] opens them and it's said. */
    settingsMoved: Boolean = false,
    onSettingsMoved: () -> Unit = {},
    /** The weekend: the week's look back is ready (until it's opened). */
    recapReady: Boolean = false,
    onRecap: () -> Unit = {},
    /** Friends phone-free right now, and joining them. */
    atFire: List<app.tend.data.Friends.AtFire> = emptyList(),
    onJoin: (app.tend.data.Friends.AtFire) -> Unit = {},
    /** Strict mode: good night can't be undone before 7:00. */
    strict: Boolean = false,
    /** Opens the full picture: time won back, the weeks, each app. */
    onOpenInsights: () -> Unit = {},
    /** Ask once whether anonymous usage counts may be shared; answered with true or false. */
    askStats: Boolean = false,
    onStats: (Boolean) -> Unit = {},
    /** The length of the last "phone down" (15 to 120 minutes), and saying a new one. */
    timerMinutes: Int = app.tend.data.TendStore.DEFAULT_FOCUS_MINUTES,
    onTimerMinutes: (Int) -> Unit = {},
    onFriendsChanged: () -> Unit = {},
    /** Opens the friends sheet once (from a note), then [onFriendsShown]. */
    openFriends: Boolean = false,
    onFriendsShown: () -> Unit = {},
    openInvite: Boolean = false,
    /** Logged in (else home offers an account once, among the next steps: setup doesn't ask). */
    signedIn: Boolean = true,
    onOpenAccount: () -> Unit = {},
    /** A friend calling you to the campfire just now (their name). */
    fireCall: String? = null,
    onAnswerCall: () -> Unit = {},
    onDismissCall: () -> Unit = {},
    /** Opens today on its own page (from today's garden). */
    onOpenToday: () -> Unit = {},
    /** Minutes still to open today with the phone down (each minute down opens one). */
    unlockable: Int = 0,
    /** The first week: days left of the gentle start (null after). */
    gentleDaysLeft: Int? = null,
    onGentleSeen: () -> Unit = {},
    /** Show the next steps; called when they're put away. */
    showNextSteps: Boolean = false,
    /** Once, on Android 15+: how to hide Android's "displaying over other apps" note; [onOverlayNoteTip] when seen. */
    overlayNoteTip: Boolean = false,
    onOverlayNoteTip: () -> Unit = {},
    widgetPlaced: Boolean = false,
    /** A phone-free session the phone interrupted, shown once. */
    brokenTimer: Boolean = false,
    onDismissBroken: () -> Unit = {},
    onNextStepsDone: () -> Unit = {},
    /** The week-later return of the next steps: only the battery and the account. */
    nextStepsImportantOnly: Boolean = false,
    /** Back after a few days away: Bo says welcome back. */
    welcomeBack: Boolean = false,
    /** The phone may stop tend in the background (battery optimisation is on for it). */
    batteryRisk: Boolean = false,
    /** It did stop it for a while: say so on home, with the fix. */
    monitorSlept: Boolean = false,
    onKeepAwake: () -> Unit = {},
    /** Notes haven't been offered yet: the last of the next steps. */
    notesOff: Boolean = false,
    onAllowNotes: () -> Unit = {},
    /** Asks the launcher to place the widget in its own dialog; false when it can't. */
    onAddWidget: () -> Boolean = { false },
) {
    var widgetGuide by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (widgetGuide) WidgetGuideDialog(avatar) { widgetGuide = false }
    var explain by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val origins = rememberOrigins()
    // How the minutes work: out of the line tapped, and back into it.
    if (explain) ExpandFrom(origins, "minutes", onClosed = { explain = false }, overPage = true, fromColor = Brand.Sage, color = Brand.Card) { close ->
        MinutesDialog(cfg, canClose = permissions.overlay, onDayOff = onDayOff, onChange = onChangeRules, onDismiss = close)
    }
    val remaining = Budget.remainingMinutes(cfg, day)
    val context = androidx.compose.ui.platform.LocalContext.current
    // The page fills the screen (the week's garden takes the rest) and still gives a little when pulled.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
    val screenH = maxHeight
    FillLastColumn(
        // Small enough that the page fits the screen with the week row too (only a small phone scrolls).
        Space.m, minLast = 200.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f),
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = Space.xs, bottom = Space.m).heightIn(min = screenH - Space.xs - Space.m),
    ) {
        // The same header as every page; here the small line also says today's minutes (a tap: how they work).
        PageHeader(greeting(), coins, onOpenShop, onOpenSettings) {
            Row(Modifier.origin(origins, "minutes").tappable(label = tr("How the minutes work", "Hogyan működnek a percek")) { explain = true }, verticalAlignment = Alignment.CenterVertically) {
                val left = when {
                    remaining > 0 -> tr("$remaining min left", "$remaining perc maradt")
                    // More opens with the phone down: not "gone".
                    unlockable > 0 -> tr("more opens with the phone down", "a letett telefon nyit többet")
                    else -> tr("no minutes left", "elfogyott a keret")
                }
                FitText(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(day.date.format(DateTimeFormatter.ofPattern(tr("MMM d", "MMM d."), app.tend.core.Lang.locale)) + " · ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(if (remaining > 0 || unlockable > 0) Brand.Moss else Brand.Coral, fontWeight = androidx.compose.ui.text.font.FontWeight(700)))
                        append(left)
                    },
                    MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // Bo speaks up only when it matters: minutes running low or gone, or back after a while.
        val left = Budget.remainingMinutes(cfg, day)
        if (welcomeBack || left < app.tend.core.Moods.LOW_BUDGET_MINUTES) Row(
            Modifier.fillMaxWidth().surface(radius = 20.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            // Few minutes left: the hourglass, nearly run down (drawn: it's Bo's own prop).
            val low = Moods.low(cfg, day)
            CharacterView(avatar, app.tend.core.Moods.atNight(Moods.of(cfg, day), isEvening), 48.dp, lightweight = low, prop = if (low) app.tend.ui.Prop.HOURGLASS else app.tend.ui.Prop.NONE)
            Spacer(Modifier.width(10.dp))
            Text(Moods.line(cfg, day, welcomeBack, canClose = permissions.overlay, unlockable = unlockable), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.weight(1f))
        }

        // One main thing to do, by the moment: a day off, a friend at the fire, or putting the phone down.
        val now = System.currentTimeMillis()
        val main = when {
            pausedUntil > now -> "rest"
            focusSecondsLeft == null && atFire.isNotEmpty() -> "fire"
            focusSecondsLeft == null && fireCall != null -> "call"
            else -> "phone"
        }
        @Composable
        fun PhoneDown() {
            // Phone down for as long as you like (15 to 120 minutes), and every app waits.
            if (focusSecondsLeft == null) {
                var minutes by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(app.tend.core.Tasks.clampTimer(timerMinutes)) }
                PlantCard(seeds, seed, onSeed, onOpenShop, minutes, { minutes = it; onTimerMinutes(it) }, unlocks = minOf(app.tend.core.Budget.unlockFor(minutes, strict), unlockable)) { onStartFocus(app.tend.core.Tasks.timer(minutes)) }
            }
        }
        when (main) {
            "rest" -> {
                if (pausedUntil > System.currentTimeMillis()) Notice("sun", tr("Day off until ${breakEnd(pausedUntil)}", "Szabadnap eddig: ${breakEnd(pausedUntil)}"), tr("No pauses, locks or counting. Tap to come back.", "Nincs Megállító, zárás, számolás. Koppints, ha visszajönnél."), onResume)
            }
            "fire" -> atFire.firstOrNull()?.let { f ->
                // A friend at the fire: join them.
                val until = java.time.Instant.ofEpochMilli(f.until).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
                Notice(
                    "friends", tr("${f.name}${if (atFire.size > 1) " and ${atFire.size - 1} more" else ""} planting now", "${f.name}${if (atFire.size > 1) " és még ${atFire.size - 1} barátod" else ""} most ültet"),
                    tr("Until ${"%d:%02d".format(until.hour, until.minute)}. Plant alongside them.", "${"%d:%02d".format(until.hour, until.minute)}-ig nő a növénye. Ültess mellé."), { onJoin(f) },
                )
            }
            "call" -> if (fireCall != null) Column(
                // A friend calling to the fire (nobody's there yet): one tap puts your phone down too.
                Modifier.fillMaxWidth().surface(radius = 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("$fireCall asks you to plant together", "$fireCall hív, hogy ültessetek együtt"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Put your phones down together.", "Tegyétek le együtt a telefont."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipButton(tr("Plant", "Ültetek"), onAnswerCall)
                    ChipButton(tr("Not now", "Most nem"), onDismissCall, filled = false)
                }
            }
            else -> PhoneDown()
        }

        // What needs a look (a permission, a crash…): one directly, more under "To do (n)".
        val todo = mutableListOf<@Composable () -> Unit>()
        var overlayHelp by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        if (onShareCrash != null) todo += { Notice("alert", tr("tend crashed last time", "A tend legutóbb összeomlott"), tr("Sorry! Tap to share the crash report.", "Bocsánat! Koppints, és megoszthatod a hibajelentést."), onShareCrash) }
        when {
            !permissions.usageAccess -> todo += { Notice("alert", tr("Limited mode", "Korlátozott mód"), tr("${avatar.displayName} can't see screen time. Tap to turn it on.", "${avatar.displayName} nem látja a képernyőidőt. Koppints, és bekapcsolhatod."), onFixPermissions) }
            !permissions.overlay -> todo += {
                Notice(
                    "alert", if (remaining <= 0) tr("Out of minutes, but your apps are open", "Elfogytak a percek, de az appjaid nyitva vannak") else tr("No pause before scrolling", "Nincs Megállító görgetés előtt"),
                    if (remaining <= 0) tr("tend can only notify you, not close them. Tap to fix.", "A tend csak értesíteni tud, bezárni nem. Koppints, és megjavítjuk.") else tr("Only a notification for now. Tap to fix.", "Egyelőre csak értesítés jön. Koppints, és megjavítjuk."), onFixPermissions,
                )
            }
        }
        if (brokenTimer) todo += {
            Notice("sparkle", tr("The phone came back a little early", "A telefon kicsit korán került elő"), tr("Tap to put this away, and try again later.", "Koppints, és eltűnik. Később újra megpróbálhatod."), onDismissBroken)
        }
        if (main != "fire" && focusSecondsLeft == null) atFire.firstOrNull()?.let { f ->
            todo += { Notice("friends", tr("${f.name} is planting", "${f.name} most ültet"), tr("Plant alongside them.", "Ültess mellé."), { onJoin(f) }) }
        }
        if (settingsMoved) todo += { Notice("sparkle", tr("Settings, rearranged", "Átrendeztük a beállításokat"), tr("Everything's still there, in a clearer place. Tap to have a look.", "Minden megvan, csak logikusabb helyen. Koppints, és megnézheted."), onSettingsMoved) }
        // Android 15 and later: once, how to quiet Android's own "displaying over other apps" note.
        if (overlayNoteTip) todo += { Notice("sparkle", tr("Android's \"over other apps\" note bothers you?", "Zavar az Android „other apps” értesítése?"), tr("Tap to see how to hide it.", "Koppints, és megmutatjuk, hogyan rejtheted el."), { overlayHelp = true }) }
        // The first days, said once: a tap and it's put away.
        gentleDaysLeft?.let { left ->
            todo += {
                Notice("sparkle", tr("Easy does it: the first days", "Lassan a testtel: az első napok"),
                    (if (left <= 1) tr("Today still the shortest pause; from tomorrow your evening and work locks start.", "Ma még a legrövidebb a Megállító; holnaptól élnek az esti és a munkaidős zárak.")
                    else tr("The shortest pause for now; the evening and work locks start on day 3.", "Egyelőre a legrövidebb a Megállító; az esti és a munkaidős zárak a 3. naptól élnek.")) + tr(" Tap to put this away.", " Koppints, és eltűnik."), onGentleSeen)
            }
        }
        if (overlayHelp) androidx.compose.material3.AlertDialog(
            onDismissRequest = { overlayHelp = false; onOverlayNoteTip() },
            title = { Text(tr("Hide Android's note", "Az Android értesítésének elrejtése")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Android shows it while tend can bring the pause up over other apps. tend works the same without it.", "Az Android akkor mutatja, amikor a tend más appok fölé tudja hozni a Megállítót. A tend nélküle is ugyanúgy működik."))
                    Text(tr("1. Pull down the notifications.\n2. Hold \"tend is displaying over other apps\".\n3. Turn it off.", "1. Húzd le az értesítéseket.\n2. Tartsd nyomva: „tend is displaying over other apps”.\n3. Kapcsold ki."))
                    if (app.tend.BuildConfig.PLAY) Text(tr("Or turn on Precise mode (Settings → Picked apps, \"Reels & Shorts only\"): with it, the note doesn't come at all.", "Vagy kapcsold be a Pontos módot (Beállítások → Kiválasztott appok, „Csak Reels és Shorts”): azzal az értesítés meg sem jelenik."), color = Brand.Muted)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { overlayHelp = false; onOverlayNoteTip() }) { Text(tr("Got it", "Értem"), color = Brand.Moss) } },
            containerColor = Brand.Card,
        )
        // The phone may stop tend in the background: the fix, as a to-do like the rest.
        if (batteryRisk) todo += {
            Notice(
                "alert", if (monitorSlept) tr("${avatar.displayName} fell asleep in the background", "${avatar.displayName} elaludt a háttérben") else tr("Keep ${avatar.displayName} awake", "Maradjon ébren: ${avatar.displayName}"),
                tr("Your phone may stop tend in the background. Tap to allow it to run.", "A telefonod leállíthatja a tendet a háttérben. Koppints, és engedélyezd."), onKeepAwake,
            )
        }
        // Sunday's look back on the week: on its own, never folded into the to-dos.
        if (recapReady) Notice("sparkle", tr("Your week, looked back on", "Kész a heti visszatekintőd"), tr("How it went, what the pause did, and a card to share.", "Hogy ment a heted, mit ért a Megállító, és egy megosztható kártya."), onRecap)
        TodoList(todo)

        if (main != "phone") PhoneDown()

        // The week at a glance: which days something grew.
        // The week's run: a tap opens the streak, out of the strip and back into it.
        var streakOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        WeekStrip(garden, Modifier.origin(origins, "streak")) { streakOpen = true }
        if (streakOpen) ExpandFrom(origins, "streak", onClosed = { streakOpen = false }, overPage = true, color = Brand.Card) { close -> StreakCard(garden, close) }

        TodayGardenCard(garden, screenDays, avatar = avatar, onOpenToday = onOpenToday, onOpen = onOpenGarden)
    }
    }
}

/** The header: the date, a greeting, today's minutes (left, of the day's), and one round button: [button]. */
private fun greeting(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> tr("Good morning", "Jó reggelt")
    in 12..17 -> tr("Good afternoon", "Szép napot")
    else -> tr("Good evening", "Szép estét")
}

/** The sky behind the phone-down screen: day, dusk or night (the dark theme is always night). */
private class Sky(val top: Color, val bottom: Color, val ink: Color, val soft: Color, val night: Boolean)

private fun skyNow(): Sky {
    val h = java.time.LocalTime.now().hour
    return when {
        Brand.dark || h >= 21 || h < 6 -> Sky(Color(0xFF101B33), Color(0xFF26385A), Color(0xFFF1F4FA), Color(0xFFB7C3DB), true)
        h >= 17 -> Sky(Color(0xFFF7D9C8), Color(0xFFE6E3F2), Color(0xFF2A2238), Color(0xFF6E6478), false)
        else -> Sky(Color(0xFFCDE7F4), Color(0xFFF2F8EE), Color(0xFF1D2A23), Color(0xFF5E6A63), false)
    }
}

/**
 * While the phone is down, the whole screen is the moment: a sky for the time of day with motes drifting
 * (stars at night), the time left, a ring filling around the island where the plant grows (and sways), Bo
 * beside it (tap him, and he talks; he says so when the plant gets finer), and giving up as a 7-second
 * hold. Nothing else: the plant itself shows how far it has come.
 */
@Composable
fun FocusTimerScreen(avatar: Avatar, task: TaskDef, species: app.tend.core.Species, secondsLeft: Long, onCancel: () -> Unit) {
    val sky = androidx.compose.runtime.remember { skyNow() }
    val appear = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(700)) }
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "focus")
    val sway by t.animateFloat(-1f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(3200, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "sway")
    val drift by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(24_000, easing = androidx.compose.animation.core.LinearEasing)), label = "drift")

    val total = task.target * 60L
    val elapsedMin = ((total - secondsLeft) / 60).toInt()
    val progress = ((total - secondsLeft).toFloat() / total).coerceIn(0f, 1f)
    val target = app.tend.core.Bloom.of(species, task.target)
    // A gift grows splendid however long: through every stage, by how far along it is.
    val now = if (species.gift) app.tend.core.Bloom.entries[(progress * (app.tend.core.Bloom.entries.size - 1)).toInt()]
        else app.tend.core.Bloom.entries.last { elapsedMin >= it.from && it.ordinal <= target.ordinal }

    // Bo. A tap: he hops, a heart rises, and he answers, by how far along it is. Tap him fast, and it
    // tickles. Tap the plant, and it wiggles while he says it's still small, or shows it off. He speaks up
    // himself when it gets finer, at halfway and near the end. At night he dozes off, until you tap him.
    val next = now.next?.takeIf { it.ordinal <= target.ordinal && !species.gift }
    val lines = listOfNotNull(
        tr("Shh, it's growing.", "Psszt, nő."),
        next?.let { n -> tr("${app.tend.core.InsightsOf.hours(n.from - elapsedMin)} more, and it's ${n.title.lowercase()}.", "Még ${app.tend.core.InsightsOf.hours(n.from - elapsedMin)}, és ${n.title.lowercase()} lesz.") },
        tr("You're doing well.", "Jól csinálod."),
        if (sky.night) tr("The stars are out. A good time to rest.", "Kint vannak a csillagok. Jó idő pihenni.") else tr("Look how it's coming along!", "Nézd, hogy halad!"),
        tr("I'll keep an eye on it.", "Figyelek rá."),
        tr("The apps can wait. This can't.", "Az appok várhatnak. Ez nem."),
        speciesLine(species),
        seasonLine(app.tend.core.Season.of(java.time.LocalDate.now())),
    )
    var said by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(if (progress < 0.05f) tr("Here we go! I'll stay right here.", "Kezdjük! Itt leszek melletted.") else tr("I'm here, keeping an eye on it.", "Itt vagyok, vigyázok rá.")) }
    var tap by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var recent by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(listOf<Long>()) }
    var awakeUntil by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis() + 15_000) }
    var lastBloom by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(now) }
    val hop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val wiggle = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val plantWiggle = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val heart = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun shake(a: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) = scope.launch {
        a.snapTo(1f); a.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.2f, stiffness = 140f))
    }
    fun jump() = scope.launch { hop.animateTo(1f, tween(160)); hop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.4f)) }
    val dozing = sky.night && System.currentTimeMillis() > awakeUntil && said == null
    fun pokeBo() {
        val t = System.currentTimeMillis()
        recent = (recent + t).filter { t - it < 2500 }
        tap++
        said = when {
            dozing -> tr("Mm? I'm awake. Still watching it.", "Hm? Ébren vagyok. Figyelek rá.")
            recent.size >= 4 -> { recent = emptyList(); tr("Hee, that tickles!", "Hihi, ez csiklandoz!") }
            else -> lines[tap % lines.size]
        }
        awakeUntil = t + 20_000
        if (said == tr("Hee, that tickles!", "Hihi, ez csiklandoz!")) shake(wiggle) else jump()
        scope.launch { heart.snapTo(0f); heart.animateTo(1f, tween(1100)) }
    }
    // A tap on the island: the plant leans toward where it was touched (harder the further out), and
    // Bo says something about what you did: its flower, the ground, the bare grass, a flurry of taps.
    var plantTaps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(listOf<Long>()) }
    fun pokePlant(at: androidx.compose.ui.geometry.Offset, area: androidx.compose.ui.geometry.Size) {
        tap++
        val t = System.currentTimeMillis()
        plantTaps = (plantTaps + t).filter { t - it < 2500 }
        val pivotX = area.width * 0.4f
        val dx = at.x - pivotX
        val lean = (if (dx < 0) -1f else 1f) * (kotlin.math.abs(dx) / (area.width * 0.22f)).coerceIn(0.4f, 1.3f)
        scope.launch {
            plantWiggle.animateTo(lean, tween(110))
            plantWiggle.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.2f, stiffness = 140f))
        }
        said = when {
            plantTaps.size >= 4 -> { plantTaps = emptyList(); tr("Easy there, it's still growing!", "Hé, óvatosan, még nő!") }
            kotlin.math.abs(dx) > area.width * 0.3f -> tr("Nothing there yet. Maybe next time.", "Ott még nincs semmi. Talán legközelebb.")
            at.y > area.height * 0.68f -> tr("No need to dig: it only needs time.", "Ásni nem kell, csak idő kell neki.")
            at.y < area.height * 0.42f -> if (now.size <= 2) tr("Gently, it's still small!", "Óvatosan, még pici!") else tr("You're tickling its petals!", "Csiklandozod a szirmait!")
            lean > 1f || lean < -1f -> tr("Whoa, it nearly tipped over!", "Hűha, majdnem eldőlt!")
            dx < 0 -> tr("It leans your way. It likes you.", "Feléd hajol. Szeret téged.")
            else -> if (now.size <= 2) tr("Gently, it's still small!", "Óvatosan, még pici!") else tr("Lovely, isn't it?", "Ugye milyen szép?")
        }
        awakeUntil = t + 20_000
    }
    // When it gets finer, Bo goes over and waters it, then back to his place.
    val walk = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    var watering by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val t2 = androidx.compose.animation.core.rememberInfiniteTransition(label = "drip")
    val drip by t2.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(700, easing = androidx.compose.animation.core.LinearEasing)), label = "drip")
    androidx.compose.runtime.LaunchedEffect(now) {
        if (now != lastBloom) {
            said = tr("It's ${now.title.lowercase()} now!", "${now.title} lett belőle!"); lastBloom = now; jump()
            walk.animateTo(1f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            watering = true; shake(plantWiggle)
            kotlinx.coroutines.delay(2600)
            watering = false
            walk.animateTo(0f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }
    val half = progress >= 0.5f
    androidx.compose.runtime.LaunchedEffect(half) { if (half && said == null && progress < 0.55f) said = tr("Halfway there!", "Félúton vagyunk!") }
    val nearEnd = secondsLeft in 1..120
    androidx.compose.runtime.LaunchedEffect(nearEnd) { if (nearEnd) { said = tr("Almost done. Hold on!", "Mindjárt kész, tarts ki!"); jump() } }
    // A line stays just long enough to read; a new tap replaces it at once.
    androidx.compose.runtime.LaunchedEffect(said, tap) { if (said != null) { kotlinx.coroutines.delay(2600); said = null } }
    // Now and then, on his own, Bo goes over to the plant: waters it, or leans in to smell it (and sometimes
    // says so), then back to his place. Not while he's dozing, nor in the middle of something else.
    val lean = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    var reading by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // By day, now and then, a butterfly comes to the plant: round it twice, and off again.
    val visit = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val wings by t2.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(240, easing = androidx.compose.animation.core.LinearEasing)), label = "wings")
    androidx.compose.runtime.LaunchedEffect(Unit) {
        var k = 0
        while (true) {
            kotlinx.coroutines.delay(45_000L + (k * 9_173L) % 30_000L)
            if (sky.night) continue
            visit.snapTo(0f); visit.animateTo(1f, tween(7000, easing = androidx.compose.animation.core.LinearEasing)); visit.snapTo(0f)
            if (k % 2 == 0 && said == null) said = tr("Look, a butterfly!", "Nézd, egy pillangó!")
            k++
        }
    }
    val dozingNow by androidx.compose.runtime.rememberUpdatedState(dozing)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        var k = 0
        while (true) {
            kotlinx.coroutines.delay(30_000L + (k * 7_919L) % 25_000L)
            if (dozingNow || watering || walk.value != 0f || reading) continue
            // Every third time he stays put and reads a little, his book open, while it grows.
            if (k % 3 == 2) {
                reading = true
                if (said == null) said = tr("I'll read a little while it grows.", "Olvasok egy kicsit, amíg nő.")
                kotlinx.coroutines.delay(7000)
                reading = false
                k++
                continue
            }
            walk.animateTo(1f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            if (k % 3 == 0) {
                watering = true; shake(plantWiggle)
                kotlinx.coroutines.delay(2200)
                watering = false
            } else {
                lean.animateTo(1f, tween(400))
                if (said == null && k % 4 == 1) said = listOf(tr("Mmm, it smells nice.", "Hmm, de jó illata van."), tr("Growing nicely.", "Szépen nő."), tr("A little taller already.", "Már egy kicsit magasabb."))[(k / 2) % 3]
                kotlinx.coroutines.delay(1500)
                lean.animateTo(0f, tween(400))
            }
            walk.animateTo(0f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            k++
        }
    }

    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(sky.top, sky.bottom)))) {
        // The air: drifting motes by day, twinkling stars by night.
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until 26) {
                val bx = ((i * 0.618f) % 1f) * size.width
                val by = ((i * 0.377f + 0.1f) % 1f) * size.height
                if (sky.night) {
                    val tw = 0.45f + 0.55f * kotlin.math.abs(kotlin.math.sin((drift * 6.283f * 3) + i))
                    drawCircle(Color.White.copy(alpha = 0.5f * tw), (1.2f + (i % 3)) * density * 0.8f, androidx.compose.ui.geometry.Offset(bx, by * 0.7f))
                } else {
                    val y = (by - drift * size.height * 0.35f + size.height) % size.height
                    val x = bx + kotlin.math.sin(drift * 6.283f + i) * 10f * density
                    drawCircle(Color.White.copy(alpha = 0.55f), (1.6f + (i % 3)) * density, androidx.compose.ui.geometry.Offset(x, y))
                }
            }
        }
        Column(
            Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }.padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // What's growing, and what it pays.
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = if (sky.night) 0.12f else 0.55f)).padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeciesIcon(species, 30.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr("Growing: ${species.title.lowercase()}", "Nő: ${species.title.lowercase()}"), style = MaterialTheme.typography.labelMedium, color = sky.ink)
                Spacer(Modifier.width(10.dp))
                CoinIcon(14.dp); Spacer(Modifier.width(4.dp))
                Text("+${app.tend.core.Bloom.of(task.target).coins}", style = MaterialTheme.typography.labelMedium, color = sky.ink)
            }
            Spacer(Modifier.height(18.dp))
            val minutesLeft = ((secondsLeft + 59) / 60).toInt()
            Text(
                "%d:%02d".format(secondsLeft / 60, secondsLeft % 60), style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 66.sp), color = sky.ink,
                modifier = Modifier.clearAndSetSemantics { contentDescription = tr("$minutesLeft min left", "még $minutesLeft perc") },
            )
            Text(tr("left · every app is resting", "van hátra · minden app pihen"), style = MaterialTheme.typography.bodySmall, color = sky.soft)

            // The ring filling around the island; the plant sways; Bo beside it.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val d = minOf(maxWidth, maxHeight) * 0.98f
                Box(Modifier.size(d), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val w = 6.dp.toPx()
                        val r = size.minDimension / 2 - w
                        val tl = androidx.compose.ui.geometry.Offset(center.x - r, center.y - r)
                        val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
                        drawCircle(Color.White.copy(alpha = if (sky.night) 0.06f else 0.35f), r)
                        drawArc(Color.White.copy(alpha = if (sky.night) 0.14f else 0.6f), 0f, 360f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
                        drawArc(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Brand.Mint, Color(0xFF316849), Brand.Mint), center), -90f, 360f * progress * appear.value, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        // A bead at the ring's head.
                        val a = Math.toRadians((-90.0 + 360.0 * progress)).toFloat()
                        drawCircle(Color.White, w * 0.9f, center + androidx.compose.ui.geometry.Offset(kotlin.math.cos(a) * r, kotlin.math.sin(a) * r))
                    }
                    androidx.compose.foundation.Canvas(
                        Modifier.fillMaxSize(0.86f).clearAndSetSemantics { contentDescription = "${species.title}, ${now.title.lowercase()}" }
                            .pointerInput(Unit) { detectTapGestures { at -> pokePlant(at, androidx.compose.ui.geometry.Size(size.width.toFloat(), size.height.toFloat())) } },
                    ) {
                        withTransform({ rotate(sway * 1.6f + plantWiggle.value * 9f, androidx.compose.ui.geometry.Offset(size.width * 0.4f, size.height * 0.72f)) }) {
                            plantOnIsland(species, now.size, size.width, size.height, 3, growth = 0.55f + 0.45f * progress, cxFrac = 0.4f, scale = 1.35f)
                        }
                    }
                    // The butterfly's visit: in from the upper right, twice round the plant, off to the upper left.
                    if (visit.value > 0f) {
                        val v = visit.value
                        val a = v * 4f * Math.PI.toFloat()
                        val ox = -0.086f + 0.15f * kotlin.math.cos(a)
                        val oy = -0.16f + 0.07f * kotlin.math.sin(a)
                        val inOut = when { v < 0.18f -> 1f - v / 0.18f; v > 0.82f -> -(v - 0.82f) / 0.18f; else -> 0f }
                        val bs = d * 0.07f
                        Butterfly(bs, wings, Modifier.align(Alignment.Center).offset(
                            x = d * (ox + (if (inOut > 0f) 0.45f * inOut else 0.45f * inOut)), y = d * (oy - 0.4f * kotlin.math.abs(inOut)),
                        ))
                    }
                    // Bo on the grass, to the right; what he says above him.
                    val bo = d * 0.2f
                    Box(Modifier.align(Alignment.Center).offset(x = d * 0.2f, y = d * 0.13f - bo / 2).graphicsLayer { translationX = -d.toPx() * 0.09f * walk.value }) {
                        // The can, held out toward the plant, water falling.
                        if (watering) WateringCan(bo * 0.8f, -1f, drip, Modifier.align(Alignment.TopStart).offset(x = -bo * 0.5f, y = bo * 0.18f))
                        Box(
                            Modifier.graphicsLayer { translationY = -14f * density * hop.value; rotationZ = 14f * wiggle.value - 12f * lean.value }
                                .tappable(label = tr("Talk to ${avatar.displayName}", "Beszélgetés: ${avatar.displayName}")) { pokeBo() },
                        ) { CharacterView(avatar, if (dozing) app.tend.core.Mood.SLEEPY else if (reading) app.tend.core.Mood.TIRED else app.tend.core.Mood.HAPPY, bo) }
                        // A heart rising from him, fading.
                        if (heart.value < 1f) Text(
                            "♥", color = Color(0xFFE86C9A), style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.align(Alignment.TopCenter).graphicsLayer { translationY = -44f * density * heart.value; alpha = 1f - heart.value; scaleX = 0.8f + 0.5f * heart.value; scaleY = scaleX },
                        )
                    }
                    // Over his head, beside the flower: longer words (or larger letters) grow upward.
                    androidx.compose.animation.AnimatedVisibility(
                        said != null, Modifier.align(Alignment.BottomCenter).offset(x = d * 0.2f, y = -d * 0.57f),
                        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.85f),
                        exit = androidx.compose.animation.fadeOut(tween(150)),
                    ) {
                        Text(
                            said.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.widthIn(max = d * 0.56f).shadow(6.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Color.White)
                                .padding(horizontal = 14.dp, vertical = 9.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(tr("Open an app, and it wilts. Calls and the clock stay open.", "Ha megnyitsz egy appot, elhervad. A hívások és az óra elérhetők."), style = MaterialTheme.typography.bodySmall, color = sky.soft, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            HoldToConfirm(tr("Hold to give up", "Tartsd nyomva, ha feladnád"), Modifier.padding(horizontal = Space.xl), onDone = onCancel)
        }
    }
}

/** What needs a look: one shows as it is; more fold under "To do (n)", opened with a tap. */
@Composable
private fun TodoList(items: List<@Composable () -> Unit>) {
    if (items.size <= 1) { items.firstOrNull()?.invoke(); return }
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Row(
            Modifier.fillMaxWidth().surface(radius = 16.dp).tappable { open = !open }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TendIcons.Badge("alert", 32.dp, accent = Brand.Coral)
            Spacer(Modifier.width(10.dp))
            Text(tr("To do (${items.size})", "Teendők (${items.size})"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 90f else 0f, label = "todo")
            Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = turn })
        }
        androidx.compose.animation.AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) { items.forEach { it() } }
        }
    }
}




/**
 * This week in one slim row: each day a small round, with the finest plant that grew that day in it
 * (today ringed, days to come faint), and how many days something grew. A tap opens the stats.
 */
@Composable
private fun WeekStrip(plants: List<app.tend.core.Plant>, modifier: Modifier, onOpen: () -> Unit) = Row(
    modifier.fillMaxWidth().surface(radius = 20.dp).tappable(label = tr("The streak", "A sorozat"), onClick = onOpen).padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val today = java.time.LocalDate.now()
    val week = app.tend.core.Period.WEEK.range(today)
    val byDay = androidx.compose.runtime.remember(plants) { plants.filter { it.grown && !it.species.together }.groupBy { it.date() } }
    val days = (0..6).count { byDay[week.start.plusDays(it.toLong())] != null }
    // Days in a row something grew: kind, never lost before the day is over (see [app.tend.core.Streak]).
    val streak = androidx.compose.runtime.remember(plants) { app.tend.core.Streak.current(plants, today) }
    Column(Modifier.width(78.dp).padding(end = 6.dp).semantics(mergeDescendants = true) {}) {
        FitText(if (streak >= 2) tr("IN A ROW", "SOROZAT") else tr("THIS WEEK", "A HÉTEN"), MaterialTheme.typography.labelSmall, color = Brand.Muted)
        Text(
            if (streak >= 2) tr("$streak days", "$streak nap") else tr("$days day${if (days == 1) "" else "s"}", "$days nap"),
            style = MaterialTheme.typography.titleMedium, color = Brand.Moss,
        )
    }
    Row(Modifier.weight(1f)) {
        for (d in 0..6) {
            val date = week.start.plusDays(d.toLong())
            val best = byDay[date]?.firstOrNull()
            // Joined to the day before and after when those grew too: the run, drawn.
            val joinLeft = best != null && d > 0 && byDay[date.minusDays(1)] != null
            val joinRight = best != null && d < 6 && byDay[date.plusDays(1)] != null
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).graphicsLayer { alpha = if (date > today) 0.4f else 1f }) {
                Box(
                    Modifier.fillMaxWidth().height(30.dp).drawBehind {
                        val h = 8.dp.toPx(); val y = size.height / 2 - h / 2
                        if (joinLeft) drawRect(Brand.Mint.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Size(size.width / 2, h))
                        if (joinRight) drawRect(Brand.Mint.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(size.width / 2, y), androidx.compose.ui.geometry.Size(size.width / 2, h))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    DayDot(grew = best != null, today = date == today, size = 30.dp)
                }
                FitText(
                    date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, app.tend.core.Lang.locale).take(3),
                    MaterialTheme.typography.labelSmall, color = if (date == today) Brand.Ink else Brand.Muted,
                )
            }
        }
    }
}

/** A day of the run: the little sprout (as on the seed bag and the Today tab) when something grew. */
@Composable
private fun DayDot(grew: Boolean, today: Boolean, size: androidx.compose.ui.unit.Dp) = Box(
    Modifier.size(size).clip(CircleShape).background(if (grew) Brand.Leaf else Brand.Sage)
        .border(if (today) 2.dp else 0.dp, if (today) Brand.Moss else Color.Transparent, CircleShape),
    contentAlignment = Alignment.Center,
) {
    if (grew) androidx.compose.material3.Icon(TendIcons.vector("sprout"), null, tint = Brand.Moss, modifier = Modifier.size(size * 0.6f))
}

/**
 * The streak, on a card of its own: the days in a row, the best run, the last five weeks with a sprout
 * on each day something grew, and what keeps it going. Kind: a missed day loses nothing.
 */
@Composable
private fun StreakCard(plants: List<app.tend.core.Plant>, onClose: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    val today = java.time.LocalDate.now()
    val streak = androidx.compose.runtime.remember(plants) { app.tend.core.Streak.current(plants, today) }
    val best = androidx.compose.runtime.remember(plants) { app.tend.core.Streak.best(plants) }
    val grew = androidx.compose.runtime.remember(plants) { plants.filter { it.grown && !it.species.together }.map { it.date() }.toSet() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        DayDot(grew = true, today = false, size = 52.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(tr("IN A ROW", "SOROZAT"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            Text(tr("$streak day${if (streak == 1) "" else "s"}", "$streak nap"), style = MaterialTheme.typography.headlineMedium, color = Brand.Moss)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(tr("BEST", "LEGJOBB"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            Text(tr("$best day${if (best == 1) "" else "s"}", "$best nap"), style = MaterialTheme.typography.titleMedium)
        }
    }
    // The last five weeks, Monday first; today ringed, the days to come faint.
    val first = app.tend.core.Period.WEEK.range(today).start.minusWeeks(4)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            for (d in 0..6) FitText(
                first.plusDays(d.toLong()).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, app.tend.core.Lang.locale).take(3),
                MaterialTheme.typography.labelSmall, color = Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f),
            )
        }
        for (w in 0..4) Row {
            for (d in 0..6) {
                val date = first.plusDays(w * 7L + d)
                Box(Modifier.weight(1f).graphicsLayer { alpha = if (date > today) 0.35f else 1f }, contentAlignment = Alignment.Center) {
                    DayDot(grew = date in grew, today = date == today, size = 34.dp)
                }
            }
        }
    }
    Text(
        when {
            today in grew -> tr("Something grew today: the run goes on.", "Ma már nőtt valami: a sorozat megy tovább.")
            streak > 0 -> tr("Nothing yet today: one small plant, and the run goes on.", "Ma még nem nőtt semmi: egy kis növény, és megy tovább a sorozat.")
            else -> tr("Grow something today, and a new run begins.", "Nőjön ma valami, és indul egy új sorozat.")
        } + tr(" If it breaks, nothing is lost.", " Ha megszakad, semmi nem vész el."),
        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
    )
    SecondaryButton(tr("Close", "Bezárás"), onClose)
}
