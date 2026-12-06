package app.tend.ui

import app.tend.core.tr

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize

/** Spacing scale: every gap in the app is one of these. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** White surface with a soft, low shadow instead of borders. */
fun Modifier.surface(radius: Dp = 24.dp, color: Color = Brand.Card): Modifier = this
    .shadow(10.dp, RoundedCornerShape(radius), ambientColor = Brand.Shade.copy(alpha = 0.05f), spotColor = Brand.Shade.copy(alpha = 0.08f))
    .clip(RoundedCornerShape(radius))
    .background(color)

/**
 * Tap with a gentle press-in and a light haptic tick. Read out as a button ([role]); [label] says what
 * a tap does when the text alone doesn't ("Open the garden").
 */
@Composable
fun Modifier.tappable(haptic: Boolean = true, role: Role? = Role.Button, label: String? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 600f), label = "press")
    val haptics = LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, indication = null, onClickLabel = label, role = role) {
            if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Column(
    modifier.fillMaxWidth().surface().padding(horizontal = 20.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) { content() }

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) = Box(
    modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
        .background(if (enabled) Brand.Moss else Brand.Moss.copy(alpha = 0.25f))
        .then(if (enabled) Modifier.tappable(onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center,
) { Text(text, style = MaterialTheme.typography.titleMedium, color = Brand.OnMoss, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }

/** Quiet alternative to the primary action: tonal, never grey outlines. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) = Box(
    modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
        .background(Brand.Mint.copy(alpha = if (enabled) 0.22f else 0.1f))
        .then(if (enabled) Modifier.tappable(onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center,
) { Text(text, style = MaterialTheme.typography.titleMedium, color = if (enabled) Brand.Moss else Brand.Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }

/** Small pill-shaped action at the end of a row ("Done", "Start"). */
@Composable
fun ChipButton(text: String, onClick: () -> Unit, filled: Boolean = true) = Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    color = if (filled) Brand.OnMoss else Brand.Moss,
    textAlign = TextAlign.Center,
    modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).background(if (filled) Brand.Moss else Brand.Mint.copy(alpha = 0.22f))
        .tappable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
)

@Composable
fun IconButtonSoft(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.size(48.dp).surface(radius = 24.dp).tappable(onClick = onClick),
    contentAlignment = Alignment.Center,
) { Icon(icon, description, tint = Brand.Ink, modifier = Modifier.size(22.dp)) }

/** One-line heads-up with an action: recap ready, permission off, connect Health Connect. */
@Composable
fun Notice(icon: String, title: String, body: String, onClick: () -> Unit, tint: Color = if (icon == "alert") Brand.Coral else Brand.Mint) = Row(
    Modifier.fillMaxWidth().surface().tappable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    TendIcons.Badge(icon, accent = tint)
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
    Icon(TendIcons.vector("chevron"), null, tint = Brand.Muted)
}

/** Every "tend" in a line of copy, in the brand green: the app's name hiding in plain sight. */
fun brandTend(text: String): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    var at = 0
    Regex("""\btend\b""", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
        append(text.substring(at, m.range.first))
        pushStyle(androidx.compose.ui.text.SpanStyle(color = Brand.Moss, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)); append(m.value); pop()
        at = m.range.last + 1
    }
    append(text.substring(at))
}

/** How long every "hold to…" button is held: the same everywhere. */
const val HOLD_SECONDS = 7f

/**
 * A button that has to be held (a few seconds) for [onDone]: for undoing a promise to yourself, like
 * good night. It fills while held; let go early and it empties again.
 */
@Composable
fun HoldToConfirm(label: String, modifier: Modifier = Modifier, seconds: Float = HOLD_SECONDS, onDone: () -> Unit) {
    val progress = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val view = androidx.compose.ui.platform.LocalView.current
    val done = androidx.compose.runtime.remember { booleanArrayOf(false) }
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Brand.Card)
            .border(1.5.dp, Brand.Mint, RoundedCornerShape(50))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val fill = scope.launch {
                        progress.animateTo(1f, androidx.compose.animation.core.tween(((1f - progress.value) * seconds * 1000).toInt(), easing = androidx.compose.animation.core.LinearEasing))
                        if (!done[0]) {
                            done[0] = true
                            view.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM else android.view.HapticFeedbackConstants.LONG_PRESS)
                            onDone()
                        }
                    }
                    tryAwaitRelease()
                    if (progress.value < 1f) { fill.cancel(); scope.launch { progress.animateTo(0f, androidx.compose.animation.core.tween(250)) } }
                })
            }
            // TalkBack: double-tap and hold does it (a long press, still not a plain tap).
            .semantics { onLongClick(label) { onDone(); true } }
            .drawBehind { drawRect(Brand.Mint, size = size.copy(width = size.width * progress.value)) }
            .heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (progress.value > 0f && progress.value < 1f) tr("Keep holding…", "Tartsd még…") else label, style = MaterialTheme.typography.labelLarge, color = Brand.Moss, textAlign = TextAlign.Center)
    }
}

/**
 * A bottom sheet's content: always the same height (most of the screen) and scrolling inside, so a
 * sheet with a few things and one with many open to the same size and nothing jumps.
 */
@Composable
fun Modifier.sheetBody(height: Float = 0.82f): Modifier = this.fillMaxHeight(height).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = Space.xl)


/**
 * A round minus or plus, drawn (a font's glyphs sit off-centre in a circle): 48dp to tap, said as
 * [description] ("5 minutes more"), greyed and inert when not [enabled]. [diameter] is the visible circle.
 */
