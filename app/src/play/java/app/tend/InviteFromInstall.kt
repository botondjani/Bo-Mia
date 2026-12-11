package app.tend

import android.content.Context
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener

/**
 * An invite that came through Google Play: the invite page links to tend's page there with the code
 * (referrer "c=ABC234"), and once installed, tend reads it back once, so the invite is waiting in Friends.
 */
object InviteFromInstall {
    fun check(context: Context) {
        val prefs = context.getSharedPreferences("tend_install", Context.MODE_PRIVATE)
        if (prefs.getBoolean("referrer_read", false)) return
        val client = InstallReferrerClient.newBuilder(context).build()
        runCatching {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(code: Int) {
                    if (code == InstallReferrerClient.InstallReferrerResponse.OK) {
                        runCatching { client.installReferrer.installReferrer }.getOrNull()
                            ?.let { app.tend.data.Friends.codeFrom(it.substringAfter("c=", "")) }
                            ?.let { app.tend.data.Friends.setPendingCode(context, it) }
                    }
                    if (code != InstallReferrerClient.InstallReferrerResponse.SERVICE_UNAVAILABLE) prefs.edit().putBoolean("referrer_read", true).apply()
                    runCatching { client.endConnection() }
                }
                override fun onInstallReferrerServiceDisconnected() = Unit
            })
        }
    }
}
