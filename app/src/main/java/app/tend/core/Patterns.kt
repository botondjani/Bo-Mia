package app.tend.core

import java.time.LocalDate
import java.time.LocalDateTime

/** A logged answer: "looking_for" from the pause screen or "worth_it" after a session. */
data class Answer(val time: LocalDateTime, val kind: String, val pkg: String, val answer: String)

/** One day, as it was closed (or today, so far). */
data class DaySummary(
    val date: LocalDate,
    val usedMinutes: Int,
    val unusedMinutes: Int,
    val tasksDone: Int,
    /** Ids of the tasks done that day (empty for days logged before this was kept). */
    val done: Set<String> = emptySet(),
    /** A day on a break: no limits, so its minutes say nothing. */
    val paused: Boolean = false,
)

enum class DayPart(val label: String) {
    MORNING(tr("Morning", "Reggel")), AFTERNOON(tr("Afternoon", "Délután")), EVENING(tr("Evening", "Este")), LATE(tr("Late night", "Késő éjjel"));

    companion object {
        fun of(hour: Int) = when (hour) {
            in 5..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..21 -> EVENING
            else -> LATE
        }
    }
}

data class WorthSplit(val yes: Int = 0, val kindOf: Int = 0, val not: Int = 0) {
    val total get() = yes + kindOf + not
    val notShare get() = if (total == 0) 0f else not.toFloat() / total

    fun add(answer: String) = when (answer) {
        "Yes" -> copy(yes = yes + 1)
        "Kind of" -> copy(kindOf = kindOf + 1)
        else -> copy(not = not + 1)
    }
}

data class WeeklyPatterns(
    /** The last 7 days, oldest first. */
    val days: List<DaySummary>,
    val gotBackMinutes: Int,
    val byDayPart: Map<DayPart, WorthSplit>,
    /** Package to split, most-answered first, at most [Patterns.TOP_APPS]. */
    val byApp: List<Pair<String, WorthSplit>>,
    val lookingFor: Map<String, Int>,
    /** One honest sentence about when scrolling felt worth it least (or most), if the data says so. */
    val insight: String?,
    /** Pause pop-ups this week, and how many ended without opening the app. */
    val pauses: Int = 0,
    val letGo: Int = 0,
)

object Patterns {
    const val TOP_APPS = 3
    private const val MIN_ANSWERS = 3

    fun week(today: LocalDate, days: List<DaySummary>, answers: List<Answer>): WeeklyPatterns {
        val from = today.minusDays(6)
        val week = days.filter { !it.date.isBefore(from) && !it.date.isAfter(today) }.sortedBy { it.date }
        val recent = answers.filter { !it.time.toLocalDate().isBefore(from) }
        val worth = recent.filter { it.kind == "worth_it" }

        val byPart = DayPart.entries.associateWith { part ->
            worth.filter { DayPart.of(it.time.hour) == part }.fold(WorthSplit()) { s, a -> s.add(a.answer) }
        }
        val byApp = worth.groupBy { it.pkg }
            .map { (pkg, list) -> pkg to list.fold(WorthSplit()) { s, a -> s.add(a.answer) } }
            .sortedByDescending { it.second.total }
            .take(TOP_APPS)
        val lookingFor = recent.filter { it.kind == "looking_for" }.groupingBy { it.answer }.eachCount()

        val pauses = recent.filter { it.kind == "pause" }
        return WeeklyPatterns(
            week, week.sumOf { it.unusedMinutes }, byPart, byApp, lookingFor, insight(byPart),
            pauses = pauses.size, letGo = pauses.count { !it.answer.startsWith("open") }, // "open", "open_5", "open_15"
        )
    }

    private fun insight(byPart: Map<DayPart, WorthSplit>): String? {
        val enough = byPart.filterValues { it.total >= MIN_ANSWERS }
        val worst = enough.maxByOrNull { it.value.notShare }
        if (worst != null && worst.value.notShare >= 0.5f) {
            val (part, s) = worst
            return tr("${part.label} scrolls felt worth it least: ${s.not} of ${s.total} were \"not really\".", "${part.label}: ekkor érte meg legkevésbé a görgetés, ${s.total} alkalomból ${s.not} „nem igazán” volt.")
        }
        val best = enough.minByOrNull { it.value.notShare }
        if (best != null && best.value.notShare <= 0.25f) {
            return tr("${best.key.label} scrolls mostly felt worth it. Nice balance.", "${best.key.label}: ekkor többnyire megérte a görgetés. Szép egyensúly.")
        }
        return null
    }
}

/**
 * The last 7 days (oldest first, today last; null where nothing was logged), and the average use
 * of the 6 closed days against the 7 before (today is still going, so it isn't averaged).
 */
data class WeekView(val days: List<DaySummary?>, val average: Int?, val before: Int?)

object WeekOverview {
    fun of(days: List<DaySummary>, today: LocalDate): WeekView {
        val by = days.filterNot { it.paused }.associateBy { it.date }
        fun span(from: Int, to: Int) = (from downTo to).map { by[today.minusDays(it.toLong())] }
        fun avg(list: List<DaySummary?>) = list.filterNotNull().takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { it.usedMinutes } / l.size }
        val week = span(6, 0)
        return WeekView(week, avg(week.dropLast(1)), avg(span(13, 7)))
    }
}

/**
 * What the Megállító did in a stretch: how often it stopped an app, and how often that app then wasn't
 * opened ("Not now", left for the home screen, or something else instead) or was.
 */
data class PauseEffect(val shown: Int, val kept: Int, val opened: Int) {
    /** Kept away, as a share of the pauses that ended either way (null: none). */
    val share: Int? get() = (kept + opened).takeIf { it > 0 }?.let { kept * 100 / it }

    companion object {
        fun of(answers: List<Answer>, range: ClosedRange<java.time.LocalDate>): PauseEffect {
            val week = answers.filter { it.kind == "pause" && it.time.toLocalDate() in range }
            val opened = week.count { it.answer.startsWith("open") }
            val kept = week.count { it.answer == "not_now" || it.answer == "left" || it.answer == "instead" }
            return PauseEffect(week.size, kept, opened)
        }
    }
}

/** Hungarian suffixes after a number, by how the number is said: "12-ből", "3-ból"; "9-szer", "5-ször", "3-szor". */
object HuNum {
    /** 0 back (a, o, u), 1 front (e, i), 2 front rounded (ö, ü): the last word's vowels. */
    private fun harmony(n: Int): Int {
        if (n == 0) return 1
        if (n % 1000 == 0) return 1 // ezer
        if (n % 100 == 0) return 0 // száz
        if (n % 10 == 0) return when ((n / 10) % 10) { 2, 3, 6, 8 -> 0; else -> 1 } // húsz, harminc, hatvan, nyolcvan; tíz, negyven, ötven…
        return when (n % 10) { 3, 6, 8 -> 0; 5 -> 2; else -> 1 } // három, hat, nyolc; öt; egy, kettő, négy, hét, kilenc
    }
    /** "12-ből" / "3-ból". */
    fun ból(n: Int) = "$n-" + if (harmony(n) == 0) "ból" else "ből"
    /** "9-szer" / "3-szor" / "5-ször". */
    fun szor(n: Int) = "$n-" + when (harmony(n)) { 0 -> "szor"; 2 -> "ször"; else -> "szer" }
}
