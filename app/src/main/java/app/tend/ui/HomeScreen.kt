package app.tend.ui

import app.tend.core.tr

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
    /** Friends phone-free right now, and joining them. */
    atFire: List<app.tend.data.Friends.AtFire> = emptyList(),
    onJoin: (app.tend.data.Friends.AtFire) -> Unit = {},
    /** Days left of the Plus trial (null when bought or over), and opening Plus. */
    plusDaysLeft: Int? = null,
    onPlus: () -> Unit = {},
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
    /** The first week: days left of the gentle start (null after), and Bo's questions, each asked once. */
    gentleDaysLeft: Int? = null,
    onGentleSeen: () -> Unit = {},
    ask: Ask? = null,
    onAnswer: (Ask, Int) -> Unit = { _, _ -> },
    /** Saturday or Sunday with the minutes gone: one more hour on offer, for today only. */
    weekendExtra: Boolean = false,
    onWeekendExtra: () -> Unit = {},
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
    if (explain) MinutesDialog(cfg, canClose = permissions.overlay, onDayOff = onDayOff, onChange = onChangeRules) { explain = false }
    val remaining = Budget.remainingMinutes(cfg, day)
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = Space.xs, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        TodayHeader(day.date, remaining to cfg.freeMinutes.coerceAtLeast(1), { explain = true }) {
            IconButtonSoft(TendIcons.vector("gear"), tr("Settings", "Beállítások"), onOpenSettings)
        }

        // The rules in force today, in one line: a tap says them plainly, with a day off and a way to change them.
        val ctxStore = androidx.compose.runtime.remember(day, pausedUntil) { app.tend.data.TendStore(context) }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(50)).background(Brand.Card)
                .tappable(label = tr("How tend protects you", "Így véd a tend")) { explain = true }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TendIcons.Glyph("dial", 16.dp, tint = Brand.Moss)
            Spacer(Modifier.width(8.dp))
            Text(rulesLine(ctxStore), style = MaterialTheme.typography.labelMedium, color = Brand.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.size(16.dp))
        }

        // Bo speaks up only when it matters: minutes running low or gone, or back after a while.
        val left = Budget.remainingMinutes(cfg, day)
        if (welcomeBack || left < app.tend.core.Moods.LOW_BUDGET_MINUTES) Row(
            Modifier.fillMaxWidth().surface(radius = 20.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            CharacterView(avatar, app.tend.core.Moods.atNight(Moods.of(cfg, day), isEvening), 48.dp)
            Spacer(Modifier.width(10.dp))
            Text(Moods.line(cfg, day, welcomeBack, canClose = permissions.overlay), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.weight(1f))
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
                PlantCard(seeds, seed, onSeed, onOpenShop, minutes, { minutes = it; onTimerMinutes(it) }) { onStartFocus(app.tend.core.Tasks.timer(minutes)) }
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
                    "friends", tr("${f.name}${if (atFire.size > 1) " and ${atFire.size - 1} more" else ""} at the fire", "${f.name}${if (atFire.size > 1) " és még ${atFire.size - 1} barátod" else ""} a tűznél ül"),
                    tr("Phone-free until ${"%d:%02d".format(until.hour, until.minute)}. Put yours down too.", "${"%d:%02d".format(until.hour, until.minute)}-ig telefon nélkül. Tedd le te is."), { onJoin(f) },
                )
            }
            "call" -> if (fireCall != null) Column(
                // A friend calling to the fire (nobody's there yet): one tap puts your phone down too.
                Modifier.fillMaxWidth().surface(radius = 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("$fireCall calls you to the fire", "$fireCall a tűzhöz hív"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Put your phones down together.", "Tegyétek le együtt a telefont."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipButton(tr("Join", "Csatlakozom"), onAnswerCall)
                    ChipButton(tr("Not now", "Most nem"), onDismissCall, filled = false)
                }
            }
            else -> PhoneDown()
        }

        // Bo asks one thing at a time in the first week: what the evening should do, who to invite, a stricter level.
        ask?.let { a -> AskCard(avatar, a) { onAnswer(a, it) } }

        // What needs a look (a permission, a crash, the trial's end…): one directly, more under "To do (n)".
        val todo = mutableListOf<@Composable () -> Unit>()
        var overlayHelp by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        var weekendAsk by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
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
            todo += { Notice("friends", tr("${f.name} is at the fire", "${f.name} a tűznél ül"), tr("Put your phone down too.", "Tedd le te is a telefont."), { onJoin(f) }) }
        }
        if (weekendExtra) todo += { Notice("sun", tr("It's the weekend: one more hour?", "Hétvége van: kérsz még egy órát?"), tr("Today's minutes are gone. Tap to see how it works.", "A mai keret elfogyott. Koppints, és megnézheted, hogy működik."), { weekendAsk = true }) }
        // The trial's last days: said once a day on home, never in the way.
        if (plusDaysLeft != null && plusDaysLeft <= 3) todo += {
            Notice(
                "sparkle", if (plusDaysLeft <= 1) tr("Last day of tend Plus", "A tend Plus utolsó napja") else tr("$plusDaysLeft more day${if (plusDaysLeft == 1) "" else "s"} of tend Plus", "Még $plusDaysLeft nap tend Plus"),
                tr("See what stays free and what Plus keeps", "Nézd meg, mi marad ingyen, és mit tart meg a Plus"), onPlus,
            )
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
        if (weekendAsk) WeekendExtraDialog(onTake = { weekendAsk = false; onWeekendExtra() }, onDismiss = { weekendAsk = false })
        TodoList(todo)

        if (monitorSlept && batteryRisk) Notice("alert", tr("${avatar.displayName} fell asleep in the background", "${avatar.displayName} elaludt a háttérben"), tr("Your phone paused tend for a while. Tap to keep ${avatar.displayName} awake.", "A telefonod egy időre leállította a tendet. Koppints, hogy ${avatar.displayName} ébren maradjon."), onKeepAwake)
        val nextSteps = showNextSteps && (batteryRisk || !signedIn || (!nextStepsImportantOnly && (!widgetPlaced || notesOff)))
        if (nextSteps) NextSteps(
            avatar,
            widget = !widgetPlaced && !nextStepsImportantOnly, onWidget = { if (!onAddWidget()) widgetGuide = true },
            notes = notesOff && !nextStepsImportantOnly, onNotes = onAllowNotes,
            battery = batteryRisk && !monitorSlept, onBattery = onKeepAwake,
            account = !signedIn, onAccount = onOpenAccount,
            onDismiss = onNextStepsDone,
        )
        if (askStats && !nextSteps) StatsAsk(onStats)

        if (main != "phone") PhoneDown()

        WeekGardenCard(garden, screenDays, appDays, onOpenGarden)


    }
}

