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

    /** The gentle start's note on home was seen. */
    var gentleSeen: Boolean
        get() = prefs.getBoolean("gentle_seen", false)
        set(v) = edit { putBoolean("gentle_seen", v) }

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


    /** The lock in force now: a bedtime or work-hours schedule (none in the first gentle days). */
    fun activeLock(pkg: String? = null): LockSchedule? =
        if (isPaused || (pkg != null && lockPassFor(pkg)) || gentleDays) null
        else LockSchedule.activeOf(lockSchedules, pkg = pkg)

    /** Once a day, not in strict mode: 5 minutes of [pkg] during a scheduled lock, for [LOCK_PASS_COINS] coins. */
    val lockPassLeft: Boolean
        get() = false // no paid way into a lock

    private fun lockPassFor(pkg: String) = prefs.getString("lock_pass_pkg", null) == pkg && System.currentTimeMillis() < prefs.getLong("lock_pass_until", 0)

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

    /** How strict tend is (an old setting; strict mode decides now). */
    var strictLevel: app.tend.core.StrictLevel
        get() = enumPref("strict_level", app.tend.core.StrictLevel.BALANCED)
        set(v) = edit { putString("strict_level", v.name) }

    /** What the evening does to the picked apps. */
    var eveningMode: app.tend.core.EveningMode
        get() = enumPref("evening_mode", app.tend.core.EveningMode.OFF).let { if (it == app.tend.core.EveningMode.SLOW) app.tend.core.EveningMode.OFF else it } // the slow evening is gone
        set(v) = edit { putString("evening_mode", v.name) }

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
    /** The week whose look back was opened ("2026-W50"): the weekend card on home goes once it has. */
    var recapSeenWeek: String
        get() = prefs.getString("recap_seen", "")!!
        set(v) = edit { putString("recap_seen", v) }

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
            morning = notesMorning, nudges = notesNudges, recap = reminderEnabled, letter = weeklyLetter,
            pauseOff = prefs.getStringSet("pause_off", emptySet())!!,
        )
        prefs.edit()
            .putString("strict_level", moved.strict.name).putString("evening_mode", moved.evening.name)
            .putString("notes_level", moved.notes.name)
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
        // "Only count" is gone: every picked app gets the Megállító.
        else -> true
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
     * it never works, the first week with tend becomes the normal.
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


    // ---- What friends see, and pranks ----

    var shareFire: Boolean
        get() = prefs.getBoolean("share_fire", true)
        set(v) = edit { putBoolean("share_fire", v) }

    /** The shared weekly goal's coins, once a week: true when they were given now. */
    fun claimWeekGoal(week: String): Boolean {
        if (prefs.getString("week_goal_claimed", "") == week) return false
        edit { putString("week_goal_claimed", week) }
        addCoins(app.tend.core.WeeklyGoal.REWARD, "week_goal")
        return true
    }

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

    /** A short note every Sunday evening about the week. */
    var weeklyLetter: Boolean
        get() = prefs.getBoolean("weekly_letter", true)
        set(v) = edit { putBoolean("weekly_letter", v) }

    var blockedPackages: Set<String>
        get() = prefs.getStringSet("blocked", emptySet())!!
        set(v) = edit { putStringSet("blocked", v) }

    /** Today's budget: what's open so far (the morning's minutes and what the phone down opened since). */
    val config: BudgetConfig get() = baseConfig.let { it.copy(freeMinutes = Budget.unlocked(it, earnedToday)) }

    /** Minutes opened today with the phone down (grown plants): minute for minute, or by bloom in strict mode. */
    val earnedToday: Int get() {
        val today = LocalDate.now()
        val strict = isStrict
        val key = "$today|$strict"
        if (prefs.getString("earned_day", "") == key) return prefs.getInt("earned_min", 0)
        // Once a day (and after each plant, or strict mode switched), from the garden itself; then kept, as this is read often.
        val n = garden().filter { it.grown && !it.species.together && it.date() == today }.sumOf { Budget.unlockFor(it.minutes, strict) }
        prefs.edit().putString("earned_day", key).putInt("earned_min", n).apply()
        return n
    }

    /** Still to be opened today with the phone down. */
    val unlockable: Int get() = (baseConfig.freeMinutes - config.freeMinutes).coerceAtLeast(0)

    /** The budget as set in Settings. */
    var baseConfig: BudgetConfig
        get() {
            val free = prefs.getInt("cfg_free", BudgetConfig().freeMinutes).coerceIn(BudgetConfig.MIN_MINUTES, BudgetConfig.MAX_MINUTES)
            val c = BudgetConfig(freeMinutes = free)
            // The morning's minutes: as set (never over half the day's), else half the day's.
            return c.copy(morningMinutes = prefs.getInt("cfg_morning", Budget.morningMax(c)).coerceIn(0, Budget.morningMax(c)))
        }
        set(v) = edit { putInt("cfg_free", v.freeMinutes); putInt("cfg_morning", v.morningMinutes.coerceIn(0, Budget.morningMax(v))) }

    /** Start of the running reading session (wall clock), 0 when none. Survives the app being closed. */
    var focusStartedAt: Long
        get() = prefs.getLong("focus_started", 0)
        set(v) = edit { putLong("focus_started", v) }

    /**
     * Calls during the running plant ("start-end", end 0 while one is on): nothing in them, nor half a
     * minute after, counts as using the phone.
     */
    val focusCalls: List<LongRange>
        get() = prefs.getString("focus_calls", "").orEmpty().split(';').mapNotNull { r ->
            r.split('-').takeIf { it.size == 2 }?.let { (a, b) ->
                val s = a.toLongOrNull() ?: return@let null
                val e = b.toLongOrNull()?.takeIf { it > 0 } ?: System.currentTimeMillis()
                s..(e + CALL_AFTER_MS)
            }
        }

    /** A call began ([on]) or ended, while a plant grows. */
    fun noteCall(on: Boolean, at: Long = System.currentTimeMillis()) {
        val list = prefs.getString("focus_calls", "").orEmpty().split(';').filter { it.isNotBlank() }.toMutableList()
        if (on) { if (list.lastOrNull()?.endsWith("-0") != true) list += "$at-0" }
        else list.lastOrNull()?.takeIf { it.endsWith("-0") }?.let { list[list.lastIndex] = it.removeSuffix("-0") + "-$at" }
        edit { putString("focus_calls", list.takeLast(20).joinToString(";")) }
    }

    fun clearCalls() = edit { remove("focus_calls") }

    /** A phone-free session the phone interrupted (task id), shown once on the home screen. */
    var timerBroken: String
        get() = prefs.getString("timer_broken", "")!!
        set(v) = edit { putString("timer_broken", v) }

    /** What the running session grows. */
    var focusSpecies: app.tend.core.Species
        // Once a gift is planted, the seed picked before it comes back.
        get() = enumPref("focus_species", app.tend.core.Species.DAISY).takeIf { it in seeds } ?: enumPref("focus_before_gift", app.tend.core.Species.DAISY).takeIf { it in seeds } ?: app.tend.core.Species.DAISY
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

    /**
     * Garden decorations are no longer sold or shown (the island stays calm): once, whatever was bought
     * comes back as coins, and the list is cleared.
     */
    fun refundDecor() {
        val had = enumSet<app.tend.core.Decor>("decor")
        if (had.isEmpty()) return
        addCoins(had.sumOf { it.price }, "decor_refund")
        edit { remove("decor") }
    }

    /** What Bo wears today: the season's, or a special time's ([app.tend.core.Outfit.of]). */
    val worn: Set<app.tend.core.Outfit> get() = setOf(app.tend.core.Outfit.of(LocalDate.now()))
    val wornAccessories: Set<app.tend.core.Accessory> get() = worn.map { it.accessory }.toSet()

    // ---- The garden ----

    /** Every plant so far, oldest first. */
    fun garden(): List<app.tend.core.Plant> = lines("garden.csv").mapNotNull(app.tend.core.Plant::parse)

    /** A session ended: its plant goes into the garden, and a grown one gives its coins. */
    fun plant(p: app.tend.core.Plant) {
        append("garden.csv", p.line())
        // The gift is used up, grown or wilted.
        if (p.species.gift) giftPending = maxOf(0, giftPending - 1)
        // A grown one opens as many minutes in the picked apps today: counted again from the garden.
        prefs.edit().remove("earned_day").apply()
        val coins = app.tend.core.Garden.coinsFor(p)
        if (coins > 0) addCoins(coins, "focus")
        Stats.log(context, if (p.grown) "plant_grown" else "plant_wilted", mapOf("minutes" to p.minutes, "species" to p.species.name.lowercase()))
        app.tend.widget.Widgets.refresh(context)
    }

    /** Seeds that can be planted: the free ones, and every one bought (never the twinflower: it only grows together). */
    val seeds: Set<app.tend.core.Species>
        get() = prefs.getStringSet("seeds", emptySet())!!.mapNotNull { n -> runCatching { app.tend.core.Species.valueOf(n) }.getOrNull() }.filter { !it.gift }.toSet() + app.tend.core.Species.entries.filter { it.price == 0 && !it.together && !it.gift } +
            // A friend's gift waiting: its seed, until it's planted.
            app.tend.core.Species.entries.filter { it.gift && giftPending > 0 }

    /** A goal for the whole phone: at most this many minutes a day on average; 0 = no goal. */
    var screenGoal: Int
        get() = prefs.getInt("screen_goal", 0)
        set(v) = edit { putInt("screen_goal", v) }

    /** Friends who planted while the last plant grew (their names); set again with each new plant. */
    var togetherWith: Set<String>
        get() = prefs.getStringSet("together", emptySet())!!
        set(v) = edit { putStringSet("together", v) }

    /** Grown with friends: a twinflower beside [p] (just before it in the garden, no coins of its own), and a bonus. */
    fun plantTogether(p: app.tend.core.Plant) {
        append("garden.csv", app.tend.core.Plant(p.start - 1, p.minutes, app.tend.core.Species.TWINFLOWER, true).line())
        addCoins(app.tend.core.Garden.togetherBonus(p), "together")
        Stats.log(context, "plant_together", mapOf("minutes" to p.minutes))
    }

    /** Buys [s] (when it's for sale now and there are coins for it); false when it can't be bought. */
    /**
     * For each new friend (the friends' [ids] as last heard), a gift: the next plant is a splendid bleeding
     * heart. The first time, the friends there already count as given (one gift, if the old gift seed came).
     */
    fun giftFor(ids: Set<String>) {
        val known = prefs.getStringSet("gift_friends", null)
        val fresh = if (known == null) (if (prefs.getStringSet("seeds", emptySet())!!.contains(app.tend.core.Species.BLEEDING_HEART.name)) 1 else 0) else (ids - known).size
        edit { putStringSet("gift_friends", (known.orEmpty() + ids)) }
        if (fresh == 0) return
        val before = focusSpecies
        giftPending += fresh; giftNew = true
        // Picked for the next plant (another can still be picked: the gift waits).
        if (!before.gift) edit { putString("focus_before_gift", before.name).putString("focus_species", app.tend.core.Species.BLEEDING_HEART.name) }
        Stats.log(context, "gift_given", mapOf("count" to fresh))
    }

    /** Gifts waiting: so many bleeding hearts to plant, each splendid however long it grows. */
    var giftPending: Int
        get() = prefs.getInt("gift_pending", 0)
        set(v) = edit { putInt("gift_pending", v) }

    /** A gift just came, not yet said on the friends page. */
    var giftNew: Boolean
        get() = prefs.getBoolean("gift_new", false)
        set(v) = edit { putBoolean("gift_new", v) }

    fun buySeed(s: app.tend.core.Species, today: LocalDate = LocalDate.now()): Boolean {
        if (s in seeds || !pay(s.price, s.forSale(today), "seed")) return false
        edit { putStringSet("seeds", seeds.map { it.name }.toSet() + s.name) }
        Stats.log(context, "seed_bought", mapOf("species" to s.name.lowercase()))
        return true
    }

    /** The start of the last plant whose ending was shown (grown or wilted); newer ones are news. -1: never set. */
    var plantSeenAt: Long
        get() = prefs.getLong("plant_seen", -1L)
        set(v) = edit { putLong("plant_seen", v) }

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
        flushHealth()
        stored?.let { d -> summary(d).let { Stats.log(context, "day_closed", mapOf("used_min" to it.usedMinutes, "unused_min" to it.unusedMinutes, "tasks" to it.tasksDone)); append("history.csv", "${it.date},${it.usedMinutes},${it.unusedMinutes},${it.tasksDone},${it.done.joinToString(";")}") } }
        writeDay(fresh) {
            if (stored != null) putInt("days_tended", prefs.getInt("days_tended", 0) + 1)
        }
        return fresh
    }

    @Synchronized
    fun update(change: (DayState) -> DayState): DayState = change(today()).also { writeDay(it) }

    /** Apps taken off the picked ones today: picked again today, their use isn't charged twice. */
    fun takenOffToday(pkg: String): Boolean = prefs.getString("off_day", "")!!.split("|").let { it[0] == LocalDate.now().toString() && pkg in it.drop(1) }
    fun noteTakenOff(pkg: String) {
        val now = LocalDate.now().toString()
        val kept = prefs.getString("off_day", "")!!.split("|").takeIf { it[0] == now }?.drop(1).orEmpty()
        edit { putString("off_day", (listOf(now) + kept + pkg).joinToString("|")) }
    }

    // ---- Limits for single apps ----

    // ---- Strict mode ----

    /**
     * No shortcuts: no replying without the wait, no 5 minutes for coins, no waking the apps after good night,
     * no break; limits only get tighter. Turning it off takes effect the next day.
     */
    val isStrict: Boolean
        get() = prefs.getBoolean("strict", false) && prefs.getLong("strict_ends", 0).let { it == 0L || System.currentTimeMillis() < it }

    /** Strict mode was turned off and ends at this moment (the coming midnight); 0 when it isn't ending. */
    val strictEndsAt: Long get() = if (isStrict) prefs.getLong("strict_ends", 0) else 0

    /**
     * Strict on for [days] days (ending at midnight after the last; 0: until turned off), or off: then it
     * still holds until midnight (or its own end, if that's sooner), so a sudden whim can't undo it.
     */
    fun setStrict(on: Boolean, days: Int = 0) {
        val zone = java.time.ZoneId.systemDefault()
        if (on) {
            val end = if (days > 0) LocalDate.now().plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli() else 0L
            edit { putBoolean("strict", true); putLong("strict_ends", end) }
        } else if (isStrict) {
            val midnight = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val cur = prefs.getLong("strict_ends", 0)
            edit { putLong("strict_ends", if (cur in 1 until midnight) cur else midnight) }
        }
        Stats.log(context, "strict", mapOf("on" to on, "days" to days))
    }

    /** Out of minutes: today's one "5 minutes now" is still there, and there are coins for it. */
    val canBorrow: Boolean
        get() = false // coins are for the garden only: minutes aren't for sale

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

    /** How strict tend is right now: Strict while strict mode lasts, else Balanced. */
    val effectiveStrict: app.tend.core.StrictLevel
        get() = if (isStrict) app.tend.core.StrictLevel.STRICT else app.tend.core.StrictLevel.BALANCED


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

    /**
     * Scheduled locks: the night rest (on when the evening mode is "lock").
     */
    val lockSchedules: List<LockSchedule>
        get() = listOf(
            // The night rest: from the evening's hour until 7:00.
            readLock("lock_bed", LockSchedule.BEDTIME).copy(on = eveningMode == app.tend.core.EveningMode.LOCK, from = eveningFrom, to = 7),
        )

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

    /** Reels and Shorts closed (optional; Android's accessibility switch must be on too). */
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
            @Suppress("UNUSED_VARIABLE") val unused = n
            return 0
        }

    /** Answers to "What are you looking for?" and "Worth it?" — source of the weekly patterns. */
    fun logAnswer(kind: String, pkg: String, answer: String, sessionSeconds: Long = 0) {
        Stats.log(context, kind, mapOf((if (kind == "pause") "outcome" else "answer") to answer))
        if (kind == "pause" && answer == "not_now") {
            val today = LocalDate.now().toString()
            val n = if (prefs.getString("not_now_day", "") == today) prefs.getInt("not_now_count", 0) else 0
            edit { putString("not_now_day", today); putInt("not_now_count", n + 1) }
            // Coins come from plants only: a "Not now" is its own reward.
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
        private const val PASS_VALID_MS = 15_000L
        /** After a call, this long still doesn't count (the call screen closing, back home). */
        const val CALL_AFTER_MS = 30_000L
        const val QUICK_LOOKS_PER_DAY = 3
        const val GENTLE_DAYS = 2
        const val LOCK_PASS_COINS = 30
    }
}
