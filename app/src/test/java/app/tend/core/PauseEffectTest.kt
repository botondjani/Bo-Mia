package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PauseEffectTest {
    private val day = LocalDate.of(2026, 12, 9)
    private fun a(answer: String, d: LocalDate = day, kind: String = "pause") = Answer(LocalDateTime.of(d, java.time.LocalTime.NOON), kind, "x", answer)

    @Test fun countsWhatStayedClosed() {
        val week = Period.WEEK.range(day)
        val e = PauseEffect.of(listOf(a("not_now"), a("left"), a("instead"), a("open_15"), a("open_5"), a("not_now", day.minusWeeks(1)), a("yes", kind = "worth")), week)
        assertEquals(5, e.shown); assertEquals(3, e.kept); assertEquals(2, e.opened); assertEquals(60, e.share)
        assertNull(PauseEffect.of(emptyList(), week).share)
    }

    @Test fun hungarianSuffixes() {
        assertEquals("12-ből", HuNum.ból(12)); assertEquals("3-ból", HuNum.ból(3)); assertEquals("20-ból", HuNum.ból(20)); assertEquals("10-ből", HuNum.ból(10)); assertEquals("100-ból", HuNum.ból(100))
        assertEquals("9-szer", HuNum.szor(9)); assertEquals("3-szor", HuNum.szor(3)); assertEquals("5-ször", HuNum.szor(5)); assertEquals("15-ször", HuNum.szor(15)); assertEquals("30-szor", HuNum.szor(30))
    }
}