/** Once: may tend send anonymous counts? Both answers are one tap, and it can be changed in settings. */
@Composable
private fun StatsAsk(onStats: (Boolean) -> Unit) = Column(
    Modifier.fillMaxWidth().surface().padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    Text(tr("Help make tend better?", "Segítesz jobbá tenni a tendet?"), style = MaterialTheme.typography.titleMedium)
    Text(tr("Share anonymous counts, like which screens get used. Never your apps or name.", "Névtelen számok megosztása, például hogy mely képernyőket használják. Az appjaid és a neved soha."), style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        Text(
            tr("Sure", "Persze"), style = MaterialTheme.typography.labelLarge, color = Brand.OnMoss, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Brand.Moss).tappable { onStats(true) }.padding(vertical = 14.dp),
        )
        Text(
            tr("No thanks", "Köszi, nem"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Brand.Sage).tappable { onStats(false) }.padding(vertical = 14.dp),
        )
    }
}

/**
 * A little after onboarding: what makes tend better from here, one card per step, swiped through.
 * Each card does its thing in one tap; the widget and the rest stay in settings.
 */
@Composable
private fun NextSteps(
    avatar: Avatar,
    widget: Boolean, onWidget: () -> Unit,
    notes: Boolean, onNotes: () -> Unit,
    battery: Boolean, onBattery: () -> Unit,
    account: Boolean = false, onAccount: () -> Unit = {},
    pause: Boolean = false, onPause: () -> Unit = {},
    onDismiss: () -> Unit,
) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    class Step(val icon: String, val title: String, val body: String, val cta: String, val action: () -> Unit)
    val name = avatar.displayName
    val steps = listOfNotNull(
        // First, so the pause keeps working: one "Allow" in a system dialog.
        if (battery) Step("sparkle", tr("Keep $name awake", "Maradjon ébren: $name"), tr("Keeps the pause working in the background.", "Így a Megállító a háttérben is működik."), tr("Allow", "Engedélyezem"), onBattery) else null,
        if (widget) Step("sun", tr("Home screen widget", "Widget a kezdőképernyőre"), tr("$name at a glance, next to your apps.", "$name egy pillantásra, az appjaid mellett."), tr("Add", "Hozzáadás"), onWidget) else null,
        if (notes) Step("moon", tr("Calm evenings", "Nyugodt esték"), tr("An evening recap, sleepy pauses at night and a Sunday letter.", "Esti összefoglaló, álmos Megállító éjjel és egy vasárnapi levél."), tr("Turn on", "Bekapcsolom"), onNotes) else null,
        // Last: an account keeps everything safe and lets friends in (setup doesn't ask for one).
        if (account) Step("friends", tr("Keep it all safe", "Tartsd biztonságban"), tr("A backup, and friends at your fire.", "Mentés, és barátok a tüzednél."), tr("Log in", "Belépés"), onAccount) else null,
        // Then: a pause before the apps that pull hardest (only the minutes count until then).
        if (pause) Step("sparkle", tr("A pause before an app", "Megállító egy app előtt"), tr("A few seconds before, say, Instagram opens.", "Pár másodperc, mielőtt mondjuk az Instagram megnyílik."), tr("Set up", "Beállítom"), onPause) else null,
    )
    val pager = androidx.compose.foundation.pager.rememberPagerState { steps.size }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (steps.size > 1) tr("NEXT STEPS · ${pager.currentPage + 1} OF ${steps.size}", "KÖVETKEZŐ LÉPÉSEK · ${pager.currentPage + 1} / ${steps.size}") else tr("NEXT STEP", "KÖVETKEZŐ LÉPÉS"),
            style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f),
        )
        Text(
            tr("Not now", "Most nem"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted,
            modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(10.dp)).tappable(onClick = onDismiss).padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    // The next card peeks in from the right, so it's clear there's more to swipe.
    androidx.compose.foundation.pager.HorizontalPager(
        pager, Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(end = if (steps.size > 1) 28.dp else 0.dp),
        pageSpacing = 10.dp, verticalAlignment = Alignment.Top,
    ) { i ->
        val step = steps[i]
        // One slim row: icon, two lines of text, and a small pill that does it. A soft mint wash
        // and a hairline edge set it apart from the cards below.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand.Card, Brand.Mint.copy(alpha = 0.22f))))
                .border(1.dp, Brand.Mint.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .tappable(onClick = step.action)
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TendIcons.Badge(step.icon, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(step.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(
                    step.body, style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    minLines = 2, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                step.cta, style = MaterialTheme.typography.labelMedium, color = Brand.OnMoss, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.Moss).padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
    if (steps.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(steps.size) { i ->
            val on = i == pager.currentPage
            Box(Modifier.padding(horizontal = 3.dp).size(if (on) 8.dp else 6.dp).clip(CircleShape).background(if (on) Brand.Moss else Brand.Mint.copy(alpha = 0.45f)))
        }
    }
}

/** The header: the date, a greeting, today's minutes (left, of the day's), and one round button: [button]. */
@Composable
internal fun TodayHeader(date: java.time.LocalDate, minutes: Pair<Int, Int>?, onMinutes: () -> Unit, button: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(date.format(DateTimeFormatter.ofPattern(tr("EEEE, MMMM d", "MMMM d., EEEE"), app.tend.core.Lang.locale)), style = MaterialTheme.typography.bodyMedium)
            Text(greeting(), style = MaterialTheme.typography.headlineMedium)
        }
        // Today's minutes, next to the greeting: what's left, a small bar, what's still to earn.
        minutes?.let { (left, available) ->
            MinutesSummary(left, available, Modifier.padding(end = 12.dp), onMinutes)
        }
        button()
    }
}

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
 * beside it (tap him, and he talks; he says so when the plant gets finer), the blooms it passes on the way
 * as small pictures, and giving up as a 7-second hold.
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
    val target = app.tend.core.Bloom.of(task.target)
    val now = app.tend.core.Bloom.entries.last { elapsedMin >= it.from && it.ordinal <= target.ordinal }
    val stages = app.tend.core.Bloom.entries.filter { it.ordinal <= target.ordinal }

    // What Bo says: on a tap, a new line; when the plant gets finer, he says so. Each fades after a while.
    val lines = listOf(
        tr("Shh, it's growing.", "Psszt, nő."),
        tr("You're doing well.", "Jól csinálod."),
        tr("I'll keep an eye on it.", "Figyelek rá."),
        tr("Look how it's coming along!", "Nézd, hogy halad!"),
        tr("The apps can wait. This can't.", "Az appok várhatnak. Ez nem."),
    ) + (now.next?.takeIf { it.ordinal <= target.ordinal }?.let { n -> listOf(tr("${app.tend.core.InsightsOf.hours(n.from - elapsedMin)} more, and it's ${n.title.lowercase()}.", "Még ${app.tend.core.InsightsOf.hours(n.from - elapsedMin)}, és ${n.title.lowercase()} lesz.")) } ?: emptyList())
    var said by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(tr("Here we go!", "Kezdjük!")) }
    var tap by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var lastBloom by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(now) }
    androidx.compose.runtime.LaunchedEffect(now) { if (now != lastBloom) { said = tr("It's ${now.title.lowercase()} now!", "${now.title} lett belőle!"); lastBloom = now } }
    androidx.compose.runtime.LaunchedEffect(said, tap) { if (said != null) { kotlinx.coroutines.delay(4500); said = null } }
    val hop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(tap) { if (tap > 0) { hop.animateTo(1f, tween(160)); hop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.4f)) } }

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
                Text("+${target.coins}", style = MaterialTheme.typography.labelMedium, color = sky.ink)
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
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize(0.86f).clearAndSetSemantics { contentDescription = "${species.title}, ${now.title.lowercase()}" }) {
                        withTransform({ rotate(sway * 1.6f, androidx.compose.ui.geometry.Offset(size.width * 0.4f, size.height * 0.72f)) }) {
                            plantOnIsland(species, now.size, size.width, size.height, 3, growth = 0.55f + 0.45f * progress, cxFrac = 0.4f, scale = 1.35f)
                        }
                    }
                    // Bo on the grass, to the right; what he says above him.
                    val bo = d * 0.2f
                    Box(Modifier.align(Alignment.Center).offset(x = d * 0.2f, y = d * 0.13f - bo / 2)) {
                        Box(
                            Modifier.graphicsLayer { translationY = -14f * density * hop.value }
                                .tappable(label = tr("Talk to ${avatar.displayName}", "Beszélgetés: ${avatar.displayName}")) { tap++; said = lines[tap % lines.size] },
                        ) { CharacterView(avatar, app.tend.core.Mood.HAPPY, bo) }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        said != null, Modifier.align(Alignment.Center).offset(x = d * 0.12f, y = -d * 0.12f),
                        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.85f),
                        exit = androidx.compose.animation.fadeOut(),
                    ) {
                        Text(
                            said.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.widthIn(max = 190.dp).shadow(6.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Color.White)
                                .padding(horizontal = 14.dp, vertical = 9.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }

            // The blooms on the way, as small pictures: reached ones bright, the one now ringed, the rest faint.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                stages.forEach { b ->
                    val reached = b.ordinal <= now.ordinal
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.graphicsLayer { alpha = if (reached) 1f else 0.4f }) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = if (sky.night) 0.12f else 0.6f))
                                .border(2.dp, if (b == now) Brand.Mint else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.foundation.Canvas(Modifier.size(40.dp)) { drawPlant(species, b.size, true, size.width / 2, size.height * 0.94f, size.width * 1.05f, seed = 3) }
                        }
                        Text(b.title.lowercase(), style = MaterialTheme.typography.bodySmall, color = if (b == now) sky.ink else sky.soft, maxLines = 1)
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

