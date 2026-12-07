package app.tend.monitor

import app.tend.core.tr

import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import app.tend.MainActivity
import app.tend.R
import app.tend.data.TendStore

/**
 * Watches the foreground app via UsageStats (polled every second):
 * - a blocked app coming to the front without a pass -> delay screen ([InterstitialActivity]),
 * - time in a blocked app counts against today's budget; at zero the app is locked,
 * - leaving a blocked app after a real session -> "Worth it?".
 * Every gap or uncaught open is written to the miss log.
 */
class MonitorService : Service() {
    private val store by lazy { TendStore(this) }
    private val handler = Handler(Looper.getMainLooper())
    private val usm by lazy { getSystemService(UsageStatsManager::class.java) }

    private var lastQuery = 0L
    private var lastTick = 0L
    private var foreground: String? = null
    private var sessionPkg: String? = null
    private var sessionStart = 0L
    /** When a time-boxed open ("Open for 5 min") runs out. */
    private var sessionEnds = Long.MAX_VALUE
    /**
     * Left the paused app, but maybe only for a moment: a link opened in the browser, the share
     * sheet, a permission dialog. The session ends (and "Worth it?" asks) only on the home screen,
     * or after a while in a real other app; coming back in time just carries on.
     */
    private var awaySince = 0L
    private val homes by lazy {
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
    }
    /** Screens apps open on top of themselves for a moment: browsers (custom tabs), share sheet, dialogs. */
    private val helpers by lazy {
        packageManager.queryIntentActivities(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com")), 0)
            .map { it.activityInfo.packageName }.toSet() + HELPER_PACKAGES
    }
    /** What stays open while a session runs (everything else waits). */
    private val essentials by lazy { FocusApps.essentials(this) }
    /** Last background Health Connect read. */
    private var lastSync = 0L
    private var lastInbox = 0L
    /** Time in paused apps in a row (breaks under [STREAK_GAP_MS] don't count): for the companion's peeks. */
    private var streakStart = 0L
    private var lastLeft = 0L
    private var nextPeekAt = Long.MAX_VALUE
    private val peek by lazy { Peek(this) }
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main) // store writes stay on the main thread, like the poll
    private var interceptedPkg: String? = null
    /** A call was on at the last poll (while a plant grows). */
    private var wasInCall = false
    private var focusCaughtPkg: String? = null
    /** The paused app last left, and when its chosen time was up: coming back in time skips the pause. */
    private var leftPkg: String? = null
    private var leftEnds = 0L
    private var focusCaughtAt = 0L
    private var interceptedAt = 0L
    /** The last foreground event handled (time stamp and app), so a look back never handles one twice. */
    private var lastEventAt = 0L
    private var lastEventPkg: String? = null

    /**
     * Android 15 and later only let an app with "display over other apps" start a screen from the
     * background while one of its overlay windows is visible: without it the pause is silently not
     * shown. So a 1-pixel window that can't be seen or touched stays up while the service runs.
     * Earlier versions start it without one, so they never get Android's "displaying over other apps" note for it.
     */
    private var anchor: android.view.View? = null
    private var accessCheckedAt = 0L
    private var accessOn = false

