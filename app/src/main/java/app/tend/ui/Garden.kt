package app.tend.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentHeight
import app.tend.core.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tend.core.Garden
import app.tend.core.Plant
import app.tend.core.Season
import app.tend.core.SpecialTime
import app.tend.core.Species
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- Drawing the plants ----

private val Stem = Color(0xFF4E8A4A)
private val Leaf = Color(0xFF6BAA5A)
private val Dry = Color(0xFF9C7B57)
private val DryHead = Color(0xFF7D6650)
private val Soil = Color(0xFF8A6446)
private val SoilDark = Color(0xFF6E4E37)

/**
 * One plant, standing on the ground at ([cx], [ground]); [unit] is the cell's width. [growth] (0 to 1)
 * draws it part way up, for one still growing. A wilted one is a dry, bent stalk.
 */
fun DrawScope.drawPlant(species: Species, size: Int, grown: Boolean, cx: Float, ground: Float, unit: Float, growth: Float = 1f) {
    val g = growth.coerceIn(0.05f, 1f)
    val h = unit * (0.34f + 0.11f * size) * g
    val head = unit * (0.11f + 0.025f * size) * (0.4f + 0.6f * g)
    if (!grown) {
        // A dry stalk, bent over, its head hanging.
        val p = Path().apply { moveTo(cx, ground); quadraticTo(cx + h * 0.1f, ground - h * 0.8f, cx + h * 0.42f, ground - h * 0.55f) }
        drawPath(p, Dry, style = Stroke(unit * 0.035f, cap = StrokeCap.Round))
        drawCircle(DryHead, head * 0.55f, Offset(cx + h * 0.45f, ground - h * 0.48f))
        drawLine(Dry, Offset(cx, ground - h * 0.3f), Offset(cx - h * 0.18f, ground - h * 0.22f), unit * 0.03f, StrokeCap.Round)
        return
    }
    fun stem(top: Float = ground - h, color: Color = Stem, bend: Float = 0f) =
        drawPath(Path().apply { moveTo(cx, ground); quadraticTo(cx + bend, (ground + top) / 2, cx, top) }, color, style = Stroke(unit * 0.035f, cap = StrokeCap.Round))
    fun leaf(y: Float, right: Boolean, len: Float = h * 0.28f, color: Color = Leaf) {
        val dir = if (right) 1f else -1f
        rotate(dir * 35f, Offset(cx, y)) { drawOval(color, Offset(cx + if (right) 0f else -len, y - len * 0.18f), Size(len, len * 0.36f)) }
    }
    // White petals get a faint edge, so they show on snow and on a white card.
    val edge = Color(0xFF9AA79E)
    fun petals(c: Offset, n: Int, r: Float, len: Float, w: Float, color: Color, turn: Float = 0f) {
        val light = color.luminance() > 0.8f
        for (i in 0 until n) {
            val a = turn + i * 360f / n
            rotate(a, c) {
                drawOval(color, Offset(c.x - w / 2, c.y - r - len), Size(w, len))
                if (light) drawOval(edge, Offset(c.x - w / 2, c.y - r - len), Size(w, len), style = Stroke(unit * 0.006f))
            }
        }
    }
    val top = Offset(cx, ground - h)
    when (species) {
        Species.DAISY -> {
            stem(); leaf(ground - h * 0.35f, true); leaf(ground - h * 0.55f, false)
            petals(top, 10, head * 0.25f, head * 0.85f, head * 0.42f, Color.White)
            drawCircle(Color(0xFFF2C230), head * 0.38f, top)
        }
        Species.LAVENDER -> {
            for (k in -1..1) {
                val x = cx + k * unit * 0.07f
                val t = ground - h * (if (k == 0) 1f else 0.82f)
                drawLine(Stem, Offset(cx, ground), Offset(x, t), unit * 0.025f, StrokeCap.Round)
                for (j in 0 until 5) drawCircle(Color(0xFF9273C9), head * 0.22f, Offset(x + (if (j % 2 == 0) -1 else 1) * head * 0.12f, t + j * head * 0.28f))
            }
        }
        Species.POPPY -> {
            stem(bend = unit * 0.04f); leaf(ground - h * 0.3f, false)
            for (i in 0 until 4) {
                val a = i * PI.toFloat() / 2 + 0.4f
                drawCircle(Color(0xFFE0452E), head * 0.55f, top + Offset(cos(a) * head * 0.42f, sin(a) * head * 0.42f))
            }
            drawCircle(Color(0xFF2B2522), head * 0.28f, top)
        }
        Species.CACTUS -> {
            val w = unit * (0.1f + 0.025f * size)
            val body = Size(w, h * 0.9f)
            drawRoundRect(Color(0xFF5E9E6B), Offset(cx - w / 2, ground - body.height), body, CornerRadius(w / 2))
            if (size >= 2) {
                drawRoundRect(Color(0xFF5E9E6B), Offset(cx + w * 0.3f, ground - body.height * 0.62f), Size(w * 0.75f, w * 0.38f), CornerRadius(w * 0.2f))
                drawRoundRect(Color(0xFF5E9E6B), Offset(cx + w * 0.75f, ground - body.height * 0.85f), Size(w * 0.38f, body.height * 0.3f), CornerRadius(w * 0.2f))
            }
            if (size >= 3) drawCircle(Color(0xFFF28BB0), w * 0.28f, Offset(cx, ground - body.height))
            for (j in 1..3) drawLine(Color(0xFF8BC79A), Offset(cx - w * 0.15f, ground - body.height * j / 4.2f), Offset(cx - w * 0.05f, ground - body.height * j / 4.2f), unit * 0.012f)
        }
        Species.STRAWBERRY -> {
            for (k in -1..1) drawCircle(Leaf, unit * 0.08f, Offset(cx + k * unit * 0.09f, ground - unit * 0.06f - (if (k == 0) unit * 0.04f else 0f)))
            val berries = size.coerceAtMost(3)
            for (b in 0 until berries) {
                val bx = cx + (b - (berries - 1) / 2f) * unit * 0.12f
                val by = ground - unit * 0.02f
                drawPath(Path().apply { moveTo(bx - head * 0.45f, by - head * 0.6f); quadraticTo(bx, by + head * 0.7f, bx + head * 0.45f, by - head * 0.6f); close() }, Color(0xFFE03C4A))
                drawCircle(Color(0xFF4E8A4A), head * 0.18f, Offset(bx, by - head * 0.62f))
                drawCircle(Color(0xFFFFE08A), head * 0.05f, Offset(bx - head * 0.12f, by - head * 0.25f))
                drawCircle(Color(0xFFFFE08A), head * 0.05f, Offset(bx + head * 0.14f, by - head * 0.1f))
            }
        }
        Species.TULIP -> {
            stem(); leaf(ground - h * 0.25f, true, h * 0.45f); leaf(ground - h * 0.18f, false, h * 0.4f)
            val c = Color(0xFFE5508A)
            drawPath(Path().apply {
                moveTo(top.x - head * 0.6f, top.y - head * 0.5f)
                lineTo(top.x - head * 0.25f, top.y - head * 0.15f); lineTo(top.x, top.y - head * 0.65f); lineTo(top.x + head * 0.25f, top.y - head * 0.15f)
                lineTo(top.x + head * 0.6f, top.y - head * 0.5f)
                quadraticTo(top.x + head * 0.65f, top.y + head * 0.45f, top.x, top.y + head * 0.45f)
                quadraticTo(top.x - head * 0.65f, top.y + head * 0.45f, top.x - head * 0.6f, top.y - head * 0.5f)
                close()
            }, c)
        }
        Species.SUNFLOWER -> {
            val tall = ground - h * 1.05f
            stem(tall); leaf(ground - h * 0.4f, true, h * 0.32f); leaf(ground - h * 0.6f, false, h * 0.3f)
            val c = Offset(cx, tall)
            petals(c, 14, head * 0.4f, head * 0.8f, head * 0.34f, Color(0xFFF5C02B))
            drawCircle(Color(0xFF6E4527), head * 0.52f, c)
            drawCircle(Color(0xFF8A5A33), head * 0.3f, c)
        }
        Species.ASTER -> {
            stem(); leaf(ground - h * 0.4f, true); leaf(ground - h * 0.6f, false)
            petals(top, 16, head * 0.22f, head * 0.75f, head * 0.2f, Color(0xFFA77BD8))
            drawCircle(Color(0xFFF2C230), head * 0.3f, top)
        }
        Species.SNOWDROP -> {
            val tip = Offset(cx + h * 0.22f, ground - h * 0.92f)
            drawPath(Path().apply { moveTo(cx, ground); quadraticTo(cx, ground - h * 1.05f, tip.x, tip.y) }, Stem, style = Stroke(unit * 0.03f, cap = StrokeCap.Round))
            leaf(ground - h * 0.15f, false, h * 0.45f, Color(0xFF7FB38E))
            for (k in -1..1) {
                drawOval(Color.White, Offset(tip.x - head * 0.22f + k * head * 0.22f, tip.y), Size(head * 0.44f, head * 0.95f))
                drawOval(edge, Offset(tip.x - head * 0.22f + k * head * 0.22f, tip.y), Size(head * 0.44f, head * 0.95f), style = Stroke(unit * 0.006f))
            }
            drawCircle(Color(0xFF9CCB8E), head * 0.14f, tip)
        }
        Species.PUMPKIN -> {
            val w = unit * (0.16f + 0.04f * size)
            val ph = w * 0.72f
            drawLine(Stem, Offset(cx, ground - ph), Offset(cx + w * 0.08f, ground - ph - w * 0.22f), unit * 0.04f, StrokeCap.Round)
            drawOval(Leaf, Offset(cx + w * 0.1f, ground - ph - w * 0.3f), Size(w * 0.4f, w * 0.2f))
            for (k in -1..1) drawOval(Color(0xFFE9822E), Offset(cx - w / 2 + k * w * 0.18f, ground - ph), Size(w, ph))
            drawOval(Color(0xFFF29A45), Offset(cx - w * 0.25f, ground - ph), Size(w * 0.5f, ph))
            // At its night, a carved face that glows.
            if (size >= 3 && SpecialTime.HALLOWEEN.on(LocalDate.now())) {
                val face = Color(0xFFFFE27A)
                drawCircle(face, w * 0.07f, Offset(cx - w * 0.15f, ground - ph * 0.6f)); drawCircle(face, w * 0.07f, Offset(cx + w * 0.15f, ground - ph * 0.6f))
                drawArc(face, 10f, 160f, false, Offset(cx - w * 0.2f, ground - ph * 0.55f), Size(w * 0.4f, ph * 0.35f), style = Stroke(w * 0.05f))
            }
        }
        Species.HELLEBORE -> {
            stem(bend = -unit * 0.03f); leaf(ground - h * 0.3f, true, h * 0.35f, Color(0xFF3F7A4C)); leaf(ground - h * 0.25f, false, h * 0.35f, Color(0xFF3F7A4C))
            petals(top, 5, head * 0.1f, head * 0.6f, head * 0.6f, Color(0xFFF6E6EC))
            drawCircle(Color(0xFFCFE08A), head * 0.26f, top)
        }
        Species.ST_JOHNS_WORT -> {
            stem(); leaf(ground - h * 0.4f, true); leaf(ground - h * 0.55f, false)
            petals(top, 5, head * 0.12f, head * 0.6f, head * 0.45f, Color(0xFFF7CB2F), 18f)
            for (i in 0 until 12) {
                val a = i * 2 * PI.toFloat() / 12
                drawLine(Color(0xFFE59A1E), top, top + Offset(cos(a) * head * 0.55f, sin(a) * head * 0.55f), unit * 0.008f)
            }
            drawCircle(Color(0xFFE59A1E), head * 0.14f, top)
        }
    }
}

