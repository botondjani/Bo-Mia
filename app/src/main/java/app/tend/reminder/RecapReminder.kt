package app.tend.reminder


import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * What notifications share: whether they may be shown, and where a tap opens the app. (The evening recap
 * that once lived here is gone; [schedule] only clears its old alarm.)
 */
object RecapReminder {
    const val EXTRA_OPEN = "open"
    /** Opened from a pause: home. */
    const val OPEN_HOME = "home"
    /** The quick picker: what to plant, how long (the widget, the tile, a notification's Start). */
    const val OPEN_PLANT = "plant"

    /** Opens tend with the quick picker. */
    fun plantIntent(context: Context): Intent = Intent(context, app.tend.MainActivity::class.java).putExtra(EXTRA_OPEN, OPEN_PLANT)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** Old links to the recap open home. */
    const val OPEN_RECAP = "recap"

    /** Clears the old evening alarm, if one is still set. */
    fun schedule(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(
        PendingIntent.getBroadcast(context, 0, Intent(context, RecapReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
    )

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

/** Kept so an old alarm has somewhere to land; it does nothing. */
class RecapReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}
