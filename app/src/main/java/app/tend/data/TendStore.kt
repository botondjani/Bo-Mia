package app.tend.data

import android.content.Context
import app.tend.core.Budget
import app.tend.core.BudgetConfig
import app.tend.core.Avatar
import app.tend.core.Answer
import app.tend.core.DayState
import app.tend.core.DaySummary
import app.tend.core.LockSchedule
import app.tend.core.slot
import app.tend.core.TaskDef
import app.tend.core.Tasks
import app.tend.core.WorthIt
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Local persistence (SharedPreferences + two CSV logs). Every state change refreshes the widget.
 * Day rollover happens on read: yesterday is closed (coins, history), everything else resets.
 */
class TendStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("tend", Context.MODE_PRIVATE)

    /** Always Bo (Mia is gone; an old choice of her reads as Bo). */
    val avatar: Avatar get() = Avatar.BO

    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) = edit { putBoolean("onboarded", v) }

    /** The user went through App info → Allow restricted settings (or said it's already done). */
    var restrictedUnlocked: Boolean
        get() = prefs.getBoolean("restricted_unlocked", false)
        set(v) = edit { putBoolean("restricted_unlocked", v) }

    /** When onboarding finished (0 for installs from before this was kept). */
    var onboardedAt: Long
        get() = prefs.getLong("onboarded_at", 0)
        set(v) = edit { putLong("onboarded_at", v) }

    /** Which day with tend this is: 1 on the day of setup (0 when it isn't known). */
    val dayOfUse: Int
        get() = onboardedAt.takeIf { it > 0 }?.let {
            java.time.temporal.ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), LocalDate.now()).toInt() + 1
        } ?: 0

    /** The first two days are gentle: the shortest Megállító, and no scheduled locks yet (they start on day 3). */
    val gentleDays: Boolean get() = dayOfUse in 1..GENTLE_DAYS

    /** Bo's questions in the first week, each asked once: the evening, a friend, a stricter level. */
    var gentleSeen: Boolean
        get() = prefs.getBoolean("gentle_seen", false)
        set(v) = edit { putBoolean("gentle_seen", v) }
    var eveningAsked: Boolean
        get() = prefs.getBoolean("asked_evening", false)
        set(v) = edit { putBoolean("asked_evening", v) }
    var inviteAsked: Boolean
        get() = prefs.getBoolean("asked_invite", false)
        set(v) = edit { putBoolean("asked_invite", v) }
    var levelAsked: Boolean
        get() = prefs.getBoolean("asked_level", false)
        set(v) = edit { putBoolean("asked_level", v) }

    /** "light" (default), "dark" or "system" (follow the phone). */
    var themeMode: String
        get() = prefs.getString("theme", "light") ?: "light"
        set(v) = edit { putString("theme", v) }

    /** Notifications: the 8:30 plan (and the hello after two quiet days). */
    var notesMorning: Boolean
        get() = prefs.getBoolean("notes_morning", true)
        set(v) = edit { putBoolean("notes_morning", v) }

    /** Notifications: "10 minutes left". */
    var notesNudges: Boolean
        get() = prefs.getBoolean("notes_nudges", true)
        set(v) = edit { putBoolean("notes_nudges", v) }

    /** The day tend was opened again after two days or more away: Bo says welcome back. */
    var welcomeBackOn: String
        get() = prefs.getString("welcome_back_on", "") ?: ""
        set(v) = edit { putString("welcome_back_on", v) }

    /** When "Not now" on the next steps lets them come back once (important ones only); MAX_VALUE: never. */
    var nextStepsAgainAt: Long
        get() = prefs.getLong("next_steps_again_at", 0)
        set(v) = edit { putLong("next_steps_again_at", v) }

    /** Last time tend was opened, for the "misses you" note. */
    var lastOpenedAt: Long
        get() = prefs.getLong("last_opened_at", 0)
        set(v) = edit { putLong("last_opened_at", v) }

    fun noteSentOn(kind: String): String = prefs.getString("note_$kind", "") ?: ""

    fun markNoteSent(kind: String, day: String) {
        edit { putString("note_$kind", day) }
        countNote()
    }

    fun notesSentToday(): Int =
        if (prefs.getString("notes_day", "") == LocalDate.now().toString()) prefs.getInt("notes_count", 0) else 0

    /** Every note that goes out counts toward the daily cap. */
    fun countNote() {
        val n = notesSentToday() + 1
        edit { putString("notes_day", LocalDate.now().toString()); putInt("notes_count", n) }
    }

    // ---- Coins ----

    /** Coins to spend (on five minutes when they're out). */
    val coins: Int get() = prefs.getInt("coins", STARTING_COINS)

    /** Adds (or takes back) coins and notes why, for "today you earned". */
    @Synchronized
    fun addCoins(amount: Int, why: String, on: LocalDate = LocalDate.now(), refreshWidgets: Boolean = true) {
        val now = coins
        if (refreshWidgets) edit { putInt("coins", (now + amount).coerceAtLeast(0)) }
        else prefs.edit().putInt("coins", (now + amount).coerceAtLeast(0)).apply()
        append("coins.csv", "$on,$why,$amount")
    }

    /** How many times "Worth it?" was asked today. */
    fun worthItAskedToday(): Int = if (prefs.getString("worth_asked_day", "") == LocalDate.now().toString()) prefs.getInt("worth_asked", 0) else 0

    fun markWorthItAsked() {
        prefs.edit().putString("worth_asked_day", LocalDate.now().toString()).putInt("worth_asked", worthItAskedToday() + 1).apply()
    }

    /** "Good night" pressed: the paused apps rest until this time (epoch ms); 0 when not. */
    var sleepUntil: Long
        get() = prefs.getLong("sleep_until", 0)
        set(v) { prefs.edit().putLong("sleep_until", v).apply() }

    /** Good night: the paused apps rest until 7:00. */
    fun goodNight(now: java.time.LocalDateTime = java.time.LocalDateTime.now()) {
        val wake = (if (now.hour < 7) now.toLocalDate() else now.toLocalDate().plusDays(1)).atTime(7, 0)
        sleepUntil = wake.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** The lock in force now: a bedtime or work-hours schedule, or "Good night" until 7:00. */
    fun activeLock(pkg: String? = null): LockSchedule? =
        if (isPaused || (pkg != null && lockPassFor(pkg))) null
        // The first days: no scheduled lock yet; a good night asked for still holds.
        else (if (gentleDays) null else LockSchedule.activeOf(lockSchedules, pkg = pkg)) ?: LockSchedule.GOOD_NIGHT.takeIf { System.currentTimeMillis() < sleepUntil }

    /** Once a day, not in strict mode: 5 minutes of [pkg] during a scheduled lock, for [LOCK_PASS_COINS] coins. */
    val lockPassLeft: Boolean
        get() = !isStrict && prefs.getString("lock_pass_day", "") != LocalDate.now().toString() && coins >= LOCK_PASS_COINS

    fun takeLockPass(pkg: String): Boolean {
        if (!lockPassLeft) return false
        addCoins(-LOCK_PASS_COINS, "lock_pass")
        edit { putString("lock_pass_day", LocalDate.now().toString()); putString("lock_pass_pkg", pkg); putLong("lock_pass_until", System.currentTimeMillis() + 5 * 60_000L) }
        grantPass(pkg, 5)
        return true
    }

    private fun lockPassFor(pkg: String) = prefs.getString("lock_pass_pkg", null) == pkg && System.currentTimeMillis() < prefs.getLong("lock_pass_until", 0)

    /** Woken up before 7:00: the apps are back. */
    /** Up again before 7:00: the apps wake (not in strict mode). */
    fun wakeUp() { if (!isStrict) sleepUntil = 0 }

    /** What each picked app does when opened, where it isn't the Megállító (the default). */
    val appModes: Map<String, app.tend.core.AppMode>
        get() = prefs.getString("app_modes", null)?.let(::parseModes)
            ?: prefs.getStringSet("pause_off", emptySet())!!.associateWith { app.tend.core.AppMode.COUNT } // before the move

    private fun parseModes(s: String) = s.split(';').mapNotNull { e ->
        e.split('=').takeIf { it.size == 2 }?.let { (pkg, m) -> runCatching { pkg to app.tend.core.AppMode.valueOf(m) }.getOrNull() }
    }.toMap()

    private fun formatModes(m: Map<String, app.tend.core.AppMode>) = m.filterValues { it != app.tend.core.AppMode.STOP }.entries.joinToString(";") { "${it.key}=${it.value}" }

    /** Sets what opening [pkg] does (the Megállító, count only, or only Reels and Shorts). */
    fun setAppMode(pkg: String, mode: app.tend.core.AppMode) =
        edit { putString("app_modes", formatModes(appModes - pkg + (pkg to mode))) }

    /** How much Bo says: sets the notes it stands for (each can still be changed under "Details"). */
    fun applyNotesLevel(level: app.tend.core.NotesLevel) {
        val on = level != app.tend.core.NotesLevel.QUIET
        notesLevel = level
        notesMorning = on; notesNudges = on; reminderEnabled = on; weeklyLetter = on
    }

    /** How strict tend is (Strict needs Plus; without it, Balanced). */
    var strictLevel: app.tend.core.StrictLevel
        get() = enumPref("strict_level", app.tend.core.StrictLevel.BALANCED)
        set(v) = edit { putString("strict_level", v.name) }

    /** What the evening does to the picked apps. */
    var eveningMode: app.tend.core.EveningMode
        get() = enumPref("evening_mode", app.tend.core.EveningMode.SLOW)
        set(v) = edit { putString("evening_mode", v.name) }

    /** The weekend's extra hour. */
    var weekendMode: app.tend.core.WeekendMode
        get() = enumPref("weekend_mode", app.tend.core.WeekendMode.ASK)
        set(v) = edit { putString("weekend_mode", v.name) }

    /** How much the companion says in notifications. */
    var notesLevel: app.tend.core.NotesLevel
        get() = enumPref("notes_level", app.tend.core.NotesLevel.NORMAL)
        set(v) = edit { putString("notes_level", v.name) }

    private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): E =
        prefs.getString(key, null)?.let { n -> runCatching { enumValueOf<E>(n) }.getOrNull() } ?: default

    /** The tip on hiding Android's "displaying over other apps" note was seen. */
    var overlayTipSeen: Boolean
        get() = prefs.getBoolean("overlay_tip_seen", false)
        set(v) = edit { putBoolean("overlay_tip_seen", v) }

    /** The settings were moved to the new shape and that hasn't been said yet (a card says it once). */
    var settingsMovedNote: Boolean
        get() = prefs.getBoolean("settings_moved_note", false)
        set(v) = edit { putBoolean("settings_moved_note", v) }

    /**
     * Once: the old switches become the new settings (strict mode → a strict level, the bedtime lock
     * and sleepy pauses → the evening mode, the notes → a notes level, an app's Megállító turned off →
     * "count only"). Someone who used tend before is told once; a new user just starts with the defaults.
     */
    @Synchronized
    fun moveSettings() {
        if (prefs.getBoolean("settings_v2", false)) return
        val moved = app.tend.core.SettingsMove.from(
            strict = prefs.getBoolean("strict", false) && prefs.getLong("strict_ends", 0) == 0L,
            bedtimeLock = prefs.getString("lock_bed", null)?.substringBefore('|')?.toBoolean() == true,
            sleepyPauses = prefs.getBoolean("evening_pause", prefs.getInt("evening_from", 22) >= 0),
            morning = notesMorning, nudges = notesNudges, recap = reminderEnabled, letter = weeklyLetter,
            pauseOff = prefs.getStringSet("pause_off", emptySet())!!,
        )
        prefs.edit()
            .putString("strict_level", moved.strict.name).putString("evening_mode", moved.evening.name)
            .putString("weekend_mode", moved.weekend.name).putString("notes_level", moved.notes.name)
            // This phone's app modes stay as they are (a restored backup carries none).
            .apply { if (!prefs.contains("app_modes")) putString("app_modes", formatModes(moved.countOnly.associateWith { app.tend.core.AppMode.COUNT })) }
            .remove("pause_off").remove("pause_apps")
            .putBoolean("settings_v2", true).putBoolean("settings_moved_note", onboarded)
            .apply()
    }


    /** Whether opening [pkg] waits on the pause screen first: unless turned off for it; always in strict mode. */
    fun pausesOnOpen(pkg: String) = isStrict || when (appModes[pkg]) {
        null -> true
        // Only Reels and Shorts close, but only once Precise mode is on: till then, the Megállító.
        app.tend.core.AppMode.SHORTS -> !app.tend.monitor.ShortsGuard.enabled(context)
        else -> false
    }

    /** A break from all limits until this moment (epoch ms); 0 = none. */
    var pausedUntil: Long
        get() = prefs.getLong("paused_until", 0)
        private set(v) = edit { putLong("paused_until", v) }

    /** Days that were (partly) on a break: no day-close coins, left out of the week and the normal. */
    val pausedDays: Set<String> get() = prefs.getStringSet("paused_days", emptySet())!!.toSet()

    val isPaused: Boolean get() = System.currentTimeMillis() < pausedUntil

    /** A break for [days] days: today counts as the first, it ends at midnight after the last. */
    fun pause(days: Int) {
        if (isStrict) return
        val start = LocalDate.now()
        val end = start.plusDays(days.toLong())
        pausedUntil = end.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        edit { putStringSet("paused_days", pausedDays + (0 until days).map { start.plusDays(it.toLong()).toString() }) }
        Stats.log(context, "paused", mapOf("days" to days))
    }

    /** Back from a break early: the days not reached are no longer marked. */
    fun resume() {
        val today = LocalDate.now()
        edit { putStringSet("paused_days", pausedDays.filter { LocalDate.parse(it) <= today }.toSet()) }
        pausedUntil = 0
    }

    /** Your normal: minutes a day in the picked apps before tend; null until known. */
    var normalMinutes: Int?
        get() = prefs.getInt("normal_min", -1).takeIf { it >= 0 }
        set(v) = edit { putInt("normal_min", v ?: -1) }

    /**
     * Learns your normal once from the phone's own usage stats: the picked apps' daily average in
     * the 14 days before tend. Without usage access (or with no data) it tries again next time; if
     * it never works, the first week with tend becomes the normal (see [closeDayCoins]).
     */
    fun learnNormal() {
        if (normalMinutes != null || blockedPackages.isEmpty()) return
        val until = onboardedAt.takeIf { it > 0 } ?: System.currentTimeMillis()
        val from = until - 14 * 86_400_000L
        val stats = runCatching {
            context.getSystemService(android.app.usage.UsageStatsManager::class.java).queryAndAggregateUsageStats(from, until)
        }.getOrNull()
        if (stats.isNullOrEmpty()) return
        normalMinutes = (blockedPackages.sumOf { stats[it]?.totalTimeInForeground ?: 0L } / 60_000L / 14).toInt()
    }

    /**
     * Each picked app's minutes a day: in the 14 days before tend, and in the last 7 (since tend, if
     * that's sooner). Most used before first; empty without usage access.
     */
    fun appMinutes(now: Long = System.currentTimeMillis()): List<Triple<String, Int, Int>> {
        val start = onboardedAt.takeIf { it > 0 } ?: return emptyList()
        val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java) ?: return emptyList()
        fun minutes(from: Long, until: Long) = runCatching { usm.queryAndAggregateUsageStats(from, until) }.getOrNull().orEmpty()
            .mapValues { it.value.totalTimeInForeground / 60_000.0 }
        val before = minutes(start - 14 * 86_400_000L, start)
        val from = maxOf(start, now - 7 * 86_400_000L)
        val days = ((now - from) / 86_400_000.0).coerceAtLeast(1.0)
        val after = minutes(from, now)
        return blockedPackages.map { Triple(it, ((before[it] ?: 0.0) / 14).toInt(), ((after[it] ?: 0.0) / days).toInt()) }
            .filter { it.second > 0 || it.third > 0 }
            .sortedByDescending { it.second }
    }

    /** At day close: within the budget, and below your normal (or, without one, a first week's average). */
    private fun closeDayCoins(d: DayState) {
        if (d.date.toString() in pausedDays) return
        val used = ((d.usedSeconds + 59) / 60).toInt()
        val available = Budget.remainingMinutes(config, d) + used
        // Plain writes here: refreshing the widgets would read today() again before the new day is saved.
        val normal = normalMinutes ?: app.tend.core.Coins.normalFrom(lines("history.csv").filter { it.substringBefore(',') !in pausedDays }.mapNotNull { it.split(',').getOrNull(1)?.toIntOrNull() })
            ?.also { prefs.edit().putInt("normal_min", it).apply() }
        val earned = app.tend.core.Coins.atDayClose(used, available, normal)
        if (earned > 0) addCoins(earned, "day", on = d.date, refreshWidgets = false)
    }

    // ---- What friends see, and pranks ----

    var shareFire: Boolean
        get() = prefs.getBoolean("share_fire", true)
        set(v) = edit { putBoolean("share_fire", v) }

    /** Days over the day's minutes ("2026-11-23"), the last few weeks; and the week buddies were told. */
    private val overDays: Set<String> get() = prefs.getStringSet("over_days", emptySet())!!

    /** Marks today if it's over its minutes; true when it is. */
    fun markOverToday(): Boolean {
        // Out of minutes (the apps close at 0) or past them.
        if (Budget.remainingMinutes(config, today()) > 0 || Budget.usedMinutes(today()) == 0) return false
        val day = LocalDate.now()
        if (day.toString() !in overDays) edit { putStringSet("over_days", overDays.filter { it >= day.minusDays(21).toString() }.toSet() + day.toString()) }
        return true
    }

    /** Days over the minutes this week (from Monday). */
    fun overDaysThisWeek(): Int {
        val monday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString()
        return overDays.count { it >= monday }
    }

    var overToldWeek: String
        get() = prefs.getString("over_told", "")!!
        set(v) = edit { putString("over_told", v) }

    /** The Play review sheet was offered (once). */
    var reviewAsked: Boolean
        get() = prefs.getBoolean("review_asked", false)
        set(v) = edit { putBoolean("review_asked", v) }

    /** The first-run tour of the home screen has been shown (or skipped). */
    var tourDone: Boolean
        get() = prefs.getBoolean("tour_done", false)
        set(v) = edit { putBoolean("tour_done", v) }

    /** The one-time "there's a widget" tip was seen. */
    var widgetTipDone: Boolean
        get() = prefs.getBoolean("widget_tip_done", false)
        set(v) = edit { putBoolean("widget_tip_done", v) }

    /** Evening mode starts at this hour (until 5 am); -1 = off. */
    /** When the evening starts (any of [app.tend.core.Budget.EVENING_HOURS]): tonight's recap, its reminder and, if on, the sleepy pause. */
    var eveningFrom: Int
        get() = prefs.getInt("evening_from", 22).let { if (it < 0) 22 else it } // -1 was "evening mode off"
        set(v) = edit { putInt("evening_from", v) }

    /** In the evening the pause waits longer and the companion is sleepy. */
    var eveningPause: Boolean
        get() = eveningMode != app.tend.core.EveningMode.OFF
        set(v) { eveningMode = if (!v) app.tend.core.EveningMode.OFF else eveningMode.takeIf { it != app.tend.core.EveningMode.OFF } ?: app.tend.core.EveningMode.SLOW }

    /** A short note every Sunday evening about the week. */
    var weeklyLetter: Boolean
        get() = prefs.getBoolean("weekly_letter", true)
        set(v) = edit { putBoolean("weekly_letter", v) }

    var blockedPackages: Set<String>
        get() = prefs.getStringSet("blocked", emptySet())!!
        set(v) = edit { putStringSet("blocked", v) }

    /** The day's budget: [baseConfig], with the weekend's extra hour when it was taken today (never in strict mode). */
    val config: BudgetConfig get() = baseConfig.let { if ((weekendExtraToday || weekendAlways) && !isStrict) it.withWeekendExtra() else it }

    /** The weekend's extra hour set to "always", and it's the weekend now. */
    private val weekendAlways: Boolean
        get() = weekendMode == app.tend.core.WeekendMode.ALWAYS && BudgetConfig.isWeekend(LocalDateTime.now())

    /** The day (yyyy-mm-dd) the weekend's extra hour was taken: one day at a time, never left on. */
    private val weekendExtraToday: Boolean get() = prefs.getString("weekend_extra", "") == LocalDate.now().toString()

    /** Saturday or Sunday, the minutes gone, not in strict mode, and not taken yet today: the extra hour is on offer. */
    val weekendExtraOffered: Boolean
        get() = weekendMode == app.tend.core.WeekendMode.ASK && BudgetConfig.isWeekend(LocalDateTime.now()) && !isStrict && !weekendExtraToday && app.tend.core.Budget.remainingMinutes(baseConfig, today()) <= 0

    /** Takes the weekend's extra hour, for today only. */
    fun takeWeekendExtra() {
        if (!BudgetConfig.isWeekend(LocalDateTime.now()) || isStrict) return
        edit { putString("weekend_extra", LocalDate.now().toString()) }
    }

    /** The budget as set in Settings, without the weekend's extra. */
    var baseConfig: BudgetConfig
        get() = BudgetConfig(
            freeMinutes = prefs.getInt("cfg_free", BudgetConfig().freeMinutes),
            // Only the picked apps count, unless other kinds were turned on (after this change) in Settings.
        )
        set(v) = edit { putInt("cfg_free", v.freeMinutes) }

    /** Start of the running reading session (wall clock), 0 when none. Survives the app being closed. */
    var focusStartedAt: Long
        get() = prefs.getLong("focus_started", 0)
        set(v) = edit { putLong("focus_started", v) }

    /** A phone-free session the phone interrupted (task id), shown once on the home screen. */
    var timerBroken: String
        get() = prefs.getString("timer_broken", "")!!
        set(v) = edit { putString("timer_broken", v) }

    /** What the running session grows. */
    var focusSpecies: app.tend.core.Species
        get() = enumPref("focus_species", app.tend.core.Species.DAISY).takeIf { it in seeds } ?: app.tend.core.Species.DAISY
        set(v) = edit { putString("focus_species", v.name) }

    // ---- The shop: decorations and outfits ----

    private inline fun <reified E : Enum<E>> enumSet(key: String): Set<E> =
        prefs.getStringSet(key, emptySet())!!.mapNotNull { n -> runCatching { enumValueOf<E>(n) }.getOrNull() }.toSet()

    /** Pays [price] for something sold on [forSale]; false when it isn't sold now or the coins aren't there. */
    private fun pay(price: Int, forSale: Boolean, why: String): Boolean {
        if (!forSale || coins < price) return false
        addCoins(-price, why)
        return true
    }

    /** Decorations bought for the garden. */
    val decor: Set<app.tend.core.Decor> get() = enumSet("decor")

    fun buyDecor(d: app.tend.core.Decor, today: LocalDate = LocalDate.now()): Boolean {
        if (d in decor || !pay(d.price, d.forSale(today), "decor")) return false
        edit { putStringSet("decor", decor.map { it.name }.toSet() + d.name) }
        Stats.log(context, "decor_bought", mapOf("which" to d.name.lowercase()))
        return true
    }

    /** Outfits bought for the companion, and the ones worn now (one per place). */
    val outfits: Set<app.tend.core.Outfit> get() = enumSet("outfits_owned")
    val worn: Set<app.tend.core.Outfit> get() = enumSet<app.tend.core.Outfit>("worn").filter { it in outfits }.toSet()
    val wornAccessories: Set<app.tend.core.Accessory> get() = worn.map { it.accessory }.toSet()

    /** Buys [o] and puts it on. */
    fun buyOutfit(o: app.tend.core.Outfit, today: LocalDate = LocalDate.now()): Boolean {
        if (o in outfits || !pay(o.price, o.forSale(today), "outfit")) return false
        edit { putStringSet("outfits_owned", outfits.map { it.name }.toSet() + o.name) }
        toggleWear(o)
        Stats.log(context, "outfit_bought", mapOf("which" to o.name.lowercase()))
        return true
    }

    /** Puts [o] on (whatever was in its place comes off), or takes it off. */
    fun toggleWear(o: app.tend.core.Outfit) {
        if (o !in outfits) return
        val now = worn
        val next = if (o in now) now - o else now.filter { it.accessory.slot != o.accessory.slot }.toSet() + o
        edit { putStringSet("worn", next.map { it.name }.toSet()) }
    }

    // ---- The garden ----

    /** Every plant so far, oldest first. */
    fun garden(): List<app.tend.core.Plant> = lines("garden.csv").mapNotNull(app.tend.core.Plant::parse)

    /** A session ended: its plant goes into the garden, and a grown one gives its coins. */
    fun plant(p: app.tend.core.Plant) {
        append("garden.csv", p.line())
        val coins = app.tend.core.Garden.coinsFor(p)
        if (coins > 0) addCoins(coins, "focus")
        Stats.log(context, if (p.grown) "plant_grown" else "plant_wilted", mapOf("minutes" to p.minutes, "species" to p.species.name.lowercase()))
        app.tend.widget.Widgets.refresh(context)
    }

    /** Seeds that can be planted: the daisy, and every one bought. */
    val seeds: Set<app.tend.core.Species>
        get() = prefs.getStringSet("seeds", emptySet())!!.mapNotNull { n -> runCatching { app.tend.core.Species.valueOf(n) }.getOrNull() }.toSet() + app.tend.core.Species.DAISY

    /** Buys [s] (when it's for sale now and there are coins for it); false when it can't be bought. */
    fun buySeed(s: app.tend.core.Species, today: LocalDate = LocalDate.now()): Boolean {
        if (s in seeds || !pay(s.price, s.forSale(today), "seed")) return false
        edit { putStringSet("seeds", seeds.map { it.name }.toSet() + s.name) }
        Stats.log(context, "seed_bought", mapOf("species" to s.name.lowercase()))
        return true
    }

    /** Length of a plain timer ([Tasks.timer]) while one runs. */
    var focusTimerMinutes: Int
        // 45 to start: long enough for a bunch, a plant that already looks like something.
        get() = prefs.getInt("focus_len", DEFAULT_FOCUS_MINUTES)
        set(v) = edit { putInt("focus_len", v) }

    val focusTask: TaskDef get() = Tasks.timer(focusTimerMinutes)

    /** Days closed since install. */
    val daysTended: Int get() { today(); return prefs.getInt("days_tended", 0) }

    /**
     * Today's state. At the first read of a new day, yesterday is closed: its coins are counted,
     * it goes into the history, the day count goes up, everything else resets.
     */
    @Synchronized
    fun today(): DayState {
        val now = LocalDate.now()
        val stored = readDay()
        if (stored != null && stored.date == now) return stored
        val fresh = DayState(now)
        stored?.let { d -> closeDayCoins(d) }
        flushHealth()
        stored?.let { d -> summary(d).let { Stats.log(context, "day_closed", mapOf("used_min" to it.usedMinutes, "unused_min" to it.unusedMinutes, "tasks" to it.tasksDone)); append("history.csv", "${it.date},${it.usedMinutes},${it.unusedMinutes},${it.tasksDone},${it.done.joinToString(";")}") } }
        writeDay(fresh) {
            if (stored != null) putInt("days_tended", prefs.getInt("days_tended", 0) + 1)
        }
        return fresh
    }

    @Synchronized
    fun update(change: (DayState) -> DayState): DayState = change(today()).also { writeDay(it) }

    // ---- tend Plus ----

    /**
     * When the free Plus trial began: the first time this is asked (so everyone gets the full 14
     * days, people already using tend included).
     */
    val plusTrialStart: Long
        get() = prefs.getLong("plus_trial_start", 0).takeIf { it > 0 }
            ?: System.currentTimeMillis().also { prefs.edit().putLong("plus_trial_start", it).apply(); Stats.log(context, "trial_started") }

    /** Bought (to come with Google Play billing). */
    var plusPaid: Boolean
        get() = prefs.getBoolean("plus_paid", false)
        set(v) = edit { putBoolean("plus_paid", v) }

    val trialEndsAt: Long get() = plusTrialStart + PLUS_TRIAL_DAYS * 86_400_000L

    /** Plus is on: bought, still in the trial, or not sold yet (then everyone has it: nothing is locked that can't be bought). */
    val isPlus: Boolean get() = plusPaid || !PLUS_ON_SALE || System.currentTimeMillis() < trialEndsAt

    /** The free trial is counting down (only once Plus can be bought). */
    val plusTrialRunning: Boolean get() = PLUS_ON_SALE && !plusPaid && isPlus

    /** Days left of the trial, counting today (1 on its last day; 0 once it's over or bought). */
    val trialDaysLeft: Int
        get() = if (plusPaid) 0 else ((trialEndsAt - System.currentTimeMillis() + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(0)

    /** The trial ended and the end screen hasn't been shown yet. */
    var trialEndShown: Boolean
        get() = prefs.getBoolean("trial_end_shown", false)
        set(v) = edit { putBoolean("trial_end_shown", v) }

    /** The "a few days left" note went out. */
    var trialNoteSent: Boolean
        get() = prefs.getBoolean("trial_note_sent", false)
        set(v) = edit { putBoolean("trial_note_sent", v) }

    /** Test builds: move the trial's start ([daysAgo] days back; 0 restarts it), and forget the notes. */
    fun setTrialStart(daysAgo: Int) = edit {
        putLong("plus_trial_start", System.currentTimeMillis() - daysAgo * 86_400_000L)
        putBoolean("trial_end_shown", false); putBoolean("trial_note_sent", false)
    }

    // ---- Limits for single apps ----

    // ---- Strict mode ----

    /**
     * No shortcuts: no replying without the wait, no 5 minutes for coins, no waking the apps after good night,
     * no break; limits only get tighter. Turning it off takes effect the next day.
     */
    val isStrict: Boolean
        get() = isPlus && prefs.getBoolean("strict", false) && prefs.getLong("strict_ends", 0).let { it == 0L || System.currentTimeMillis() < it }

    /** Strict mode was turned off and ends at this moment (the coming midnight); 0 when it isn't ending. */
    val strictEndsAt: Long get() = if (isStrict) prefs.getLong("strict_ends", 0) else 0

    fun setStrict(on: Boolean) {
        if (on) edit { putBoolean("strict", true); putLong("strict_ends", 0) }
        else if (isStrict) {
            val midnight = LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            edit { putLong("strict_ends", midnight) }
        }
        Stats.log(context, "strict", mapOf("on" to on))
    }

    /** Out of minutes: today's one "5 minutes now" is still there, and there are coins for it. */
    val canBorrow: Boolean
        get() = !isStrict && prefs.getString("borrow_on", "") != LocalDate.now().toString() && coins >= app.tend.core.Coins.BORROW

    /** Spends coins on five uncounted minutes in [pkg], once a day. */
    fun borrow(pkg: String): Boolean {
        if (!canBorrow) return false
        addCoins(-app.tend.core.Coins.BORROW, "borrow")
        // A minute's grace to get the app open; the session itself ends after the five minutes.
        val until = System.currentTimeMillis() + (app.tend.core.Coins.BORROW_MINUTES + 1) * 60_000L
        edit { putString("borrow_on", LocalDate.now().toString()); putString("borrow_pkg", pkg); putLong("borrow_until", until) }
        grantPass(pkg, app.tend.core.Coins.BORROW_MINUTES)
        Stats.log(context, "borrowed", emptyMap())
        return true
    }

    /** [pkg] is open on borrowed minutes: they aren't counted and don't close it. */
    fun borrowing(pkg: String?): Boolean =
        pkg != null && prefs.getString("borrow_pkg", null) == pkg && System.currentTimeMillis() < prefs.getLong("borrow_until", 0)

    /** Short-lived permission to open a package after the delay screen. */
    /** [minutes] > 0: the open lasts that long, then tend checks in again ("Open for 5 min"). */
    fun grantPass(pkg: String, minutes: Int = 0) =
        edit { putString("pass_pkg", pkg); putLong("pass_at", System.currentTimeMillis()); putInt("pass_minutes", minutes) }

    /** The minutes of a fresh pass for [pkg] (0 = open-ended), or null when there is none. */
    fun consumePass(pkg: String): Int? {
        val ok = prefs.getString("pass_pkg", null) == pkg &&
            System.currentTimeMillis() - prefs.getLong("pass_at", 0) < PASS_VALID_MS
        if (!ok) return null
        edit { remove("pass_pkg") }
        return prefs.getInt("pass_minutes", 0)
    }

    /** Notes a pause shown now; returns how many there were in the hour before it. */
    fun recordOpen(now: Long = System.currentTimeMillis()): Int {
        val hourAgo = now - 3_600_000L
        val recent = prefs.getString("recent_opens", "")!!.split(',').mapNotNull { it.toLongOrNull() }.filter { it in hourAgo..now }
        prefs.edit().putString("recent_opens", (recent + now).takeLast(30).joinToString(",")).apply()
        return recent.size
    }

    /** How strict tend is right now: Strict only with Plus (and while strict mode lasts), else the level chosen. */
    val effectiveStrict: app.tend.core.StrictLevel
        get() = if (isStrict) app.tend.core.StrictLevel.STRICT else strictLevel.takeIf { it != app.tend.core.StrictLevel.STRICT } ?: app.tend.core.StrictLevel.BALANCED

    /** Whether the evening makes the Megállító wait longer (the evening mode isn't off). */
    val eveningSlows: Boolean get() = eveningMode != app.tend.core.EveningMode.OFF

    /** The minutes last chosen on the Megállító (5 or 15), for "your 15 minutes are up". */
    val lastPassMinutes: Int get() = prefs.getInt("pass_minutes", 0)

    /**
     * With the accessibility service on, the Megállító needs no invisible window (and so no Android
     * "displaying over other apps" note). Should a pause still not show without one, the window comes
     * back for good on this phone.
     */
    var needsAnchor: Boolean
        get() = prefs.getBoolean("needs_anchor", false)
        set(v) = edit { putBoolean("needs_anchor", v) }

    /** "Gyors belesés": open for a couple of minutes without the wait, a few times a day. */
    fun quickLooksLeft(): Int = if (isStrict) 0 else
        QUICK_LOOKS_PER_DAY - if (prefs.getString("quick_day", "") == LocalDate.now().toString()) prefs.getInt("quick_used", 0) else 0

    fun useQuickLook() {
        val used = QUICK_LOOKS_PER_DAY - quickLooksLeft() + 1
        edit { putString("quick_day", LocalDate.now().toString()); putInt("quick_used", used) }
    }

    /**
     * Scheduled locks: bedtime (on when the evening mode is "lock"), and work hours.
     */
    val lockSchedules: List<LockSchedule>
        get() = listOf(
            readLock("lock_bed", LockSchedule.BEDTIME).copy(on = eveningMode == app.tend.core.EveningMode.LOCK),
            readLock("lock_work", LockSchedule.WORK),
        )

    fun setLockSchedule(s: LockSchedule) = edit {
        val days = s.days.sortedBy { it.value }.joinToString("") { it.value.toString() }
        putString(lockKey(s.id), "${s.on}|${s.from}|${s.to}|$days|${s.apps.joinToString(",")}|${s.label.replace('|', ' ')}")
    }

    private fun lockKey(id: String) = when (id) { "bed" -> "lock_bed"; "work" -> "lock_work"; else -> "lock_$id" }

    private fun readLock(key: String, default: LockSchedule): LockSchedule {
        val p = prefs.getString(key, null)?.split('|') ?: return default
        return runCatching {
            default.copy(
                on = p[0].toBoolean(), from = p[1].toInt(), to = p[2].toInt(),
                days = p.getOrNull(3)?.mapNotNull { it.digitToIntOrNull()?.let(java.time.DayOfWeek::of) }?.toSet()?.takeIf { it.isNotEmpty() } ?: default.days,
                apps = p.getOrNull(4)?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
                label = p.getOrNull(5)?.takeIf { it.isNotBlank() } ?: default.label,
            )
        }.getOrDefault(default)
    }

    /** The background monitor was found stopped for a while (battery savers do that). */
    /** The whole phone's screen time of past days, kept (Android keeps its own only for a few days). */
    fun screenLog(): Map<LocalDate, Int> = prefs.getString("screen_log", "").orEmpty().split(';').mapNotNull { e ->
        e.split(':').takeIf { it.size == 2 }?.let { (d, m) -> runCatching { LocalDate.parse(d) to m.toInt() }.getOrNull() }
    }.toMap()

    fun logScreen(days: Map<LocalDate, Int>) {
        val all = (screenLog() + days).entries.sortedBy { it.key }.takeLast(800)
        edit { putString("screen_log", all.joinToString(";") { "${it.key}:${it.value}" }) }
    }

    /** Said for two days after it happened, then let go (it comes back only if it happens again). */
    var monitorSlept: Boolean
        get() = System.currentTimeMillis() - prefs.getLong("monitor_slept_at", 0) < 2 * 86_400_000L
        set(v) = edit { putLong("monitor_slept_at", if (v) System.currentTimeMillis() else 0) }

    /** Reels and Shorts closed (Plus, optional; Android's accessibility switch must be on too). */
    var shortsGuardOn: Boolean
        get() = prefs.getBoolean("shorts_guard", false)
        set(v) = edit { putBoolean("shorts_guard", v) }

    /** Reels and Shorts closed today. */
    val shortsClosedToday: Int
        get() = if (prefs.getString("shorts_day", "") == LocalDate.now().toString()) prefs.getInt("shorts_count", 0) else 0

    fun countShortsClosed() {
        val today = LocalDate.now().toString()
        edit { putString("shorts_day", today); putInt("shorts_count", shortsClosedToday + 1) }
    }

    /** Friends whose friendship has been said (their ids), each once. */
    val friendsCelebrated: Set<String> get() = prefs.getStringSet("friends_celebrated", emptySet())!!.toSet()

    /** Marks friends not said yet; returns those. */
    fun celebrateFriends(ids: List<String>): List<String> {
        val known = friendsCelebrated
        val fresh = ids.filter { it.isNotBlank() && it !in known }.distinct()
        if (fresh.isNotEmpty()) edit { putStringSet("friends_celebrated", known + fresh) }
        return fresh
    }

    /** Coins the next "Not now" earns today (0 once today's are all earned). */
    val nextNotNowCoins: Int
        get() {
            val n = if (prefs.getString("not_now_day", "") == LocalDate.now().toString()) prefs.getInt("not_now_count", 0) else 0
            return app.tend.core.Coins.forNotNows(n + 1) - app.tend.core.Coins.forNotNows(n)
        }

    /** Answers to "What are you looking for?" and "Worth it?" — source of the weekly patterns. */
    fun logAnswer(kind: String, pkg: String, answer: String, sessionSeconds: Long = 0) {
        Stats.log(context, kind, mapOf((if (kind == "pause") "outcome" else "answer") to answer))
        if (kind == "pause" && answer == "not_now") {
            val today = LocalDate.now().toString()
            val n = if (prefs.getString("not_now_day", "") == today) prefs.getInt("not_now_count", 0) else 0
            edit { putString("not_now_day", today); putInt("not_now_count", n + 1) }
            val delta = app.tend.core.Coins.forNotNows(n + 1) - app.tend.core.Coins.forNotNows(n)
            if (delta > 0) addCoins(delta, "not_now")
        }
        append("answers.csv", "${LocalDateTime.now()},$kind,$pkg,$answer,$sessionSeconds")
    }

    /** Every case where blocking did not run: monitor stopped, or an open was not caught. */
    fun logMiss(reason: String, pkg: String = "") {
        append("misses.csv", "${LocalDateTime.now()},$reason,$pkg")
        when {
            reason == "open_retry" -> countHealth("retry")
            reason == "open_not_caught" -> countHealth("missed")
            reason.startsWith("monitor_not_running") -> countHealth("gap")
            reason == "monitor_destroyed" -> countHealth("stopped")
        }
    }

    /**
     * How well the pause works on this phone, counted through the day and sent once (with consent,
     * like all stats): shown, needed a second try, never came, or the monitor wasn't running. With
     * the maker and model, so a phone family that misses can be found. No app names.
     */
    @Synchronized
    fun countHealth(what: String) {
        val today = LocalDate.now().toString()
        if (prefs.getString("health_day", "") != today) flushHealth()
        prefs.edit().putString("health_day", today).putInt("health_$what", prefs.getInt("health_$what", 0) + 1).apply()
    }

    /** Sends a finished day's counts (any day but today) and starts again. */
    @Synchronized
    fun flushHealth() {
        val day = prefs.getString("health_day", "").orEmpty()
        if (day.isEmpty() || day == LocalDate.now().toString()) return
        val counts = HEALTH.associateWith { prefs.getInt("health_$it", 0) }
        if (counts.values.any { it > 0 }) Stats.log(context, "pause_health", counts + mapOf("maker" to android.os.Build.MANUFACTURER.lowercase(), "model" to android.os.Build.MODEL))
        prefs.edit().apply { HEALTH.forEach { remove("health_$it") } }.putString("health_day", "").apply()
    }

    /** All logged answers (looking-for and worth-it), oldest first. */
    fun answers(): List<Answer> = lines("answers.csv").mapNotNull { line ->
        val p = line.split(',')
        if (p.size < 4) null else runCatching { Answer(LocalDateTime.parse(p[0]), p[1], p[2], p[3]) }.getOrNull()
    }

    /** Today's "Worth it?" answers, for the evening recap. */
    fun worthItToday(): List<WorthIt> = answers()
        .filter { it.kind == "worth_it" && it.time.toLocalDate() == LocalDate.now() }
        .map { WorthIt(it.time.toLocalTime(), it.answer) }

    /** Closed days from the history log, plus today so far. */
    fun daySummaries(): List<DaySummary> {
        val paused = pausedDays
        return (lines("history.csv").mapNotNull { line ->
            val p = line.split(',')
            runCatching {
                DaySummary(LocalDate.parse(p[0]), p[1].toInt(), p[2].toInt(), p[3].toInt(), p.getOrNull(4)?.split(';')?.filter { it.isNotEmpty() }?.toSet().orEmpty())
            }.getOrNull()
        } + summary(today())).map { if (it.date.toString() in paused) it.copy(paused = true) else it }
    }

    private fun summary(d: DayState) = DaySummary(
        d.date, ((d.usedSeconds + 59) / 60).toInt(), Budget.unusedMinutesAtClose(config, d), 0, emptySet(),
    )

    private fun lines(name: String): List<String> =
        File(context.filesDir, name).takeIf { it.exists() }?.readLines().orEmpty()

    /** Evening recap reminder. */
    var reminderEnabled: Boolean
        get() = prefs.getBoolean("reminder_on", false)
        set(v) = edit { putBoolean("reminder_on", v) }

    /** The home screen asked once; don't ask again. */
    var reminderPrompted: Boolean
        get() = prefs.getBoolean("reminder_prompted", false)
        set(v) = edit { putBoolean("reminder_prompted", v) }

    /** Opened tonight's recap already: the reminder stays quiet. */
    var recapSeenOn: String
        get() = prefs.getString("recap_seen", "")!!
        set(v) = edit { putString("recap_seen", v) }

    fun missCount(): Int = File(context.filesDir, "misses.csv").takeIf { it.exists() }?.readLines()?.size ?: 0

    private fun append(name: String, line: String) {
        File(context.filesDir, name).appendText(line.replace("\n", " ") + "\n")
    }

    private fun readDay(): DayState? {
        val date = prefs.getString("day_date", null) ?: return null
        return DayState(
            date = LocalDate.parse(date),
            usedSeconds = prefs.getLong("day_used", 0),
            opensToday = prefs.getInt("day_opens", 0),
        )
    }

    private fun writeDay(d: DayState, extra: android.content.SharedPreferences.Editor.() -> Unit = {}) = edit {
        putString("day_date", d.date.toString())
        putLong("day_used", d.usedSeconds)
        putInt("day_opens", d.opensToday)
        extra()
    }

    private fun edit(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        app.tend.widget.Widgets.refresh(context)
    }

    companion object {
        const val STARTING_COINS = 20
        const val DEFAULT_FOCUS_MINUTES = 45
        private val HEALTH = listOf("shown", "retry", "missed", "gap", "stopped")
        const val PLUS_TRIAL_DAYS = 14
        /** Whether Plus can be bought (Google Play billing). Until it can, it's on for everyone and no trial counts down. */
        const val PLUS_ON_SALE = false
        private const val PASS_VALID_MS = 15_000L
        const val QUICK_LOOKS_PER_DAY = 3
        const val GENTLE_DAYS = 2
        const val LOCK_PASS_COINS = 30
    }
}
