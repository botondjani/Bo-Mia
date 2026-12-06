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

    /** The phone's own call and clock apps by name, for when Android won't say (the call screen is often an app of its own). */
    private val CALLS_AND_CLOCKS = setOf(
        "com.android.incallui", "com.google.android.incallui", "com.samsung.android.incallui", "com.android.phone", "com.android.dialer",
        "com.samsung.android.dialer", "com.samsung.android.app.telephonyui", "com.oneplus.dialer", "com.huawei.contacts", "com.android.contacts",
        "com.google.android.contacts", "com.samsung.android.contacts", "com.miui.voip", "com.android.server.telecom",
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage", "com.oneplus.deskclock", "com.huawei.deskclock",
    )

    /** Calls, the clock, settings, the keyboard and the system's own screens. */
    fun essentials(context: Context): Set<String> {
        val pm = context.packageManager
        val dialer = runCatching { context.getSystemService(android.telecom.TelecomManager::class.java).defaultDialerPackage }.getOrNull()
        // Every app that shows calls (the in-call screen), dials, or rings an alarm or a timer.
        val calls = runCatching { pm.queryIntentServices(Intent("android.telecom.InCallService"), 0).map { it.serviceInfo.packageName } }.getOrDefault(emptyList()) +
            runCatching { pm.queryIntentActivities(Intent(Intent.ACTION_DIAL), 0).map { it.activityInfo.packageName } }.getOrDefault(emptyList())
        val clock = listOf(android.provider.AlarmClock.ACTION_SHOW_ALARMS, android.provider.AlarmClock.ACTION_SET_TIMER, android.provider.AlarmClock.ACTION_SHOW_TIMERS)
            .flatMap { a -> runCatching { pm.queryIntentActivities(Intent(a), 0).map { it.activityInfo.packageName } }.getOrDefault(emptyList()) }
        val keyboard = runCatching {
            android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
        }.getOrNull()
        return HELPER_PACKAGES + CALLS_AND_CLOCKS + listOfNotNull(dialer, keyboard) + calls + clock +
            setOf("com.android.settings", "com.android.emergency", "com.google.android.dialer", "com.android.server.telecom")
    }

    /** Everything that doesn't count as using the phone during a session: tend, the home screen, the essentials. */
    fun open(context: Context) = homes(context) + essentials(context) + context.packageName
}
