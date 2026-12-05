package app.tend.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class DayLogTest {
    @Test fun `the same app again within a minute is one stretch`() {
        val m = DayLog.merge(listOf(
            DayLog.Use("a", 0, 60_000), DayLog.Use("a", 90_000, 200_000),
            DayLog.Use("b", 200_000, 260_000), DayLog.Use("a", 400_000, 500_000),
        ))
        assertEquals(listOf(DayLog.Use("a", 0, 200_000), DayLog.Use("b", 200_000, 260_000), DayLog.Use("a", 400_000, 500_000)), m)
    }
}
