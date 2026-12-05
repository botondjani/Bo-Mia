package app.tend.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import kotlin.math.roundToInt
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.layout.heightIn
import app.tend.core.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.unit.sp
import app.tend.core.Avatar
import app.tend.core.BudgetConfig
import androidx.compose.ui.graphics.graphicsLayer

/** Settings after onboarding: the same pickers, on one page. */
@Composable
fun SettingsScreen(
    catalog: AppCatalog,
    avatar: Avatar,
    cfg: BudgetConfig,
    blocked: Set<String>,
    /** After signing in or out: save the profile, redraw. */
    onAccountChanged: () -> Unit = {},
    /** After a backup was restored: start the app again on the restored data. */
    onRestored: () -> Unit = {},
    onConfig: (BudgetConfig) -> Unit,
    onToggleApp: (String) -> Unit,
    missCount: Int,
    reminderEnabled: Boolean,
    onReminder: (enabled: Boolean) -> Unit,
    eveningFrom: Int,
    onEvening: (Int) -> Unit,
    weeklyLetter: Boolean,
    onWeeklyLetter: (Boolean) -> Unit,
    /** Side-loaded test builds: share all logs. Null on the Play build. */
    onExport: (() -> Unit)?,
    /** Play build: rate tend on Google Play. */
    onRate: (() -> Unit)? = null,
    /** Opens the privacy page. */
    onPrivacy: () -> Unit = {},
    /** Mail to the support address; null when none is set. */
    onFeedback: (() -> Unit)? = null,
    /** Asks the launcher to place the widget in its own dialog; false when it can't. */
    onAddWidget: () -> Boolean = { false },
    /** Asks Android to add the "Phone down" tile (13+), saying whether it's there now; null where it can't ask. */
    onAddTile: ((done: (Boolean) -> Unit) -> Unit)? = null,
    /** Deletes everything and starts onboarding again. */
    onStartOver: () -> Unit = {},
    version: String = "",
    /** Anonymous usage counts, off until the user says yes. */
    shareStats: Boolean = false,
    onShareStats: (Boolean) -> Unit = {},
    notesMorning: Boolean,
    notesNudges: Boolean,
    onNotes: (kind: String, on: Boolean) -> Unit,
    theme: String,
    onTheme: (String) -> Unit,
    lockSchedules: List<app.tend.core.LockSchedule> = emptyList(),
    onLockSchedule: (app.tend.core.LockSchedule) -> Unit = {},
    /** A break from all limits until this moment (epoch ms); in the past = none. */
    pausedUntil: Long = 0,
    /** Starts a break of that many days; 0 ends it. */
    onPause: (Int) -> Unit = {},
    strict: Boolean = false,
    /** Strict mode was turned off and ends then (epoch ms); 0 = it isn't ending. */
    strictEndsAt: Long = 0,
    onStrict: (Boolean) -> Unit = {},
    /** Plus is on (bought or in the trial), and the trial's days left (null when over or bought). */
    plus: Boolean = true,
    trialDaysLeft: Int? = null,
    plusPaid: Boolean = false,
    onPlus: (PlusFrom) -> Unit = {},
    /** Test builds only: move the trial's start this many days back (0 restarts it). */
    onTestTrial: ((Int) -> Unit)? = null,
    onDone: () -> Unit,
    /** Open on this part (e.g. "apps"), not the list. */
    openSection: String? = null,
) {
    // One short list; each part opens as its own page (back returns to the list). "widget": the app part.
    // One list, grouped like the app works; two parts open as their own page: the picked apps, and the account.
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(openSection?.takeIf { it == "apps" || it == "account" }) }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    @Composable
    fun Section(key: String) {
        when (key) {
        // The apps, in one list; what opening each does; the full picker opens below it.
        "apps" -> AppsCard(catalog, blocked, onToggleApp, strict)
        // The account and friends: signing in, the backup, what friends see, starting over.
        else -> {
            var confirmReset by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            AccountCard(onAccountChanged, onRestored, onStartOver = { confirmReset = true })
            if (confirmReset) androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmReset = false },
                title = { Text(tr("Start over?", "Újrakezded?")) },
                text = { Text(tr("This deletes your minutes, history and settings on this phone, and signs you out; you start again with setup. Your account and its backup stay: log in again any time to bring it all back.", "Ez törli a perceidet, az előzményeidet és a beállításaidat erről a telefonról, és kijelentkeztet; újra a beállítással kezdesz. A fiókod és a mentésed megmarad: ha újra belépsz, bármikor visszahozhatod.")) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmReset = false; onStartOver() }) { Text(tr("Delete everything", "Mindent törlök"), color = Brand.Warn) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmReset = false }) { Text(tr("Keep", "Mégsem")) } },
                containerColor = Brand.Card,
            )
        }
        }
    }

    val store = remember { app.tend.data.TendStore(ctx) }
    androidx.compose.animation.AnimatedContent(
        page,
        transitionSpec = {
            // In to a part from the right, back to the list from the left: no jumping in place.
            val dir = if (targetState != null) 1 else -1
            (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(260)) { it / 4 * dir } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200))) togetherWith
                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))
        },
        label = "settings",
    ) { shown ->
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val title = SETTINGS_PAGES.firstOrNull { it.first == shown }?.second ?: tr("Settings", "Beállítások")
        // The same height and place as every page's header.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs).height(64.dp)) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), if (shown != null && openSection == null) ({ page = null }) else onDone)
            Spacer(Modifier.width(Space.m))
            Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (shown != null) Section(shown)
        else {
            // tend Plus isn't on sale yet: nothing of it shows (everything is included).
            // You: the account (backup, friends), at the top.
            val user = app.tend.data.Account.user(ctx)
            Row(
                Modifier.fillMaxWidth().surface(radius = 20.dp).tappable(onClick = { page = "account" }).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CharacterView(avatar, app.tend.core.Mood.HAPPY, 48.dp, lightweight = true)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(user?.name?.ifBlank { null } ?: user?.email ?: tr("Your account", "Fiókod"), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(if (user != null) tr("Backup on · friends", "Mentés bekapcsolva · barátok") else tr("Log in: backup and friends", "Belépés: mentés és barátok"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                }
                Chevron()
            }

            // How tend protects you: which apps, how many minutes, the night, strict, a day off.
            var night by remember { androidx.compose.runtime.mutableStateOf(store.eveningMode == app.tend.core.EveningMode.LOCK) }
            Group(tr("PROTECTION", "VÉDELEM"), key = "protect", open = true, summary = rulesLine(store)) {
                SettingItem("lock", tr("Picked apps", "Kiválasztott appok"), if (blocked.isEmpty()) tr("None yet", "Még egy sincs") else tr("${blocked.size} app${if (blocked.size == 1) "" else "s"}", "${blocked.size} app"), onClick = { page = "apps" }) { Chevron() }
                Divider()
                MinutesSetting(cfg, strict, onConfig)
                Divider()
                // Strict keeps the night rest on: then the switch says so instead of seeming stuck.
                val nightLocked = strict && night
                SwitchItem(
                    "moon", tr("Night rest", "Éjszakai pihenő"),
                    if (nightLocked) tr("Stays on in strict mode", "Szigorú módban bekapcsolva marad") else tr("The picked apps closed until 7:00", "A kiválasztott appok reggel 7-ig zárva"),
                    night, enabled = !nightLocked,
                ) { on -> store.eveningMode = if (on) app.tend.core.EveningMode.LOCK else app.tend.core.EveningMode.OFF; night = on; onAccountChanged() }
                if (night) Row(Modifier.fillMaxWidth().padding(start = 48.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("From", "Kezdete"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    EveningStepper(eveningFrom, onEvening)
                }
                Divider()
                SwitchItem(
                    "star", tr("Strict mode", "Szigorú mód"),
                    if (strict && strictEndsAt > 0) tr("Strict until midnight", "Éjfélig szigorú") else tr("10-second wait, no day off, minutes only go down", "10 mp várakozás, nincs szabadnap, a keret csak csökkenhet"),
                    strict && strictEndsAt == 0L, onChange = onStrict,
                )
                Divider()
                var dayOff by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                SettingItem(
                    "sun", tr("Day off", "Szabadnap"),
                    if (pausedUntil > System.currentTimeMillis()) tr("Until ${breakEnd(pausedUntil)}", "Eddig: ${breakEnd(pausedUntil)}") else tr("A day (or more) without limits", "Egy (vagy több) nap korlátok nélkül"),
                    onClick = { dayOff = true },
                ) { Chevron() }
                if (dayOff) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { dayOff = false },
                    text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { BreakRows(pausedUntil, strict) { onPause(it); dayOff = false } } },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { dayOff = false }) { Text(tr("Close", "Bezárás"), color = Brand.Moss) } },
                    containerColor = Brand.Card,
                )
            }

            // A goal for the whole phone, judged each week (in the stats and the Sunday overview).
            var goal by remember { androidx.compose.runtime.mutableIntStateOf(store.screenGoal) }
            Group(tr("GOAL", "CÉL"), key = "goal", open = true, summary = if (goal > 0) tr("At most ${app.tend.core.InsightsOf.hours(goal)} a day", "Legfeljebb napi ${app.tend.core.InsightsOf.hours(goal)}") else tr("Off", "Kikapcsolva")) {
                fun setGoal(m: Int) { goal = m; store.screenGoal = m; onAccountChanged() }
                SwitchItem("trophy", tr("Phone time a day", "Napi telefonidő"), tr("Every app counts; judged weekly", "Minden app számít; hetente nézzük"), goal > 0) { setGoal(if (it) 180 else 0) }
                if (goal > 0) Row(Modifier.fillMaxWidth().padding(start = 48.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("At most, a day", "Legfeljebb naponta"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Brand.Sage).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        StepButton(false, tr("15 minutes less", "15 perccel kevesebb"), goal > 60, diameter = 36.dp) { setGoal(goal - 15) }
                        Text(app.tend.core.InsightsOf.hours(goal), style = MaterialTheme.typography.titleMedium, color = Brand.Moss, textAlign = TextAlign.Center, modifier = Modifier.width(76.dp))
                        StepButton(true, tr("15 minutes more", "15 perccel több"), goal < 480, diameter = 36.dp) { setGoal(goal + 15) }
                    }
                }
            }

            // What Bo tells you: one switch each.
            Group(
                tr("NOTIFICATIONS", "ÉRTESÍTÉSEK"), key = "notes", open = false,
                summary = listOf(notesMorning, notesNudges, weeklyLetter).count { it }.let { n -> if (n == 0) tr("Only your plant and friends", "Csak a növényed és a barátok") else tr("$n of 3 on", "3-ból $n bekapcsolva") },
            ) {
                SwitchItem("sprout", tr("An invite to the garden", "Meghívó a kertbe"), tr("Late afternoon, if nothing has grown yet", "Délután, ha még nem nőtt semmi"), notesMorning) { onNotes("morning", it) }
                Divider()
                SwitchItem("bell", tr("Minutes running out", "Fogyó percek"), tr("When 10 minutes are left", "Amikor 10 perc maradt"), notesNudges) { onNotes("nudges", it) }
                Divider()
                SwitchItem("calendar", tr("Weekly overview", "Heti összesítés"), tr("Sunday evening", "Vasárnap este"), weeklyLetter, onChange = onWeeklyLetter)
                Text(tr("Your plant and your friends' calls always come. At most three others a day, never at night.", "A növényed és a barátaid hívása mindig jön. Másból naponta legfeljebb három, éjjel soha."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(start = 48.dp, bottom = 10.dp))
            }

            // How it looks and sounds: each a row with its value; a tap opens the choice.
            val themeName = mapOf("light" to tr("Light", "Világos"), "dark" to tr("Dark", "Sötét"), "system" to tr("Like the phone", "Mint a telefon"))
            val langName = if (app.tend.core.Lang.code == "hu") "Magyar" else "English"
            var choosing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
            Group(tr("APPEARANCE", "MEGJELENÉS"), key = "look", open = false, summary = "$langName · ${themeName[theme] ?: themeName.getValue("system")}") {
                SettingItem("learn", tr("Language", "Nyelv"), onClick = { choosing = "lang" }) { Value(langName) }
                Divider()
                SettingItem("sun", tr("Theme", "Téma"), onClick = { choosing = "theme" }) { Value(themeName[theme] ?: themeName.getValue("system")) }
                Sounds.Kind.entries.forEach { kind ->
                    Divider()
                    var on by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Sounds.on(ctx, kind)) }
                    SwitchItem("music", kind.title, kind.about, on) { on = it; Sounds.set(ctx, kind, it) }
                }
            }
            when (choosing) {
                "lang" -> ChoiceDialog(tr("Language", "Nyelv"), listOf("en" to "English", "hu" to "Magyar"), app.tend.core.Lang.code, { choosing = null }) { app.tend.TendApp.setLanguage(ctx, it) }
                "theme" -> ChoiceDialog(tr("Theme", "Téma"), themeName.toList(), theme, { choosing = null }) { onTheme(it) }
            }

            // Planting without opening tend.
            Group(tr("SHORTCUTS", "GYORSELÉRÉS"), key = "short", open = false, summary = tr("Widget, quick settings", "Widget, gyorsbeállítás")) {
                // The widget: placed from here where the launcher allows it, else how to do it by hand.
                var widgetGuide by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                val placed = remember { WidgetKind.anyPlaced(ctx) }
                SettingItem("sprout", tr("Home-screen widget", "Widget a kezdőképernyőre"), if (placed) tr("On your home screen", "Kint van a kezdőképernyődön") else tr("Bo, today's island, and Plant", "Bo, a mai sziget és Ültetés"), onClick = { if (!onAddWidget()) widgetGuide = true }) {
                    Value(tr("Add", "Hozzáadás"))
                }
                if (widgetGuide) WidgetGuideDialog(avatar) { widgetGuide = false }
                Divider()
                // The tile: Android asks itself where it can; where it can't (or says no), how to add it by hand.
                var tileGuide by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                SettingItem("hourglass", tr("Quick settings tile", "Gyorsbeállítás csempe"), tr("Swipe down, and plant", "Lehúzod, és ültetsz"), onClick = { if (onAddTile == null) tileGuide = true else onAddTile { ok -> if (!ok) tileGuide = true } }) {
                    Value(tr("Add", "Hozzáadás"))
                }
                if (tileGuide) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { tileGuide = false },
                    title = { Text(tr("Add the tile by hand", "A csempe kézi hozzáadása")) },
                    text = { Text(tr("Swipe down twice from the top, tap the pencil (edit), find \"Phone down\" and drag it up among your tiles.", "Húzd le kétszer a képernyő tetejét, koppints a ceruzára (szerkesztés), keresd meg a „Telefon le” csempét, és húzd fel a többi közé.")) },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { tileGuide = false }) { Text(tr("OK", "Rendben"), color = Brand.Moss) } },
                    containerColor = Brand.Card,
                )
            }

            // Data and help.
            Group(tr("DATA & HELP", "ADATOK ÉS SEGÍTSÉG"), key = "help", open = false, summary = tr("Stats, rating, feedback, privacy", "Statisztika, értékelés, visszajelzés, adatvédelem")) {
                SwitchItem("heart", tr("Share anonymous stats", "Névtelen statisztika"), tr("No names or apps", "Se név, se appok"), shareStats, onChange = onShareStats)
                listOfNotNull(
                    onRate?.let { Triple("star", tr("Rate tend", "Értékeld a tendet"), it) },
                    onFeedback?.let { Triple("pen", tr("Feedback", "Visszajelzés"), it) },
                    Triple("lock", tr("Privacy", "Adatvédelem"), onPrivacy),
                    onExport?.let { Triple("share", tr("Export data", "Adatok exportálása"), it) },
                ).forEach { (icon, label, action) ->
                    Divider()
                    SettingItem(icon, label, onClick = action) { Chevron() }
                }
            }
            // Testers only: the Play build doesn't show it.
            val diagnostics = if (app.tend.BuildConfig.PLAY) "" else if (missCount == 0) tr(" · no blocking misses", " · nem maradt el Megállító") else tr(" · $missCount blocking misses", " · $missCount elmaradt Megállító")
            Text("tend $version$diagnostics", style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.padding(bottom = 24.dp))
    }
    }
}

