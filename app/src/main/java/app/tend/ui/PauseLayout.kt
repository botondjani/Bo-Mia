package app.tend.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tend.core.Avatar
import app.tend.core.Mood

/**
 * The shape every pause shares (the Megállító, the night rest, a growing plant, "Was it worth it?"):
 * which app it's about, one picture in a round, one line, one quiet fact, and the buttons. Centred,
 * nothing else, so it reads at a glance over whatever app is underneath.
 */
@Composable
fun ColumnScope.PauseLayout(
    pkg: String?,
    app: String?,
    note: String?,
    figure: @Composable () -> Unit,
    title: AnnotatedString,
    body: String? = null,
    fact: Pair<String, String>? = null,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    // A phone on its side: the picture beside the words and buttons, so it all fits.
    val c = androidx.compose.ui.platform.LocalConfiguration.current
    if (c.screenWidthDp > c.screenHeightDp && c.screenHeightDp < 520) androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        figure()
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (app != null) PauseApp(pkg, app, note)
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center)
            if (fact != null) PauseFact(fact.first, fact.second)
            Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = buttons)
        }
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (app != null) PauseApp(pkg, app, note)
            figure()
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = TextAlign.Center)
            if (fact != null) PauseFact(fact.first, fact.second)
        }
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
    }
}

/** The app the pause is for, small: its icon, its name, and where this open stands. */
@Composable
private fun PauseApp(pkg: String?, label: String, note: String?) {
    val context = LocalContext.current
    val icon = remember(pkg) {
        pkg?.let { p -> runCatching { context.packageManager.getApplicationIcon(p).let { d -> android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, 96, 96); d.draw(android.graphics.Canvas(b)) } }.asImageBitmap() }.getOrNull() }
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Brand.Card).padding(start = if (icon != null) 6.dp else 14.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Image(icon, null, Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))); Spacer(Modifier.width(8.dp)) }
        Text(listOfNotNull(label, note).joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = Brand.Ink, maxLines = 1)
    }
}

/** One quiet fact under the line (the minutes left, why the wait is longer): an icon and a few words. */
@Composable
private fun PauseFact(icon: String, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    TendIcons.Glyph(icon, 16.dp, tint = Brand.Moss)
    Spacer(Modifier.width(6.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Brand.Moss, textAlign = TextAlign.Center)
}

/**
 * A picture in a soft round, with a ring round it: the wait running out, or a plant's time growing
 * ([progress] 0..1; null: no ring).
 */
@Composable
fun PauseRound(progress: Float?, size: Dp = 136.dp, content: @Composable () -> Unit) {
    val p by animateFloatAsState(progress ?: 0f, tween(900), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().padding(9.dp).clip(CircleShape).background(Brand.Leaf), contentAlignment = Alignment.Center) { content() }
        if (progress != null) Canvas(Modifier.fillMaxSize()) {
            val w = 5.dp.toPx()
            val inset = w / 2
            val arc = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            drawArc(Brand.Mint.copy(alpha = 0.28f), 0f, 360f, false, androidx.compose.ui.geometry.Offset(inset, inset), arc, style = Stroke(w))
            drawArc(Brand.Moss, -90f, 360f * p.coerceIn(0f, 1f), false, androidx.compose.ui.geometry.Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
    }
}

/** Bo in the round, as the moment calls for. */
@Composable
fun PauseBo(avatar: Avatar, mood: Mood, progress: Float? = null) = PauseRound(progress) {
    CharacterView(avatar, mood, 100.dp, lightweight = true)
}