/**
 * A phone lying face down on the ground, seen from a little above: the back up (camera bump, lenses,
 * flash, a soft sheen), its thickness showing below, a shadow under it, and two small z's rising.
 */
@Composable
internal fun FaceDownPhone(modifier: Modifier = Modifier) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "zz")
    val phase by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(2600, easing = androidx.compose.animation.core.LinearEasing)), label = "z")
    androidx.compose.foundation.Canvas(modifier.size(92.dp, 70.dp)) {
        val u = size.width / 120f // one unit of the phone's own measure (it's 100 long, 48 wide)
        val cx = size.width * 0.46f
        val cy = size.height * 0.72f
        val tilt = -16f
        val squash = 0.42f
        val thick = 5.5f * u
        val body = androidx.compose.ui.geometry.RoundRect(-50f * u, -24f * u, 50f * u, 24f * u, androidx.compose.ui.geometry.CornerRadius(10f * u))
        fun flat(dy: Float = 0f, block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
            withTransform({ translate(cx, cy + dy); scale(1f, squash, androidx.compose.ui.geometry.Offset.Zero); rotate(tilt, androidx.compose.ui.geometry.Offset.Zero) }, block)
        val path = androidx.compose.ui.graphics.Path().apply { addRoundRect(body) }
        // The shadow, soft and a little to the right.
        flat(thick + 2f * u) {
            drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(body.copy(left = body.left - 1f * u, right = body.right + 5f * u, top = body.top + 1f * u, bottom = body.bottom + 5f * u)) }, Color.Black.copy(alpha = 0.10f))
        }
        // The side: the same outline, stacked down, darker toward the bottom.
        val steps = 8
        for (i in steps downTo 1) flat(thick * i / steps) { drawPath(path, androidx.compose.ui.graphics.lerp(Color(0xFF3C434B), Color(0xFF1C2024), i / steps.toFloat())) }
        // A side button, a sliver on the near edge.
        flat(thick * 0.5f) { drawRoundRect(Color(0xFF59626C), androidx.compose.ui.geometry.Offset(8f * u, 22.5f * u), androidx.compose.ui.geometry.Size(16f * u, 2.2f * u), androidx.compose.ui.geometry.CornerRadius(1f * u)) }
        flat {
            // The back: graphite, a touch lighter at the far end.
            drawPath(path, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF4A525B), Color(0xFF2E343A)), androidx.compose.ui.geometry.Offset(-50f * u, -24f * u), androidx.compose.ui.geometry.Offset(50f * u, 24f * u)))
            drawPath(path, Color(0xFF6B747E), style = androidx.compose.ui.graphics.drawscope.Stroke(1.4f * u))
            // A soft sheen across it.
            clipPath(path) {
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(-8f * u, -30f * u); lineTo(10f * u, -30f * u); lineTo(-10f * u, 30f * u); lineTo(-28f * u, 30f * u); close()
                }, Color.White.copy(alpha = 0.10f))
            }
            // The camera bump in the far corner: lenses with a glint, and the flash.
            val bump = androidx.compose.ui.geometry.RoundRect(-44f * u, -19f * u, -18f * u, 7f * u, androidx.compose.ui.geometry.CornerRadius(7f * u))
            drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(bump.copy(top = bump.top + 1.5f * u, bottom = bump.bottom + 1.5f * u)) }, Color.Black.copy(alpha = 0.25f))
            drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(bump) }, Color(0xFF23282D))
            drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(bump) }, Color(0xFF59626C), style = androidx.compose.ui.graphics.drawscope.Stroke(1.1f * u))
            for (c in listOf(androidx.compose.ui.geometry.Offset(-37f * u, -12f * u), androidx.compose.ui.geometry.Offset(-37f * u, 0f), androidx.compose.ui.geometry.Offset(-25f * u, -12f * u))) {
                drawCircle(Color(0xFF7A848F), 5f * u, c)
                drawCircle(Color(0xFF0D0F12), 4f * u, c)
                drawCircle(Color(0xFF2B3A55), 2.2f * u, c)
                drawCircle(Color.White.copy(alpha = 0.75f), 0.9f * u, c + androidx.compose.ui.geometry.Offset(-1.2f * u, -1.2f * u))
            }
            drawCircle(Color(0xFFF4E7B9), 2f * u, androidx.compose.ui.geometry.Offset(-25f * u, 0f))
        }
        // Two z's rising from it, one after the other: it's asleep.
        for (k in 0..1) {
            val p = (phase + k * 0.5f) % 1f
            val zs = (5f + 3f * k) * u * (0.7f + 0.3f * p)
            val zx = cx + 22f * u + 10f * u * p + k * 8f * u
            val zy = cy - 12f * u - 34f * u * p
            val a = kotlin.math.sin(p * kotlin.math.PI.toFloat()).coerceAtLeast(0f)
            drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(zx - zs / 2, zy - zs / 2); lineTo(zx + zs / 2, zy - zs / 2); lineTo(zx - zs / 2, zy + zs / 2); lineTo(zx + zs / 2, zy + zs / 2)
            }, Brand.Moss.copy(alpha = 0.8f * a), style = androidx.compose.ui.graphics.drawscope.Stroke(2.4f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

/** Today's minutes in a header: what's left, and a small bar of it. */
@Composable
fun MinutesSummary(remaining: Int, available: Int, modifier: Modifier = Modifier, onClick: () -> Unit = {}) =
    // A little wider in Hungarian: "perc maradt" is longer than "min left".
    Column(
        modifier.widthIn(min = if (app.tend.core.Lang.hu) 118.dp else 96.dp).width(androidx.compose.foundation.layout.IntrinsicSize.Max).heightIn(min = 48.dp).tappable(label = tr("How the minutes work", "Hogyan működnek a percek"), onClick = onClick),
        horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (remaining > 0) "$remaining" else "0", style = MaterialTheme.typography.headlineMedium, color = if (remaining > 0) Brand.Moss else Brand.Coral)
            Spacer(Modifier.width(4.dp))
            Text(tr("min left", "perc maradt"), style = MaterialTheme.typography.bodySmall, color = Brand.Ink, maxLines = 1, softWrap = false, modifier = Modifier.padding(bottom = 4.dp))
        }
        val left by animateFloatAsState((remaining.toFloat() / available.coerceAtLeast(1)).coerceIn(0f, 1f), tween(700), label = "left")
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Brand.Card)) {
            Box(Modifier.fillMaxWidth(left).height(5.dp).clip(RoundedCornerShape(50)).background(if (remaining > 0) Brand.Mint else Brand.Coral))
        }
    }

