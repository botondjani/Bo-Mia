package app.tend.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.widthIn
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
    /** A break from all limits until this moment (epoch ms); in the past = none. */
    pausedUntil: Long = 0,
    /** Starts a break of that many days; 0 ends it. */
    onPause: (Int) -> Unit = {},
    strict: Boolean = false,
    /** Strict mode was turned off and ends then (epoch ms); 0 = it isn't ending. */
    strictEndsAt: Long = 0,
    /** Strict on for that many days (0: until turned off), or off (it holds until midnight). */
    onStrict: (Boolean, Int) -> Unit = { _, _ -> },
    onDone: () -> Unit,
    /** The header's coins (a tap opens the shop), as on every page. */
    coins: Int = 0,
    onShop: () -> Unit = {},
    /** Open on this part (e.g. "apps"), not the list. */
    openSection: String? = null,
    /** Opens the look back on the week of that day. */
    onRecap: (java.time.LocalDate) -> Unit = {},
) {
    // One short list; each part opens as its own page (back returns to the list). "widget": the app part.
    // One list, grouped like the app works; two parts open as their own page: the picked apps, and the account.
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(openSection?.takeIf { k -> SETTINGS_PAGES.any { it.first == k } }) }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    @Composable
    fun Section(key: String) {
        when (key) {
        // The apps: the picked ones (what opening each does), suggestions, and every app to search.
        "apps" -> AppsPage(catalog, blocked, onToggleApp, strict)
        "strict" -> StrictPage(strict, strictEndsAt, onStrict)
        // A goal for the whole phone, judged each week (in the stats and the Sunday overview).
        "goal" -> {
            val st = remember { app.tend.data.TendStore(ctx) }
            var goal by remember { androidx.compose.runtime.mutableIntStateOf(st.screenGoal) }
            fun setGoal(m: Int) { goal = m; st.screenGoal = m; onAccountChanged() }
            Group(tr("GOAL", "CÉL")) {
                SwitchItem("trophy", tr("A goal for phone time", "Cél a telefonidőre"), tr("Every app counts; the average is judged each week", "Minden app számít; hetente az átlagot nézzük"), goal > 0) { setGoal(if (it) 180 else 0) }
                if (goal > 0) Row(Modifier.fillMaxWidth().padding(start = 48.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("At most, a day", "Legfeljebb naponta"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Brand.Sage).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        StepButton(false, tr("15 minutes less", "15 perccel kevesebb"), goal > 60, diameter = 36.dp) { setGoal(goal - 15) }
                        Text(app.tend.core.InsightsOf.hours(goal), style = MaterialTheme.typography.titleMedium, color = Brand.Moss, textAlign = TextAlign.Center, modifier = Modifier.width(76.dp))
                        StepButton(true, tr("15 minutes more", "15 perccel több"), goal < 480, diameter = 36.dp) { setGoal(goal + 15) }
                    }
                }
            }
            Text(tr("The stats draw the goal as a line, and Bo tells you on Sunday evening how the week went.", "A statisztika vonalként mutatja a célt, és Bo vasárnap este elmondja, hogy ment a hét."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 4.dp))
        }
        // What Bo tells you: one switch each.
        "notes" -> {
            Group(tr("NOTIFICATIONS", "ÉRTESÍTÉSEK")) {
                SwitchItem("sprout", tr("An invite to the garden", "Meghívó a kertbe"), tr("Late afternoon, if nothing has grown yet", "Délután, ha még nem nőtt semmi"), notesMorning) { onNotes("morning", it) }
                Divider()
                SwitchItem("bell", tr("Minutes running out", "Fogyó percek"), tr("When 10 minutes are left", "Amikor 10 perc maradt"), notesNudges) { onNotes("nudges", it) }
                Divider()
                SwitchItem("calendar", tr("Weekly overview", "Heti összesítés"), tr("Sunday evening", "Vasárnap este"), weeklyLetter, onChange = onWeeklyLetter)
            }
            Text(tr("Your plant and your friends' calls always come. At most three others a day, never at night.", "A növényed és a barátaid hívása mindig jön. Másból naponta legfeljebb három, éjjel soha."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 4.dp))
        }
        // How it looks and sounds: each a row with its value; a tap opens the choice.
        "look" -> {
            val themeName = mapOf("light" to tr("Light", "Világos"), "dark" to tr("Dark", "Sötét"), "system" to tr("Like the phone", "Mint a telefon"))
            var choosing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
            Group(tr("APPEARANCE AND SOUNDS", "MEGJELENÉS ÉS HANGOK")) {
                SettingItem("learn", tr("Language", "Nyelv"), onClick = { choosing = "lang" }) { Value(if (app.tend.core.Lang.code == "hu") "Magyar" else "English") }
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
        }
        // Planting without opening tend.
        "short" -> {
            var widgetGuide by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            var tileGuide by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            Group(tr("SHORTCUTS", "GYORSELÉRÉS")) {
                // The widget: placed from here where the launcher allows it, else how to do it by hand.
                val placed = remember { WidgetKind.anyPlaced(ctx) }
                SettingItem("sprout", tr("Home-screen widget", "Widget a kezdőképernyőre"), if (placed) tr("On your home screen", "Kint van a kezdőképernyődön") else tr("Bo, today's island, and Plant", "Bo, a mai sziget és Ültetés"), onClick = { if (!onAddWidget()) widgetGuide = true }) { if (roomy()) Value(tr("Add", "Hozzáadás")) else Chevron() }
                Divider()
                // The tile: Android asks itself where it can; where it can't (or says no), how to add it by hand.
                SettingItem("hourglass", tr("Quick settings tile", "Gyorsbeállítás csempe"), tr("Swipe down, and plant", "Lehúzod, és ültetsz"), onClick = { if (onAddTile == null) tileGuide = true else onAddTile { ok -> if (!ok) tileGuide = true } }) { if (roomy()) Value(tr("Add", "Hozzáadás")) else Chevron() }
            }
            if (widgetGuide) WidgetGuideDialog(avatar) { widgetGuide = false }
            if (tileGuide) androidx.compose.material3.AlertDialog(
                onDismissRequest = { tileGuide = false },
                title = { Text(tr("Add the tile by hand", "A csempe kézi hozzáadása")) },
                text = { Text(tr("Swipe down twice from the top, tap the pencil (edit), find \"Phone down\" and drag it up among your tiles.", "Húzd le kétszer a képernyő tetejét, koppints a ceruzára (szerkesztés), keresd meg a „Telefon le” csempét, és húzd fel a többi közé.")) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { tileGuide = false }) { Text(tr("OK", "Rendben"), color = Brand.Moss) } },
                containerColor = Brand.Card,
            )
        }
        // Data and help.
        "help" -> Group(tr("DATA & HELP", "ADATOK ÉS SEGÍTSÉG")) {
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
        // The account and friends: signing in, the backup, what friends see, starting over.
        else -> {
            var confirmReset by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            AccountCard(onAccountChanged, onRestored, onStartOver = { confirmReset = true })
            PastWeeks(onRecap)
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
    // The list keeps its place while a part is open: back from it, you're where you were.
    val listScroll = rememberScrollState()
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
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Sage)) {
    val screenH = maxHeight
    // Like every page: what fits doesn't scroll, it only gives a little when pulled.
    Column(
        Modifier.fillMaxSize().verticalScroll(if (shown == null) listScroll else rememberScrollState()).padding(horizontal = 20.dp).heightIn(min = screenH),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val title = SETTINGS_PAGES.firstOrNull { it.first == shown }?.second ?: tr("Settings", "Beállítások")
        // The same height and place as every page's header.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs).heightIn(min = 64.dp)) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), if (shown != null && openSection == null) ({ page = null }) else onDone)
            Spacer(Modifier.width(Space.m))
            FitText(title, MaterialTheme.typography.headlineMedium, Modifier.weight(1f))
            // As on every page: the coins (the shop) and the gear (here it closes settings, back into itself).
            if (shown == null) {
                if (!tight()) CoinPill(coins, Modifier.height(40.dp).pageOrigin("shop").clip(RoundedCornerShape(50)).tappable(label = tr("Open the shop", "A bolt megnyitása")) { ShopFromCoins.on = true; onShop() })
                Spacer(Modifier.width(8.dp))
                IconButtonSoft(TendIcons.vector("gear"), tr("Close settings", "Beállítások bezárása"), onDone, Modifier.pageOrigin("settings"))
            }
        }
        if (shown != null) Section(shown)
        else {
            // tend Plus isn't on sale yet: nothing of it shows (everything is included).
            // Strict holding: said first, plainly, with how long and where to change it.
            if (strict) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Warn.copy(alpha = 0.1f)).tappable(onClick = { page = "strict" }).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Brand.Warn.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { TendIcons.Glyph("lock", 24.dp, tint = Brand.Warn) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Strict mode is on", "Szigorú mód bekapcsolva"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        (if (strictEndsAt <= 0) tr("Until you turn it off", "Amíg ki nem kapcsolod") else strictUntil(strictEndsAt).replaceFirstChar { it.uppercase() }) + tr(" · rules only get tighter", " · csak szigorítani lehet"),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    )
                }
                Chevron()
            }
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
                    Text(if (user != null) tr("Backup on · friends", "Mentés bekapcsolva · barátok") else tr("Log in: backup and friends", "Belépés: mentés és barátok"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Chevron()
            }

            // How tend protects you, on one card: the apps, the minutes, the night, a day off, strict, the goal.
            // While strict holds, it says so at the top, and what it keeps fixed says so in its own line.
            var night by remember { androidx.compose.runtime.mutableStateOf(store.eveningMode == app.tend.core.EveningMode.LOCK) }
            Group(tr("PROTECTION", "VÉDELEM")) {
                SettingItem("lock", tr("Picked apps", "Kiválasztott appok"), if (blocked.isEmpty()) tr("None yet", "Még egy sincs") else tr("${blocked.size} app${if (blocked.size == 1) "" else "s"}", "${blocked.size} app"), onClick = { page = "apps" }) { Chevron() }
                Divider()
                MinutesSetting(cfg, strict, onConfig)
                Divider()
                val nightLocked = strict && night
                SwitchItem(
                    "moon", tr("Night rest", "Éjszakai pihenő"),
                    if (nightLocked) tr("Stays on while strict mode holds", "Amíg a szigorú mód tart, bekapcsolva marad") else tr("The picked apps closed until 7:00", "A kiválasztott appok reggel 7-ig zárva"),
                    night, enabled = !nightLocked,
                ) { on -> store.eveningMode = if (on) app.tend.core.EveningMode.LOCK else app.tend.core.EveningMode.OFF; night = on; onAccountChanged() }
                if (night) Row(Modifier.fillMaxWidth().padding(start = 48.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("From", "Kezdete"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    EveningStepper(eveningFrom, onEvening)
                }
                Divider()
                var dayOff by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                val resting = pausedUntil > System.currentTimeMillis()
                SettingItem(
                    "sun", tr("Day off", "Szabadnap"),
                    when { resting -> tr("Until ${breakEnd(pausedUntil)}", "Eddig: ${breakEnd(pausedUntil)}"); strict -> tr("Not while strict mode holds", "Amíg a szigorú mód tart, nem lehet"); else -> tr("A day (or more) without limits", "Egy (vagy több) nap korlátok nélkül") },
                    onClick = if (strict && !resting) null else ({ dayOff = true }),
                ) { if (strict && !resting) TendIcons.Glyph("lock", 18.dp, tint = Brand.Muted) else Chevron() }
                if (dayOff) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { dayOff = false },
                    text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { BreakRows(pausedUntil, strict) { onPause(it); dayOff = false } } },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { dayOff = false }) { Text(tr("Close", "Bezárás"), color = Brand.Moss) } },
                    containerColor = Brand.Card,
                )
                Divider()
                SettingItem("star", tr("Strict mode", "Szigorú mód"), tr("Harder to slip: for a week, a month, or longer", "Hogy ne csússz vissza: egy hétre, egy hónapra vagy tovább"), onClick = { page = "strict" }) {
                    Value(if (strict) (if (strictEndsAt <= 0) tr("On", "Be") else strictUntil(strictEndsAt)) else tr("Off", "Ki"))
                }
            }

            // The rest, right here: nothing hidden behind a page that a switch can say.
            Section("goal")
            Section("notes")
            Section("look")
            Section("short")
            Section("help")
            // Testers only: the Play build doesn't show it.
            val diagnostics = if (app.tend.BuildConfig.PLAY) "" else if (missCount == 0) tr(" · no blocking misses", " · nem maradt el Megállító") else tr(" · $missCount blocking misses", " · $missCount elmaradt Megállító")
            Text("tend $version$diagnostics", style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.padding(bottom = 24.dp))
    }
    }
    }
}

