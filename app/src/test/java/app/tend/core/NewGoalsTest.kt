package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NewGoalsTest {
    private val cfg = BudgetConfig()
    private val day = DayState(LocalDate.of(2026, 10, 31))
    private val min = 60_000L

    @Test fun `only time in other apps counts, not a screen that is just on`() {
        val open = setOf("app.tend", "launcher", "com.strava")
        val fg = PhoneFree.Kind.FOREGROUND; val bg = PhoneFree.Kind.BACKGROUND; val off = PhoneFree.Kind.SCREEN_OFF
        val t = listOf(
            PhoneFree.Event(1 * min, off),                    // locked
            PhoneFree.Event(5 * min, fg, "launcher"),         // screen on, home screen: nothing
            PhoneFree.Event(6 * min, fg, "com.strava"),       // the tracker: nothing
            PhoneFree.Event(7 * min, bg, "com.strava"),
            PhoneFree.Event(7 * min, fg, "insta"),            // 2 min of scrolling
            PhoneFree.Event(9 * min, off),
            PhoneFree.Event(20 * min, fg, "insta"),           // still open at the end: 5 min more
        )
        assertEquals(7 * min, PhoneFree.appUseMillis(0, 25 * min, t, open))
        assertEquals(0L, PhoneFree.appUseMillis(0, 25 * min, emptyList(), open))
    }

    @Test fun `phone-free session is done, running or broken`() {
        val t = Tasks.timer(30)
        // A few seconds in another app are forgiven; more than ten wilt it.
        assertEquals(PhoneFree.Outcome.DONE, PhoneFree.outcome(t, 0, 30 * min, 5_000))
        assertEquals(PhoneFree.Outcome.RUNNING, PhoneFree.outcome(t, 0, 20 * min, 5_000))
        assertEquals(PhoneFree.Outcome.BROKEN, PhoneFree.outcome(t, 0, 20 * min, 11_000))
        assertTrue(PhoneFree.runsPhoneFree(Tasks.timer(30))) // every session wilts if the phone is used
    }

}

class PauseAndEveningTest {
    private val today = java.time.LocalDate.of(2026, 11, 1)

    @Test fun `pause decisions are counted for the week`() {
        fun pause(d: Long, a: String) = Answer(today.minusDays(d).atTime(21, 0), "pause", "insta", a)
        val p = Patterns.week(today, emptyList(), listOf(pause(0, "open"), pause(1, "not_now"), pause(2, "instead"), pause(3, "open"), pause(9, "not_now")))
        assertEquals(4, p.pauses)
        assertEquals(2, p.letGo)
    }

    @Test fun `evening mode waits longer and runs past midnight`() {
        val cfg = BudgetConfig()
        assertEquals(5, Budget.openDelaySeconds(StrictLevel.BALANCED, 1))
        assertEquals(10, Budget.openDelaySeconds(StrictLevel.BALANCED, 1, evening = true))
        assertEquals(15, Budget.openDelaySeconds(StrictLevel.STRICT, 1, evening = true))
        assertTrue(Budget.isEvening(22, 23) && Budget.isEvening(22, 1))
        assertTrue(!Budget.isEvening(22, 12) && !Budget.isEvening(-1, 23))
    }
}

class EveningMoodTest {
    @org.junit.Test fun contentCompanionIsSleepyAtNight() {
        org.junit.Assert.assertEquals(Mood.SLEEPY, Moods.atNight(Mood.HAPPY, night = true))
        org.junit.Assert.assertEquals(Mood.SCROLLING, Moods.atNight(Mood.SCROLLING, night = true)) // still says what's going on
        org.junit.Assert.assertEquals(Mood.HAPPY, Moods.atNight(Mood.HAPPY, night = false))
        org.junit.Assert.assertEquals("Bo is sleepy", Moods.status("Bo", Mood.SLEEPY))
    }
}

class ScheduleTest {
    private fun at(day: Int, hour: Int) = java.time.LocalDateTime.of(2026, 11, day, hour, 30) // Nov 2 2026 is a Monday

    @org.junit.Test fun bedtimeWrapsPastMidnight() {
        val bed = LockSchedule.BEDTIME.copy(on = true)
        org.junit.Assert.assertTrue(bed.activeAt(at(2, 23)))
        org.junit.Assert.assertTrue(bed.activeAt(at(3, 6)))
        org.junit.Assert.assertFalse(bed.activeAt(at(3, 7)))
        org.junit.Assert.assertFalse(bed.activeAt(at(3, 22)))
        org.junit.Assert.assertFalse(LockSchedule.BEDTIME.activeAt(at(2, 23))) // off by default
    }

    @org.junit.Test fun workHoursOnWeekdaysOnly() {
        val work = LockSchedule.WORK.copy(on = true)
        org.junit.Assert.assertTrue(work.activeAt(at(2, 10)))   // Monday
        org.junit.Assert.assertFalse(work.activeAt(at(2, 17)))  // 17:30, after
        org.junit.Assert.assertFalse(work.activeAt(at(7, 10)))  // Saturday
        org.junit.Assert.assertEquals("Work hours", LockSchedule.activeOf(listOf(LockSchedule.BEDTIME, work), at(4, 11))?.label)
    }

    @org.junit.Test fun timeBoxEnds() {
        org.junit.Assert.assertEquals(300_000L, TimeBox.endsAt(0, 5))
        org.junit.Assert.assertEquals(Long.MAX_VALUE, TimeBox.endsAt(0, 0))
    }
}

class WelcomeBackTest {
    @org.junit.Test fun backAfterAFewDaysStartsSmall() {
        val day = DayState(java.time.LocalDate.of(2026, 11, 1))
        val line = Moods.line(BudgetConfig(), day, welcomeBack = true)
        org.junit.Assert.assertTrue(line, line.startsWith("Welcome back!"))
    }

    @Test fun `one thing shows per place`() {
        assertEquals(setOf(Accessory.CROWN), Accessories.shown(setOf(Accessory.CROWN, Accessory.HAT)))
        assertEquals(2, Accessories.shown(setOf(Accessory.CROWN, Accessory.SCARF)).size)
    }
}
