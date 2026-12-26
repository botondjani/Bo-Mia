package app.tend.scratch

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.tend.core.*
import app.tend.ui.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Frames of the real app for the campaign videos. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "hu-w360dp-h780dp-xhdpi")
class FramesTest {
    init { java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Pacific/Kiritimati")); Lang.hu = true }
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val dir = System.getenv("FRAMES")
    @Before fun up() { ThemeChoice.mode = "light"; rule.mainClock.autoAdvance = false; rule.activity.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)) }
    private fun save(name: String, alpha: Boolean, w: Int = 0, h: Int = 0) {
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(if (w > 0) w else v.width, if (h > 0) h else v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(b)) }
        val f = File("$dir/$name." + if (alpha) "webp" else "jpg"); f.parentFile!!.mkdirs()
        f.outputStream().use { b.compress(if (alpha) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.JPEG, 92, it) }
    }
    private fun run(name: String, n: Int, alpha: Boolean = false, w: Int = 0, h: Int = 0, step: (Int) -> Unit = {}) {
        for (i in 0 until n) { rule.runOnUiThread { step(i) }; rule.mainClock.advanceTimeBy(33); save("$name/%03d".format(i), alpha, w, h) }
    }
    private fun show(c: @Composable () -> Unit) { rule.setContent { TendTheme { c() } }; rule.mainClock.advanceTimeBy(50) }
    private fun focus(name: String, sp: Species, min: Int, n: Int) {
        var left by mutableLongStateOf(min * 60L)
        show { FocusTimerScreen(Avatar.BO, Tasks.timer(min), sp, left, {}) }
        rule.mainClock.advanceTimeBy(900)
        run(name, n) { left = (min * 60L * (1 - it / (n - 1f))).toLong() }
    }
    @Test fun growPoppy() = focus("grow45", Species.POPPY, 45, 150)
    @Test fun growRose() = focus("grow120", Species.ROSE, 120, 270)
    @Test fun pause() {
        var left by mutableIntStateOf(7)
        show { PopupSheet({}, centered = true) {
            PauseLayout(null, "Instagram", null, { PauseBo(Avatar.BO, Mood.SCROLLING, 1f - left / 7f) }, brandTend(Taglines.forOpen(2, "Bo")), fact = "hourglass" to "Ma még 24\u00A0perced van") {
                PrimaryButton("Most nem", {})
                SecondaryButton(if (left > 0) "Instagram megnyitása · $left" else "Instagram megnyitása", {}, enabled = left == 0)
            }
        } }
        run("pause", 234, alpha = true) { left = (7 - it / 30).coerceAtLeast(0) }
    }
    @Test fun popup() {
        show { PopupSheet({}, centered = true) {
            PauseLayout(null, "Instagram", "pihen", { PauseRound(0.4f) { Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) { plantOnIsland(Species.POPPY, 3, size.width, size.height, 3, growth = 0.6f, scale = 1.25f) } } },
                AnnotatedString("A pipacs nő: még 27 perc."), "Addig minden app pihen; ha megnyitsz egyet, elhervad. A hívások és az óra elérhetők.") {
                PrimaryButton("Vissza hozzá", {})
                HoldToConfirm("Nyomva tartva elhervad, és megnyílik: Instagram") {}
            }
        } }
        run("popup", 40, alpha = true)
    }
    private val day0 = LocalDate.now()
    private val kinds = listOf(Species.DAISY to 25, Species.POPPY to 45, Species.LAVENDER to 45, Species.SNOWDROP to 75, Species.ROSE to 45, Species.CORNFLOWER to 45, Species.FIR to 75, Species.PEONY to 45, Species.IRIS to 45, Species.HYDRANGEA to 75, Species.DAISY to 45, Species.POPPY to 75)
    private val plants = kinds.mapIndexed { i, (s, m) -> Plant(day0.minusDays(6L - i / 2).atTime(9 + i % 2 * 9, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), m, s, true) }
    @Test fun home() {
        show { HomeScreen(Avatar.BO, BudgetConfig(), DayState(day0, usedSeconds = 18 * 60L), false, Permissions(true, true), null, null, {}, {}, {},
            seeds = listOf(Species.DAISY, Species.LAVENDER, Species.POPPY), seed = Species.POPPY, garden = plants, coins = 245) }
        rule.mainClock.advanceTimeBy(3000); run("home", 1)
    }
    @Test fun recap() {
        val s = (0L..13L).associate { day0.minusDays(it) to if (it < 7) 170 - it.toInt() * 4 else 235 }
        val answers = (0 until 40).map { Answer(day0.minusDays(it % 7L).atTime(10, it), "pause", "x", if (it % 4 != 0) "not_now" else "open_0") }
        show { WeekRecapSheet(day0, plants, s, s.mapValues { it.value / 3 }, answers, Avatar.BO) {} }
        rule.mainClock.advanceTimeBy(1500); run("recap", 1, alpha = true)
    }
    @Test fun gardens() {
        var n by mutableIntStateOf(0)
        show { Box(Modifier.width(360.dp)) { GardenBed(plants.take(n), Modifier.fillMaxWidth(), day0) } }
        run("garden", 13, alpha = true, w = 720, h = 760) { n = it }
    }
    @Test fun plant() {
        var g by mutableFloatStateOf(0f); var ok by mutableStateOf(true)
        show { Canvas(Modifier.size(360.dp)) { plantOnIsland(Species.POPPY, 3, size.width, size.height, 3, growth = g, scale = 1.25f, grown = ok) } }
        run("plant", 62, alpha = true, w = 720, h = 720) { g = (it / 60f).coerceIn(0.02f, 1f); ok = it < 61 }
    }
    @Test fun bo() {
        var m by mutableStateOf(Mood.HAPPY)
        show { CharacterView(Avatar.BO, m, 260.dp, lightweight = true) }
        for (x in listOf(Mood.HAPPY, Mood.SCROLLING, Mood.SLEEPY)) { rule.runOnUiThread { m = x }; rule.mainClock.advanceTimeBy(600); run("bo-${x.name.lowercase()}", 90, alpha = true, w = 560, h = 640) }
    }
}