/** The parts that open as their own page (the rest is on the list itself). */
private val SETTINGS_PAGES = listOf(
    "apps" to tr("Picked apps", "Kiválasztott appok"),
    "account" to tr("Account & friends", "Fiók és barátok"),
    "strict" to tr("Strict mode", "Szigorú mód"),
)

/** How long strict holds, in a few words: "until midnight", "until Dec 12", "until turned off". */
internal fun strictUntil(endsAt: Long): String {
    if (endsAt <= 0) return tr("until turned off", "amíg ki nem kapcsolod")
    val zone = java.time.ZoneId.systemDefault()
    val last = java.time.Instant.ofEpochMilli(endsAt - 1).atZone(zone).toLocalDate()
    return if (last == java.time.LocalDate.now()) tr("until midnight", "éjfélig")
    else tr("until " + last.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", app.tend.core.Lang.locale)), last.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", app.tend.core.Lang.locale)) + "-ig")
}

/** A group of settings: its name in small capitals (if any), then its rows on one card. */
@Composable
internal fun Group(label: String?, content: @Composable () -> Unit) = Column {
    if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 6.dp))
    Column(Modifier.fillMaxWidth().surface(radius = 20.dp).animateContentSize().padding(horizontal = 14.dp, vertical = 2.dp)) { content() }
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
    FitText(text, MaterialTheme.typography.labelLarge, if (roomy()) Modifier else Modifier.widthIn(max = 96.dp), color = Brand.Moss)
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
        Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) Brand.Warn else Brand.Ink)
        sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
    }
    Spacer(Modifier.width(8.dp))
    trailing()
}

