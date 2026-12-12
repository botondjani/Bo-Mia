package app.tend.widget

import app.tend.core.tr

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.tend.MainActivity
import app.tend.R
import app.tend.core.Budget
import app.tend.core.Moods
import app.tend.data.TendStore
import app.tend.ui.CharacterPainter
import app.tend.health.TaskSync

/** 2x2: today's island, today in a line (or what's growing now), and Plant. */
class TendWidgetGarden : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context, force = true)
}

/** 2x1: Bo, the minutes left and today in a line (or what's growing), and Plant. */
class TendWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context, force = true)
}

/** 1x1: just Bo, in today's mood; a tap opens tend. */
class TendWidgetFace : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context, force = true)
}

object Widgets {
    /** What the widgets showed last; the store changes every second, the widgets only when this does. */
    @Volatile private var lastShown: String? = null

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * Redraws the widgets when what they show has changed. Called on every store write, from any
     * thread: the drawing itself always happens on the main thread (the painters share their
     * brushes with the app's own screens), and a widget that can't be drawn never takes the app down.
     */
    fun refresh(context: Context, force: Boolean = false) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            val app = context.applicationContext
            main.post { refresh(app, force) }
            return
        }
        runCatching { draw(context, force) }.onFailure { android.util.Log.w("tend", "Widgets not redrawn", it) }
    }

    private fun draw(context: Context, force: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = { cls: Class<*> -> manager.getAppWidgetIds(ComponentName(context, cls)) }
        val wide = ids(TendWidget::class.java)
        val face = ids(TendWidgetFace::class.java)
        val garden = ids(TendWidgetGarden::class.java)
        if (wide.isEmpty() && face.isEmpty() && garden.isEmpty()) return

        // Cheap things only before the "has anything changed?" check: this runs on every store write.
        val store = TendStore(context)
        val cfg = store.config
        val day = store.today()
        val remaining = Budget.remainingMinutes(cfg, day).coerceAtLeast(0)
        val night = Budget.isEvening(store.eveningFrom, java.time.LocalTime.now().hour)
        val mood = Moods.atNight(Moods.of(cfg, day), night)
        // Few minutes left: Bo holds an hourglass.
        val low = Moods.low(cfg, day)
        // Phone down now: minutes to go (redrawn each minute the store is written).
        val growing = TaskSync.focusSecondsLeft(store, System.currentTimeMillis())?.takeIf { it > 0 }?.let { ((it + 59) / 60).toInt() }
        val today = java.time.LocalDate.now()
        val plants = app.tend.core.Garden.between(store.garden(), today, today)
        val shown = listOf(store.avatar, mood, low, remaining, night, store.worn, growing, plants.size, plants.lastOrNull()?.start, today, store.focusSpecies).joinToString("|")
        if (!force && shown == lastShown) return
        lastShown = shown

        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        // Plant: tend, with the quick picker (what, and how long). Never a timer started unseen.
        val plant = PendingIntent.getActivity(context, 31, app.tend.reminder.RecapReminder.plantIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val species = store.focusSpecies
        val s = app.tend.core.Garden.summary(plants)
        val todayLine = when {
            growing != null -> tr("${species.title} growing · $growing min", "Nő: ${species.title.lowercase()} · még $growing p")
            plants.isEmpty() -> tr("Nothing planted yet today", "Ma még nincs növény")
            else -> tr("Today: ${s.grown} plant${if (s.grown == 1) "" else "s"}", "Ma: ${s.grown} növény")
        }
        val text = if (night) NIGHT_TEXT else DAY_TEXT
        val muted = if (night) NIGHT_MUTED else DAY_MUTED
        val bg = if (night) R.drawable.widget_bg_night else R.drawable.widget_bg

        if (wide.isNotEmpty()) manager.updateAppWidget(wide, RemoteViews(context.packageName, R.layout.widget).apply {
            setImageViewBitmap(R.id.face, CharacterPainter.bitmap(store.avatar, if (growing != null) app.tend.core.Mood.HAPPY else mood, 160, store.wornAccessories, if (growing == null && low) app.tend.ui.Prop.HOURGLASS else app.tend.ui.Prop.NONE))
            // Narrow: two short lines. "45 min / left today", or while it grows, "12 min / and it's grown".
            setTextViewText(R.id.minutes, "${growing ?: remaining}")
            setTextViewText(R.id.caption, tr("min", "perc"))
            setTextViewText(R.id.status, if (growing != null) tr("and it's grown", "és kinő") else tr("left today", "maradt ma"))
            setContentDescription(R.id.root, todayLine)
            setTextViewText(R.id.start_text, tr("Plant", "Ültetés"))
            setViewVisibility(R.id.start, if (growing == null) android.view.View.VISIBLE else android.view.View.GONE)
            setOnClickPendingIntent(R.id.start, plant)
            setOnClickPendingIntent(R.id.root, open)
            setInt(R.id.root, "setBackgroundResource", bg)
            setTextColor(R.id.minutes, text)
            setTextColor(R.id.caption, muted)
            setTextColor(R.id.status, muted)
            setTextColor(R.id.start_text, text)
        })
        if (garden.isNotEmpty()) manager.updateAppWidget(garden, RemoteViews(context.packageName, R.layout.widget_garden).apply {
            setImageViewBitmap(R.id.island, app.tend.ui.gardenBitmap(context, plants, today, 520))
            setTextViewText(R.id.title, todayLine)
            setTextViewText(
                R.id.sub,
                if (growing != null) tr("Phone down. Bo's keeping watch.", "Telefon lent. Bo vigyáz rá.")
                else if (s.minutes > 0) tr("${app.tend.core.InsightsOf.hours(s.minutes)} with the phone down", "${app.tend.core.InsightsOf.hours(s.minutes)} telefon nélkül")
                else tr("$remaining min left today", "Ma még $remaining perc maradt"),
            )
            setTextViewText(R.id.start_text, tr("Plant", "Ültetés"))
            setViewVisibility(R.id.start, if (growing == null) android.view.View.VISIBLE else android.view.View.GONE)
            setOnClickPendingIntent(R.id.start, plant)
            setOnClickPendingIntent(R.id.root, open)
            setInt(R.id.root, "setBackgroundResource", bg)
            setTextColor(R.id.title, text)
            setTextColor(R.id.sub, muted)
        })
        if (face.isNotEmpty()) manager.updateAppWidget(face, RemoteViews(context.packageName, R.layout.widget_face).apply {
            setImageViewBitmap(R.id.face, CharacterPainter.bitmap(store.avatar, if (growing != null) app.tend.core.Mood.HAPPY else mood, 192, store.wornAccessories, if (growing == null && low) app.tend.ui.Prop.HOURGLASS else app.tend.ui.Prop.NONE))
            setContentDescription(R.id.face, if (growing != null) todayLine else if (low) tr("${store.avatar.displayName} watches the time", "${store.avatar.displayName} figyeli az időt") else Moods.status(store.avatar.displayName, mood))
            setOnClickPendingIntent(R.id.root, open)
        })
    }

    private const val DAY_TEXT = 0xFF316849.toInt()
    private const val DAY_MUTED = 0xFF6B756F.toInt()
    private const val NIGHT_TEXT = 0xFF8FD3AE.toInt()
    private const val NIGHT_MUTED = 0xFFA3B0A8.toInt()
}