/** What the weekend's extra hour is, before taking it. */
@Composable
fun WeekendExtraDialog(onTake: () -> Unit, onDismiss: () -> Unit) = androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Weekend hour", "Hétvégi óra")) },
    text = {
        Text(
            tr(
                "Weekends have more free time, so on Saturday and Sunday, once today's minutes are gone, you can take one more hour: +${BudgetConfig.WEEKEND_PLUS} minutes now, and the day's max goes up as much.\n\nIt's for today only, once a day: tomorrow starts with your usual minutes. Not in strict mode.",
                "Hétvégén több a szabadidő, ezért szombaton és vasárnap, ha elfogyott a mai keret, kérhetsz még egy órát: most +${BudgetConfig.WEEKEND_PLUS} perc, és a napi maximum is ennyivel nő.\n\nCsak mára szól, naponta egyszer: holnap a szokásos kerettel indulsz. Szigorú módban nem kérhető.",
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    },
    confirmButton = { androidx.compose.material3.TextButton(onClick = onTake) { Text(tr("Take the hour", "Kérem az órát"), color = Brand.Moss) } },
    dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("Not now", "Most nem")) } },
    containerColor = Brand.Card,
)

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

/** What Bo asks in the first week, once each. */
sealed class Ask {
    /** The first evening: what should the evening do? Answers: 0 nothing, 1 slower, 2 closed. */
    data object Evening : Ask()
    /** After the first good day: who to invite to the fire? 1 invite, 0 not now. */
    data object Invite : Ask()
    /** After a week: one step stricter ([to]); 1 have a look, 0 not now. */
    data class Level(val to: app.tend.core.StrictLevel) : Ask()
}

