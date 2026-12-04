package app.tend.core

/** How a timed session runs: a plain timer, or one that ends (the plant wilts) if the phone is used. */
enum class Verification(val label: String) {
    FOCUS_TIMER(tr("timer", "időzítő")), PHONE_FREE(tr("phone-free", "telefonmentes"));

    /** Started with a button and runs for [TaskDef.target] minutes. */
    val timed get() = true
}

data class TaskDef(
    val id: String,
    val title: String,
    val subtitle: String,
    val verification: Verification,
    /** The session's length in minutes. */
    val target: Int,
    /** Key into tend's icon set (ui/TendIcons). */
    val icon: String,
)

object Tasks {
    const val TIMER_ID = "timer"

    /** "Phone down": a plant grows while every app waits; using the phone for more than a few seconds wilts it. */
    fun timer(minutes: Int) = TaskDef(TIMER_ID, tr("Phone down", "Telefon le"), tr("Phone down · $minutes min", "Telefon le · $minutes perc"), Verification.PHONE_FREE, minutes, "sparkle")

    const val TIMER_MIN = 15
    const val TIMER_MAX = 120
    const val TIMER_STEP = 5

    /** A plain timer's length: 15 to 120 minutes, in steps of 5. */
    fun clampTimer(minutes: Int): Int = ((minutes.coerceIn(TIMER_MIN, TIMER_MAX) + TIMER_STEP / 2) / TIMER_STEP * TIMER_STEP).coerceIn(TIMER_MIN, TIMER_MAX)
}