private val SETTINGS_PAGES = listOf(
    "apps" to tr("Picked apps", "Kiválasztott appok"),
    "account" to tr("Account & friends", "Fiók és barátok"),
)

/**
 * A group of settings: its name in small capitals, then its rows on one card. A tap on the name folds it
 * away ([open] at first; remembered by [key]), and folded, the card says in a line how it's set ([summary]).
 */
@Composable
internal fun Group(label: String, key: String, open: Boolean, summary: String, content: @Composable () -> Unit) = Column {
    var shown by androidx.compose.runtime.saveable.rememberSaveable(key) { androidx.compose.runtime.mutableStateOf(open) }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (shown) 90f else 0f, label = "fold")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).tappable(label = label) { shown = !shown }.padding(start = 4.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f))
        androidx.compose.material3.Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = turn })
    }
    Column(Modifier.fillMaxWidth().surface(radius = 20.dp).animateContentSize().padding(horizontal = 14.dp, vertical = 2.dp)) {
        if (shown) content()
        else Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).tappable { shown = true }, verticalAlignment = Alignment.CenterVertically) {
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(tr("Show", "Mutasd"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
        }
    }
}

/** A setting that's a switch: the whole row turns it (not only the switch), and it can be held as it is. */
@Composable
internal fun SwitchItem(icon: String, title: String, sub: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    SettingItem(icon, title, sub, onClick = if (enabled) ({ onChange(!checked) }) else null) {
        Switch(checked = checked, onCheckedChange = if (enabled) onChange else null, enabled = enabled)
    }

/** A row's value on the right, with an arrow in. */
@Composable
internal fun Value(text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = Brand.Moss, maxLines = 1)
    Spacer(Modifier.width(2.dp))
    Chevron()
}

