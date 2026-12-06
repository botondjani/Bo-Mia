package app.tend.core

import java.time.LocalDate

/** User-set limits. All minutes. */
data class BudgetConfig(
    /** Minutes a day in the picked apps, at most. */
    val freeMinutes: Int = 45,
    /**
     * Open from the morning; the rest of [freeMinutes] opens with the phone down, minute for minute.
     * At most half the day's (5-minute steps).
     */
    val morningMinutes: Int = freeMinutes / 10 * 5,
    /** Delay before the first open of a blocked app. */
    val baseDelaySeconds: Int = 5,
    /** Every further open today waits this much longer. */
    val delayStepSeconds: Int = 1,
    /** The wait never grows beyond this. */
    val maxDelaySeconds: Int = 10,
    /** In evening mode every open waits this long: late scrolls are the ones we regret most. */
    val eveningDelaySeconds: Int = 10,
) {
    companion object {
        /** The day's minutes can be set from half an hour to four hours. */
        const val MIN_MINUTES = 30
        const val MAX_MINUTES = 240
    }
}

/** Everything that resets at midnight. */
data class DayState(
    val date: LocalDate,
    val usedSeconds: Long = 0,
    val opensToday: Int = 0,
)

object Budget {

    /**
     * Minutes a grown plant of [minutes] opens: as many in the usual mode; in strict mode far fewer, by
     * its bloom (under 25 minutes nothing, then 5, 10, 15, and 25 for two hours).
     */
    fun unlockFor(minutes: Int, strict: Boolean): Int = if (!strict) minutes else when (Bloom.of(minutes)) {
        Bloom.SMALL -> 0; Bloom.BUDDING -> 5; Bloom.BUNCH -> 10; Bloom.BUSH -> 15; Bloom.SPLENDID -> 25
    }

    /** The most the morning can open: half the day's minutes, in 5-minute steps. */
    fun morningMax(cfg: BudgetConfig): Int = cfg.freeMinutes / 10 * 5

    /**
     * What's open today: the morning's minutes, and as many more as the phone was down today (minutes
     * of grown plants), up to the day's.
     */
    fun unlocked(cfg: BudgetConfig, earnedMinutes: Int): Int =
        minOf(cfg.freeMinutes, cfg.morningMinutes.coerceIn(0, morningMax(cfg)) + earnedMinutes.coerceAtLeast(0))

    /** Minutes still usable today. Can go negative (overuse). */
    fun remainingMinutes(cfg: BudgetConfig, day: DayState): Int =
        cfg.freeMinutes - usedMinutes(day)

    /** At zero, the picked apps stay closed until tomorrow. */
    fun isLocked(cfg: BudgetConfig, day: DayState): Boolean = remainingMinutes(cfg, day) <= 0

    /** The Megállító's wait before a picked app opens: 5 seconds, 10 in Strict mode. */
    @Suppress("UNUSED_PARAMETER")
    fun openDelaySeconds(level: StrictLevel, earlierThisHour: Int = 0, evening: Boolean = false): Int = when (level) {
        // Fixed, so it's always clear: 5 seconds, 10 in Strict mode (3 only in the first gentle days).
        StrictLevel.EASY -> 3; StrictLevel.BALANCED -> 5; StrictLevel.STRICT -> 10
    }

    /** What the evening adds to the Megállító's wait. */
    const val EVENING_EXTRA_SECONDS = 5

    /** Evening mode runs from [fromHour] until 5 am; a negative hour means it's off. */
    /** From [fromHour] until 5:00. A start after midnight (0–4) means only those small hours. */
    fun isEvening(fromHour: Int, hour: Int): Boolean = when {
        fromHour < 0 -> false
        fromHour < 5 -> hour in fromHour until 5
        else -> hour >= fromHour || hour < 5
    }

    /** The hours the evening can start at: from 16:00 round to 3:00. */
    val EVENING_HOURS: List<Int> = (16..23).toList() + (0..3).toList()

    /** Minutes not used by the end of the day ("got back"). Overuse never carries over. */
    fun unusedMinutesAtClose(cfg: BudgetConfig, day: DayState): Int =
        remainingMinutes(cfg, day).coerceAtLeast(0)

    fun usedMinutes(day: DayState): Int = ((day.usedSeconds + 59) / 60).toInt()
}
