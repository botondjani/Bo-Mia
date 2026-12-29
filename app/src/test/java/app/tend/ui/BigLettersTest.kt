package app.tend.ui

import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The phone's letter size is followed, up to a point; the rest of its settings always. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BigLettersTest {
    private fun config(phone: Float): Configuration {
        RuntimeEnvironment.setQualifiers("w360dp-h780dp-night")
        RuntimeEnvironment.setFontScale(phone)
        return Robolectric.buildActivity(app.tend.health.PrivacyActivity::class.java).create().get().resources.configuration
    }

    @Test fun lettersAreCappedAndTheRestKept() {
        for ((phone, used) in listOf(0.85f to 0.85f, 1f to 1f, 1.3f to 1.3f, 2f to MAX_LETTERS)) {
            val c = config(phone)
            assertEquals(used, c.fontScale, 0.001f)
            assertEquals(360, c.screenWidthDp)
            assertEquals(Configuration.UI_MODE_NIGHT_YES, c.uiMode and Configuration.UI_MODE_NIGHT_MASK)
        }
    }
}
