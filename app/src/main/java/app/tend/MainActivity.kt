package app.tend

import app.tend.core.tr

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts
import app.tend.core.Budget
import app.tend.core.Recap
import app.tend.reminder.RecapReminder
import app.tend.reminder.WeeklyLetter
import java.time.LocalDate
import java.time.LocalTime
import app.tend.health.TaskSync
import app.tend.data.TendStore
import app.tend.monitor.MonitorService
import app.tend.ui.AppCatalog
import app.tend.ui.FocusTimerScreen
import app.tend.ui.HomeScreen
import app.tend.ui.Onboarding
import app.tend.ui.PermissionActions
import app.tend.ui.PermissionLock
import app.tend.ui.Permissions
import app.tend.ui.PermissionsScreen
import app.tend.ui.SettingsScreen
import app.tend.ui.TendTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: android.content.Context) { super.attachBaseContext(base); app.tend.ui.capLetters(this, base) }

    private val store by lazy { TendStore(this) }
    private val handler = Handler(Looper.getMainLooper())

    /** Bumped whenever we come back to the app, so the UI re-reads the store. */
    private var refresh by mutableIntStateOf(0)

    /** The user went to a settings page and came back without the permission. */
    private var usageAttempted = false
    private var overlayAttempted = false
    /** What the permission flow last opened, so coming back can take the next step by itself. */
    private var launched = Launched.NONE
    /** Android has refused a switch once (fallback when the lock state can't be read). */
    private var tripped = false

    private enum class Launched { NONE, TRIP, APP_INFO, OVERLAY, USAGE }

    private enum class Screen { HOME, SETTINGS, PERMISSIONS, RECAP, SLEEP, INSIGHTS, GARDEN, SHOP, FRIENDS, COLLECTION }

    /** Set when the evening notification was tapped. */
    private var openRecap by mutableStateOf(false)
    /** Home with the friends list up (from a friend's note, or an invite). */
    private var openFriends by mutableStateOf(false)
    private var openInvite by mutableStateOf(false)
    /** Opened from a pause: home. */
    private var openHome by mutableStateOf(false)
    /** Opened from the Sunday letter: the week. */
    private var openWeek by mutableStateOf(false)
    /** Opened from "Anna put her phone down": join her at the fire. */
    private var joinFire by mutableStateOf(false)
    /** Opened from the widget, the tile or a notification's Start: the quick picker. */
    private var openPlant by mutableStateOf(false)

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (store.reminderPrompted) store.reminderEnabled = granted // asked for the evening reminder, not for nudges
        RecapReminder.schedule(this)
        // Allowed while a timer is already running: its countdown shows from now.
        if (granted && store.focusStartedAt > 0) app.tend.health.TimerAlarm.showRunning(this, store.focusTask, store.focusStartedAt + store.focusTask.target * 60_000L)
        refresh++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Installed from an invite (through Google Play): the invite waits in Friends.
        InviteFromInstall.check(applicationContext)
        // The plant icons the shop and the collection show, made ahead (off the main thread).
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.Default) { runCatching { app.tend.ui.PlantIcons.warm(this@MainActivity) } }
        // tend is always light: dark status-bar icons even when the phone is in dark mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        loadCatalog()
        RecapReminder.schedule(this)
        app.tend.reminder.WeeklyLetter.schedule(this)
        app.tend.reminder.MorningNote.schedule(this)
        app.tend.reminder.DayClock.schedule(this)
        store.moveSettings() // once: the old switches become the new settings
        store.refundDecor() // once: garden decorations are gone; what they cost comes back as coins
        // Not again when Android brings the screen back, or reopens it from recents with the intent it once had.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) handleIntent(intent)
        setContent {
            TendTheme {
                // What the companion wears, everywhere he's drawn.
                @Suppress("UNUSED_VARIABLE") val changed = refresh
                androidx.compose.runtime.CompositionLocalProvider(app.tend.ui.LocalAccessories provides store.wornAccessories) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) { catalog?.let { Content(it) } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val open = intent?.getStringExtra(RecapReminder.EXTRA_OPEN)
        // Opened from a friend's note (the widget or a notification): it's been seen, so the widget lets it go.
        if (open in setOf(app.tend.data.Friends.OPEN_JOIN, app.tend.data.Friends.OPEN_NOTES)) app.tend.data.Friends.markSeen(this)
        when (open) {
            RecapReminder.OPEN_RECAP -> openRecap = true
            app.tend.data.Friends.OPEN_JOIN -> joinFire = true
            app.tend.data.Friends.OPEN_NOTES -> openFriends = true
            WeeklyLetter.OPEN_WEEK -> openWeek = true
            RecapReminder.OPEN_PLANT -> openPlant = true
            else -> if (open != null) openHome = true
        }
        intent?.removeExtra(RecapReminder.EXTRA_OPEN) // handled once
        // A friend's invite: keep the code (it waits through onboarding or logging in) and open the friends list.
        app.tend.data.Friends.codeFrom(intent?.dataString)?.let { code ->
            app.tend.data.Friends.setPendingCode(this, code)
            if (store.onboarded) openFriends = true
        }
    }

    private fun setReminder(enabled: Boolean) {
        store.reminderPrompted = true
        if (enabled && !RecapReminder.canNotify(this) && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        store.reminderEnabled = enabled
        RecapReminder.schedule(this)
        refresh++
    }

    /** An e-mail to the support address with the version and phone, nothing else. */
    private fun sendFeedback(mail: String) {
        val body = "\n\n—\ntend ${BuildConfig.VERSION_NAME} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}"
        open(
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(mail))
                .putExtra(Intent.EXTRA_SUBJECT, tr("tend feedback", "tend visszajelzés")).putExtra(Intent.EXTRA_TEXT, body),
        )
    }

    /** Settings → Start over: everything on this phone goes, and onboarding begins again. */
    private fun startOver() {
        TaskSync.stopTimer(this)
        stopService(Intent(this, MonitorService::class.java))
        for (name in listOf("tend", "tend_monitor", "tend_ui", app.tend.data.Stats.PREFS, app.tend.data.Account.PREFS_NAME)) getSharedPreferences(name, MODE_PRIVATE).edit().clear().commit()
        filesDir.listFiles()?.forEach { it.deleteRecursively() }
        cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        // Started over on purpose: logging in later asks before bringing the old camp back.
        getSharedPreferences("tend", MODE_PRIVATE).edit().putBoolean("started_over", true).commit()
        app.tend.widget.Widgets.refresh(this, force = true)
        app.tend.ui.ThemeChoice.mode = null // read again from the (now empty) store
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    /** After a restore: stop what runs on the old data, then start again on the restored one. */
    private fun restartFresh() {
        TaskSync.stopTimer(this)
        stopService(Intent(this, MonitorService::class.java))
        app.tend.widget.Widgets.refresh(this, force = true)
        app.tend.ui.ThemeChoice.mode = null
        // A backup made in the other language: the whole app starts again in it.
        if (getSharedPreferences("tend", MODE_PRIVATE).getString("lang", null).let { it != null && it != app.tend.core.Lang.code }) return TendApp.restart(this)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    /** The picked apps' minutes by day (days off left out). */
    private fun appDays(): Map<LocalDate, Int> = store.daySummaries().filter { !it.paused }.associate { it.date to it.usedMinutes }

    private fun openPlayListing() = open(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")),
    )

    /** Asks Android to let tend run in the background: one "Allow" in a system dialog. */
    private fun keepAwake() {
        store.monitorSlept = false
        if (BuildConfig.PLAY) {
            // Play build: the system list, where the user picks tend and "Don't optimise".
            hint(tr("Find tend and choose \"Don't optimise\"", "Keresd meg a tendet, és válaszd: „Ne optimalizálja”"))
            open(highlightTend(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)))
        } else {
            @android.annotation.SuppressLint("BatteryLife") // side-loaded build; the pause depends on it
            val ask = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            open(ask, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        refresh++
    }

    /** From the end of onboarding: notes on, the recap reminder included, asking Android if needed. */
    private fun allowNotes() {
        store.weeklyLetter = true
        WeeklyLetter.schedule(this)
        store.reminderPrompted = true
        store.reminderEnabled = true
        store.notesMorning = true
        store.notesNudges = true
        if (!RecapReminder.canNotify(this) && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        RecapReminder.schedule(this)
        refresh++
    }

    /** A settings switch for one kind of note; turning one on asks Android first if needed. */
    private fun setNotes(kind: String, on: Boolean) {
        when (kind) {
            "morning" -> store.notesMorning = on
            "nudges" -> store.notesNudges = on
        }
        if (on && !RecapReminder.canNotify(this) && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        refresh++
    }

    private fun setWeeklyLetter(on: Boolean) {
        store.weeklyLetter = on
        if (on && !RecapReminder.canNotify(this) && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        WeeklyLetter.schedule(this)
        refresh++
    }

    /** Shares everything tend logged on this phone as one text, for testing. */
    private fun exportTestData() {
        val text = buildString {
            appendLine("tend test data · ${java.time.LocalDateTime.now()}")
            appendLine("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("app ${packageManager.getPackageInfo(packageName, 0).versionName}")
            appendLine("evening from ${store.eveningFrom}")
            for (name in listOf("answers.csv", "history.csv", "misses.csv", "last_crash.txt")) {
                val f = java.io.File(filesDir, name)
                appendLine()
                appendLine("== $name ==")
                // Last lines only: a share intent carries well under 1 MB.
                appendLine(if (f.exists()) f.readLines().takeLast(1500).joinToString("\n") else "(none)")
            }
        }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "tend test data")
            .putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, "Export test data"))
    }

    /** Installed apps and, with usage access, how much each is used; read again once access is given. */
    private var catalog by mutableStateOf<AppCatalog?>(null)
    private var catalogHasUsage = false
    private var catalogLoading = false

    private fun loadCatalog() {
        catalogLoading = true
        val fresh = AppCatalog(this)
        fresh.preload { c ->
            val hasUsage = c.dailyMinutes.isNotEmpty()
            runOnUiThread {
                // Nothing is picked for the user: setup starts with no apps chosen.
                catalog = c
                catalogHasUsage = hasUsage
                catalogLoading = false
                refresh++
            }
        }
        if (catalog == null) catalog = fresh
    }

    override fun onResume() {
        super.onResume()
        // Usage access just given (during setup, or later): read the apps again to suggest the right ones.
        if (!catalogLoading && !catalogHasUsage && permissions().usageAccess) loadCatalog()
        handler.removeCallbacksAndMessages(null)
        // Back from App info: when the lock can't be read, trust the visit and move on.
        if (launched == Launched.APP_INFO && restrictedMode() == null) store.restrictedUnlocked = true
        launched = Launched.NONE
        val nowMs = System.currentTimeMillis()
        if (store.onboarded && store.lastOpenedAt > 0 && nowMs - store.lastOpenedAt > 2 * DAY_MS) store.welcomeBackOn = LocalDate.now().toString()
        store.lastOpenedAt = nowMs
        if (store.onboarded) app.tend.data.Stats.appOpen(this)
        app.tend.data.Stats.flush(this)
        refresh++
        // Usage access is enough to count minutes; without the overlay the monitor nudges by notification.
        if (store.onboarded) lifecycleScope.launch { app.tend.data.Backup.uploadIfDue(this@MainActivity) }
        // What friends see, and what they sent.
        if (store.onboarded) saveProfile()
        // An invite waiting (from a link, or from installing through one): Friends, where it's answered.
        if (store.onboarded && app.tend.data.Account.user(this) != null && app.tend.data.Friends.pendingCode(this) != null) openFriends = true
        if (store.onboarded) lifecycleScope.launch { if (app.tend.data.Friends.syncInbox(this@MainActivity)) { refresh++; app.tend.widget.Widgets.refresh(this@MainActivity) } }
        if (store.onboarded && permissions().usageAccess) {
            MonitorService.start(this)
            store.learnNormal()
        }
    }

    override fun onStop() {
        super.onStop()
        app.tend.data.Stats.flush(this)
        // Leaving tend: what changed (a plant, coins) is backed up now, not hours later.
        if (store.onboarded) lifecycleScope.launch { app.tend.data.Backup.uploadIfChanged(this@MainActivity) }
    }

    @Composable
    private fun Content(catalog: AppCatalog) {
        refresh // read so recomposition follows onResume
        // Status and navigation bar icons follow the theme in use.
        val dark = app.tend.ui.Brand.dark
        LaunchedEffect(dark) {
            val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        }
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        // Settings go back where they were opened from.
        var settingsBack by rememberSaveable { mutableStateOf(Screen.HOME) }
        var lastScreen by rememberSaveable { mutableStateOf(Screen.HOME) }
        // The stats opened on a day (from today's garden on home: its island swims over); null: as usual.
        var statsDay by rememberSaveable { mutableStateOf<Long?>(null) }
        // From the Sunday letter: the stats open on the week (else always on the day).
        var statsWeek by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(screen) { if (screen != Screen.GARDEN) { statsDay = null; statsWeek = false } }
        // The shop goes back where it was opened from: the garden or home.
        var shopBack by rememberSaveable { mutableStateOf(Screen.GARDEN) }
        // The shop opened from the collection (on a seed): where the shop went back to before, so going
        // back from the collection to the shop and on never loops between the two.
        var shopBackBefore by rememberSaveable { mutableStateOf(Screen.HOME) }
        val closeShop: () -> Unit = {
            val to = shopBack
            if (to == Screen.COLLECTION) shopBack = shopBackBefore
            screen = to
        }
        LaunchedEffect(screen) {
            // Back from the shop opened in settings: settings still go back where they came from.
            if (screen == Screen.SETTINGS && lastScreen != Screen.SETTINGS && !(lastScreen == Screen.SHOP && shopBack == Screen.SETTINGS)) settingsBack = lastScreen
            lastScreen = screen
        }
        var settingsSection by remember { mutableStateOf<String?>(null) }
        // Signing up from a next step: right there, in a popup.
        var signUp by remember { mutableStateOf(false) }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

        // What ended since it was last shown (here, or in the background while tend was closed): the
        // newest one, in a small sheet; how many others ended too. Before this existed: nothing is news.
        var news by remember { mutableStateOf<Triple<app.tend.core.Plant, Int, Set<String>?>?>(null) }
        suspend fun sync() {
            // A plant that's due: who planted alongside is heard from first (for the twinflower).
            TaskSync.hearFriendsIfDue(this@MainActivity)
            TaskSync.sync(this@MainActivity)
            val garden = store.garden()
            // By time, not by the file's order (a restored backup needn't be in order).
            if (store.plantSeenAt < 0) { store.plantSeenAt = garden.maxOfOrNull { it.start } ?: 0L; return }
            val fresh = garden.filter { it.start > store.plantSeenAt }.sortedBy { it.start }
            val last = fresh.lastOrNull() ?: return
            store.plantSeenAt = last.start
            // Grown with a friend: the twinflower beside it is part of this news, not another one.
            val twin = fresh.any { it.species.together && it.start == last.start - 1 }
            news = Triple(last, fresh.count { !it.species.together } - 1, store.togetherWith.takeIf { twin && it.isNotEmpty() })
            if (last.grown) app.tend.ui.Sounds.coins(this@MainActivity)
            // Friends see the week's new count (the shared goal) and the garden straight away; the backup has it too.
            saveProfile()
            lifecycleScope.launch { app.tend.data.Backup.uploadIfChanged(this@MainActivity) }
        }
        LaunchedEffect(refresh) { if (store.onboarded) sync() }
        LaunchedEffect(Unit) {
            while (true) {
                delay(1000)
                now = System.currentTimeMillis()
                // The timer the moment it ends.
                if (store.onboarded && TaskSync.focusSecondsLeft(store, now) == 0L) { sync(); refresh++ }
            }
        }
        // System back always leads home from inner pages.
        androidx.activity.compose.BackHandler(enabled = store.onboarded && screen != Screen.HOME) {
            screen = when (screen) { Screen.SETTINGS -> { settingsSection = null; settingsBack }; Screen.SHOP -> { closeShop(); return@BackHandler }; Screen.COLLECTION -> Screen.SHOP; else -> Screen.HOME }
        }
        LaunchedEffect(openRecap) { if (openRecap) { screen = Screen.HOME; openRecap = false } }
        LaunchedEffect(openHome) { if (openHome) { screen = Screen.HOME; openHome = false } }
        // The week looked back on (from the Sunday letter, the weekend card on home, or the stats' week).
        var recapWeek by rememberSaveable { mutableStateOf<Long?>(null) }
        val openRecap: (LocalDate) -> Unit = { d ->
            recapWeek = d.toEpochDay()
            if (d >= app.tend.core.Period.WEEK.range(LocalDate.now()).start) store.recapSeenWeek = app.tend.core.WeeklyGoal.key(LocalDate.now())
            refresh++
        }
        LaunchedEffect(openWeek) { if (openWeek) { statsWeek = true; screen = Screen.GARDEN; openWeek = false; openRecap(LocalDate.now()) } }
        LaunchedEffect(openFriends) { if (openFriends) { screen = Screen.FRIENDS; openFriends = false } }

        // The shared campfire: who's phone-free now (heard every minute while tend is open), and joining them.
        var atFire by remember { mutableStateOf(app.tend.data.Friends.atFire(this)) }
        LaunchedEffect(Unit) {
            while (true) {
                if (app.tend.data.Account.user(this@MainActivity) != null) runCatching { app.tend.data.Friends.list(this@MainActivity) }
                // A new friendship: said once.
                app.tend.data.Friends.takeNewFriends(this@MainActivity)?.let { news -> Toast.makeText(this@MainActivity, news, Toast.LENGTH_LONG).show(); refresh++ }
                val fire = app.tend.data.Friends.atFire(this@MainActivity)
                if (fire != atFire) { atFire = fire; app.tend.widget.Widgets.refresh(this@MainActivity) }
                kotlinx.coroutines.delay(60_000)
            }
        }
        // The quick picker (from outside the app, or a friend planting): who with, if anyone.
        var quickPlant by remember { mutableStateOf(false) }
        var plantWith by remember { mutableStateOf<String?>(null) }
        // A friend to call once your own plant starts (not before: no call for a plant that never began).
        var callFriend by remember { mutableStateOf<String?>(null) }
        val startFocus: (app.tend.core.TaskDef) -> Unit = { task ->
            TaskSync.startTimer(this@MainActivity, task)
            // The moment notes make sense: "Bo will tell you when it's done". Asked once; asked again at
            // later timers too: the time left counts down in a notification.
            if (!RecapReminder.canNotify(this@MainActivity)) {
                if (!store.reminderPrompted) allowNotes() else if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            screen = Screen.HOME
            refresh++
        }
        // Planting with a friend (from their row, or their note): the quick picker, their name on it.
        val join: (app.tend.data.Friends.AtFire) -> Unit = {
            if (store.focusStartedAt == 0L) {
                app.tend.data.Stats.log(this, "fire_join")
                plantWith = it.name; quickPlant = true
            }
        }
        // From a call, or from "Anna put her phone down": whoever it was, by name on the picker.
        val answerCall: () -> Unit = {
            if (store.focusStartedAt == 0L) {
                plantWith = app.tend.data.Friends.fireCall(this)?.name ?: app.tend.data.Friends.atFire(this).maxByOrNull { it.started }?.name
                quickPlant = true
            }
        }
        LaunchedEffect(joinFire, atFire) { if (joinFire) { joinFire = false; screen = Screen.HOME; answerCall() } }
        // From the widget, the tile or a notification: home, and the picker (unless one is already growing).
        LaunchedEffect(openPlant) {
            if (openPlant) { openPlant = false; screen = Screen.HOME; plantWith = null; quickPlant = store.onboarded && store.focusStartedAt == 0L }
        }

        val toggleApp: (String) -> Unit = { pkg ->
            val b = store.blockedPackages
            // Strict mode: apps can be added, not taken off.
            if (pkg in b && store.isStrict) strictNo()
            else {
                store.blockedPackages = if (pkg in b) b - pkg else b + pkg
                // Taken off: picked again later, it starts with the Megállító, like any newly picked app.
                if (pkg in b && pkg in store.appModes) store.setAppMode(pkg, app.tend.core.AppMode.STOP)
                if (pkg in b) store.noteTakenOff(pkg)
                // Picked (after setup): what it was used today already comes off today's minutes.
                else if (store.onboarded && !store.takenOffToday(pkg)) app.tend.monitor.ScreenTime.minutes(this, LocalDate.now(), pkg)?.takeIf { it > 0 }?.let { m ->
                    store.update { it.copy(usedSeconds = it.usedSeconds + m * 60L) }
                    app.tend.widget.Widgets.refresh(this)
                }
                refresh++
            }
        }

        val page = when {
            !store.onboarded -> "setup"
            screen != Screen.HOME -> screen.name
            (TaskSync.focusSecondsLeft(store, now) ?: 0) > 0 -> "focus"
            else -> "HOME"
        }
        // The phone's screen time by day (kept ones and the last week), for home and the overview.
        val screenDays = androidx.compose.runtime.produceState(emptyMap<LocalDate, Int>(), refresh) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                // The finished days' app use is kept too (for a day's breakdown), before Android forgets it.
                app.tend.monitor.DayLog.keep(this@MainActivity)
                app.tend.monitor.ScreenTime.days(this@MainActivity, LocalDate.now().minusYears(3))
            }
        }.value
        // Each page (as a function, so `this` inside stays the activity).
        // The garden, read once for every page (not again each time a page opens: that stuttered).
        val gardenNow = remember(refresh) { store.garden() }
        // A plant to open in the shop as it opens (from the collection's "See it in the shop").
        var shopShow by remember { mutableStateOf<app.tend.core.Species?>(null) }
        val pageContent: @Composable (String) -> Unit = { p ->
        @Suppress("UNUSED_VARIABLE") val changed = refresh // every page reads the store again after each change
        when {
            p == "setup" -> {
                val finish: () -> Unit = {
                    store.onboarded = true
                    store.onboardedAt = System.currentTimeMillis()
                    store.tourDone = true
                    app.tend.data.Stats.log(this, "onboarding_done")
                    if (permissions().usageAccess) MonitorService.start(this)
                    // Android's own question, once, as setup ends: timers ending, friends at the fire, and (without the
                    // overlay) the nudge all need it.
                    if (Build.VERSION.SDK_INT >= 33 && !RecapReminder.canNotify(this)) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    saveProfile()
                    screen = Screen.HOME
                    refresh++
                }
                Onboarding(
                    catalog = catalog,
                    avatar = store.avatar,
                    cfg = store.baseConfig,
                    blocked = store.blockedPackages,
                    perms = permissionActions(),
                    onConfig = { store.baseConfig = it; refresh++ },
                    onToggleApp = toggleApp,
                    signedIn = app.tend.data.Account.user(this) != null,
                    // Logged in: straight into the app (after a restore offer, if there's a backup).
                    account = { done -> app.tend.ui.AccountCard(onChanged = { refresh++ }, onRestored = ::restartFresh, onSignedIn = done) },
                    onFinish = finish,
                    // The first plant: setup ends, and the phone goes down for 25 minutes.
                    onFirstPlant = { finish(); startFocus(app.tend.core.Tasks.timer(25)) },
                )
            }

            p == "SETTINGS" -> SettingsScreen(
                catalog = catalog,
                avatar = store.avatar,
                cfg = store.baseConfig,
                blocked = store.blockedPackages,
                onAccountChanged = { saveProfile(); refresh++ },
                onRestored = ::restartFresh,
                onConfig = {
                    val now = store.baseConfig
                    if (store.isStrict && (it.freeMinutes > now.freeMinutes || it.morningMinutes > now.morningMinutes)) strictNo() else { store.baseConfig = it; refresh++ }
                },
                onToggleApp = toggleApp,
                missCount = store.missCount(),
                reminderEnabled = store.reminderEnabled,
                onReminder = ::setReminder,
                eveningFrom = store.eveningFrom,
                onEvening = { store.eveningFrom = it; RecapReminder.schedule(this); app.tend.reminder.DayClock.schedule(this); refresh++ },
                weeklyLetter = store.weeklyLetter,
                onWeeklyLetter = ::setWeeklyLetter,
                onExport = if (BuildConfig.PLAY) null else ::exportTestData,
                onRate = if (BuildConfig.PLAY) ::openPlayListing else null,
                onPrivacy = { startActivity(Intent(this, app.tend.health.PrivacyActivity::class.java)) },
                onFeedback = getString(R.string.support_email).takeIf { it.isNotBlank() }?.let { mail -> { sendFeedback(mail) } },
                onStartOver = ::startOver,
                onAddWidget = ::pinWidget,
                // Android's own "add this tile?" (13+). Added or already there: said in a toast; refused or
                // not possible here: the settings show how to add it by hand.
                onAddTile = if (Build.VERSION.SDK_INT >= 33) ({ done ->
                    runCatching {
                        getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
                            android.content.ComponentName(this, app.tend.monitor.PhoneDownTile::class.java), tr("Phone down", "Telefon le"),
                            android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_t_hourglass), mainExecutor,
                        ) { result ->
                            when (result) {
                                android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> { Toast.makeText(this, tr("Added to your quick settings", "Bekerült a gyorsbeállítások közé"), Toast.LENGTH_SHORT).show(); done(true) }
                                android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> { Toast.makeText(this, tr("It's already in your quick settings", "Már ott van a gyorsbeállítások között"), Toast.LENGTH_SHORT).show(); done(true) }
                                android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> done(true) // said no: nothing to add
                                else -> done(false)
                            }
                        }
                    }.onFailure { done(false) }
                }) else null,
                version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                shareStats = app.tend.data.Stats.consent(this) == true,
                onShareStats = { app.tend.data.Stats.setConsent(this, it); refresh++ },
                notesMorning = store.notesMorning,
                notesNudges = store.notesNudges,
                onNotes = ::setNotes,
                theme = app.tend.ui.ThemeChoice.mode ?: store.themeMode,
                onTheme = { store.themeMode = it; app.tend.ui.ThemeChoice.mode = it },
                pausedUntil = store.pausedUntil,
                onPause = { if (it == 0) store.resume() else if (store.isStrict) strictNo() else store.pause(it); refresh++ },
                strict = store.isStrict,
                strictEndsAt = store.strictEndsAt,
                onStrict = { on, days -> store.setStrict(on, days); refresh++ },
                onDone = { settingsSection = null; screen = settingsBack },
                coins = store.coins,
                // Settings opened from the shop: its coins just go back there (no round between the two).
                onShop = { if (settingsBack == Screen.SHOP) { settingsSection = null; screen = Screen.SHOP } else { shopBack = Screen.SETTINGS; screen = Screen.SHOP } },
                openSection = settingsSection,
                onRecap = openRecap,
            )

            p == "FRIENDS" -> app.tend.ui.FriendsScreen(
                { screen = Screen.SETTINGS }, { saveProfile(); refresh++ }, openInvite.also { if (it) openInvite = false },
                coins = store.coins, onShop = { shopBack = Screen.FRIENDS; screen = Screen.SHOP },
                // Planting with a friend: the quick picker, their name on it (unless one is already growing).
                onPlantWith = { name -> if (store.focusStartedAt == 0L) { plantWith = name; callFriend = null; quickPlant = true } },
                onCallFriend = { id, name -> if (store.focusStartedAt == 0L) { plantWith = name; callFriend = id; quickPlant = true } },
            )

            p == "PERMISSIONS" -> PermissionsScreen(store.avatar, permissionActions()) {
                MonitorService.start(this)
                screen = Screen.HOME
            }

            p == "focus" -> FocusTimerScreen(
                // Still drawn for a moment while the page fades out after the timer stops: 0 then, never a crash.
                store.avatar, store.focusTask, store.focusSpecies, TaskSync.focusSecondsLeft(store, now) ?: 0L,
                // Given up here, on purpose: no news sheet about it after.
                onCancel = { TaskSync.giveUp(this@MainActivity); store.garden().maxOfOrNull { it.start }?.let { store.plantSeenAt = it }; refresh++ },
            )

            p == "GARDEN" || p == "INSIGHTS" -> app.tend.ui.OverviewScreen(
                store.avatar, gardenNow, store.coins, screenDays, remember(refresh) { appDays() },
                goal = store.screenGoal.takeIf { it > 0 },
                openDay = statsDay?.let { LocalDate.ofEpochDay(it) },
                startWeek = statsWeek,
                onRecap = openRecap,
                onShop = { shopBack = Screen.GARDEN; screen = Screen.SHOP },
            ) { screen = Screen.SETTINGS }

            p == "COLLECTION" -> app.tend.ui.CollectionScreen(
                gardenNow, store.seeds,
                onShop = { sp -> shopShow = sp; if (shopBack != Screen.COLLECTION) shopBackBefore = shopBack; shopBack = Screen.COLLECTION; screen = Screen.SHOP },
                coins = store.coins, onSettings = { screen = Screen.SETTINGS },
            ) { screen = Screen.SHOP }

            p == "SHOP" -> {
                val bought: (Boolean) -> Boolean = { ok -> if (ok) { app.tend.ui.Sounds.coins(this); saveProfile(); refresh++ }; ok }
                app.tend.ui.ShopScreen(
                    store.avatar, store.coins, store.seeds,
                    // A new seed is the one planted next.
                    onBuySeed = { bought(store.buySeed(it)).also { ok -> if (ok) store.focusSpecies = it } },
                    onCollection = { screen = Screen.COLLECTION },
                    grownKinds = remember(gardenNow) { gardenNow.filter { pl -> pl.grown }.map { pl -> pl.species }.distinct() },
                    show = shopShow, onShown = { shopShow = null },
                    // The shop opened from settings: its gear just goes back there (no round between the two).
                    onSettings = { if (shopBack == Screen.SETTINGS) closeShop() else screen = Screen.SETTINGS },
                    onClose = closeShop,
                )
            }

            else -> HomeScreen(
                avatar = store.avatar,
                cfg = store.config,
                day = store.today(),
                isEvening = app.tend.core.Budget.isEvening(store.eveningFrom, LocalTime.now().hour),
                permissions = permissions(),
                // Test builds only: Google Play collects crashes by itself.
                onShareCrash = TendApp.crashFile(this).takeIf { !BuildConfig.PLAY && it.exists() }?.let { file ->
                    {
                        val report = file.readText()
                        file.delete()
                        startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, tr("tend crash report", "tend hibajelentés")).putExtra(Intent.EXTRA_TEXT, report),
                                tr("Share crash report", "Hibajelentés megosztása"),
                            ),
                        )
                        refresh++
                    }
                },
                focusSecondsLeft = TaskSync.focusSecondsLeft(store, now),
                onFixPermissions = { screen = Screen.PERMISSIONS },
                onStartFocus = startFocus,
                onDayOff = { if (store.isStrict) strictNo() else store.pause(1); refresh++ },
                onChangeRules = { settingsSection = "minutes"; screen = Screen.SETTINGS },
                onOpenSettings = { screen = Screen.SETTINGS },
                seeds = remember(refresh) { app.tend.core.Species.entries.filter { it in store.seeds } },
                seed = store.focusSpecies,
                onSeed = { store.focusSpecies = it; refresh++ },
                garden = gardenNow,
                screenDays = screenDays,
                appDays = remember(refresh) { appDays() },
                coins = store.coins,
                onOpenGarden = { screen = Screen.GARDEN },
                onOpenShop = { shopBack = Screen.HOME; screen = Screen.SHOP },
                history = remember(refresh) { store.daySummaries() },
                pausedUntil = store.pausedUntil,
                onResume = { store.resume(); refresh++ },
                settingsMoved = store.settingsMovedNote,
                onSettingsMoved = { store.settingsMovedNote = false; screen = Screen.SETTINGS; refresh++ },
                recapReady = LocalDate.now().dayOfWeek == java.time.DayOfWeek.SUNDAY,
                onRecap = { openRecap(LocalDate.now()) },
                atFire = atFire,
                onJoin = join,
                strict = store.isStrict,
                onOpenInsights = { screen = Screen.GARDEN },
                askStats = app.tend.data.Stats.consent(this@MainActivity) == null && store.daysTended >= 1,
                onStats = { app.tend.data.Stats.setConsent(this@MainActivity, it); refresh++ },
                timerMinutes = store.focusTimerMinutes,
                onTimerMinutes = { store.focusTimerMinutes = it },
                onFriendsChanged = { saveProfile(); refresh++ },
                openFriends = openFriends,
                onFriendsShown = { openFriends = false; openInvite = false },
                openInvite = openInvite,
                signedIn = app.tend.data.Account.user(this@MainActivity) != null,
                onOpenAccount = { signUp = true },
                fireCall = remember(refresh, now / 60_000) { app.tend.data.Friends.fireCall(this@MainActivity)?.name },
                onAnswerCall = answerCall,
                onDismissCall = { app.tend.data.Friends.doneFireCall(this@MainActivity); refresh++ },
                unlockable = store.unlockable,
                onOpenToday = { statsDay = LocalDate.now().toEpochDay(); screen = Screen.GARDEN },
                gentleDaysLeft = store.dayOfUse.takeIf { store.gentleDays && !store.gentleSeen }?.let { TendStore.GENTLE_DAYS + 1 - it },
                onGentleSeen = { store.gentleSeen = true; refresh++ },
                // Right after setup; after a "Not now", the important ones once more a week later.
                showNextSteps = store.tourDone && (!store.widgetTipDone || store.nextStepsAgainAt in 1..now),
                nextStepsImportantOnly = store.widgetTipDone,
                widgetPlaced = widgetPlaced(),
                onNextStepsDone = {
                    // The first "Not now" lets the important steps come back once, a week later.
                    store.nextStepsAgainAt = if (store.widgetTipDone) Long.MAX_VALUE else System.currentTimeMillis() + 7 * DAY_MS
                    store.widgetTipDone = true
                    refresh++
                },
                overlayNoteTip = Build.VERSION.SDK_INT >= 35 && permissions().overlay && store.daysTended >= 1 &&
                    !store.overlayTipSeen && !app.tend.monitor.ShortsGuard.enabled(this@MainActivity),
                onOverlayNoteTip = { store.overlayTipSeen = true; refresh++ },
                brokenTimer = store.timerBroken.isNotEmpty(),
                onDismissBroken = { store.timerBroken = ""; refresh++ },
                welcomeBack = store.welcomeBackOn == LocalDate.now().toString(),
                // Only where it matters: phones known to stop background apps (Samsung, Xiaomi and the like), or any
                // phone that already put tend to sleep. A Pixel leaves a foreground service alone.
                batteryRisk = !getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName) &&
                    (store.monitorSlept || Build.MANUFACTURER.lowercase() in STRICT_BATTERY_MAKERS),
                monitorSlept = store.monitorSlept,
                onKeepAwake = ::keepAwake,
                // One "calm evenings" step: the recap and notes, sleepy pauses, the Sunday letter.
                // Quiet was chosen: nothing to ask. Otherwise: the letter off, or the recap never set up.
                notesOff = store.notesLevel != app.tend.core.NotesLevel.QUIET && (!store.weeklyLetter ||
                    (!store.reminderPrompted && !(store.reminderEnabled && RecapReminder.canNotify(this@MainActivity)))),
                onAllowNotes = ::allowNotes,
                onAddWidget = ::pinWidget,
            )
        }
        }
        // Shared between pages: today's garden on home and on its day's page is one and the same.
        @OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
        // Away from the shop (once it has closed back into the coins): the next one may come from the tab bar.
        LaunchedEffect(page) { if (page != "SHOP" && page != "COLLECTION") { delay(700); app.tend.ui.ShopFromCoins.on = false } }
        androidx.compose.animation.SharedTransitionLayout {
        // Pages that open out of what was tapped (the gear, the coins, the collection's row) and close back into it.
        fun origin(p: String) = when (p) { "SETTINGS" -> "settings"; "COLLECTION" -> "collection"; "SHOP" -> "shop".takeIf { app.tend.ui.ShopFromCoins.on }; else -> null }
        // Which page each one was opened from: it closes back (into the spot tapped) only to that one.
        val openers = remember { mutableMapOf<String, String>() }
        fun closing(from: String, to: String) = origin(from) != null && openers[from] == to
        fun opening(from: String, to: String) = origin(to) != null && !closing(from, to)
        val lastPage = remember { arrayOf(page) }
        // Which page is drawn over which: each one placed relative to the one it came from.
        val layers = remember { mutableMapOf<String, Float>() }
        val pageFrom = remember(page) { lastPage[0] }
        SideEffect { if (lastPage[0] != page) { if (opening(lastPage[0], page)) openers[page] = lastPage[0]; lastPage[0] = page } }
        androidx.compose.animation.AnimatedContent(
            page, label = "page",
            transitionSpec = {
                val below = layers[initialState] ?: 0f
                val z = if (closing(initialState, targetState)) below - 1f else below + 1f
                layers[targetState] = z
                if (opening(initialState, targetState) || closing(initialState, targetState)) {
                    // The page grows out of (or back into) the spot tapped, over the other one, which stays.
                    (androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.KeepUntilTransitionsFinished)
                        .apply { targetContentZIndex = z }
                } else {
                    // Overlapping, never a blank moment between the two pages. Home and stats: quicker, as
                    // today's garden carries over.
                    val day = (targetState == "GARDEN" && initialState == "HOME") || (initialState == "GARDEN" && targetState == "HOME")
                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(if (day) 220 else 360)) togetherWith
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if (day) 200 else 300))).apply { targetContentZIndex = z }
                }
            },
        ) { p ->
            val grows = if (p == page) opening(pageFrom, p) else closing(p, page)
            val open by transition.animateFloat(transitionSpec = { androidx.compose.animation.core.tween(420, delayMillis = 60, easing = androidx.compose.animation.core.FastOutSlowInEasing) }, label = "open") {
                if (it == androidx.compose.animation.EnterExitState.Visible) 1f else 0f
            }
            androidx.compose.runtime.CompositionLocalProvider(app.tend.ui.LocalShared provides app.tend.ui.SharedScopes(this@SharedTransitionLayout, this@AnimatedContent)) {
            // The four places stay at hand at the bottom; elsewhere (setup, phone down, settings) the page has the screen.
            val tab = when (p) {
                "HOME" -> app.tend.ui.Tab.HOME; "GARDEN", "INSIGHTS" -> app.tend.ui.Tab.WEEK; "SHOP", "COLLECTION" -> app.tend.ui.Tab.SHOP; "FRIENDS" -> app.tend.ui.Tab.FRIENDS
                else -> null
            }
            app.tend.ui.ExpandingPage(origin(p) ?: "", { if (grows) open else 1f }, androidx.compose.ui.Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
                // A card opened from deep inside a page (the seeds from their bag) sits on the page's own layer.
                val overlay = remember { app.tend.ui.PageOverlay() }
                androidx.compose.runtime.CompositionLocalProvider(app.tend.ui.LocalPageOverlay provides overlay) {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                        pageContent(p)
                        overlay.content?.invoke()
                    }
                }
                if (tab != null) app.tend.ui.TabBar(tab) { t ->
                    screen = when (t) { app.tend.ui.Tab.HOME -> Screen.HOME; app.tend.ui.Tab.WEEK -> Screen.GARDEN; app.tend.ui.Tab.SHOP -> { shopBack = Screen.HOME; app.tend.ui.ShopFromCoins.on = false; Screen.SHOP }; app.tend.ui.Tab.FRIENDS -> Screen.FRIENDS }
                }
            }
            }
            }
        }
        }
        // With a friend already planting: as long as they have left (to 5 minutes), so you finish together.
        val withFire = plantWith?.let { n -> app.tend.data.Friends.atFire(this).firstOrNull { it.name == n } }
        val withLeft = withFire?.let { ((it.until - System.currentTimeMillis()) / 60_000L).toInt().coerceAtLeast(1) }
        if (quickPlant) app.tend.ui.QuickPlantSheet(
            seeds = app.tend.core.Species.entries.filter { it in store.seeds }, chosen = store.focusSpecies,
            minutes = withLeft?.let { app.tend.core.Tasks.clampTimer(it) } ?: store.focusTimerMinutes, with = plantWith,
            withCompanion = withFire?.companion, withLeft = withLeft, calling = callFriend != null,
            onStart = { sp, m ->
                store.focusSpecies = sp; quickPlant = false; startFocus(app.tend.core.Tasks.timer(m))
                // Now that yours is growing: the friend gets the call.
                callFriend?.let { id ->
                    val name = plantWith
                    callFriend = null
                    lifecycleScope.launch {
                        val ok = app.tend.data.Friends.send(this@MainActivity, id, app.tend.data.Friends.Kind.FIRE)
                        if (ok) app.tend.data.Stats.log(this@MainActivity, "fire_call")
                        android.widget.Toast.makeText(this@MainActivity, if (ok) tr("$name got your call.", "$name megkapta a hívást.") else tr("Couldn't call $name right now (once an hour to each friend).", "Most nem sikerült hívni: $name (egy barátot óránként egyszer lehet)."), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { quickPlant = false; callFriend = null },
        )
        // Said on home (where the garden is), not over settings or another page: it waits until then.
        news?.takeIf { page == "HOME" }?.let { (p, more, with) ->
            app.tend.ui.PlantNewsSheet(p, more, onAgain = { news = null; plantWith = null; quickPlant = true }, onDismiss = { news = null }, avatar = store.avatar, together = with)
        }
        recapWeek?.let { w ->
            app.tend.ui.WeekRecapSheet(
                LocalDate.ofEpochDay(w), gardenNow, screenDays, remember(refresh) { appDays() }, remember(refresh) { store.answers() }, store.avatar,
            ) { recapWeek = null }
        }
        if (signUp) androidx.compose.ui.window.Dialog(onDismissRequest = { signUp = false }) {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)).background(app.tend.ui.Brand.Sage).padding(20.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                androidx.compose.material3.Text(tr("Sign up or log in", "Regisztráció vagy belépés"), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                app.tend.ui.AccountCard(
                    // Signed in: the window stays open until the backup is fetched (and restored, or offered),
                    // so closing it can't cut that short; it closes itself after.
                    onChanged = { saveProfile(); refresh++ },
                    onRestored = ::restartFresh,
                    onSignedIn = { signUp = false },
                )
            }
        }
    }

    private fun strictNo() =
        android.widget.Toast.makeText(this, tr("Strict mode is on: things can only get tighter until it ends.", "Szigorú fokozatban vagy: amíg tart, csak szigorítani lehet."), android.widget.Toast.LENGTH_LONG).show()

    /** Name, companion and level on the server, when signed in (friends will see them). */
    private fun saveProfile() {
        if (app.tend.data.Account.user(this) == null) return
        lifecycleScope.launch { app.tend.data.Account.saveProfile(this@MainActivity) }
    }

    private fun permissionActions(): PermissionActions {
        val p = permissions()
        return PermissionActions(
            permissions = p,
            // "Blocked" (send them to App info) only where Android can block it: a side-loaded install.
            // From Google Play a switch left off just means "not yet": the same button asks again.
            usageBlocked = usageAttempted && !p.usageAccess && installedOutsideStore(),
            overlayBlocked = overlayAttempted && !p.overlay && installedOutsideStore(),
            requestUsage = ::requestUsage,
            requestOverlay = ::requestOverlay,
            openAppInfo = ::openUnlock,
            lock = lock(),
            startUnlock = ::tripLock,
            unlockAppInfo = ::openUnlock,
            skipUnlock = { store.restrictedUnlocked = true; refresh++ },
        )
    }

    private fun requestUsage() {
        usageAttempted = true
        launched = Launched.USAGE
        returnWhenGranted { permissions().usageAccess }
        hint(tr("Switch on usage access for tend", "Kapcsold be a használati hozzáférést a tendnek"))
        // Straight to tend's own switch where the phone supports it, else the list scrolled to tend.
        open(highlightTend(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName"))), highlightTend(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
    }

    private fun requestOverlay() {
        overlayAttempted = true
        launched = Launched.OVERLAY
        returnWhenGranted { Settings.canDrawOverlays(this) }
        // Android 11+ shows the whole list here whatever is asked (Google's rule; tend's own page can't be opened
        // directly), so the note says where tend is in it. Some phones (Samsung) still open tend's own page.
        hint(tr("Scroll down to tend (under T) and switch it on", "Görgess le a tendig (a T betűnél), és kapcsold be"))
        open(
            Intent("android.settings.MANAGE_APP_OVERLAY_PERMISSION", Uri.parse("package:$packageName")),
            highlightTend(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))),
            highlightTend(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)),
        )
    }

    /**
     * Android only offers "Allow restricted settings" after it has refused a switch once, so the
     * unlock starts by letting it refuse: tend's own overlay switch, one tap, "OK".
     */
    private fun tripLock() {
        tripped = true
        launched = Launched.TRIP
        // Back as soon as Android has said no (or yes, on phones without the lock), where Android lets us.
        returnWhenGranted(tr("Done! Press back to return to tend", "Kész! A vissza gombbal térhetsz vissza a tendbe")) {
            restrictedMode() == AppOpsManager.MODE_IGNORED || permissions().let { it.overlay || it.usageAccess }
        }
        hint(tr("Tap tend's switch. Android will say it's restricted: tap OK", "Koppints a tend kapcsolójára. Az Android azt írja majd, hogy korlátozott: nyomj OK-t"))
        // tend's own usage-access switch where the phone supports it, else the list scrolled to tend.
        open(
            highlightTend(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName"))),
            highlightTend(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)),
        )
    }

    private fun openUnlock() {
        launched = Launched.APP_INFO
        returnWhenGranted(tr("Unlocked! Press back to return to tend", "Feloldva! A vissza gombbal térhetsz vissza a tendbe")) { restrictedMode() == AppOpsManager.MODE_ALLOWED }
        hint(tr("Tap ⋮ in the top right, then \"Allow restricted settings\"", "Koppints jobb fent a ⋮ ikonra, aztán: „Korlátozott beállítások engedélyezése”"))
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    /**
     * Android 13+ "restricted settings": side-loaded apps can't get these switches until the user
     * allows it in App info, and that option only appears after Android has refused once. Read from
     * the app op itself where the phone allows it, so setup knows exactly which step is next.
     */
    private fun lock(): PermissionLock {
        val p = permissions()
        if (p.overlay || p.usageAccess) return PermissionLock.NONE // a switch worked, so nothing is locked
        if (!installedOutsideStore()) return PermissionLock.NONE // from Google Play: nothing is restricted
        return when (restrictedMode()) {
            AppOpsManager.MODE_ERRORED -> PermissionLock.LOCKED
            AppOpsManager.MODE_IGNORED -> PermissionLock.TRIPPED
            null -> when {
                store.restrictedUnlocked || !installedOutsideStore() -> PermissionLock.NONE
                tripped -> PermissionLock.TRIPPED
                else -> PermissionLock.LOCKED
            }
            else -> PermissionLock.NONE
        }
    }

    /** The restricted-settings op for tend, or null when this phone doesn't have it or won't say. */
    private fun restrictedMode(): Int? {
        if (Build.VERSION.SDK_INT < 33) return AppOpsManager.MODE_ALLOWED
        return runCatching {
            getSystemService(AppOpsManager::class.java).unsafeCheckOpRawNoThrow("android:access_restricted_settings", Process.myUid(), packageName)
        }.getOrNull()
    }

    /**
     * While the user is on a system settings page, watch for the switch and bring tend back
     * as soon as it flips, so they don't have to find their way back.
     */
    private fun returnWhenGranted(doneHint: String? = null, granted: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 120_000
        handler.removeCallbacksAndMessages(null)
        handler.post(object : Runnable {
            override fun run() = when {
                granted() -> {
                    // Before the overlay is on, Android may not let tend come forward by itself:
                    // then a short note on top of Settings says the step is done and how to get back.
                    doneHint?.let { hint(it) }
                    startActivity(
                        Intent(this@MainActivity, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                }
                SystemClock.uptimeMillis() < deadline -> { handler.postDelayed(this, 500); Unit }
                else -> Unit
            }
        })
    }

    /** Asks Settings to scroll to and flash tend's row, where the phone supports it. */
    private fun highlightTend(intent: Intent) = intent
        .putExtra(":settings:fragment_args_key", packageName)
        .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", packageName) })

    /** A short note that stays visible on top of the Settings page. */
    private fun hint(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    /**
     * Android 13+ locks some switches for side-loaded apps until the user allows "restricted
     * settings" in App info. Anything not installed by an app store counts as side-loaded.
     */
    private fun installedOutsideStore(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        val source = runCatching { packageManager.getInstallSourceInfo(packageName).packageSource }.getOrNull()
        return source != android.content.pm.PackageInstaller.PACKAGE_SOURCE_STORE
    }

    private fun open(vararg intents: Intent) {
        for (intent in intents) {
            // Not there on this phone, or not open to apps (a protected settings page): the next one.
            try { startActivity(intent); return } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
        }
    }

    /** Null when the launcher can't pin widgets from inside the app. */
    private fun widgetPlaced() = app.tend.ui.WidgetKind.anyPlaced(this)

    /**
     * Asks the launcher to place a widget (its own dialog): the 1x1 Bo, which can stand in for the
     * app icon, else the 2x1. False when neither can be placed from the app.
     */
    private fun pinWidget(): Boolean {
        val manager = android.appwidget.AppWidgetManager.getInstance(this)
        if (!manager.isRequestPinAppWidgetSupported) return false
        // The garden first (the week, and Start); where the launcher won't, Bo, then the 2x1.
        return listOf(app.tend.ui.WidgetKind.GARDEN, app.tend.ui.WidgetKind.FACE, app.tend.ui.WidgetKind.WIDE).any { kind ->
            runCatching { manager.requestPinAppWidget(android.content.ComponentName(this, kind.provider), null, null) }.getOrDefault(false)
        }
    }

    private fun permissions(): Permissions {
        val ops = getSystemService(AppOpsManager::class.java)
        val usage = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } == AppOpsManager.MODE_ALLOWED
        return Permissions(usage, Settings.canDrawOverlays(this))
    }

    private companion object {
        /** Makers whose phones stop background apps on their own, so tend asks to be left running. */
        val STRICT_BATTERY_MAKERS = setOf("samsung", "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "vivo", "realme", "oneplus", "meizu", "asus", "tecno", "infinix")
        const val DAY_MS = 24 * 3_600_000L
    }
}