/** One of a few: a small dialog with the choices, the current one ticked. */
@Composable
private fun ChoiceDialog(title: String, options: List<Pair<String, String>>, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) = androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column {
            options.forEach { (key, label) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).tappable(role = androidx.compose.ui.semantics.Role.RadioButton) { onDismiss(); onPick(key) }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (key == current) androidx.compose.material3.Icon(TendIcons.vector("check"), null, tint = Brand.Moss, modifier = Modifier.size(20.dp))
                }
            }
        }
    },
    confirmButton = {},
    containerColor = Brand.Card,
)

/** One setting: an icon, its name, a line on how it works (or how it's set), and its control on the right. */
@Composable
internal fun SettingItem(icon: String, title: String, sub: String? = null, onClick: (() -> Unit)? = null, danger: Boolean = false, trailing: @Composable () -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = 58.dp).then(if (onClick != null) Modifier.tappable(onClick = onClick) else Modifier).padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Brand.Sage), contentAlignment = Alignment.Center) { TendIcons.Glyph(icon, 18.dp) }
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) Brand.Warn else Brand.Ink, maxLines = 1)
        sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2) }
    }
    Spacer(Modifier.width(8.dp))
    trailing()
}

@Composable
internal fun Chevron() = androidx.compose.material3.Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.size(20.dp))

