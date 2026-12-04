package app.tend.flows

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.tend.core.*
import app.tend.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "hu-w400dp-h860dp-xxhdpi")
class NewUserFlowTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    /** A moment on the page ([n] names it, for reading the test). */
    private fun save(@Suppress("UNUSED_PARAMETER") n: String) {
        // Time passes, on the frame clock and the system's (some steps wait on it).
        rule.mainClock.advanceTimeBy(2000); org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2)); rule.waitForIdle()
    }
    @Test fun skipPermissions() {
        ThemeChoice.mode = "light"
        val perms = PermissionActions(Permissions(false, false), false, false, {}, {}, {})
        var finished = false
        rule.setContent { TendTheme {
            Onboarding(AppCatalog(rule.activity), Avatar.BO, BudgetConfig(), setOf("x"), perms, {}, {},
                account = { AccountCard(onChanged = {}) }) { finished = true }
        } }
        save("n0")
        // The account is optional: offered as a link, not a step.
        rule.onNodeWithText("Van már fiókom").assertExists()
        rule.onNodeWithText("Kezdjük").performClick(); save("n1")
        rule.onNodeWithText("Folytatom nélküle").performClick(); rule.waitForIdle(); save("n3b")
        rule.onNodeWithText("Folytatom így").performClick(); save("n4")
        rule.onNodeWithText("Tovább 1 appal").performClick(); save("n5")
        rule.onNodeWithText("Tovább").performClick(); save("n6")
        // The last page offers the first plant; "Later" finishes without it.
        rule.onNodeWithText("Elültetem", substring = true).assertExists()
        rule.onNodeWithText("Később").performClick(); rule.waitForIdle()
        org.junit.Assert.assertTrue(finished)
    }
    @Test fun backFromAppsWithPermissionsOn() {
        ThemeChoice.mode = "light"
        val perms = PermissionActions(Permissions(true, true), false, false, {}, {}, {})
        rule.setContent { TendTheme {
            Onboarding(AppCatalog(rule.activity), Avatar.BO, BudgetConfig(), setOf("x"), perms, {}, {}, signedIn = true) {}
        } }
        rule.onNodeWithText("Van már fiókom").assertDoesNotExist()
        rule.onNodeWithText("Kezdjük").performClick(); save("b1")
        // All on already: Continue, not a bounce.
        rule.onNodeWithText("Tovább").performClick(); save("b3")
        rule.onNodeWithText("Tovább 1 appal").assertExists()
        rule.activity.onBackPressedDispatcher.let { d -> rule.runOnUiThread { d.onBackPressed() } }; save("b4")
        rule.mainClock.advanceTimeBy(3000); save("b5")
        // Still on the permissions page, and back again goes further back.
        rule.onNodeWithText("Két engedély kell", substring = true).assertExists()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; save("b6")
        rule.onNodeWithText("Kezdjük").assertExists()
    }
}