    /**
     * Whether the window is needed: from Android 15, unless the accessibility service (Pontos mód) is
     * on, which lets the pause start by itself; unless a pause once didn't show without it.
     */
    private fun anchorNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < 35) return false
        val now = android.os.SystemClock.uptimeMillis()
        if (now - accessCheckedAt > 10_000L) { accessOn = ShortsGuard.enabled(this); accessCheckedAt = now }
        return !accessOn || store.needsAnchor
    }

    private fun dropAnchor() {
        anchor?.let { v -> runCatching { getSystemService(android.view.WindowManager::class.java).removeView(v) } }
        anchor = null
    }

    private fun keepAnchor() {
        if (!anchorNeeded()) return dropAnchor()
        if (anchor != null || !android.provider.Settings.canDrawOverlays(this)) return
        val wm = getSystemService(android.view.WindowManager::class.java)
        val view = android.view.View(this)
        val params = android.view.WindowManager.LayoutParams(
            1, 1, android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSPARENT,
        ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.START }
        if (runCatching { wm.addView(view, params) }.isSuccess) anchor = view
    }
    /** A pause that didn't show: tried again once. */
    private var retried = false

    private val tick = object : Runnable {
        override fun run() {
            keepAnchor()
            poll()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("tend_monitor", MODE_PRIVATE)
        val lastBeat = prefs.getLong("heartbeat", 0)
        val gap = (System.currentTimeMillis() - lastBeat) / 1000
        store.moveSettings() // an update can start the monitor before tend is opened
        if (lastBeat > 0 && gap > GAP_LOG_SECONDS) store.logMiss("monitor_not_running_${gap}s")
        // Stopped for over 10 minutes and a picked app was used meanwhile: a battery saver let it through.
        // Not after a restart of the phone, and not when nothing was missed (a quiet night, an update).
        if (lastBeat > 0 && gap > 600 && store.onboarded && missedWhileAsleep(lastBeat)) store.monitorSlept = true
        startInForeground()
        lastQuery = System.currentTimeMillis() - 5_000
        lastTick = System.currentTimeMillis()
        handler.post(tick)
    }

    /** Whether a picked app came to the front between [since] and now, within this boot. */
    private fun missedWhileAsleep(since: Long): Boolean {
        val bootedAt = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()
        if (since < bootedAt) return false
        val blocked = store.blockedPackages
        val events = runCatching { getSystemService(UsageStatsManager::class.java).queryEvents(since, System.currentTimeMillis()) }.getOrNull() ?: return false
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && e.packageName in blocked) return true
        }
        return false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        dropAnchor()
        peek.hide()
        scope.cancel()
        handler.removeCallbacks(tick)
        store.logMiss("monitor_destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun poll() {
        val now = System.currentTimeMillis()
        if (now - lastSync > SYNC_EVERY_MS) {
            lastSync = now
            scope.launch { backgroundSync() }
        }
        // Friends more often: a wave or a prank should reach the widget while it's still news.
        if (now - lastInbox > INBOX_EVERY_MS) {
            lastInbox = now
            scope.launch {
                if (runCatching { app.tend.data.Friends.syncInbox(this@MonitorService) }.getOrDefault(false)) app.tend.widget.Widgets.refresh(this@MonitorService)
                // Who's at the fire: the widget shows them, and a new one gets a note.
                if (app.tend.data.Account.user(this@MonitorService) != null) {
                    val before = app.tend.data.Friends.atFire(this@MonitorService)
                    runCatching { app.tend.data.Friends.list(this@MonitorService) }
                    if (app.tend.data.Friends.atFire(this@MonitorService) != before) app.tend.widget.Widgets.refresh(this@MonitorService)
                    app.tend.data.Friends.notifyAtFire(this@MonitorService)
                }
            }
        }
        getSharedPreferences("tend_monitor", MODE_PRIVATE).edit().putLong("heartbeat", now).apply()
        // A call while a plant grows (ringing, on the phone, a voice call in an app): noted, so it never wilts it.
        if (store.focusStartedAt > 0) {
            val mode = getSystemService(android.media.AudioManager::class.java)?.mode
            val inCall = mode == android.media.AudioManager.MODE_RINGTONE || mode == android.media.AudioManager.MODE_IN_CALL || mode == android.media.AudioManager.MODE_IN_COMMUNICATION
            if (inCall != wasInCall) { store.noteCall(inCall, now); wasInCall = inCall }
        } else wasInCall = false

        // Null when the system won't answer (usage access just taken away): nothing new, try again next time.
        // Android sometimes hands an event over a moment late, stamped with an earlier time: the window
        // looks a few seconds back, and what was already handled is skipped by its time stamp.
        val events = runCatching { usm.queryEvents(lastQuery - EVENT_LAG_MS, now) }.getOrNull()
        val e = UsageEvents.Event()
        // Every switch in order, not only the last one: home and back into an app within one poll is still an opening.
        val opened = ArrayList<String>()
        while (events?.hasNextEvent() == true) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            if (e.eventType != UsageEvents.Event.MOVE_TO_FOREGROUND) continue
            if (e.timeStamp < lastEventAt || (e.timeStamp == lastEventAt && e.packageName == lastEventPkg)) continue
            lastEventAt = e.timeStamp
            lastEventPkg = e.packageName
            if (opened.lastOrNull() != e.packageName) opened += e.packageName
        }
        lastQuery = now
        for (pkg in opened) if (pkg != foreground) onForegroundChanged(foreground, pkg, now)

        // Screen off or locked: nothing is in use. The session ends (coming back is an opening again, with
        // the usual few seconds' grace), and the time the phone lay there doesn't count.
        if (!getSystemService(android.os.PowerManager::class.java).isInteractive) {
            if (sessionPkg != null) endSession(now)
            foreground = null
            lastTick = now
            return
        }
        val blocked = store.blockedPackages
        val fg = foreground
        // While a plant grows, an app in front is caught again whenever it slipped past (back in it a moment
        // after leaving the pop-up): not only at the moment it's opened.
        if (fg != null && fg != packageName && fg !in homes && fg !in essentials && store.onboarded && !store.isPaused &&
            (app.tend.health.TaskSync.focusSecondsLeft(store) ?: 0L) > 0L && now - focusCaughtAt > 2_500L && android.provider.Settings.canDrawOverlays(this)
        ) {
            if (sessionPkg != null) endSession(now)
            peek.hide()
            interceptedPkg = fg
            interceptedAt = now
            focusCaughtPkg = fg
            focusCaughtAt = now
            startActivity(InterstitialActivity.intent(this, fg, focus = true))
            lastTick = now
            return
        }
        // On a break: nothing is paused, counted or closed.
        if (store.isPaused) {
            if (sessionPkg != null) endSession(now)
            lastTick = now
            return
        }
        if (sessionPkg != null && awaySince > 0 && fg != null) {
            val waited = now - awaySince
            when {
                fg in helpers -> if (waited > HELPER_MAX_MS) endSession(now)
                waited > AWAY_CONFIRM_MS -> endSession(now) // really in another app
            }
        }
        if (fg != null && fg == sessionPkg && (now > sessionEnds || scheduledLock(fg) != null)) {
            // The chosen minutes are up, or a scheduled lock just began: check in again, kindly.
            val timeUp = now > sessionEnds
            endSession(now)
            intercept(fg, now, timeUp = timeUp)
        } else if (fg != null && fg == sessionPkg && store.borrowing(fg)) {
            // Borrowed minutes: not counted, and the session's own end checks in again.
        } else if (fg != null && fg == sessionPkg) {
            val seconds = ((now - lastTick) / 1000).coerceAtMost(MAX_TICK_SECONDS) // a gap (the phone asleep) never counts as use
            // Once a whole second has passed, not on every poll: each write also redraws the widgets.
            if (seconds > 0) {
                store.update { it.copy(usedSeconds = it.usedSeconds + seconds) }
                app.tend.reminder.Notes.checkLowMinutes(this)
            }
            maybePeek(fg, now)
            // Strict mode: a quarter of an hour in a row, and it's over for now (home, and a card to plant instead).
            if (store.isStrict && streakStart > 0 && now - streakStart >= STRICT_STRETCH_MS) {
                kick(fg, now)
                return
            }
            // The day's minutes are used up.
            if (seconds > 0 && store.isLocked()) {
                endSession(now)
                intercept(fg, now)
            }
        } else if (fg != null && fg in blocked && fg == interceptedPkg &&
            now - interceptedAt > MISS_AFTER_MS
        ) {
            // The delay screen should have covered the app by now: once more, then it's logged. Not if it
            // did show (Android only told us late) and was left with Home: that would bring it back on the home screen.
            if (InterstitialActivity.shownAt >= interceptedAt) interceptedPkg = null
            else if (!retried) {
                retried = true; store.logMiss("open_retry", fg)
                // Not shown without the window (Pontos mód on): the window comes back for good, and once more.
                if (anchor == null && Build.VERSION.SDK_INT >= 35) { store.needsAnchor = true; accessCheckedAt = 0L; keepAnchor() }
                intercept(fg, now)
            }
            else { store.logMiss("open_not_caught", fg); interceptedPkg = null }
        }
        lastTick = now - (now - lastTick) % 1000
    }

    private fun onForegroundChanged(old: String?, new: String, now: Long) {
        foreground = new
        if (new == packageName) {
            interceptedPkg = null // our delay screen is showing
            retried = false
            return
        }
        if (sessionPkg != null && new == sessionPkg && awaySince > 0) {
            awaySince = 0 // back from the browser or the share sheet: same session, no new pause
            return
        }
        if (old != null && old == sessionPkg) {
            if (new in homes) endSession(now) else awaySince = now
        } else if (awaySince > 0 && new in homes) {
            endSession(now) // from the helper screen straight home
        }
        // An activity on its timer (reading, phone-free, a workout): every app waits until it's done, not only the paused ones.
        if (store.onboarded && !store.isPaused && (app.tend.health.TaskSync.focusSecondsLeft(store) ?: 0L) > 0L && new !in homes && new !in essentials) {
            if (sessionPkg != null) endSession(now)
            if (!android.provider.Settings.canDrawOverlays(this)) return
            // Just caught, and the pop-up is still closing: not a second one on top.
            if (new == focusCaughtPkg && now - focusCaughtAt < 2_500L) return
            peek.hide()
            interceptedPkg = new
            interceptedAt = now
            focusCaughtPkg = new
            focusCaughtAt = now
            startActivity(InterstitialActivity.intent(this, new, focus = true))
            return
        }
        if (store.onboarded && new in store.blockedPackages && !store.isPaused) {
            if (sessionPkg != null) endSession(now) // another paused app: the pause takes over
            val closed = (store.isLocked() && !store.borrowing(new)) || scheduledLock(new) != null
            val pass = if (closed) null else store.consumePass(new)
            // Back in the same app within 10 seconds (slipped out by mistake, a quick look elsewhere), in
            // either mode: no second pause, the same minutes carry on. Never when it's closed.
            val back = !closed && pass == null && new == leftPkg && now < leftEnds && now - lastLeft < QUICK_BACK_MS
            // No pause asked for this app (only the minutes count): straight in, time running, until they're gone.
            val free = !closed && pass == null && !back && !store.pausesOnOpen(new)
            if (free) {
                sessionPkg = new
                sessionStart = now
                sessionEnds = Long.MAX_VALUE
                if (now - lastLeft > STREAK_GAP_MS || streakStart == 0L) { streakStart = now; nextPeekAt = now + peekEvery() }
            } else if (pass != null || back) {
                sessionPkg = new
                sessionStart = now
                sessionEnds = if (back) leftEnds else app.tend.core.TimeBox.endsAt(now, pass!!)
                if (back) app.tend.data.Stats.log(this, "pause_skipped_reentry")
                // Opened for a few minutes: the time left counts down in the notifications.
                if (sessionEnds != Long.MAX_VALUE) {
                    val label = runCatching { packageManager.getApplicationInfo(new, 0).loadLabel(packageManager).toString() }.getOrDefault(tr("This app", "Ez az app"))
                    app.tend.health.TimerAlarm.showRunning(this, tr("$label, for ${((sessionEnds - now + 59_999) / 60_000)} min", "$label, még ${((sessionEnds - now + 59_999) / 60_000)} percig"), tr("${store.avatar.displayName} checks in when the time is up.", "${store.avatar.displayName} szól, ha letelt az idő."), sessionEnds)
                }
                // Carrying on after a short break (another "15 more", a quick look elsewhere): the same stretch.
                if (now - lastLeft > STREAK_GAP_MS || streakStart == 0L) { streakStart = now; nextPeekAt = now + peekEvery() }
            } else {
                intercept(new, now)
            }
        }
    }

    private fun scheduledLock(pkg: String) = store.activeLock(pkg)

    /** Strict mode's end of a stretch: back home, the stretch starts over, and Bo offers planting instead. */
    private fun kick(pkg: String, now: Long) {
        val minutes = ((now - streakStart) / 60_000L).toInt()
        endSession(now)
        leftPkg = null // no way straight back in: the next open gets the pause
        streakStart = 0L
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        app.tend.data.Stats.log(this, "strict_stretch_end", mapOf("minutes" to minutes))
        if (android.provider.Settings.canDrawOverlays(this)) peek.kick(store.avatar, store.wornAccessories, minutes) {
            app.tend.data.Stats.log(this, "strict_stretch_plant")
            startActivity(app.tend.reminder.RecapReminder.plantIntent(this))
        }
    }

    /**
     * Every ten minutes in a row in paused apps, the companion peeks in from the edge: not right
     * after a pause screen, and not when one is about to come anyway.
     */
    private fun maybePeek(pkg: String, now: Long) {
        if (streakStart == 0L) { streakStart = sessionStart; nextPeekAt = sessionStart + peekEvery() }
        if (now < nextPeekAt || peek.showing) return
        nextPeekAt = now + peekEvery()
        if (!android.provider.Settings.canDrawOverlays(this)) return
        if (now - sessionStart < 90_000L || sessionEnds - now < 60_000L) return
        val minutes = ((now - streakStart) / 60_000L).toInt()
        app.tend.data.Stats.log(this, "peek", mapOf("minutes" to minutes))
        peek.show(
            store.avatar, store.wornAccessories, minutes,
            onTap = {
                app.tend.data.Stats.log(this, "peek_come", mapOf("minutes" to minutes))
                startActivity(Intent(this, app.tend.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            },
            // Twice in a row let go by: the next one comes after twice the time.
            onIgnored = {},
        )
    }

    /** Time between peeks: 10 minutes, always. */
    private fun peekEvery() = Peek.EVERY_MS

    private fun intercept(pkg: String, now: Long, timeUp: Boolean = false) {
        if (!android.provider.Settings.canDrawOverlays(this)) return nudge(pkg)
        // The pause for this app was just left with Home: an "opening" this soon is the system bringing the
        // app back for a moment as the pause closes. Look again in a moment; only if it's really still in
        // front does the pause come (so a real reopen isn't let in without it).
        val sinceLeft = now - InterstitialActivity.leftWithHomeAt
        if (pkg == InterstitialActivity.leftWithHomePkg && sinceLeft in 0 until LEFT_WITH_HOME_MS) {
            handler.postDelayed({
                val t = System.currentTimeMillis()
                if (foreground == pkg && sessionPkg == null && interceptedPkg != pkg) intercept(pkg, t, timeUp)
            }, LEFT_WITH_HOME_MS - sinceLeft)
            return
        }
        keepAnchor()
        if (pkg != interceptedPkg) retried = false
        peek.hide()
        interceptedPkg = pkg
        interceptedAt = now
        startActivity(InterstitialActivity.intent(this, pkg, timeUp))
    }

    /**
     * Limited mode (no "display over other apps"): Android won't let us show the pause, so a
     * notification nudges instead; tapping it opens the pause. Minutes are still counted.
     */
    private fun nudge(pkg: String) {
        val cfg0 = store.config
        if (!app.tend.reminder.RecapReminder.canNotify(this)) {
            if (!app.tend.core.Budget.isLocked(cfg0, store.today())) { sessionPkg = pkg; sessionStart = System.currentTimeMillis() }
            return
        }
        val label = runCatching { packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString() }.getOrDefault(pkg)
        val cfg = store.config
        val day = store.today()
        val text = if (app.tend.core.Budget.isLocked(cfg, day)) tr("Out of minutes for today. ${store.avatar.displayName} is here if you want to earn some.", "Mára elfogytak a percek. ${store.avatar.displayName} itt van, ha szereznél párat.")
            else tr("${app.tend.core.Budget.remainingMinutes(cfg, day)} min left today. Worth it right now?", "Ma még ${app.tend.core.Budget.remainingMinutes(cfg, day)} perced van. Megéri most?")
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(NUDGE_CHANNEL, tr("Pause nudges", "Megállító-emlékeztetők"), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(this, 3, InterstitialActivity.intent(this, pkg), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(
            3,
            Notification.Builder(this, NUDGE_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(tr("Opening $label", "Megnyitod: $label"))
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setTimeoutAfter(60_000)
                .build(),
        )
        // Without the pause, the open itself is the session start (not when locked: one nudge, no loop).
        if (!app.tend.core.Budget.isLocked(cfg, day)) {
            sessionPkg = pkg
            sessionStart = System.currentTimeMillis()
        }
    }

    /** Every 15 minutes: a finished phone-down session even when tend isn't open. */
    private suspend fun backgroundSync() {
        if (!store.onboarded) return
        runCatching {
            app.tend.health.TaskSync.hearFriendsIfDue(this)
            // A plant that ended: friends see it now, not only when tend is opened next.
            if (app.tend.health.TaskSync.sync(this) != null) app.tend.data.Account.saveProfile(this)
        }
        app.tend.widget.Widgets.refresh(this)
        // The finished days' app use, before Android forgets it (kept a month, on the phone only).
        DayLog.keep(this)
        // A plant that finished while tend was closed is backed up too.
        runCatching { app.tend.data.Backup.uploadIfChanged(this) }
    }

    private fun endSession(now: Long) {
        val pkg = sessionPkg ?: return
        lastLeft = now
        leftPkg = pkg
        leftEnds = sessionEnds
        peek.hide()
        if (sessionEnds != Long.MAX_VALUE) app.tend.health.TimerAlarm.hideRunning(this)
        sessionPkg = null
        sessionEnds = Long.MAX_VALUE
        awaySince = 0
    }

    private fun TendStore.isLocked() = app.tend.core.Budget.isLocked(config, today())

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        // Android needs this one while tend watches the picked apps. As quiet as it can be: the lowest
        // importance (folded away, no icon up top, never a sound), one plain line. A channel's importance
        // can't be lowered once made, so the old one gives way to a new, quiet one.
        nm.deleteNotificationChannel(OLD_CHANNEL)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Watching the picked apps", "A kiválasztott appok figyelése"), NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentText(tr("Watching over your picked apps", "Vigyáz a kiválasztott appjaidra"))
            .setCategory(Notification.CATEGORY_SERVICE)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    companion object {
        private const val CHANNEL = "monitor_quiet"
        private const val OLD_CHANNEL = "monitor"
        private const val NUDGE_CHANNEL = "nudge"
        /** How often the foreground app is checked: fast enough that the pause beats the app's first scroll. */
        private const val POLL_MS = 300L
        private const val MISS_AFTER_MS = 1500L
        /** After a pause is left with Home, how long an opening of the same app is checked twice. */
        private const val LEFT_WITH_HOME_MS = 2500L
        private const val GAP_LOG_SECONDS = 120
        private const val SYNC_EVERY_MS = 15 * 60_000L
        private const val INBOX_EVERY_MS = 2 * 60_000L
        private const val STREAK_GAP_MS = 3 * 60_000L
        /** Back in the same app within this long (and within its chosen time): no second pause. */
        /** Strict mode: this long in a row in picked apps, and it's back home. */
        private const val STRICT_STRETCH_MS = 15 * 60_000L
        /** Back in the same app within this long: no pause, whatever was chosen (strict too), unless it's closed. */
        const val QUICK_BACK_MS = 10_000L
        /** The most one poll can count: polls are 0.3 s apart, so anything longer was the phone asleep. */
        private const val MAX_TICK_SECONDS = 3L
        /** How far back each poll looks for events Android hands over late. */
        private const val EVENT_LAG_MS = 3_000L
        private const val AWAY_CONFIRM_MS = 8_000L
        private const val HELPER_MAX_MS = 10 * 60_000L
        private val HELPER_PACKAGES = FocusApps.HELPER_PACKAGES

        fun start(context: Context) {
            // Android can refuse a start from the background (no overlay permission yet, a battery saver): the next open starts it.
            runCatching { context.startForegroundService(Intent(context, MonitorService::class.java)) }
        }
    }
}

/** Restarts monitoring after a reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        app.tend.reminder.RecapReminder.schedule(context) // alarms don't survive a reboot or an update
        app.tend.reminder.WeeklyLetter.schedule(context)
        app.tend.reminder.MorningNote.schedule(context)
        app.tend.reminder.DayClock.schedule(context)
        val store = TendStore(context)
        // A timer that was running keeps its end alarm.
        if (store.focusStartedAt > 0) {
            val end = store.focusStartedAt + store.focusTask.target * 60_000L
            app.tend.health.TimerAlarm.schedule(context, end + 2_000L)
            if (end > System.currentTimeMillis()) app.tend.health.TimerAlarm.showRunning(context, store.focusTask, end)
        }
        // Only once setup is done: the apps are pre-selected from the first start, the pause isn't.
        if (store.onboarded && store.blockedPackages.isNotEmpty()) MonitorService.start(context)
    }
}