/**
 * The day's minutes for the picked apps, to the 5 minutes: from half an hour to four hours, on a
 * slider with a step either side. In strict mode they can only go down.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MinutesSetting(cfg: BudgetConfig, strict: Boolean, onConfig: (BudgetConfig) -> Unit) {
    val min = BudgetConfig.MIN_MINUTES; val max = BudgetConfig.MAX_MINUTES
    var v by remember(cfg.freeMinutes) { androidx.compose.runtime.mutableIntStateOf(cfg.freeMinutes) }
    fun allowed(n: Int) = (n / 5 * 5).coerceIn(min, max).let { if (strict && it > cfg.freeMinutes) cfg.freeMinutes else it }
    fun save(n: Int) { v = allowed(n); if (v != cfg.freeMinutes) onConfig(cfg.copy(freeMinutes = v)) }
    // The same line in strict mode too (strict only stops the plus): nothing jumps when it's switched.
    SettingItem("hourglass", tr("Minutes a day", "Napi keret"), tr("For the picked apps, together", "A kiválasztott appokra, együtt")) {
        Text(app.tend.core.InsightsOf.hours(v), style = MaterialTheme.typography.titleMedium, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite })
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(false, tr("5 minutes fewer", "5 perccel kevesebb"), v > min, diameter = 36.dp) { save(v - 5) }
        androidx.compose.material3.Slider(
            value = v.toFloat(), onValueChange = { v = allowed(it.roundToInt()) }, onValueChangeFinished = { save(v) },
            valueRange = min.toFloat()..max.toFloat(),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp).semantics { contentDescription = tr("Minutes a day", "Napi keret") },
            // The same slider as the plant card's: a filled track, a round thumb, no tick marks.
            thumb = { Box(Modifier.size(24.dp).shadow(3.dp, androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White).padding(4.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Brand.Moss)) },
            track = { state ->
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    val f = (state.value - min) / (max - min).toFloat()
                    drawRoundRect(Brand.Mint.copy(alpha = 0.28f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                    drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Brand.Mint, Brand.Moss)), size = androidx.compose.ui.geometry.Size(size.width * f, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                }
            },
        )
        StepButton(true, tr("5 minutes more", "5 perccel több"), v < max && !(strict && v >= cfg.freeMinutes), diameter = 36.dp) { save(v + 5) }
    }
}

/** Any hour from 16:00 round to 3:00, one step at a time. */
@Composable
private fun EveningStepper(hour: Int, onChange: (Int) -> Unit) {
    val hours = app.tend.core.Budget.EVENING_HOURS
    val i = hours.indexOf(hour).let { if (it < 0) hours.indexOf(22) else it }
    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Brand.Sage).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(false, tr("An hour earlier", "Egy órával korábban"), i > 0, diameter = 36.dp) { onChange(hours[i - 1]) }
        Text("%d:00".format(hours[i]), style = MaterialTheme.typography.titleMedium, color = Brand.Moss)
        StepButton(true, tr("An hour later", "Egy órával később"), i < hours.lastIndex, diameter = 36.dp) { onChange(hours[i + 1]) }
    }
}