/** A decoration, standing on the ground at ([cx], [ground]); [u] is a garden cell's width. */
fun DrawScope.drawDecor(d: app.tend.core.Decor, cx: Float, ground: Float, u: Float) {
    val wood = Color(0xFFB98552); val woodDark = Color(0xFF8E6237); val stone = Color(0xFFB9BDB8); val stoneDark = Color(0xFF8F948E)
    when (d) {
        app.tend.core.Decor.FENCE -> {
            drawRect(woodDark, Offset(cx - u * 0.45f, ground - u * 0.22f), Size(u * 0.9f, u * 0.04f))
            drawRect(woodDark, Offset(cx - u * 0.45f, ground - u * 0.12f), Size(u * 0.9f, u * 0.04f))
            for (k in 0..4) {
                val x = cx - u * 0.42f + k * u * 0.2f
                drawPath(Path().apply { moveTo(x, ground); lineTo(x, ground - u * 0.3f); lineTo(x + u * 0.04f, ground - u * 0.35f); lineTo(x + u * 0.08f, ground - u * 0.3f); lineTo(x + u * 0.08f, ground); close() }, Color(0xFFF3EEE2))
            }
        }
        app.tend.core.Decor.WATERING_CAN -> {
            val c = Color(0xFF6FA3C8)
            drawRoundRect(c, Offset(cx - u * 0.13f, ground - u * 0.2f), Size(u * 0.26f, u * 0.2f), CornerRadius(u * 0.04f))
            drawLine(c, Offset(cx + u * 0.12f, ground - u * 0.08f), Offset(cx + u * 0.27f, ground - u * 0.24f), u * 0.035f, StrokeCap.Round)
            drawArc(c, 180f, 180f, false, Offset(cx - u * 0.1f, ground - u * 0.3f), Size(u * 0.2f, u * 0.2f), style = Stroke(u * 0.025f))
        }
        app.tend.core.Decor.BENCH -> {
            drawRect(wood, Offset(cx - u * 0.38f, ground - u * 0.2f), Size(u * 0.76f, u * 0.05f))
            drawRect(wood, Offset(cx - u * 0.38f, ground - u * 0.34f), Size(u * 0.76f, u * 0.05f))
            for (x in listOf(-0.34f, 0.3f)) drawRect(woodDark, Offset(cx + u * x, ground - u * 0.34f), Size(u * 0.04f, u * 0.34f))
        }
        app.tend.core.Decor.LANTERN -> {
            drawLine(Color(0xFF3E4A42), Offset(cx, ground), Offset(cx, ground - u * 0.5f), u * 0.025f)
            drawCircle(Color(0xFFFFE08A).copy(alpha = 0.35f), u * 0.12f, Offset(cx, ground - u * 0.56f))
            drawRoundRect(Color(0xFFFFE08A), Offset(cx - u * 0.06f, ground - u * 0.64f), Size(u * 0.12f, u * 0.14f), CornerRadius(u * 0.02f))
            drawRect(Color(0xFF3E4A42), Offset(cx - u * 0.08f, ground - u * 0.67f), Size(u * 0.16f, u * 0.03f))
        }
        app.tend.core.Decor.BIRDHOUSE -> {
            drawLine(woodDark, Offset(cx, ground), Offset(cx, ground - u * 0.35f), u * 0.04f)
            drawRect(wood, Offset(cx - u * 0.1f, ground - u * 0.52f), Size(u * 0.2f, u * 0.18f))
            drawPath(Path().apply { moveTo(cx - u * 0.14f, ground - u * 0.5f); lineTo(cx, ground - u * 0.64f); lineTo(cx + u * 0.14f, ground - u * 0.5f); close() }, Color(0xFFC0532E))
            drawCircle(Color(0xFF4A3424), u * 0.035f, Offset(cx, ground - u * 0.44f))
        }
        app.tend.core.Decor.BIRDBATH -> {
            drawRect(stoneDark, Offset(cx - u * 0.04f, ground - u * 0.25f), Size(u * 0.08f, u * 0.25f))
            drawOval(stone, Offset(cx - u * 0.2f, ground - u * 0.32f), Size(u * 0.4f, u * 0.1f))
            drawOval(Color(0xFF9CCBE3), Offset(cx - u * 0.15f, ground - u * 0.31f), Size(u * 0.3f, u * 0.06f))
            drawCircle(Color(0xFF6E8C9E), u * 0.035f, Offset(cx + u * 0.1f, ground - u * 0.37f))
        }
        app.tend.core.Decor.GNOME -> {
            drawOval(Color(0xFF4F7FBF), Offset(cx - u * 0.1f, ground - u * 0.2f), Size(u * 0.2f, u * 0.2f))
            drawOval(Color.White, Offset(cx - u * 0.08f, ground - u * 0.25f), Size(u * 0.16f, u * 0.12f))
            drawCircle(Color(0xFFF2C9A5), u * 0.05f, Offset(cx, ground - u * 0.27f))
            drawPath(Path().apply { moveTo(cx - u * 0.08f, ground - u * 0.29f); lineTo(cx, ground - u * 0.5f); lineTo(cx + u * 0.08f, ground - u * 0.29f); close() }, Color(0xFFD94A3D))
        }
        app.tend.core.Decor.SCARECROW -> {
            drawLine(woodDark, Offset(cx, ground), Offset(cx, ground - u * 0.62f), u * 0.04f)
            drawLine(woodDark, Offset(cx - u * 0.22f, ground - u * 0.42f), Offset(cx + u * 0.22f, ground - u * 0.42f), u * 0.035f)
            drawRect(Color(0xFF6C8DB5), Offset(cx - u * 0.12f, ground - u * 0.46f), Size(u * 0.24f, u * 0.2f))
            drawCircle(Color(0xFFE8D29A), u * 0.07f, Offset(cx, ground - u * 0.55f))
            drawRect(Color(0xFF8A6A3A), Offset(cx - u * 0.11f, ground - u * 0.64f), Size(u * 0.22f, u * 0.03f))
            drawRect(Color(0xFF8A6A3A), Offset(cx - u * 0.06f, ground - u * 0.7f), Size(u * 0.12f, u * 0.07f))
        }
        app.tend.core.Decor.SNOWMAN -> {
            drawCircle(Color.White, u * 0.13f, Offset(cx, ground - u * 0.13f)); drawCircle(Color(0xFFDCE4E8), u * 0.13f, Offset(cx, ground - u * 0.13f), style = Stroke(u * 0.008f))
            drawCircle(Color.White, u * 0.09f, Offset(cx, ground - u * 0.33f)); drawCircle(Color(0xFFDCE4E8), u * 0.09f, Offset(cx, ground - u * 0.33f), style = Stroke(u * 0.008f))
            drawCircle(Color(0xFF2B2522), u * 0.012f, Offset(cx - u * 0.03f, ground - u * 0.35f)); drawCircle(Color(0xFF2B2522), u * 0.012f, Offset(cx + u * 0.03f, ground - u * 0.35f))
            drawPath(Path().apply { moveTo(cx, ground - u * 0.32f); lineTo(cx + u * 0.08f, ground - u * 0.31f); lineTo(cx, ground - u * 0.3f); close() }, Color(0xFFE9822E))
            drawRect(Color(0xFFD94A3D), Offset(cx - u * 0.09f, ground - u * 0.26f), Size(u * 0.18f, u * 0.03f))
        }
        app.tend.core.Decor.JACK_O_LANTERN -> {
            drawCircle(Color(0xFFFFB347).copy(alpha = 0.3f), u * 0.2f, Offset(cx, ground - u * 0.1f))
            for (k in -1..1) drawOval(Color(0xFFE9822E), Offset(cx - u * 0.12f + k * u * 0.05f, ground - u * 0.2f), Size(u * 0.24f, u * 0.2f))
            val face = Color(0xFFFFE27A)
            drawPath(Path().apply { moveTo(cx - u * 0.08f, ground - u * 0.14f); lineTo(cx - u * 0.04f, ground - u * 0.16f); lineTo(cx - u * 0.05f, ground - u * 0.11f); close() }, face)
            drawPath(Path().apply { moveTo(cx + u * 0.08f, ground - u * 0.14f); lineTo(cx + u * 0.04f, ground - u * 0.16f); lineTo(cx + u * 0.05f, ground - u * 0.11f); close() }, face)
            drawArc(face, 10f, 160f, false, Offset(cx - u * 0.07f, ground - u * 0.11f), Size(u * 0.14f, u * 0.07f), style = Stroke(u * 0.02f))
            drawLine(Stem, Offset(cx, ground - u * 0.2f), Offset(cx + u * 0.02f, ground - u * 0.25f), u * 0.025f, StrokeCap.Round)
        }
        app.tend.core.Decor.ADVENT_TREE -> {
            drawRect(woodDark, Offset(cx - u * 0.03f, ground - u * 0.08f), Size(u * 0.06f, u * 0.08f))
            for (k in 0..2) {
                val w = u * (0.34f - k * 0.08f); val y = ground - u * (0.08f + k * 0.15f)
                drawPath(Path().apply { moveTo(cx - w / 2, y); lineTo(cx, y - u * 0.22f); lineTo(cx + w / 2, y); close() }, Color(0xFF2F6B45))
            }
            listOf(-0.1f to 0.14f, 0.08f to 0.2f, -0.05f to 0.32f, 0.06f to 0.4f, 0.12f to 0.1f).forEachIndexed { i, (dx, dy) ->
                val col = listOf(Color(0xFFFFD36B), Color(0xFFE85A4F), Color(0xFF8FD3AE))[i % 3]
                drawCircle(col, u * 0.022f, Offset(cx + u * dx, ground - u * dy))
            }
            drawCircle(Color(0xFFFFD36B), u * 0.035f, Offset(cx, ground - u * 0.53f))
        }
        app.tend.core.Decor.FIREFLY_JAR -> {
            drawRoundRect(Color(0xFFDDEFF0).copy(alpha = 0.8f), Offset(cx - u * 0.09f, ground - u * 0.26f), Size(u * 0.18f, u * 0.26f), CornerRadius(u * 0.04f))
            drawRect(Color(0xFF8E6237), Offset(cx - u * 0.08f, ground - u * 0.3f), Size(u * 0.16f, u * 0.04f))
            for ((dx, dy) in listOf(-0.03f to 0.08f, 0.04f to 0.14f, -0.02f to 0.19f)) {
                drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.5f), u * 0.03f, Offset(cx + u * dx, ground - u * dy)); drawCircle(Color(0xFFFFF6C8), u * 0.012f, Offset(cx + u * dx, ground - u * dy))
            }
        }
    }
}

