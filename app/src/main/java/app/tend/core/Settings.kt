package app.tend.core

/**
 * The settings as they're organised from now on (see the plan): how strict tend is, what the
 * evening does, what each picked app does when opened and how much the companion says. Each is one choice instead of several switches that touched the same thing.
 */
enum class StrictLevel { EASY, BALANCED, STRICT }

/** After the evening starts: nothing different, or the night rest (the apps closed). SLOW is an old saved value, read as OFF. */
enum class EveningMode { OFF, SLOW, LOCK }

/** What opening a picked app does: the Megállító, only counting its time, or closing only Reels and Shorts. */
enum class AppMode { STOP, COUNT, SHORTS }

/** How much the companion says in notifications. */
enum class NotesLevel { QUIET, NORMAL, CHATTY }

/** The new settings, taken over once from the switches the earlier versions had. */
data class NewSettings(
    val strict: StrictLevel,
    val evening: EveningMode,
    val notes: NotesLevel,
    /** Picked apps whose Megállító was turned off: they only count their time now. */
    val countOnly: Set<String>,
)

object SettingsMove {
    /**
     * From the old switches: strict mode on → Strict, else Balanced; the bedtime lock on → the
     * night rest, else nothing; every note turned off
     * → quiet, else normal; an app with its Megállító turned off → it only counts.
     */
    fun from(
        strict: Boolean, bedtimeLock: Boolean,
        morning: Boolean, nudges: Boolean, recap: Boolean, letter: Boolean,
        pauseOff: Set<String>,
    ) = NewSettings(
        strict = if (strict) StrictLevel.STRICT else StrictLevel.BALANCED,
        evening = if (bedtimeLock) EveningMode.LOCK else EveningMode.OFF,
        notes = if (!morning && !nudges && !recap && !letter) NotesLevel.QUIET else NotesLevel.NORMAL,
        countOnly = pauseOff,
    )
}