@Composable
internal fun Chevron() = androidx.compose.material3.Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted, modifier = Modifier.size(20.dp))

/**
 * The day's minutes for the picked apps (half an hour to four hours), and how many of them are open
 * from the morning (up to half); each to the 5 minutes. In strict mode they can only go down.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun MinutesSetting(cfg: BudgetConfig, strict: Boolean, onConfig: (BudgetConfig) -> Unit) {
    // The day's most; then how much of it is open from the morning (the rest opens with the phone down).
    MinutesRow(
        "hourglass", tr("Minutes a day", "Napi keret"), tr("At most, for the picked apps together", "Legfeljebb ennyi, a kiválasztott appokra együtt"),
        cfg.freeMinutes, BudgetConfig.MIN_MINUTES, BudgetConfig.MAX_MINUTES, canRaise = !strict,
    ) { n -> onConfig(cfg.copy(freeMinutes = n).let { c -> c.copy(morningMinutes = cfg.morningMinutes.coerceAtMost(app.tend.core.Budget.morningMax(c))) }) }
    MinutesRow(
        "sun", tr("Open in the morning", "Reggel elérhető"),
        if (strict) tr("The rest opens with the phone down: 5 to 25 minutes a plant", "A többi a letett telefonnal oldódik fel: növényenként 5–25 perc")
        else tr("The rest opens with the phone down, minute for minute", "A többi a letett telefonnal oldódik fel, percre pontosan"),
        cfg.morningMinutes, 0, app.tend.core.Budget.morningMax(cfg), canRaise = !strict,
    ) { n -> onConfig(cfg.copy(morningMinutes = n)) }
}

/** One amount of minutes, to the 5 minutes: a slider with a step either side. In strict mode it only goes down. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MinutesRow(icon: String, title: String, sub: String, value: Int, min: Int, max: Int, canRaise: Boolean, onSave: (Int) -> Unit) {
    var v by remember(value, max) { androidx.compose.runtime.mutableIntStateOf(value.coerceIn(min, max)) }
    fun allowed(n: Int) = (n / 5 * 5).coerceIn(min, max).let { if (!canRaise && it > value) value else it }
    fun save(n: Int) { v = allowed(n); if (v != value) onSave(v) }
    // The same line in strict mode too (strict only stops the plus): nothing jumps when it's switched.
    SettingItem(icon, title, sub) {
        Text(app.tend.core.InsightsOf.hours(v), style = MaterialTheme.typography.titleMedium, color = Brand.Moss, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite })
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(false, tr("5 minutes fewer", "5 perccel kevesebb"), v > min, diameter = 36.dp) { save(v - 5) }
        androidx.compose.material3.Slider(
            value = v.toFloat(), onValueChange = { v = allowed(it.roundToInt()) }, onValueChangeFinished = { save(v) },
            valueRange = min.toFloat()..maxOf(max, min + 5).toFloat(),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp).semantics { contentDescription = title },
            // The same slider as the plant card's: a filled track, a round thumb, no tick marks.
            thumb = { Box(Modifier.size(24.dp).shadow(3.dp, androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White).padding(4.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Brand.Moss)) },
            track = { state ->
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    val f = ((state.value - min) / (maxOf(max, min + 5) - min).toFloat()).coerceIn(0f, 1f)
                    drawRoundRect(Brand.Mint.copy(alpha = 0.28f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                    drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Brand.Mint, Brand.Moss)), size = androidx.compose.ui.geometry.Size(size.width * f, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                }
            },
        )
        StepButton(true, tr("5 minutes more", "5 perccel több"), v < max && (canRaise || v < value), diameter = 36.dp) { save(v + 5) }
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

/**
 * Strict mode on its own page: what it keeps fixed, for how long (a week, a month, or until turned off),
 * and turning it off: a 7-second hold, and it still holds until midnight.
 */