/** A decoration on its own, for the shop. */
@Composable
fun DecorIcon(d: app.tend.core.Decor, size: androidx.compose.ui.unit.Dp) = Canvas(Modifier.size(size).clip(CircleShape).background(Brand.Leaf)) {
    drawDecor(d, this.size.width / 2, this.size.height * 0.84f, this.size.width * 1.1f)
}

/** A seed's look on its own (in the shop and the picker): grown, of a good size, on a little mound. */
@Composable
fun SpeciesIcon(species: Species, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size).clip(CircleShape).background(Brand.Leaf)) {
    val unit = this.size.width
    val ground = this.size.height * 0.86f
    drawOval(Soil, Offset(unit * 0.22f, ground - unit * 0.05f), Size(unit * 0.56f, unit * 0.12f))
    drawPlant(species, 3, true, unit / 2, ground, unit * 1.05f)
}

// ---- The garden ----

/** The ground's colours for a season. */
private fun groundOf(s: Season): Pair<Color, Color> = when (s) {
    Season.SPRING -> Color(0xFFB9DE9A) to Color(0xFFA6D184)
    Season.SUMMER -> Color(0xFF9CCB76) to Color(0xFF8BBE64)
    Season.AUTUMN -> Color(0xFFC9C27E) to Color(0xFFB9AE68)
    Season.WINTER -> Color(0xFFEFF4F7) to Color(0xFFDCE7EE)
}

