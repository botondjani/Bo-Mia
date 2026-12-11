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
import app.tend.data.TendStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** The weekly overview on Sunday evening: the phone down, what grew, the phone a day, against last week. Opens the overview. */
object WeeklyLetter {
    private const val CHANNEL = "weekly"
    const val OPEN_WEEK = "week"

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context)
        alarms.cancel(pi)
        if (!TendStore(context).weeklyLetter) return
        var at = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(18, 30)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusWeeks(1)
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), 20 * 60_000L, pi)
    }

    /** The week in a sentence or two, against the last: the phone down, what grew, the phone a day. */
    fun text(store: TendStore, context: Context): Pair<String, String> {
        val today = LocalDate.now()
        val p = app.tend.core.Period.WEEK
        val screen = app.tend.monitor.ScreenTime.days(context, today.minusWeeks(2))
        val apps = store.daySummaries().associate { it.date to it.usedMinutes }
        val cur = app.tend.core.PeriodStats.of(p.range(today), store.garden(), screen, apps, today)
        val prev = app.tend.core.PeriodStats.of(p.range(today.minusWeeks(1)), store.garden(), screen, apps, today)
        val h = app.tend.core.InsightsOf::hours
        val title = tr("Your week is ready", "Kész a heti összesítőd")
        val body = buildString {
            append(if (cur.grown > 0) tr("${cur.grown} plants grew, ${h(cur.phoneDown)} with the phone down", "${cur.grown} növény nőtt ki, ${h(cur.phoneDown)} telefon nélkül") else tr("Nothing grew this week", "A héten nem nőtt semmi"))
            if (prev.phoneDown > 0) append(tr(" (last week ${h(prev.phoneDown)})", " (múlt héten ${h(prev.phoneDown)})"))
            append(".")
            // What the Megállító did: how often the app then stayed closed.
            app.tend.core.PauseEffect.of(store.answers(), p.range(today)).takeIf { it.share != null }?.let { e ->
                append(tr(" After the pause you left the app ${e.kept} of ${e.kept + e.opened} times.", " A Megállító után ${app.tend.core.HuNum.ból(e.kept + e.opened)} ${app.tend.core.HuNum.szor(e.kept)} nem nyitottad meg az appot."))
            }
            cur.screenPerDay?.let { append(tr(" On the phone ${h(it)} a day.", " Telefonon naponta ${h(it)}.")) }
            // The goal, said by Bo: under it, a well done; over it, how far, kindly.
            val goal = store.screenGoal
            cur.screenPerDay?.takeIf { goal > 0 }?.let { avg ->
                append(
                    if (avg <= goal) tr(" Under your goal of ${h(goal)}. Well done!", " A célod (${h(goal)}) alatt maradtál. Szép munka!")
                    else tr(" ${h(avg - goal)} a day over your goal. Next week!", " Napi ${h(avg - goal)}-cel a cél fölött. Jövő héten menni fog!"),
                )
            }
        }
        return title to body
    }

    internal fun post(context: Context) {
        val store = TendStore(context)
        if (!store.weeklyLetter || !store.onboarded || !RecapReminder.canNotify(context)) return
        val (title, body) = text(store, context)
        store.countNote()
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Weekly overview", "Heti összesítés"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 7,
            Intent(context, MainActivity::class.java).putExtra(RecapReminder.EXTRA_OPEN, OPEN_WEEK)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            8,
            Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title).setContentText(body)
                // The week's island as the picture, the sentence under it.
                .setStyle(weekPicture(context, store)?.let { Notification.BigPictureStyle().bigPicture(it).setSummaryText(body) } ?: Notification.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
    }

    /** The week's island on a soft background, 2:1; null when nothing grew. */
    private fun weekPicture(context: Context, store: TendStore): android.graphics.Bitmap? = runCatching {
        val today = LocalDate.now()
        val r = app.tend.core.Period.WEEK.range(today)
        val plants = app.tend.core.Garden.between(store.garden(), r.start, r.endInclusive)
        if (plants.none { it.grown }) return null
        val island = app.tend.ui.gardenBitmap(context, plants, today, 380)
        android.graphics.Bitmap.createBitmap(760, 380, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
            val c = android.graphics.Canvas(b)
            c.drawRect(0f, 0f, 760f, 380f, android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, 380f, 0xFFE3F1F8.toInt(), 0xFFE9F4E1.toInt(), android.graphics.Shader.TileMode.CLAMP) })
            c.drawBitmap(island, (760 - island.width) / 2f, (380 - island.height) / 2f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
    }.getOrNull()

    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(
        context, 9, Intent(context, WeeklyLetterReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class WeeklyLetterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WeeklyLetter.post(context)
        WeeklyLetter.schedule(context)
    }
}