@Composable
private fun StrictPage(strict: Boolean, endsAt: Long, onStrict: (Boolean, Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (strict) Brand.Warn.copy(alpha = 0.12f) else Brand.Card).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TendIcons.Glyph("lock", 34.dp, tint = if (strict) Brand.Warn else Brand.Moss)
        Text(if (strict) tr("Strict mode is on", "A szigorú mód be van kapcsolva") else tr("Strict mode is off", "A szigorú mód ki van kapcsolva"), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            if (!strict) tr("For when you want tend to hold you to it.", "Arra az időre, amikor szeretnéd, hogy a tend tartsa magát a szabályaidhoz.")
            else if (endsAt <= 0) tr("Until you turn it off.", "Amíg ki nem kapcsolod.")
            else tr("It holds ${strictUntil(endsAt)}.", strictUntil(endsAt).replaceFirstChar { it.uppercase() } + " tart."),
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        )
    }
    Group(tr("WHILE IT HOLDS", "AMÍG TART")) {
        listOf(
            Triple("lock", tr("Minutes only go down", "A keret csak csökkenhet"), tr("The day's and the morning's too; and no app can be taken off", "A napi és a reggeli is; appot elvenni sem lehet")),
            Triple("dial", tr("The pause for every picked app", "Minden kiválasztott appnál Megállító"), tr("\"Only Reels and Shorts closed\" waits until it ends", "A „Csak Reels és Shorts zárva” addig szünetel")),
            Triple("clock", tr("A break after 15 minutes", "15 perc után szünet"), tr("In a row in picked apps: back to the home screen", "Egyhuzamban a kiválasztott appokban: vissza a főképernyőre")),
            Triple("sprout", tr("Fewer minutes for the phone down", "Kevesebb perc a letett telefonért"), tr("5 to 25 minutes a plant, not minute for minute", "Növényenként 5–25 perc, nem percre pontosan")),
            Triple("moon", tr("Night rest stays", "Az éjszakai pihenő marad"), tr("Once on, it can't be turned off", "Ha be van kapcsolva, nem kapcsolható ki")),
            Triple("sun", tr("No day off", "Nincs szabadnap"), null),
        ).forEachIndexed { i, (icon, title, sub) -> if (i > 0) Divider(); SettingItem(icon, title, sub) }
    }
    if (!strict) {
        var days by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(7) }
        Group(tr("FOR HOW LONG", "MENNYI IDŐRE")) {
            listOf(7 to tr("A week", "Egy hét"), 30 to tr("A month", "Egy hónap"), 0 to tr("Until I turn it off", "Amíg ki nem kapcsolom")).forEachIndexed { i, (d, label) ->
                if (i > 0) Divider()
                SettingItem("calendar", label, onClick = { days = d }) {
                    if (days == d) androidx.compose.material3.Icon(TendIcons.vector("check"), null, tint = Brand.Moss, modifier = Modifier.size(20.dp))
                }
            }
        }
        // How it ends, said before it starts: no one should feel trapped.
        Text(
            tr("You can always turn it off: hold the button for 7 seconds, and it ends at midnight.", "Bármikor kikapcsolhatod: tartsd nyomva a gombot 7 másodpercig, és éjfélkor véget ér."),
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
        var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        PrimaryButton(tr("Turn on strict mode", "Bekapcsolom a szigorú módot"), { confirm = true })
        if (confirm) androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("Turn on strict mode?", "Bekapcsolod a szigorú módot?")) },
            text = {
                Text(
                    (when (days) { 7 -> tr("For a week, ", "Egy hétig "); 30 -> tr("For a month, ", "Egy hónapig "); else -> tr("Until you turn it off, ", "Amíg ki nem kapcsolod, ") }) +
                        tr("every picked app has the pause (Reels and Shorts only too), after 15 minutes in a row it's back to the home screen, the phone down opens 5 to 25 minutes a plant, the day's and the morning's minutes can only go down, no app can be taken off, night rest stays on if it's on, and there's no day off.\n\nTo end it early, hold the button for 7 seconds on this page: it ends at midnight.", "minden kiválasztott appnál Megállító van (a Reels/Shorts-osnál is), 15 perc egyhuzamban után a főképernyő jön, a letett telefon növényenként 5–25 percet nyit, a napi és a reggeli keret csak csökkenhet, appot elvenni nem lehet, a bekapcsolt éjszakai pihenő marad, és nincs szabadnap.\n\nHa korábban abbahagynád, ezen az oldalon tartsd nyomva a gombot 7 másodpercig: éjfélkor véget ér.")
                )
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { confirm = false; onStrict(true, days) }) { Text(tr("Turn it on", "Bekapcsolom"), color = Brand.Moss) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text(tr("Not now", "Most nem"), color = Brand.Muted) } },
            containerColor = Brand.Card,
        )
    } else {
        val tonight = endsAt > 0 && strictUntil(endsAt) == tr("until midnight", "éjfélig")
        Text(
            if (tonight) tr("It ends by itself at midnight. Until then every rule stays.", "Éjfélkor magától kikapcsol. Addig minden szabály marad.")
            else tr("Turning it off takes a long press, and it still holds until midnight: a sudden whim can't undo it.", "Kikapcsolni hosszú nyomással lehet, és éjfélig még érvényes marad: egy hirtelen ötlet nem írja felül."),
            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
        if (!tonight) HoldToConfirm(tr("Hold to turn it off", "Tartsd nyomva a kikapcsoláshoz")) { onStrict(false, 0) }
    }
}