@Composable
fun StepButton(plus: Boolean, description: String, enabled: Boolean = true, diameter: Dp = 48.dp, onClick: () -> Unit) = Box(
    Modifier.minimumInteractiveComponentSize().size(diameter).clip(androidx.compose.foundation.shape.CircleShape)
        .background(Brand.Mint.copy(alpha = if (enabled) 0.25f else 0.1f))
        .then(if (enabled) Modifier.tappable(onClick = onClick) else Modifier)
        .semantics { contentDescription = description; if (!enabled) disabled() },
    contentAlignment = Alignment.Center,
) {
    androidx.compose.foundation.Canvas(Modifier.size(diameter * 0.28f)) {
        val col = if (enabled) Brand.Moss else Brand.Muted.copy(alpha = 0.4f)
        val w = 2.2.dp.toPx()
        drawLine(col, androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2), w, androidx.compose.ui.graphics.StrokeCap.Round)
        if (plus) drawLine(col, androidx.compose.ui.geometry.Offset(size.width / 2, 0f), androidx.compose.ui.geometry.Offset(size.width / 2, size.height), w, androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

/** The four places of the app, always at hand at the bottom: the garden (home), the week, the shop, friends. */
enum class Tab(val icon: String, val label: String) {
    HOME("sprout", tr("Today", "Ma")),
    WEEK("calendar", tr("Stats", "Statisztika")),
    SHOP("bag", tr("Shop", "Bolt")),
    FRIENDS("friends", tr("Friends", "Barátok")),
}

/** The four places, on a floating card at the bottom, clear of the screen's edges. */
@Composable
fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) = Box(Modifier.fillMaxWidth().background(Brand.Sage).padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
    Row(
        Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(30.dp), ambientColor = Brand.Shade.copy(alpha = 0.08f), spotColor = Brand.Shade.copy(alpha = 0.14f))
            .clip(RoundedCornerShape(30.dp)).background(Brand.Card).padding(horizontal = 6.dp, vertical = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Tab.entries.forEach { t ->
            val on = t == selected
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(24.dp))
                    .semantics { this.selected = on }.tappable(role = Role.Tab) { onSelect(t) }.padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(width = 48.dp, height = 28.dp).clip(RoundedCornerShape(50)).background(if (on) Brand.Picked else Color.Transparent), contentAlignment = Alignment.Center) {
                    TendIcons.Glyph(t.icon, 21.dp, tint = if (on) Brand.Moss else Brand.Muted)
                }
                Text(t.label, style = MaterialTheme.typography.labelMedium.copy(fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp)), color = if (on) Brand.Moss else Brand.Muted, maxLines = 1)
            }
        }
    }
}

/**
 * A column whose last child takes whatever height is left (at least [minLast]), so a page fills the
 * screen when it's short and simply scrolls when it's long.
 */
@Composable
fun FillLastColumn(spacing: Dp, minLast: Dp, modifier: Modifier = Modifier, growLast: Boolean = false, content: @Composable () -> Unit) =
    androidx.compose.ui.layout.Layout(content, modifier) { items, c ->
        val gap = spacing.roundToPx()
        val width = c.maxWidth
        val heads = items.dropLast(1).map { it.measure(androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width)) }
        val used = heads.sumOf { it.height } + gap * (items.size - 1).coerceAtLeast(0)
        val lastHeight = maxOf(minLast.roundToPx(), c.minHeight - used)
        // [growLast]: at least what's left, and taller if it needs to be (the page then scrolls).
        val last = items.lastOrNull()?.measure(
            if (growLast) androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width, minHeight = lastHeight)
            else androidx.compose.ui.unit.Constraints.fixed(width, lastHeight),
        )
        layout(width, used + (last?.height ?: 0)) {
            var y = 0
            heads.forEach { it.place(0, y); y += it.height + gap }
            last?.place(0, y)
        }
    }

/**
 * Every main page's header, the same size and in the same place everywhere: a small line on top (the
 * date, and on home today's minutes), the page's title under it; on the right the coins (a tap opens
 * the shop) and the settings.
 */
@Composable
fun PageHeader(
    title: String,
    coins: Int,
    onCoins: (() -> Unit)?,
    onSettings: () -> Unit,
    overline: @Composable () -> Unit = { Text(dateLine(), style = MaterialTheme.typography.bodyMedium, maxLines = 1) },
) = Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        overline()
        Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
    // The shop grows out of the coins, and closes back into them.
    CoinPill(
        coins,
        Modifier.height(40.dp).then(
            if (onCoins != null) Modifier.sharedPage("shop", source = true).clip(RoundedCornerShape(50)).tappable(label = tr("Open the shop", "A bolt megnyitása")) { ShopFromCoins.on = true; onCoins() } else Modifier,
        ),
    )
    Spacer(Modifier.width(8.dp))
    // Settings open out of the gear, and close back into it.
    IconButtonSoft(TendIcons.vector("gear"), tr("Settings", "Beállítások"), onSettings, Modifier.sharedPage("settings", source = true))
}

/** Today, as the headers say it: "Saturday, December 5" / "december 5., szombat". */
fun dateLine(date: java.time.LocalDate = java.time.LocalDate.now()): String =
    date.format(java.time.format.DateTimeFormatter.ofPattern(tr("EEEE, MMMM d", "MMMM d., EEEE"), app.tend.core.Lang.locale))
