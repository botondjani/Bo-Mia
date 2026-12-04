package app.tend.reminder

import app.tend.core.tr

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tend.MainActivity
import app.tend.R
import app.tend.core.Budget
import app.tend.data.TendStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * tend's notifications, in one place. Few and useful, one level for everyone:
 * - the plant you started: when it has grown (or wilted) — always, you asked for it;
 * - an invite to the garden late afternoon, only on a day nothing has grown yet, with a button that
 *   puts the phone down there and then; on the first day of a special time it says what's new;
 *   after two days away, a hello instead;
 * - a heads-up once a day at 10 minutes left;
 * - the weekly overview on Sunday evening;
 * - friends calling you to the fire.
 * At most [DAILY_CAP] a day besides the ones you started; never at night; each kind once a day.
 */
object Notes {
    const val DAILY_CAP = 3
    /** When the invite comes: late afternoon, before the evening. */
    const val INVITE_HOUR = 17

    enum class Kind(val channel: String, val channelName: String, val importance: Int, val notificationId: Int) {
        /** Late afternoon, nothing grown yet today: an invite, with "Start" right in it. */
        INVITE("garden", tr("The garden", "A kert"), NotificationManager.IMPORTANCE_DEFAULT, 10),
        /** Once a day when 10 minutes are left. */
        LOW_MINUTES("nudges", tr("Minutes running out", "Fogyó percek"), NotificationManager.IMPORTANCE_DEFAULT, 11),
        /** Instead of the invite after two days without opening tend. */
        MISSED("garden", tr("The garden", "A kert"), NotificationManager.IMPORTANCE_DEFAULT, 12),
    }

    /** Called by every kind of note (also the weekly overview) to keep the daily cap. */
    fun underCap(store: TendStore) = store.notesSentToday() < DAILY_CAP

    private fun quietNow(store: TendStore): Boolean {
        val hour = LocalTime.now().hour
        // Quiet before 8 and once the evening is under way.
        return hour < 8 || (app.tend.core.Budget.isEvening(store.eveningFrom, hour) && hour != store.eveningFrom)
    }

    private fun enabled(store: TendStore, kind: Kind) = when (kind) {
        Kind.INVITE, Kind.MISSED -> store.notesMorning
        Kind.LOW_MINUTES -> store.notesNudges
    }

    /** Posts [kind] if the rules allow it; true when it went out. [start] adds a "Start" button for [startMinutes]. */
    fun post(context: Context, kind: Kind, title: String, text: String, startMinutes: Int? = null): Boolean {
        val store = TendStore(context)
        if (!store.onboarded || !RecapReminder.canNotify(context) || !enabled(store, kind)) return false
        if (quietNow(store) || !underCap(store)) return false
        val today = LocalDate.now().toString()
        if (store.noteSentOn(kind.name) == today) return false
        store.markNoteSent(kind.name, today)
        store.countNote()

        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(kind.channel, kind.channelName, kind.importance))
        val open = PendingIntent.getActivity(
            context, 20 + kind.ordinal,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = Notification.Builder(context, kind.channel).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true)
        startMinutes?.let { m ->
            val start = PendingIntent.getBroadcast(context, 30, Intent(context, PlantNowReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            b.addAction(Notification.Action.Builder(null, tr("Start · ${app.tend.core.Tasks.clampTimer(m)} min", "Indítás · ${app.tend.core.Tasks.clampTimer(m)} perc"), start).build())
        }
        nm.notify(kind.notificationId, b.build())
        return true
    }

    /** From the monitor while a paused app is in use: once a day when 10 minutes or fewer are left. */
    fun checkLowMinutes(context: Context) {
        val store = TendStore(context)
        val remaining = Budget.remainingMinutes(store.config, store.today())
        if (remaining !in 1..10 || store.noteSentOn(Kind.LOW_MINUTES.name) == LocalDate.now().toString()) return
        post(
            context, Kind.LOW_MINUTES, tr("$remaining minutes left today", "Ma még $remaining perced van"),
            tr("Make them count. Or put the phone down, and let something grow.", "Használd ki jól. Vagy tedd le a telefont, és hadd nőjön valami."),
        )
    }

    /** The late-afternoon note: a hello after two quiet days, else an invite on a day nothing has grown yet. */
    fun invite(context: Context) {
        val store = TendStore(context)
        val name = store.avatar.displayName
        val away = System.currentTimeMillis() - store.lastOpenedAt > 2 * 24 * 3_600_000L && store.lastOpenedAt > 0
        if (away) {
            post(context, Kind.MISSED, tr("$name misses you", "Hiányzol: $name vár"), tr("Your garden is waiting. One small plant today is enough.", "A kerted vár. Ma egyetlen kis növény is elég."), store.focusTimerMinutes)
            return
        }
        val today = LocalDate.now()
        if (store.focusStartedAt > 0 || store.isPaused || store.garden().any { it.grown && it.date() == today }) return
        val minutes = store.focusTimerMinutes
        val bloom = app.tend.core.Bloom.of(minutes)
        val special = app.tend.core.SpecialTime.on(today)?.takeIf { !it.on(today.minusDays(1)) }
        val (title, text) = if (special != null) tr("${special.title} is here", "Itt van: ${special.title}") to (special.line + tr(" New things in the shop.", " Új dolgok a boltban."))
        else tr("Nothing has grown today yet", "Ma még nem nőtt semmi") to tr("Put the phone down for $minutes minutes, and ${store.focusSpecies.the} grows: ${bloom.title.lowercase()}, +${bloom.coins} coins.", "Tedd le $minutes percre, és nő ${store.focusSpecies.the}: ${bloom.title.lowercase()}, +${bloom.coins} érme.")
        post(context, Kind.INVITE, title, text, minutes)
    }
}

/** "Start" in a notification: the phone goes down there and then, with the last length and seed. */
class PlantNowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = TendStore(context)
        context.getSystemService(NotificationManager::class.java).cancel(Notes.Kind.INVITE.notificationId)
        context.getSystemService(NotificationManager::class.java).cancel(Notes.Kind.MISSED.notificationId)
        app.tend.health.TaskSync.startTimer(context, app.tend.core.Tasks.timer(store.focusTimerMinutes))
    }
}

/** Schedules the late-afternoon note (inexact, no exact-alarm permission needed). */
object MorningNote {
    private const val WINDOW_MS = 20 * 60_000L

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, 7, Intent(context, MorningNoteReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        alarms.cancel(pi)
        var at = LocalDate.now().atTime(Notes.INVITE_HOUR, 30)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), WINDOW_MS, pi)
    }
}

class MorningNoteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notes.invite(context)
        MorningNote.schedule(context)
    }
}