/**
 * The picked apps, the new way: the ones picked (what opening each does, and taking one off), the ones
 * worth adding (most used, social media; all heavy ones at once), and every other app to search.
 */
@Composable
internal fun AppsPage(catalog: AppCatalog, blocked: Set<String>, onToggleApp: (String) -> Unit, strict: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = remember { app.tend.data.TendStore(ctx) }
    var editing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var modes by remember { androidx.compose.runtime.mutableStateOf(store.appModes) }
    var askShorts by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    // Taking one off: asked first, and only by holding for a while (not in a quick moment).
    var takingOff by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val origins = rememberOrigins()
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    fun usage(pkg: String) = catalog.dailyMinutes[pkg]?.let { m -> tr("${app.tend.core.InsightsOf.hours(m)} a day", "napi ${app.tend.core.InsightsOf.hours(m)}") }
    @Composable fun Icon(pkg: String) {
        val icon = remember(pkg) { catalog.icon(pkg) }
        if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
        else Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Brand.Mint))
    }
    @Composable fun AddRow(pkg: String, label: String) = Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).tappable(label = tr("Add $label", "$label hozzáadása")) { onToggleApp(pkg) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(pkg)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            usage(pkg)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(Brand.Mint.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(TendIcons.vector("plus"), null, tint = Brand.Moss, modifier = Modifier.size(16.dp))
        }
    }

    takingOff?.let { pkg ->
        // Out of its ✕, on the page's own layer (over the list, not inside it).
        ExpandFrom(origins, pkg, onClosed = { takingOff = null }, overPage = true, color = Brand.Card) { close ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                Icon(pkg)
                Text(tr("Take ${catalog.label(pkg)} off?", "Kiveszed: ${catalog.label(pkg)}?"), style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(
                    tr("Its time won't come off your minutes any more, and the pause won't greet you when you open it.", "Az ideje többé nem fogy a keretedből, és megnyitáskor nem fogad a Megállító."),
                    style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                HoldToConfirm(tr("Hold for 10 seconds to take it off", "Tartsd nyomva 10 másodpercig"), seconds = 10f) { onToggleApp(pkg); close() }
                SecondaryButton(tr("Keep it", "Maradjon"), close, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    Text(tr("Their time comes off your daily minutes, and the pause greets you when you open one.", "Az idejük a napi keretedből fogy, és megnyitáskor a Megállító fogad."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 4.dp))
    Group(if (blocked.isEmpty()) tr("PICKED", "KIVÁLASZTVA") else tr("PICKED · ${blocked.size}", "KIVÁLASZTVA · ${blocked.size}")) {
        if (blocked.isEmpty()) Text(tr("None yet. Add some below.", "Még egy sincs. Adj hozzá lent."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 14.dp))
        blocked.sortedBy { catalog.label(it).lowercase() }.forEachIndexed { i, pkg ->
            if (i > 0) Divider()
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).tappable(label = catalog.label(pkg)) { editing = pkg }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(pkg)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(catalog.label(pkg), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    val shorts = !strict && modes[pkg] == app.tend.core.AppMode.SHORTS
                    Text(
                        listOfNotNull(if (shorts) tr("Only Reels and Shorts closed", "Csak Reels és Shorts zárva") else tr("With the pause", "Megállítóval"), usage(pkg)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1,
                    )
                }
                // Taking one off: not while strict holds.
                if (strict) TendIcons.Glyph("lock", 18.dp, tint = Brand.Muted)
                else Box(Modifier.size(40.dp).origin(origins, pkg).clip(CircleShape).tappable(label = tr("Take ${catalog.label(pkg)} off", "${catalog.label(pkg)} elvétele")) { takingOff = pkg }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(TendIcons.vector("close"), null, tint = Brand.Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
    // Worth adding: the most used and the usual social media, and every heavy one at once.
    val suggested = catalog.suggested.filter { it.pkg !in blocked }
    val heavy = AppCatalog.heavyToAdd(catalog.dailyMinutes, catalog.all.map { it.pkg }, blocked)
    if (suggested.isNotEmpty() || heavy.size > 1) Group(tr("SUGGESTED", "JAVASOLT")) {
        if (heavy.size > 1) {
            SettingItem("plus", tr("All I use a lot", "Mindet, amit sokat használok"), tr("${heavy.size} apps, ${AppCatalog.HEAVY_MINUTES}+ minutes a day", "${heavy.size} app, napi ${AppCatalog.HEAVY_MINUTES}+ perc"), onClick = { heavy.forEach(onToggleApp) }) { Value(tr("Add", "Hozzáadás")) }
            if (suggested.isNotEmpty()) Divider()
        }
        suggested.forEachIndexed { i, a -> if (i > 0) Divider(); AddRow(a.pkg, a.label) }
    }
    // Everything else: search.
    Group(tr("ALL APPS", "MINDEN APP")) {
        androidx.compose.material3.OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text(tr("Search apps", "Keresés az appok között")) },
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        )
        val matches = remember(query, blocked) {
            catalog.others.filter { it.pkg !in blocked && (query.isBlank() || it.label.contains(query.trim(), ignoreCase = true)) }.take(if (query.isBlank()) 30 else 200)
        }
        matches.forEachIndexed { i, a -> if (i > 0) Divider(); AddRow(a.pkg, a.label) }
        if (matches.isEmpty() && query.isNotBlank()) Text(tr("No app by that name.", "Nincs ilyen nevű app."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(vertical = 12.dp))
    }

    // Only Reels and Shorts: it needs Android's accessibility switch for tend, said plainly first.
    askShorts?.let {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askShorts = null },
            title = { Text(tr("One more step", "Még egy lépés")) },
            text = {
                Text(tr("tend uses Android's accessibility service for this. It only checks whether the short-video player is showing; if it is, it goes back. Nothing on your screen is read, kept or sent, and no other app is looked at.", "A tend ehhez az Android akadálymentesítési szolgáltatását használja. Csak azt nézi, hogy a rövidvideó-lejátszó látszik-e; ha igen, visszalép. Semmit nem olvas, nem tárol és nem küld el a képernyődről, más appba nem néz bele."))
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                askShorts = null
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(tr("Turn it on", "Bekapcsolom"), color = Brand.Moss) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { askShorts = null }) { Text(tr("Later", "Később"), color = Brand.Muted) } },
            containerColor = Brand.Card,
        )
    }
    // What opening it does: the pause (the default), or only Reels and Shorts closed (where the app has them).
    editing?.let { pkg ->
        val options = listOfNotNull(app.tend.core.AppMode.STOP, app.tend.core.AppMode.SHORTS.takeIf { app.tend.monitor.ShortsGuard.supports(pkg) })
        val current = if (strict) app.tend.core.AppMode.STOP else modes[pkg] ?: app.tend.core.AppMode.STOP
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(catalog.label(pkg)) },
            text = {
                Column {
                    Text(tr("When it opens", "Megnyitáskor"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(bottom = 6.dp))
                    options.forEach { m ->
                        SettingItem(
                            if (m == app.tend.core.AppMode.STOP) "hourglass" else "camera",
                            if (m == app.tend.core.AppMode.STOP) tr("The pause", "Megállító") else tr("Only Reels and Shorts", "Csak Reels és Shorts"),
                            if (m == app.tend.core.AppMode.STOP) tr("A few seconds before it opens", "Pár másodperc megnyitás előtt") else tr("The app stays; the endless videos close", "Az app marad, a végtelen videók bezárnak"),
                            onClick = if (strict) null else ({
                                store.setAppMode(pkg, m); modes = store.appModes
                                if (m == app.tend.core.AppMode.SHORTS && !app.tend.monitor.ShortsGuard.enabled(ctx)) askShorts = pkg
                            }),
                        ) { if (current == m) androidx.compose.material3.Icon(TendIcons.vector("check"), null, tint = Brand.Moss, modifier = Modifier.size(20.dp)) }
                    }
                    if (strict) Text(tr("While strict mode holds, every picked app opens with the pause.", "Amíg a szigorú mód tart, minden kiválasztott app Megállítóval nyílik."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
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



/** The weeks looked back on: each finished week since setup (this one too on Sunday), newest first. */
@Composable
private fun PastWeeks(onRecap: (java.time.LocalDate) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val weeks = remember {
        val today = java.time.LocalDate.now()
        val since = app.tend.data.TendStore(ctx).onboardedAt.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() } ?: today.minusWeeks(4)
        var w = app.tend.core.Period.WEEK.range(today).start.let { if (today.dayOfWeek == java.time.DayOfWeek.SUNDAY) it else it.minusWeeks(1) }
        buildList { while (w.plusDays(6) >= since && size < 8) { add(w); w = w.minusWeeks(1) } }
    }
    if (weeks.isEmpty()) return
    Group(tr("YOUR WEEKS", "A HETEID")) {
        weeks.forEachIndexed { i, w ->
            if (i > 0) Divider()
            SettingItem("calendar", label(app.tend.core.Period.WEEK, w), onClick = { onRecap(w) }) { Chevron() }
        }
    }
}
