package app.tend.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.ZoneId

/** The phone's whole screen time (every app but the home screen), as Android's own events tell it. */
object ScreenTime {
    /** Minutes on [date] (up to now for today), of every app or only [pkg]; null without usage access. */
    fun minutes(context: Context, date: LocalDate, pkg: String? = null): Int? = runCatching {
        val zone = ZoneId.systemDefault()
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = minOf(System.currentTimeMillis(), date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, to)
        val e = UsageEvents.Event()
        var cur: String? = null
        var start = 0L
        var total = 0L
        var seen = false
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            seen = true
            @Suppress("DEPRECATION")
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    if (cur != null) total += e.timeStamp - start
                    cur = e.packageName.takeIf { it != home && (pkg == null || it == pkg) }; start = e.timeStamp
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> if (e.packageName == cur) { total += e.timeStamp - start; cur = null }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> { if (cur != null) total += e.timeStamp - start; cur = null }
            }
        }
        if (cur != null) total += to - start
        // No events at all: no usage access (a phone in use always has some).
        if (seen) (total / 60_000).toInt() else null
    }.getOrNull()

    /**
     * Screen time by day from [from] to today: past days from the kept log, the rest (and any of the last
     * week not kept yet) from Android, which are then kept. Empty without usage access.
     */
    fun days(context: Context, from: LocalDate): Map<LocalDate, Int> {
        val store = app.tend.data.TendStore(context)
        val kept = store.screenLog()
        val today = LocalDate.now()
        val fresh = mutableMapOf<LocalDate, Int>()
        var d = maxOf(from, today.minusDays(7))
        while (!d.isAfter(today)) {
            if (d !in kept || d == today) minutes(context, d)?.let { fresh[d] = it }
            d = d.plusDays(1)
        }
        store.logScreen(fresh.filterKeys { it < today })
        return (kept + fresh).filterKeys { !it.isBefore(from) }
    }
}