/** Plants per row in the garden. */
const val GARDEN_COLUMNS = 5

/** A row's height, in cells: room for the tallest sunflower under the bed above. */
private const val ROW = 1.22f

/** The strip along the front where the decorations stand, in cells. */
private const val DECOR_ROW = 0.85f

/** The garden's decorations, so every garden picture shows them without passing them through. */
val LocalDecor = androidx.compose.runtime.compositionLocalOf<Set<app.tend.core.Decor>> { emptySet() }

/**
 * The garden: [plants] in rows of [GARDEN_COLUMNS], oldest first, on the season's ground, with what
 * the season and any special time add (a light dusting of snow, autumn leaves, Advent's little lights).
 * [minRows] keeps a few empty beds in view; a tap on a plant calls [onTap].
 */
@Composable
fun GardenBed(plants: List<Plant>, modifier: Modifier = Modifier, date: LocalDate = LocalDate.now(), minRows: Int = 2, decor: Collection<app.tend.core.Decor> = LocalDecor.current, onTap: ((Plant) -> Unit)? = null) {
    val season = Season.of(date)
    val special = SpecialTime.on(date)
    val rows = maxOf(minRows, (plants.size + GARDEN_COLUMNS - 1) / GARDEN_COLUMNS)
    val (ground, stripe) = groundOf(season)
    Canvas(
        modifier.fillMaxWidth().aspectRatio(GARDEN_COLUMNS / (rows * ROW + 0.35f + if (decor.isEmpty()) 0f else DECOR_ROW)).clip(RoundedCornerShape(24.dp))
            .then(if (onTap != null) Modifier.pointerInput(plants) {
                detectTapGestures { at ->
                    val cell = size.width / GARDEN_COLUMNS
                    val top = cell * 0.35f
                    val c = (at.x / cell).toInt().coerceIn(0, GARDEN_COLUMNS - 1)
                    val r = ((at.y - top) / (cell * ROW)).toInt()
                    plants.getOrNull(r * GARDEN_COLUMNS + c)?.let(onTap)
                }
            } else Modifier)
            .semantics { contentDescription = gardenDescription(plants, decor, season, special) },
    ) {
        drawRect(ground)
        val cell = size.width / GARDEN_COLUMNS
        val top = cell * 0.35f
        // Soft stripes, like a mown lawn (or ploughed snow).
        for (r in 0..rows) drawRect(stripe, Offset(0f, top + r * cell * ROW - cell * 0.12f), Size(size.width, cell * 0.24f))
        // The season's own touch on the ground.
        val seed = 7
        for (i in 0 until 26) {
            val x = ((i * 73 + seed * 31) % 100) / 100f * size.width
            val y = ((i * 41 + seed * 17) % 100) / 100f * size.height
            when (season) {
                Season.SPRING -> drawCircle(if (i % 2 == 0) Color(0xFFFFF4B8) else Color.White, cell * 0.018f, Offset(x, y))
                Season.SUMMER -> drawLine(Color(0xFF7CB257), Offset(x, y), Offset(x + cell * 0.02f, y - cell * 0.05f), cell * 0.012f)
                Season.AUTUMN -> drawOval(if (i % 3 == 0) Color(0xFFD9822B) else Color(0xFFC0532E), Offset(x, y), Size(cell * 0.06f, cell * 0.035f))
                Season.WINTER -> drawCircle(Color.White, cell * 0.022f, Offset(x, y))
            }
        }
        // The beds and what grows in them.
        for (r in 0 until rows) for (c in 0 until GARDEN_COLUMNS) {
            val cx = (c + 0.5f) * cell
            val gy = top + (r + 0.78f) * cell * ROW
            drawOval(Soil, Offset(cx - cell * 0.32f, gy - cell * 0.07f), Size(cell * 0.64f, cell * 0.16f))
            drawOval(SoilDark, Offset(cx - cell * 0.26f, gy - cell * 0.02f), Size(cell * 0.52f, cell * 0.07f))
            if (season == Season.WINTER) drawOval(Color.White.copy(alpha = 0.7f), Offset(cx - cell * 0.28f, gy - cell * 0.075f), Size(cell * 0.4f, cell * 0.06f))
            plants.getOrNull(r * GARDEN_COLUMNS + c)?.let { p -> drawPlant(p.species, p.size, p.grown, cx, gy, cell) }
        }
        // The decorations along the front, evenly spaced.
        if (decor.isNotEmpty()) {
            val gy = size.height - cell * 0.12f
            val shown = decor.sortedBy { it.ordinal }
            shown.forEachIndexed { i, d -> drawDecor(d, (i + 0.5f) * size.width / shown.size, gy, cell.coerceAtMost(size.width / shown.size * 1.3f)) }
        }
        // A special time over it all.
        when (special) {
            SpecialTime.ADVENT -> {
                // A string of warm little lights along the top.
                val path = Path().apply { moveTo(0f, cell * 0.12f); quadraticTo(size.width / 2, cell * 0.36f, size.width, cell * 0.12f) }
                drawPath(path, Color(0xFF3E5A44), style = Stroke(cell * 0.012f))
                for (i in 1 until 12) {
                    val t = i / 12f
                    val x = t * size.width
                    val y = cell * 0.12f + (cell * 0.24f) * 4 * t * (1 - t) * 0.5f + cell * 0.05f
                    val col = listOf(Color(0xFFFFD36B), Color(0xFFE85A4F), Color(0xFF8FD3AE))[i % 3]
                    drawCircle(col.copy(alpha = 0.35f), cell * 0.05f, Offset(x, y)); drawCircle(col, cell * 0.024f, Offset(x, y))
                }
            }
            SpecialTime.HALLOWEEN -> drawRect(Color(0xFF3B2B5C).copy(alpha = 0.12f))
            SpecialTime.MIDSUMMER -> for (i in 0 until 14) {
                val x = ((i * 59 + 13) % 100) / 100f * size.width
                val y = ((i * 37 + 29) % 100) / 100f * size.height
                drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.4f), cell * 0.05f, Offset(x, y)); drawCircle(Color(0xFFFFF6C8), cell * 0.018f, Offset(x, y))
            }
            null -> Unit
        }
        // In the dark theme, dusk: the same garden, a little dimmer, so it doesn't glare.
        if (Brand.dark) drawRect(Color(0xFF0A0F0C).copy(alpha = 0.18f))
    }
}

