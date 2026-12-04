package app.tend.monitor

import android.content.Context
import android.content.Intent

/** What stays open while a session runs; everything else waits (and counts as using the phone). */
object FocusApps {
    /** Screens apps open on top of themselves for a moment, and the system's own. */
    val HELPER_PACKAGES = setOf(
        "android", "com.android.systemui", "com.android.intentresolver", "com.android.permissioncontroller",
        "com.google.android.permissioncontroller", "com.google.android.gms", "com.android.packageinstaller",
        "com.google.android.packageinstaller", "com.google.android.documentsui", "com.android.documentsui",
    )

    fun homes(context: Context) = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        .map { it.activityInfo.packageName }.toSet()

    /** Calls, the clock, settings, the keyboard and the system's own screens. */
    fun essentials(context: Context): Set<String> {
        val dialer = runCatching { context.getSystemService(android.telecom.TelecomManager::class.java).defaultDialerPackage }.getOrNull()
        val clock = context.packageManager.queryIntentActivities(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS), 0).map { it.activityInfo.packageName }
        val keyboard = runCatching {
            android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
        }.getOrNull()
        return HELPER_PACKAGES + listOfNotNull(dialer, keyboard) + clock +
            setOf("com.android.settings", "com.android.emergency", "com.google.android.dialer", "com.android.server.telecom")
    }

    /** Everything that doesn't count as using the phone during a session: tend, the home screen, the essentials. */
    fun open(context: Context) = homes(context) + essentials(context) + context.packageName
}
