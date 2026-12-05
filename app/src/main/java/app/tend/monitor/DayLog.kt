package app.tend.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * What the phone was used for, app by app and when, for a day's breakdown in the stats. Android keeps
 * these details only for about a week, so tend keeps each finished day itself, for [KEEP_DAYS] days,
 * on the phone only: never sent anywhere, never in the backup (it says which apps are used).
 */
object DayLog {
    const val KEEP_DAYS = 31

    /** One stretch in one app. */
    data class Use(val pkg: String, val start: Long, val end: Long) {
        val millis: Long get() = end - start
    }

    private fun dir(c: Context) = File(c.filesDir, "daylog").apply { mkdirs() }
    private fun file(c: Context, date: LocalDate) = File(dir(c), "$date.csv")

    /**
     * The day's stretches in apps, in order: kept ones for a past day, else Android's (and then kept).
     * Empty when nothing is known (no usage access, or too long ago).
     */
    fun uses(c: Context, date: LocalDate): List<Use> {
        val today = LocalDate.now()
        val f = file(c, date)
        if (date < today && f.exists()) return read(f)
        val fresh = fromAndroid(c, date)
        if (date < today && fresh.isNotEmpty()) write(f, fresh)
        return fresh
    }

    /** Keeps the last week's finished days (before Android forgets them) and drops what's past [KEEP_DAYS]. */
    fun keep(c: Context) = runCatching {
        val today = LocalDate.now()
        for (n in 1L..7L) { val d = today.minusDays(n); if (!file(c, d).exists()) fromAndroid(c, d).takeIf { it.isNotEmpty() }?.let { write(file(c, d), it) } }
        val oldest = today.minusDays(KEEP_DAYS.toLong())
        dir(c).listFiles()?.forEach { f -> runCatching { LocalDate.parse(f.nameWithoutExtension) }.getOrNull()?.let { if (it < oldest) f.delete() } }
    }

    private fun read(f: File): List<Use> = f.readLines().mapNotNull { l ->
        l.split(',').takeIf { it.size == 3 }?.let { (p, s, e) -> runCatching { Use(p, s.toLong(), e.toLong()) }.getOrNull() }
    }

    private fun write(f: File, uses: List<Use>) = f.writeText(uses.joinToString("") { "${it.pkg},${it.start},${it.end}\n" })

    /** The day from Android's events: each app in front, until another came, the screen went off, or the home screen. */
    fun fromAndroid(c: Context, date: LocalDate): List<Use> = runCatching {
        val zone = ZoneId.systemDefault()
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = minOf(System.currentTimeMillis(), date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        val home = c.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        val events = c.getSystemService(UsageStatsManager::class.java).queryEvents(from, to)
        val e = UsageEvents.Event()
        val out = mutableListOf<Use>()
        var cur: String? = null
        var start = 0L
        fun close(at: Long) { cur?.let { if (at > start) out += Use(it, start, at) }; cur = null }
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> if (e.packageName != cur) { close(e.timeStamp); if (e.packageName != home) { cur = e.packageName; start = e.timeStamp } }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> if (e.packageName == cur) close(e.timeStamp)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> close(e.timeStamp)
            }
        }
        close(to)
        merge(out)
    }.getOrDefault(emptyList())

    /** The same app again within a minute is one stretch (a notification glanced at, a quick switch). */
    internal fun merge(uses: List<Use>): List<Use> {
        val out = mutableListOf<Use>()
        for (u in uses.sortedBy { it.start }) {
            val last = out.lastOrNull()
            if (last != null && last.pkg == u.pkg && u.start - last.end < 60_000L) out[out.lastIndex] = last.copy(end = maxOf(last.end, u.end))
            else out += u
        }
        return out
    }
}
