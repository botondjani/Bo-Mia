package app.tend.core

/**
 * Bo's states: a mirror of the day, never a punishment, and never glum. TIRED is Bo resting with a
 * book (the minutes are low or gone); SCROLLING is Bo holding up a seedling ("plant something instead?").
 */
enum class Mood { HAPPY, TIRED, SCROLLING, OUTSIDE, /** Asleep after "Good night": eyes closed, a smile, z z. */ SLEEPING, /** The evening: heavy lids, still smiling. */ SLEEPY }

/** The companion: Bo. */
enum class Avatar(val displayName: String) { BO("Bo") }

object Moods {
    const val LOW_BUDGET_MINUTES = 10

    /** Mood for home screen and widget: always content (few minutes left shows as [low], an hourglass). */
    @Suppress("UNUSED_PARAMETER")
    fun of(cfg: BudgetConfig, day: DayState): Mood = Mood.HAPPY

    /** Few minutes left today: Bo holds an hourglass with little sand left (not a book, as before). */
    fun low(cfg: BudgetConfig, day: DayState): Boolean = Budget.remainingMinutes(cfg, day) < LOW_BUDGET_MINUTES

    /** In the evening a content companion is sleepy instead (the widget and home say so). */
    fun atNight(mood: Mood, night: Boolean): Mood =
        if (night && (mood == Mood.HAPPY || mood == Mood.OUTSIDE)) Mood.SLEEPY else mood

    /** A two-word status for the widget: "Bo is happy". */
    fun status(name: String, mood: Mood): String = when (mood) {
        Mood.HAPPY -> tr("$name is happy", "$name jókedvű")
        Mood.TIRED -> tr("$name is reading", "$name olvas")
        Mood.SCROLLING -> tr("$name would plant", "$name ültetne")
        Mood.OUTSIDE -> tr("$name is glowing", "$name ragyog")
        Mood.SLEEPING -> tr("$name is asleep", "$name alszik")
        Mood.SLEEPY -> tr("$name is sleepy", "$name álmos")
    }

    /** Companion line for home: what today's minutes mean, never shaming. */
    fun line(cfg: BudgetConfig, day: DayState, welcomeBack: Boolean = false, canClose: Boolean = true, unlockable: Int = 0): String {
        val left = Budget.remainingMinutes(cfg, day)
        return when {
            welcomeBack -> tr("Welcome back! I missed you. Let's start small today.", "Jó újra látni! Hiányoztál. Kezdjük ma valami kicsivel.")
            // More opens with the phone down: said so, not "until tomorrow".
            left <= 0 && unlockable > 0 -> tr("What's open is used up. Put the phone down: a plant that grows opens more (up to $unlockable today).", "Elfogyott, ami nyitva volt. Tedd le a telefont: a kinőtt növény újabb perceket nyit (ma még $unlockable).")
            left <= 0 && canClose -> tr("Out of minutes: your apps rest until tomorrow. Put the phone down with me?", "Elfogytak a percek: az appjaid holnapig pihennek. Leteszed velem a telefont?")
            left <= 0 -> tr("Out of minutes for today. Put the phone down with me?", "Mára elfogytak a percek. Leteszed velem a telefont?")
            left < LOW_BUDGET_MINUTES -> tr("Only $left minutes left. Let's keep them for something good.", "Már csak $left perc maradt. Tartsuk meg valami jóra.")
            else -> tr("$left minutes for today. Shall we put the phone down for a while?", "$left perced van mára. Letegyük egy kicsit a telefont?")
        }
    }
}
