package app.tend.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/** The phone's larger letters are followed up to this; the pages are made to hold it. */
const val MAX_LETTERS = 1.3f

/** From an activity's attachBaseContext: the phone's letter size, but never larger than [MAX_LETTERS]. */
fun capLetters(activity: android.view.ContextThemeWrapper, base: Context) {
    // Only the letter size is set: everything else (turning the phone, dark mode) keeps following the phone.
    if (base.resources.configuration.fontScale > MAX_LETTERS) activity.applyOverrideConfiguration(Configuration().apply { fontScale = MAX_LETTERS })
}

/** How wide the screen is, measured in letters: a small phone and large letters both make it less. */
@Composable
private fun lettersWide() = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale

/** Room for text and a button side by side. */
@Composable
fun roomy() = lettersWide() >= 330

/** Neither: a small phone with large letters. */
@Composable
fun tight() = lettersWide() < 270

/** [usual] tiles to a row, fewer when their names wouldn't fit. */
@Composable
fun tilesInRow(usual: Int) = lettersWide().let { if (it >= 330) usual else if (it >= 270) usual - 1 else usual - 2 }.coerceAtLeast(2)

/** One line that gets a little smaller rather than being cut. */
@Composable
fun FitText(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, textAlign: TextAlign? = null) = Text(
    text, modifier, color, style = style, textAlign = textAlign, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.6f, maxFontSize = style.fontSize, stepSize = 0.5.sp),
)

@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, textAlign: TextAlign? = null) =
    FitText(AnnotatedString(text), style, modifier, color, textAlign)

/** A name that may take two lines between its words; a single word gets smaller, never broken in two. */
@Composable
fun NameText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    if (' ' in text) Text(text, modifier, color, style = style, textAlign = TextAlign.Center)
    else FitText(text, style, modifier, color, TextAlign.Center)
