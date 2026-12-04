package app.tend.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** The stretch of time the overview shows: a week (the main one), a month or a year. */
enum class Period { WEEK, MONTH, YEAR;

    /** The period holding [day]: Monday to Sunday, the 1st to the last, January to December. */
    fun range(day: LocalDate): ClosedRange<LocalDate> = when (this) {
        WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it..it.plusDays(6) }
        MONTH -> day.withDayOfMonth(1).let { it..it.plusMonths(1).minusDays(1) }
        YEAR -> day.withDayOfYear(1).let { it..it.plusYears(1).minusDays(1) }
    }

    /** The same period [n] steps before (negative) or after. */
    fun shift(day: LocalDate, n: Long): LocalDate = when (this) { WEEK -> day.plusWeeks(n); MONTH -> day.plusMonths(n); YEAR -> day.plusYears(n) }

    /** The bars of a chart: days for a week or month, months for a year; each a range of days. */
    fun buckets(day: LocalDate): List<ClosedRange<LocalDate>> {
        val r = range(day)
        return if (this == YEAR) (0L until 12L).map { m -> r.start.plusMonths(m).let { it..it.plusMonths(1).minusDays(1) } }
        else generateSequence(r.start) { it.plusDays(1) }.takeWhile { it <= r.endInclusive }.map { it..it }.toList()
    }
}

/** One period in numbers: what grew, how long the phone was down, and the time on the phone. */
data class PeriodStats(
    val grown: Int,
    val wilted: Int,
    /** Minutes of phone down that grew a plant. */
    val phoneDown: Int,
    /** The whole phone's screen time and the picked apps' time, summed over the days known (null: none known). */
    val screen: Int?,
    val apps: Int?,
    /** How many days had screen time known, for a daily average. */
    val screenDays: Int,
    val appDays: Int,
) {
    val screenPerDay: Int? get() = screen?.let { it / screenDays.coerceAtLeast(1) }
    val appsPerDay: Int? get() = apps?.let { it / appDays.coerceAtLeast(1) }

    companion object {
        /**
         * The numbers for [range], up to [today]: [plants] from the garden, [screen] and [apps] as minutes by day
         * (days missing from them are left out of the sums and the averages).
         */
        fun of(range: ClosedRange<LocalDate>, plants: List<Plant>, screen: Map<LocalDate, Int>, apps: Map<LocalDate, Int>, today: LocalDate): PeriodStats {
            val inRange = Garden.between(plants, range.start, range.endInclusive)
            val s = Garden.summary(inRange)
            val days = generateSequence(range.start) { it.plusDays(1) }.takeWhile { it <= range.endInclusive && it <= today }.toList()
            val sd = days.mapNotNull { screen[it] }
            val ad = days.mapNotNull { apps[it] }
            return PeriodStats(s.grown, s.wilted, s.minutes, sd.takeIf { it.isNotEmpty() }?.sum(), ad.takeIf { it.isNotEmpty() }?.sum(), sd.size, ad.size)
        }
    }
}