@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }

/** Shown when a permission was revoked after onboarding. */
@Composable
fun PermissionsScreen(avatar: Avatar, perms: PermissionActions, onDone: () -> Unit) = Column(
    Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(tr("Let ${avatar.displayName} notice again", "Hadd figyeljen újra ${avatar.displayName}"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 20.dp))
    Text(tr("A permission was turned off, so the pause can't appear right now.", "Egy engedély ki lett kapcsolva, ezért a Megállító most nem tud megjelenni."), style = MaterialTheme.typography.bodyLarge, color = Brand.Muted)
    PermissionSteps(perms)
    PrimaryButton(tr("Done", "Kész"), onDone, enabled = perms.permissions.allGranted, modifier = Modifier.padding(vertical = 20.dp))
}

/** A holiday, a sick day: every limit off for a while, and those days don't count against you. */
@Composable
internal fun BreakRows(pausedUntil: Long, strict: Boolean, onPause: (Int) -> Unit) {
    if (pausedUntil > System.currentTimeMillis()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Day off until ${breakEnd(pausedUntil)}", "Szabadnap eddig: ${breakEnd(pausedUntil)}"), style = MaterialTheme.typography.bodyLarge)
                Text(tr("No pauses, locks or counting", "Nincs Megállító, zárás, számolás"), style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                tr("Come back", "Visszajövök"), style = MaterialTheme.typography.labelLarge, color = Brand.OnMoss,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.Moss).tappable { onPause(0) }.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    } else {
        Text(tr("Day off", "Szabadnap"), style = MaterialTheme.typography.bodyLarge)
        Text(
            if (strict) tr("Not while strict mode is on.", "Szigorú fokozatban nem lehet.") else tr("Holiday or a sick day: every limit off, and those days don't count.", "Nyaralás vagy betegség: minden korlát kikapcsol, és ezek a napok nem számítanak."),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!strict) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            listOf(1 to tr("Today", "Ma"), 3 to tr("3 days", "3 nap"), 7 to tr("A week", "Egy hét")).forEach { (days, label) ->
                Text(
                    label, style = MaterialTheme.typography.labelLarge, color = Brand.Moss, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Brand.Sage).tappable { onPause(days) }.padding(vertical = 10.dp),
                )
            }
        }
    }
}

