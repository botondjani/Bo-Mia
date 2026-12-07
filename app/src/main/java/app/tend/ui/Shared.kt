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
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch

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

/** Where the pages that open out of a tap were tapped: the gear, the coins, the collection's row. */
val PageOrigins = Origins()

/** Marks where page [key] opens out of (and closes back into). */
fun Modifier.pageOrigin(key: String): Modifier = onGloballyPositioned { PageOrigins.bounds[key] = it.boundsInWindow() }

/**
 * A page opening out of where [key] was tapped as [k] goes from 0 to 1, and closing back into it as it
 * goes back: the frame grows from that spot, the page fades in as it does (the same as [ExpandFrom]).
 */
@Composable
fun ExpandingPage(key: String, k: () -> Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val target = remember { arrayOf(Rect.Zero) }
    val startR = with(LocalDensity.current) { 20.dp.toPx() }
    Box(
        modifier.onPlaced { target[0] = it.boundsInWindow() }
            .graphicsLayer {
                val t = target[0]; val f = PageOrigins.bounds[key] ?: t
                val p = k()
                var sx = 1f; var sy = 1f
                if (t.width > 0f && t.height > 0f && p < 1f) {
                    sx = lerp(f.width, t.width, p) / t.width; sy = lerp(f.height, t.height, p) / t.height
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = sx; scaleY = sy
                    translationX = lerp(f.left, t.left, p) - t.left
                    translationY = lerp(f.top, t.top, p) - t.top
                }
                val r = (lerp(startR, 0f, p) / minOf(sx, sy).coerceAtLeast(0.02f)).coerceAtMost(minOf(t.width, t.height) / 2f)
                shape = RoundedCornerShape(r); clip = p < 1f
            }
            .drawBehind { drawRect(androidx.compose.ui.graphics.lerp(Brand.Card, Brand.Sage, (k() * 2f).coerceAtMost(1f))) },
    ) {
        Box(Modifier.graphicsLayer { alpha = ((k() - 0.3f) / 0.5f).coerceIn(0.004f, 1f) }) { content() }
    }
}

/** A layer over the whole page, for a card opened from deep inside it ([ExpandFrom] with `overPage`). */
class PageOverlay { var content by mutableStateOf<(@Composable () -> Unit)?>(null) }

val LocalPageOverlay = compositionLocalOf<PageOverlay?> { null }

/** The shop was opened from the coins in a header (it grows out of them, and back), not from the tab bar. */
object ShopFromCoins { var on by mutableStateOf(false) }

/** Where the things a card can open out of sit on screen, and which one is open (it steps aside meanwhile). */
class Origins {
    internal val bounds = mutableMapOf<Any, Rect>()
    internal var open by mutableStateOf<Any?>(null)
}

@Composable
fun rememberOrigins() = remember { Origins() }

/** Marks what a card opens out of ([key]: which one); while it's open, it steps aside. */
fun Modifier.origin(o: Origins, key: Any): Modifier =
    onGloballyPositioned { o.bounds[key] = it.boundsInWindow() }.graphicsLayer { alpha = if (o.open == key) 0f else 1f }

/**
 * A card that opens out of what was tapped ([key] in [from]) and, closed, shrinks back into it: it
 * follows the tap instead of just appearing. Call it inside a Box that fills the page ([page]: it becomes
 * the whole page; else a card in the middle). [overPage]: on the page's own layer, when the page's Box isn't at hand.
 * [content] gets the way to close it (back, a tap outside, or its own button).
 */
@Composable
fun ExpandFrom(
    from: Origins, key: Any, onClosed: () -> Unit,
    page: Boolean = false, overPage: Boolean = false,
    fromColor: Color = Brand.Card, color: Color = Brand.Sage,
    content: @Composable (close: () -> Unit) -> Unit,
) {
    val p = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    DisposableEffect(key) { from.open = key; onDispose { if (from.open == key) from.open = null } }
    // Two frames first: the card is built (still unseen), then it grows without a stutter.
    LaunchedEffect(key) { androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }; p.animateTo(1f, tween(if (page) 440 else 400, easing = FastOutSlowInEasing)) }
    val close: () -> Unit = {
        if (!closing) { closing = true; scope.launch { p.animateTo(0f, tween(320, easing = FastOutSlowInEasing)); from.open = null; onClosed() } }
    }
    val body = @Composable {
        androidx.activity.compose.BackHandler { close() }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = p.value }.background(Brand.Shade.copy(alpha = if (page) 0.2f else 0.36f)).pointerInput(Unit) { detectTapGestures { close() } })
            val target = remember { arrayOf(Rect.Zero) }
            val density = LocalDensity.current
            val startR = with(density) { 18.dp.toPx() }
            val endR = with(density) { (if (page) 0.dp else 28.dp).toPx() }
            Box(
                (if (page) Modifier.fillMaxSize() else Modifier.align(Alignment.Center).imePadding().padding(horizontal = 16.dp, vertical = 24.dp).widthIn(max = 460.dp).fillMaxWidth())
                    .onPlaced { target[0] = it.boundsInWindow() }
                    .graphicsLayer {
                        val t = target[0]; val f = from.bounds[key] ?: t
                        val k = p.value
                        var sx = 1f; var sy = 1f
                        if (t.width > 0f && t.height > 0f) {
                            sx = lerp(f.width, t.width, k) / t.width; sy = lerp(f.height, t.height, k) / t.height
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = sx; scaleY = sy
                            translationX = lerp(f.left, t.left, k) - t.left
                            translationY = lerp(f.top, t.top, k) - t.top
                        }
                        // The corners as they look on screen: the tile's at first, the card's at the end.
                        val r = (lerp(startR, endR, k) / minOf(sx, sy).coerceAtLeast(0.02f)).coerceAtMost(minOf(t.width, t.height) / 2f)
                        shape = RoundedCornerShape(r); clip = true
                    }
                    .drawBehind { drawRect(androidx.compose.ui.graphics.lerp(fromColor, color, (p.value * 2f).coerceAtMost(1f))) }
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                // Never quite 0: the content is drawn (and kept) from the first frame, not halfway through.
                Box(Modifier.graphicsLayer { alpha = ((p.value - 0.4f) / 0.6f).coerceIn(0.004f, 1f) }) { content(close) }
            }
        }
    }
    val host = LocalPageOverlay.current
    if (overPage && host != null) {
        SideEffect { host.content = body }
        DisposableEffect(Unit) { onDispose { if (host.content === body) host.content = null } }
    } else body()
}