/** The garden in words, for screen readers: "Winter garden, Advent. 2 plants · 1 h 10 min · 1 wilted. Daisy, daisy. Decorations: fence." */
private fun gardenDescription(plants: List<Plant>, decor: Collection<app.tend.core.Decor>, season: Season, special: SpecialTime?): String {
    val head = tr("${season.title} garden", "Kert, ${season.title.lowercase()}") + (special?.let { ", ${it.title}" } ?: "") + ". "
    val body = if (plants.isEmpty()) tr("Nothing planted yet.", "Még nincs ültetve semmi.") else gardenLine(plants) + ". " +
        plants.groupBy { it.species }.entries.joinToString(", ") { (sp, l) -> "${sp.title} ${l.size}" } + "."
    val things = if (decor.isEmpty()) "" else tr(" Decorations: ", " Díszek: ") + decor.sortedBy { it.ordinal }.joinToString(", ") { it.title.lowercase() } + "."
    return head + body + things
}

/** A few words for a stretch of the garden: "4 plants · 95 min · 1 wilted". */
fun gardenLine(plants: List<Plant>): String {
    val s = Garden.summary(plants)
    val wilted = if (s.wilted > 0) tr(" · ${s.wilted} wilted", " · ${s.wilted} elhervadt") else ""
    return tr("${s.grown} plant${if (s.grown == 1) "" else "s"} · ${hours(s.minutes)}", "${s.grown} növény · ${hours(s.minutes)}") + wilted
}

