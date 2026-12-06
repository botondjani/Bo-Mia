package app.tend.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/** The pages' shared transition: what stays put between two pages (a garden), and the page it's on. */
@OptIn(ExperimentalSharedTransitionApi::class)
class SharedScopes(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

val LocalShared = compositionLocalOf<SharedScopes?> { null }

/** The same garden on two pages ([key]: its day): it comes forward, it doesn't jump. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedGarden(key: String): Modifier {
    val s = LocalShared.current ?: return this
    return with(s.shared) { this@sharedGarden.sharedElement(rememberSharedContentState("garden-$key"), s.visibility) }
}

/** The rest of a page swims in from one side ([fromLeft]) as it opens, and back out as it closes. */
@Composable
fun Modifier.swimIn(fromLeft: Boolean, delayMs: Int = 0): Modifier {
    val s = LocalShared.current ?: return this
    return with(s.visibility) {
        this@swimIn.animateEnterExit(
            enter = slideInHorizontally(tween(440, delayMs, FastOutSlowInEasing)) { if (fromLeft) -it else it } + fadeIn(tween(300, delayMs)),
            exit = slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { if (fromLeft) -it else it } + fadeOut(tween(200)),
        )
    }
}
