package app.tend.core

/** How acorns are earned and spent. Never by budget size: the same day is worth the same with any budget. */
object Acorns {
    const val PER_NOT_NOW = 1
    const val NOT_NOW_CAP = 5
    const val WITHIN_BUDGET = 5
    const val BELOW_NORMAL_CAP = 10
    /** Out of minutes, once a day: five minutes now, not counted, for this many acorns. */
    const val BORROW = 20
    const val BORROW_MINUTES = 5

    fun forNotNows(count: Int): Int = (count * PER_NOT_NOW).coerceIn(0, NOT_NOW_CAP)

    /**
     * At day close: +5 for staying within the day's budget, and +1 per 20 minutes below your own
     * normal (null while it isn't known yet).
     */
    fun atDayClose(usedMinutes: Int, availableMinutes: Int, normalMinutes: Int?): Int {
        val within = if (usedMinutes <= availableMinutes) WITHIN_BUDGET else 0
        val below = normalMinutes?.let { ((it - usedMinutes) / 20).coerceIn(0, BELOW_NORMAL_CAP) } ?: 0
        return within + below
    }

    /** Your normal from days with tend, when nothing from before is known: needs a week. */
    fun normalFrom(usedMinutesPerDay: List<Int>): Int? =
        usedMinutesPerDay.takeIf { it.size >= 7 }?.take(7)?.average()?.toInt()
}