private fun hours(m: Int) = if (m >= 60) tr("${m / 60} h ${m % 60} min", "${m / 60} ó ${m % 60} p") else tr("$m min", "$m perc")

/** The coins, as a small pill. */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) = Row(
    modifier.clip(RoundedCornerShape(50)).background(Brand.Card).padding(horizontal = 10.dp, vertical = 5.dp)
        .clearAndSetSemantics { contentDescription = tr("$coins coins", "$coins érme") },
    verticalAlignment = Alignment.CenterVertically,
) {
    CoinIcon(16.dp)
    Spacer(Modifier.width(5.dp))
    Text("$coins", style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
}

/** A coin: gold, with a little sprout stamped on it. */
@Composable
fun CoinIcon(size: androidx.compose.ui.unit.Dp) = Canvas(Modifier.size(size)) {
    val r = this.size.minDimension / 2
    val c = center
    drawCircle(Color(0xFFD9A23A), r, c)
    drawCircle(Color(0xFFF2C452), r * 0.82f, c)
    drawLine(Color(0xFFB07E22), c + Offset(0f, r * 0.45f), c + Offset(0f, -r * 0.15f), r * 0.16f, StrokeCap.Round)
    drawOval(Color(0xFFB07E22), c + Offset(-r * 0.5f, -r * 0.45f), Size(r * 0.5f, r * 0.28f))
    drawOval(Color(0xFFB07E22), c + Offset(0f, -r * 0.55f), Size(r * 0.5f, r * 0.28f))
}

/**
 * The garden page: the day, the week, the month or everything; what grew and what wilted; a plant
 * tapped says when and how long. The seed shop is one tap away.
 */
@Composable
fun GardenScreen(plants: List<Plant>, coins: Int, onShop: () -> Unit, onBack: () -> Unit) {
    var span by rememberSaveable { mutableStateOf(1) }
    var picked by remember { mutableStateOf<Plant?>(null) }
    val today = LocalDate.now()
    val from = when (span) { 0 -> today; 1 -> today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)); 2 -> today.withDayOfMonth(1); else -> LocalDate.MIN }
    val shown = plants.filter { it.date() >= from }
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(12.dp))
            Text(tr("Your garden", "A kerted"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            CoinPill(coins)
        }
        SeasonLine(today)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(tr("Today", "Ma"), tr("Week", "Hét"), tr("Month", "Hónap"), tr("All", "Mind")).forEachIndexed { i, label ->
                Text(
                    label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    color = if (span == i) Brand.OnMoss else Brand.Moss,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (span == i) Brand.Moss else Color.Transparent)
                        .semantics { selected = span == i }.tappable(role = Role.Tab) { span = i; picked = null }.heightIn(min = 48.dp).wrapContentHeight(),
                )
            }
        }
        Text(if (shown.isEmpty()) tr("Nothing yet. Put the phone down, and something grows.", "Még semmi. Tedd le a telefont, és nő valami.") else gardenLine(shown), style = MaterialTheme.typography.bodyLarge)
        GardenBed(shown, minRows = 3) { picked = it }
        picked?.let { p ->
            val at = java.time.Instant.ofEpochMilli(p.start).atZone(java.time.ZoneId.systemDefault())
            Row(Modifier.fillMaxWidth().surface(radius = 20.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                SpeciesIcon(p.species, 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.species.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "%s · %d:%02d · %s".format(at.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern(tr("MMM d", "MMM d."), app.tend.core.Lang.locale)), at.hour, at.minute, hours(p.minutes)) +
                            if (p.grown) "" else tr(" · wilted", " · elhervadt"),
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                    )
                }
            }
        }
        PrimaryButton(tr("Shop", "Bolt"), onShop, modifier = Modifier.fillMaxWidth())
    }
}

