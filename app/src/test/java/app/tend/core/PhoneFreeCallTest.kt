package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneFreeCallTest {
    private fun fg(t: Long, p: String) = PhoneFree.Event(t, PhoneFree.Kind.FOREGROUND, p)
    private fun bg(t: Long, p: String) = PhoneFree.Event(t, PhoneFree.Kind.BACKGROUND, p)

    @Test fun `nothing during a call counts, the rest does`() {
        // In an app from 10 s to 70 s; a call from 0 to 50 s: only 50..70 counts.
        val events = listOf(fg(10_000, "x"), bg(70_000, "x"))
        assertEquals(60_000L, PhoneFree.appUseMillis(0, 100_000, events, emptySet()))
        assertEquals(20_000L, PhoneFree.appUseMillis(0, 100_000, events, emptySet(), listOf(0L..50_000L)))
        // The call screen itself is one of the open apps: it never counts.
        assertEquals(0L, PhoneFree.appUseMillis(0, 100_000, listOf(fg(10_000, "com.samsung.android.incallui"), bg(90_000, "com.samsung.android.incallui")), setOf("com.samsung.android.incallui")))
    }
}
