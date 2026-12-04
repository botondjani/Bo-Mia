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

/** 2x1: face, minutes left (or what earns them back), and how the companion is doing. */
class TendWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context, force = true)
}

/** 1x1: just the companion, in today's mood. */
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
        if (wide.isEmpty() && face.isEmpty()) return

        val store = TendStore(context)
        val cfg = store.config
        val day = store.today()
        val remaining = Budget.remainingMinutes(cfg, day)
        val night = Budget.isEvening(store.eveningFrom, java.time.LocalTime.now().hour)
        val mood = Moods.atNight(Moods.of(cfg, day), night)
        val fresh = app.tend.data.Friends.unseen(context)
        // Evening (from the evening hour until 5:00): a dark card and a sleepy companion.
        // Cheap things only before the "has anything changed?" check: this runs on every store write.
        val shown = listOf(store.avatar, mood, remaining, night, fresh?.id, store.worn, java.time.LocalTime.now().hour).joinToString("|")
        if (!force && shown == lastShown) return
        lastShown = shown

        // Something from a friend: a tap goes straight to where it's answered.
        val open = if (fresh != null) PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).putExtra(app.tend.reminder.RecapReminder.EXTRA_OPEN, app.tend.data.Friends.openFor(fresh.kind)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ) else PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val minutes = "${remaining.coerceAtLeast(0)}"
        val available = cfg.freeMinutes.coerceAtLeast(1)

        if (wide.isNotEmpty()) manager.updateAppWidget(wide, RemoteViews(context.packageName, R.layout.widget).apply {
            setImageViewBitmap(R.id.face, CharacterPainter.bitmap(store.avatar, mood, 160, store.wornAccessories))
            setTextViewText(R.id.minutes, minutes)
            setProgressBar(R.id.progress, 100, (remaining * 100 / available).coerceIn(0, 100), false)
                setTextViewText(
                R.id.status,
                if (fresh != null) fresh.kind.received(fresh.name) + "!"
                else if (remaining > 0) Moods.status(store.avatar.displayName, mood)
                else tr("Fresh start tomorrow", "Holnap tiszta lappal"),
            )
            setOnClickPendingIntent(R.id.root, open)
            setInt(R.id.root, "setBackgroundResource", if (night) R.drawable.widget_bg_night else R.drawable.widget_bg)
            setTextColor(R.id.minutes, if (night) NIGHT_TEXT else DAY_TEXT)
            setTextColor(R.id.status, if (night) NIGHT_TEXT else DAY_TEXT)
            setTextColor(R.id.caption, if (night) NIGHT_MUTED else DAY_MUTED)
            setTextViewText(R.id.caption, tr("min left", "perc maradt"))
        })
        if (face.isNotEmpty()) manager.updateAppWidget(face, RemoteViews(context.packageName, R.layout.widget_face).apply {
            // A friend did something: the companion lights up, and a badge says what.
            setImageViewBitmap(R.id.face, CharacterPainter.bitmap(store.avatar, if (fresh != null) app.tend.core.Mood.HAPPY else mood, 192, store.wornAccessories))
            setContentDescription(R.id.face, fresh?.let { it.kind.received(it.name) } ?: Moods.status(store.avatar.displayName, mood))
            setViewVisibility(R.id.badge, android.view.View.GONE)
            setOnClickPendingIntent(R.id.root, open)
        })
    }

    private const val DAY_TEXT = 0xFF316849.toInt()
    private const val DAY_MUTED = 0xFF6B756F.toInt()
    private const val NIGHT_TEXT = 0xFF8FD3AE.toInt()
    private const val NIGHT_MUTED = 0xFFA3B0A8.toInt()
}