/** The season, and the special time if one is on: "Winter · Advent, 22 more days". */
@Composable
fun SeasonLine(date: LocalDate) {
    val special = SpecialTime.on(date)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(Season.of(date).title, style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
        special?.let {
            Text(" · ${it.title}", style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
            Text(tr(" · ${it.daysLeft(date)} more days", " · még ${it.daysLeft(date)} nap"), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        }
    }
}

/** One thing for sale: what it looks like, its name, when it's sold, and the price or what it is to you. */
@Composable
private fun ShopTile(
    title: String, whenSold: String?, price: Int, coins: Int, owned: Boolean, forSale: Boolean, modifier: Modifier,
    ownedLabel: String = tr("Yours", "Megvan"), onOwned: (() -> Unit)? = null, onBuy: () -> Unit, picture: @Composable () -> Unit,
) = Column(
    modifier.surface(radius = 18.dp).then(if (owned && onOwned != null) Modifier.tappable(label = ownedLabel, onClick = onOwned) else Modifier).padding(horizontal = 6.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    picture()
    Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
    // Only what's seasonal says when; the rest is sold all year.
    whenSold?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center, maxLines = 2) }
    // Tiles side by side are the same height: the price sits at the bottom of both.
    Spacer(Modifier.weight(1f))
    when {
        owned -> Text(ownedLabel, style = MaterialTheme.typography.labelMedium, color = Brand.Moss, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
        !forSale -> Text(tr("Not now", "Most nem"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
        else -> Row(
            Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(50)).background(if (coins >= price) Brand.Moss else Brand.Mint.copy(alpha = 0.3f))
                .clearAndSetSemantics { contentDescription = tr("Buy $title, $price coins", "$title megvétele, $price érme") }
                .tappable(onClick = onBuy).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoinIcon(13.dp)
            Spacer(Modifier.width(4.dp))
            Text("$price", style = MaterialTheme.typography.labelMedium, color = if (coins >= price) Brand.OnMoss else Brand.Moss)
        }
    }
}

/** Tiles three to a row. */
@Composable
private fun <T> TileGrid(items: List<T>, tile: @Composable (T, Modifier) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items.chunked(3).forEach { row ->
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * The shop, in four parts: seeds, things for the garden, things for the companion, and what's
 * special right now (the season's, and a special time's, with how long it lasts).
 */
@Composable
fun ShopScreen(
    avatar: app.tend.core.Avatar, coins: Int,
    seeds: Set<Species>, decor: Set<app.tend.core.Decor>, outfits: Set<app.tend.core.Outfit>, worn: Set<app.tend.core.Outfit>,
    onBuySeed: (Species) -> Boolean, onBuyDecor: (app.tend.core.Decor) -> Boolean, onBuyOutfit: (app.tend.core.Outfit) -> Boolean, onWear: (app.tend.core.Outfit) -> Unit,
    onBack: () -> Unit,
) {
    val today = LocalDate.now()
    var tab by rememberSaveable { mutableStateOf(if (SpecialTime.on(today) != null) 3 else 0) }
    var note by remember { mutableStateOf<String?>(null) }
    fun buy(price: Int, ok: Boolean) { note = if (ok) null else tr("Not enough coins yet: ${price - coins} more.", "Még nincs elég érméd: hiányzik ${price - coins}.") }
    val season = app.tend.core.Season.of(today)
    val special = SpecialTime.on(today)
    @Composable fun OutfitTile(o: app.tend.core.Outfit, m: Modifier) =
        ShopTile(
            o.title, o.whenSold, o.price, coins, o in outfits, o.forSale(today), m,
            ownedLabel = if (o in worn) tr("Wearing", "Rajta van") else tr("Put on", "Felveszi"), onOwned = { onWear(o) },
            onBuy = { buy(o.price, onBuyOutfit(o)) },
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalAccessories provides setOf(o.accessory)) { CharacterView(avatar, app.tend.core.Mood.HAPPY, 52.dp, lightweight = true) }
        }
    // Any mix of seeds, decorations and outfits, as tiles in one grid.
    @Composable fun Tile(item: Any, m: Modifier) = when (item) {
        is Species -> ShopTile(item.title, item.whenSold, item.price, coins, item in seeds, item.forSale(today), m, onBuy = { buy(item.price, onBuySeed(item)) }) { SpeciesIcon(item, 52.dp) }
        is app.tend.core.Decor -> ShopTile(item.title, item.whenSold, item.price, coins, item in decor, item.forSale(today), m, ownedLabel = tr("In the garden", "Kertben"), onBuy = { buy(item.price, onBuyDecor(item)) }) { DecorIcon(item, 52.dp) }
        is app.tend.core.Outfit -> OutfitTile(item, m)
        else -> Unit
    }
    @Composable fun Items(list: List<Any>) = TileGrid(list) { item, m -> Tile(item, m) }
    @Composable fun Seeds(list: List<Species>) = Items(list)
    @Composable fun Decors(list: List<app.tend.core.Decor>) = Items(list)
    @Composable fun Outfits(list: List<app.tend.core.Outfit>) = Items(list)
    // Not owned and on sale now first; then the rest of the year's; owned last.
    fun <T> sorted(list: List<T>, owned: (T) -> Boolean, sale: (T) -> Boolean) = list.sortedBy { if (owned(it)) 2 else if (sale(it)) 0 else 1 }
    Column(
        Modifier.fillMaxSize().background(Brand.Sage).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButtonSoft(TendIcons.vector("back"), tr("Back", "Vissza"), onBack)
            Spacer(Modifier.width(12.dp))
            Text(tr("Shop", "Bolt"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            CoinPill(coins)
        }
        Text(tr("1 minute grown = 1 coin. What you buy stays yours.", "1 perc növekedés = 1 érme. Amit veszel, megmarad."), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brand.Card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(tr("Seeds", "Magok"), tr("Garden", "Kert"), avatar.displayName, tr("Special", "Különleges")).forEachIndexed { i, label ->
                Text(
                    label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1,
                    color = if (tab == i) Brand.OnMoss else Brand.Moss,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (tab == i) Brand.Moss else Color.Transparent)
                        .semantics { selected = tab == i }.tappable(role = Role.Tab) { tab = i; note = null }.heightIn(min = 48.dp).wrapContentHeight(),
                )
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Warn, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        when (tab) {
            0 -> Seeds(sorted(Species.entries, { it in seeds }, { it.forSale(today) }))
            1 -> Decors(sorted(app.tend.core.Decor.entries, { it in decor }, { it.forSale(today) }))
            2 -> {
                // The companion as they are now, then what they can wear: tap one you have to put it on or take it off.
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalAccessories provides worn.map { it.accessory }.toSet()) { CharacterView(avatar, app.tend.core.Mood.HAPPY, 88.dp) }
                }
                Outfits(sorted(app.tend.core.Outfit.entries, { it in outfits }, { it.forSale(today) }))
            }
            else -> {
                // What's only now: the special time (and how long it lasts), then the season's.
                if (special != null) {
                    Row(Modifier.fillMaxWidth().surface(radius = 18.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(special.title, style = MaterialTheme.typography.titleMedium, color = Brand.Moss)
                            Text(special.line, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(tr("${special.daysLeft(today)} days left", "még ${special.daysLeft(today)} nap"), style = MaterialTheme.typography.labelMedium, color = Brand.Warn)
                    }
                    Items(Species.entries.filter { it.special == special } + app.tend.core.Decor.entries.filter { it.special == special } + app.tend.core.Outfit.entries.filter { it.special == special })
                } else {
                    val next = SpecialTime.entries.minByOrNull { st -> (1..366).first { st.on(today.plusDays(it.toLong())) } }
                    next?.let { st ->
                        val inDays = (1..366).first { st.on(today.plusDays(it.toLong())) }
                        Text(tr("Next: ${st.title}, in $inDays days.", "Legközelebb: ${st.title}, $inDays nap múlva."), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(tr("THIS SEASON: ${season.title.uppercase()}", "EZ AZ ÉVSZAK: ${season.title.uppercase()}"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 2.dp))
                Items(Species.entries.filter { it.season == season } + app.tend.core.Decor.entries.filter { it.season == season } + app.tend.core.Outfit.entries.filter { it.season == season })
            }
        }
    }
}

/** The seeds to plant, in a row: the chosen one ringed. */
@Composable
fun SeedPicker(seeds: List<Species>, chosen: Species, onPick: (Species) -> Unit, onMore: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
) {
    seeds.forEach { s ->
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(if (s == chosen) Brand.Mint.copy(alpha = 0.35f) else Color.Transparent)
                .border(2.dp, if (s == chosen) Brand.Moss else Color.Transparent, RoundedCornerShape(16.dp))
                .semantics { selected = s == chosen }.tappable(role = Role.RadioButton) { onPick(s) }.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SpeciesIcon(s, 44.dp)
            Text(s.title, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp), color = if (s == chosen) Brand.Ink else Brand.Muted, maxLines = 2, minLines = 2, modifier = Modifier.widthIn(min = 76.dp), textAlign = TextAlign.Center)
        }
    }
    // More seeds: to the shop.
    if (onMore != null) Column(
        Modifier.clip(RoundedCornerShape(16.dp)).tappable(label = tr("Open the shop", "A bolt megnyitása"), onClick = onMore).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).border(1.5.dp, Brand.Mint, CircleShape), contentAlignment = Alignment.Center) {
            Icon(TendIcons.vector("plus"), null, tint = Brand.Moss, modifier = Modifier.size(20.dp))
        }
        Text(tr("More seeds", "Több mag"), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp), color = Brand.Moss, maxLines = 2, minLines = 2, modifier = Modifier.widthIn(min = 76.dp), textAlign = TextAlign.Center)
    }
}

/** The plant growing during a session: from a sprout to full size as the minutes pass. */
@Composable
fun GrowingPlant(species: Species, minutes: Int, progress: Float, modifier: Modifier = Modifier) = Canvas(modifier) {
    val unit = size.width
    val ground = size.height * 0.9f
    drawOval(Soil, Offset(unit * 0.18f, ground - unit * 0.06f), Size(unit * 0.64f, unit * 0.14f))
    drawOval(SoilDark, Offset(unit * 0.26f, ground - unit * 0.01f), Size(unit * 0.48f, unit * 0.06f))
    drawPlant(species, Plant(0, minutes, species, true).size, true, unit / 2, ground, unit, growth = 0.3f + 0.7f * progress)
}

/** Home's garden card: today's plants (or a word on what to do), the coins, and the way in. */
@Composable
fun TodayGardenCard(today: List<Plant>, coins: Int, onOpen: () -> Unit) = Column(
    Modifier.fillMaxWidth().surface(radius = 24.dp).tappable(label = tr("Open the garden", "A kert megnyitása"), onClick = onOpen).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("TODAY'S GARDEN", "A MAI KERT"), style = MaterialTheme.typography.labelSmall)
            Text(if (today.isEmpty()) tr("Nothing yet. Put the phone down.", "Még semmi. Tedd le a telefont.") else gardenLine(today), style = MaterialTheme.typography.bodyMedium)
        }
        CoinPill(coins)
    }
    GardenBed(today, minRows = 1)
    Text(tr("The whole garden →", "Az egész kert →"), style = MaterialTheme.typography.labelLarge, color = Brand.Moss)
}

