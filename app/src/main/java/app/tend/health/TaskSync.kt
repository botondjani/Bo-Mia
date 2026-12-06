package app.tend.health

import android.content.Context
import kotlinx.coroutines.launch
import app.tend.core.PhoneFree
import app.tend.core.TaskDef
import app.tend.core.Tasks
import app.tend.data.TendStore

/** The running "phone down" session: starting, stopping, and the plant it leaves in the garden. */
object TaskSync {

    /** The plant of a session that just ended, if one did. */
    fun sync(context: Context): app.tend.core.Plant? = checkTimer(context)?.let { TendStore(context).garden().lastOrNull() }

    fun focusSecondsLeft(store: TendStore, now: Long = System.currentTimeMillis()): Long? {
        val start = store.focusStartedAt.takeIf { it > 0 } ?: return null
        return (store.focusTask.target * 60L - (now - start) / 1000).coerceAtLeast(0)
    }

    enum class TimerResult { DONE, BROKEN }

    /** Starts a session growing [species] (planted ones only); it also finishes in the background. */
    fun startTimer(context: Context, wanted: TaskDef, species: app.tend.core.Species? = null) {
        val task = Tasks.timer(Tasks.clampTimer(wanted.target))
        val store = TendStore(context)
        if (store.focusStartedAt > 0) return
        species?.takeIf { it in store.seeds }?.let { store.focusSpecies = it }
        app.tend.data.Friends.doneFireCall(context) // phone down now: a call to the fire is answered
        store.timerBroken = ""
        store.clearCalls()
        store.focusTimerMinutes = task.target
        store.focusStartedAt = System.currentTimeMillis()
        // Who's planting right now counts as together; more are noted as friends are heard from.
        store.togetherWith = emptySet()
        noteTogether(context)
        TimerAlarm.schedule(context, store.focusStartedAt + task.target * 60_000L + 2_000L)
        TimerAlarm.showRunning(context, task, store.focusStartedAt + task.target * 60_000L)
        // Friends see it: your companion sits at their campfire until then.
        val ctx = context.applicationContext
        val until = store.focusStartedAt + task.target * 60_000L
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { app.tend.data.Friends.setFocus(ctx, until, task.id) } }
    }

    /** Given up: the session ends, and what was growing wilts (it stays in the garden). */
    fun giveUp(context: Context) {
        val store = TendStore(context)
        val start = store.focusStartedAt.takeIf { it > 0 } ?: return
        stopTimer(context)
        store.plant(app.tend.core.Plant(start, store.focusTask.target, store.focusSpecies, grown = false))
    }

    fun stopTimer(context: Context) {
        TendStore(context).focusStartedAt = 0
        TimerAlarm.cancel(context)
        TimerAlarm.hideRunning(context)
        val ctx = context.applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { app.tend.data.Friends.setFocus(ctx, null, null) } }
    }

    /**
     * While a plant grows: friends planting now (as last heard) are noted, so it counts as planted
     * together. Called when it starts and whenever friends are heard from.
     */
    fun noteTogether(context: Context) {
        val store = TendStore(context)
        if (store.focusStartedAt == 0L) return
        val names = app.tend.data.Friends.atFire(context).map { it.name }.toSet()
        if (!store.togetherWith.containsAll(names)) store.togetherWith = store.togetherWith + names
    }

    /**
     * Before a session that's due is credited: who planted alongside is heard from first (a few seconds
     * at most), so a friend who started while this phone slept still counts.
     */
    suspend fun hearFriendsIfDue(context: Context) {
        val store = TendStore(context)
        val start = store.focusStartedAt.takeIf { it > 0 } ?: return
        if (System.currentTimeMillis() < start + store.focusTask.target * 60_000L || app.tend.data.Account.user(context) == null) return
        kotlinx.coroutines.withTimeoutOrNull(6_000L) { runCatching { app.tend.data.Friends.list(context) } }
    }

    /** Credits a session that has run its course; ends a phone-free one the phone interrupted. */
    fun checkTimer(context: Context): TimerResult? {
        val store = TendStore(context)
        val start = store.focusStartedAt.takeIf { it > 0 } ?: return null
        val task = store.focusTask
        val now = System.currentTimeMillis()
        val outcome = when {
            PhoneFree.runsPhoneFree(task) -> PhoneFree.outcome(task, start, now, appUseMillis(context, start, now))
            now - start >= task.target * 60_000L -> PhoneFree.Outcome.DONE
            else -> PhoneFree.Outcome.RUNNING
        }
        return when (outcome) {
            PhoneFree.Outcome.RUNNING -> null
            PhoneFree.Outcome.DONE -> {
                stopTimer(context)
                val p = app.tend.core.Plant(start, task.target, store.focusSpecies, grown = true)
                // With a friend planting at the same time (seen while it grew, or their session as last
                // heard overlapping it): the twinflower first, so the plant stays the newest.
                val with = store.togetherWith + app.tend.data.Friends.plantedWith(context, start, now)
                if (with != store.togetherWith) store.togetherWith = with
                if (with.isNotEmpty()) store.plantTogether(p)
                store.plant(p)
                TimerResult.DONE
            }
            PhoneFree.Outcome.BROKEN -> {
                stopTimer(context)
                store.plant(app.tend.core.Plant(start, task.target, store.focusSpecies, grown = false))
                store.timerBroken = task.id
                TimerResult.BROKEN
            }
        }
    }

    /** Time in other apps (not tend, the home screen, calls or the clock) since [start]. */
    private fun appUseMillis(context: Context, start: Long, now: Long): Long {
        val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
        val events = runCatching { usm.queryEvents(start, now) }.getOrNull() ?: return 0
        val e = android.app.usage.UsageEvents.Event()
        val list = mutableListOf<PhoneFree.Event>()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            when (e.eventType) {
                android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> list += PhoneFree.Event(e.timeStamp, PhoneFree.Kind.FOREGROUND, e.packageName)
                android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> list += PhoneFree.Event(e.timeStamp, PhoneFree.Kind.BACKGROUND, e.packageName)
                android.app.usage.UsageEvents.Event.SCREEN_NON_INTERACTIVE, android.app.usage.UsageEvents.Event.KEYGUARD_SHOWN ->
                    list += PhoneFree.Event(e.timeStamp, PhoneFree.Kind.SCREEN_OFF)
            }
        }
        return PhoneFree.appUseMillis(start, now, list, app.tend.monitor.FocusApps.open(context), TendStore(context).focusCalls)
    }
}
