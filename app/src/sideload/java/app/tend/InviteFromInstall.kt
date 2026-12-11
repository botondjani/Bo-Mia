package app.tend

import android.content.Context

/** Side-loaded builds don't come through Google Play: no invite to read from the install. */
object InviteFromInstall {
    @Suppress("UNUSED_PARAMETER")
    fun check(context: Context) = Unit
}