/** One of Bo's first-week questions, with its answers as buttons. */
@Composable
private fun AskCard(avatar: Avatar, ask: Ask, onAnswer: (Int) -> Unit) = Column(
    Modifier.fillMaxWidth().surface(radius = 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CharacterView(avatar, app.tend.core.Mood.HAPPY, 48.dp, lightweight = true)
        Spacer(Modifier.width(10.dp))
        Text(
            when (ask) {
                Ask.Evening -> tr("It's your first evening. What should the evenings do?", "Ez az első estéd. Mit csináljanak az esték?")
                Ask.Invite -> tr("A good day! Who would you invite to the fire?", "Jó nap volt! Kit hívnál a tűzhöz?")
                is Ask.Level -> tr("A week together. Ready for a little more?", "Egy hete vagyunk együtt. Jöhet egy kicsit több?")
            },
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
        )
    }
    Text(
        when (ask) {
            Ask.Evening -> tr("Slower: a longer, sleepy pause. Closed: the apps rest until morning. You can change it any time.", "Lassít: hosszabb, álmos Megállító. Zár: az appok reggelig pihennek. Bármikor átállíthatod.")
            Ask.Invite -> tr("Put your phones down together, at the fire.", "Tegyétek le együtt a telefont, a tűznél.")
            is Ask.Level -> if (ask.to == app.tend.core.StrictLevel.STRICT) tr("Strict: a 10-second wait and no shortcuts. It's in Settings, if you'd like it.", "Szigorú: 10 mp várakozás, kiskapuk nélkül. A Beállításokban megtalálod, ha kéred.")
                else tr("Balanced: a 5-second wait instead of 3, and ${avatar.displayName} peeks in a bit sooner.", "Kiegyensúlyozott: 3 helyett 5 mp várakozás, és ${avatar.displayName} kicsit hamarabb benéz.")
        },
        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
    )
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (ask) {
            Ask.Evening -> {
                ChipButton(tr("Slower", "Lassítson"), { onAnswer(1) })
                ChipButton(tr("Closed", "Zárjon"), { onAnswer(2) }, filled = false)
                ChipButton(tr("Nothing", "Semmi"), { onAnswer(0) }, filled = false)
            }
            Ask.Invite -> {
                ChipButton(tr("Invite someone", "Meghívok valakit"), { onAnswer(1) })
                ChipButton(tr("Not now", "Most nem"), { onAnswer(0) }, filled = false)
            }
            is Ask.Level -> {
                ChipButton(if (ask.to == app.tend.core.StrictLevel.STRICT) tr("Have a look", "Megnézem") else tr("Yes, Balanced", "Igen, Kiegyensúlyozott"), { onAnswer(1) })
                ChipButton(tr("Not now", "Most nem"), { onAnswer(0) }, filled = false)
            }
        }
    }
}