/** "tomorrow morning" or "Friday": the midnight a break ends at, as people say it. */
fun breakEnd(until: Long): String {
    val end = java.time.Instant.ofEpochMilli(until).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val last = end.minusDays(1)
    val weekday = last.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, app.tend.core.Lang.locale)
    return if (last == java.time.LocalDate.now()) tr("tonight", "ma éjfél") else tr("the end of $weekday", "$weekday éjfél")
}

/** Picked apps: tap one to choose what opening it does. */
@Composable
private fun AppsCard(catalog: AppCatalog, blocked: Set<String>, onToggleApp: (String) -> Unit, strict: Boolean) = Card {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = remember { app.tend.data.TendStore(ctx) }
    var editing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var picking by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(blocked.isEmpty()) }
    // What each app does when opened: changes show at once.
    var modes by remember { androidx.compose.runtime.mutableStateOf(store.appModes) }
    var askShorts by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    fun modeLabel(m: app.tend.core.AppMode?) = when (m) {
        app.tend.core.AppMode.SHORTS -> tr("Only Reels and Shorts closed", "Csak a Reels és a Shorts zárva")
        else -> tr("Opens with the pause", "Megállítóval nyílik")
    }
    if (blocked.isNotEmpty()) Text(tr("Their time comes off your daily minutes. Tap one to choose what opening it does.", "Az idejük a napi keretedből fogy. Koppints egyre: kiválaszthatod, mi történjen megnyitáskor."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    blocked.sortedBy { catalog.label(it).lowercase() }.forEach { pkg ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tappable { editing = pkg }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = remember(pkg) { catalog.icon(pkg) }
            if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)))
            else Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Brand.Mint))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(catalog.label(pkg), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                val mode = if (strict) null else modes[pkg]
                Text(
                    modeLabel(mode), style = MaterialTheme.typography.bodySmall, color = if (mode == null) Brand.Moss else Brand.Muted,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
    // Adding or taking off apps: the full picker, folded away until wanted.
    Text(
        if (picking) tr("Done", "Kész") else tr("Add or remove apps", "Appok hozzáadása vagy elvétele"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).tappable { picking = !picking }.padding(vertical = 6.dp),
    )
    androidx.compose.animation.AnimatedVisibility(picking) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { AppPicker(catalog, blocked, onToggleApp) }
    }
    // Only Reels and Shorts: it needs Android's accessibility switch for tend, said plainly first.
    askShorts?.let {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askShorts = null },
            title = { Text(tr("One more step", "Még egy lépés")) },
            text = {
                Text(tr("tend uses Android's accessibility service for this. It only checks whether the short-video player is showing; if it is, it goes back. Nothing on your screen is read, kept or sent, and no other app is looked at. It also makes the pause quicker, and Android's \"over other apps\" note goes away.", "A tend ehhez az Android akadálymentesítési szolgáltatását használja. Csak azt nézi, hogy a rövidvideó-lejátszó látszik-e; ha igen, visszalép. Semmit nem olvas, nem tárol és nem küld el a képernyődről, más appba nem néz bele. A Megállító is gyorsabb lesz tőle, és az Android „other apps” értesítése eltűnik."))
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                askShorts = null
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(tr("Turn it on", "Bekapcsolom"), color = Brand.Moss) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { askShorts = null }) { Text(tr("Later", "Később"), color = Brand.Muted) } },
            containerColor = Brand.Card,
        )
    }
    editing?.let { pkg ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(catalog.label(pkg)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // What opening it does: the Megállító (the default), only counting, or only Reels and Shorts closed.
                    Text(tr("When it opens", "Megnyitáskor"), style = MaterialTheme.typography.bodyMedium)
                    val modeOptions = listOfNotNull(app.tend.core.AppMode.STOP, app.tend.core.AppMode.SHORTS.takeIf { app.tend.monitor.ShortsGuard.supports(pkg) })
                    val current = modes[pkg] ?: app.tend.core.AppMode.STOP
                    modeOptions.forEach { m ->
                        OptionCard(
                            when (m) { app.tend.core.AppMode.STOP -> tr("Pause", "Megállító"); app.tend.core.AppMode.COUNT -> tr("Only count", "Csak számol"); app.tend.core.AppMode.SHORTS -> tr("Only Reels and Shorts", "Csak Reels és Shorts") },
                            when (m) {
                                app.tend.core.AppMode.STOP -> tr("A few seconds before it opens: often enough to change your mind.", "Pár másodperc megnyitás előtt: sokszor ennyi is elég, hogy meggondold.")
                                app.tend.core.AppMode.COUNT -> tr("Opens straight away; its time comes off your minutes.", "Azonnal nyílik; az ideje a keretedből fogy.")
                                app.tend.core.AppMode.SHORTS -> tr("The app stays open; the endless videos close.", "Az app nyitva marad; a végtelen videók bezárnak.")
                            },
                            picked = !strict && current == m || strict && m == app.tend.core.AppMode.STOP,
                        ) {
                            if (strict) return@OptionCard
                            store.setAppMode(pkg, m); modes = store.appModes
                            if (m == app.tend.core.AppMode.SHORTS && !app.tend.monitor.ShortsGuard.enabled(ctx)) askShorts = pkg
                        }
                    }
                    if (strict) Text(tr("Strict: every picked app opens with the pause.", "Szigorú fokozatban minden kiválasztott app Megállítóval nyílik."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { editing = null }) { Text(tr("Done", "Kész"), color = Brand.Moss) } },
            containerColor = Brand.Card,
        )
    }
}

/** A thin line between groups inside one card. */
@Composable
internal fun Divider() = Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(Brand.Sage))

/** One option as a card: a title, what it means, ticked when picked. */
@Composable
private fun OptionCard(title: String, body: String, picked: Boolean, plusMark: Boolean = false, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(16.dp)).background(if (picked) Brand.Picked else Brand.Sage)
        .border(2.dp, if (picked) Brand.Moss else Color.Transparent, RoundedCornerShape(16.dp))
        .tappable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (picked) Brand.Moss else Brand.Ink)
            if (plusMark) { Spacer(Modifier.width(6.dp)); PlusMark() }
        }
        Text(body, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
    // The tick's place is kept when it isn't picked, so the text doesn't reflow on a tap.
    Text("✓", style = MaterialTheme.typography.titleMedium, color = if (picked) Brand.Moss else Color.Transparent, modifier = Modifier.padding(start = 8.dp))
}

