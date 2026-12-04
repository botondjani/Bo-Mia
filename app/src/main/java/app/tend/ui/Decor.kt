package app.tend.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import app.tend.core.Decor

// ---- The decorations, lit like the plants: from the upper left, each with its shadow ----

private val Wood = Color(0xFFC08A55)
private val WoodDark = Color(0xFF7E552E)
private val Stone = Color(0xFFC4C8C2)
private val Iron = Color(0xFF3E4A42)

private fun Color.lit(f: Float) = lerp(this, Color.White, f)
private fun Color.shade(f: Float) = lerp(this, Color.Black, f)

/** Lit from the left: lighter there, darker on the right. */
private fun side(c: Color, x0: Float, x1: Float) = Brush.horizontalGradient(listOf(c.lit(0.22f), c, c.shade(0.25f)), x0, x1)

private fun DrawScope.sphere(c: Color, r: Float, at: Offset) =
    drawCircle(Brush.radialGradient(listOf(c.lit(0.45f), c, c.shade(0.22f)), at + Offset(-r * 0.35f, -r * 0.4f), r * 1.5f), r, at)

private fun DrawScope.plank(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float = h * 0.25f) =
    drawRoundRect(side(c, x, x + w), Offset(x, y), Size(w, h), CornerRadius(r))

/** A decoration, standing on the ground at ([cx], [ground]); [u] is its scale (a garden cell's width). */
fun DrawScope.drawDecor(d: Decor, cx: Float, ground: Float, u: Float) {
    drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent), Offset(cx, ground), u * 0.3f), Offset(cx - u * 0.3f, ground - u * 0.04f), Size(u * 0.6f, u * 0.08f))
    when (d) {
        Decor.FENCE -> {
            plank(WoodDark.lit(0.15f), cx - u * 0.45f, ground - u * 0.24f, u * 0.9f, u * 0.045f)
            plank(WoodDark.lit(0.15f), cx - u * 0.45f, ground - u * 0.12f, u * 0.9f, u * 0.045f)
            for (k in 0..4) {
                val x = cx - u * 0.42f + k * u * 0.2f
                drawPath(Path().apply { moveTo(x, ground); lineTo(x, ground - u * 0.3f); lineTo(x + u * 0.04f, ground - u * 0.36f); lineTo(x + u * 0.08f, ground - u * 0.3f); lineTo(x + u * 0.08f, ground); close() }, side(Color(0xFFF3EEE2), x, x + u * 0.08f))
            }
        }
        Decor.WATERING_CAN -> {
            val c = Color(0xFF5E9CC9)
            drawLine(c.shade(0.15f), Offset(cx + u * 0.11f, ground - u * 0.07f), Offset(cx + u * 0.28f, ground - u * 0.25f), u * 0.04f, StrokeCap.Round)
            drawOval(c.shade(0.2f), Offset(cx + u * 0.25f, ground - u * 0.29f), Size(u * 0.07f, u * 0.05f))
            drawRoundRect(side(c, cx - u * 0.14f, cx + u * 0.14f), Offset(cx - u * 0.14f, ground - u * 0.22f), Size(u * 0.28f, u * 0.22f), CornerRadius(u * 0.05f))
            drawArc(c.shade(0.1f), 180f, 180f, false, Offset(cx - u * 0.1f, ground - u * 0.33f), Size(u * 0.2f, u * 0.22f), style = Stroke(u * 0.028f, cap = StrokeCap.Round))
            drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(cx - u * 0.11f, ground - u * 0.19f), Size(u * 0.04f, u * 0.14f), CornerRadius(u * 0.02f))
        }
        Decor.BENCH -> {
            for (x in listOf(-0.34f, 0.3f)) plank(Iron, cx + u * x, ground - u * 0.22f, u * 0.04f, u * 0.22f, u * 0.01f)
            plank(Wood, cx - u * 0.4f, ground - u * 0.22f, u * 0.8f, u * 0.055f)
            plank(Wood.shade(0.08f), cx - u * 0.38f, ground - u * 0.4f, u * 0.76f, u * 0.05f)
            plank(Wood.shade(0.08f), cx - u * 0.38f, ground - u * 0.32f, u * 0.76f, u * 0.05f)
            for (x in listOf(-0.34f, 0.3f)) plank(Iron, cx + u * x, ground - u * 0.42f, u * 0.035f, u * 0.2f, u * 0.01f)
        }
        Decor.LANTERN -> {
            drawLine(Iron, Offset(cx, ground), Offset(cx, ground - u * 0.52f), u * 0.028f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9A0).copy(alpha = 0.55f), Color.Transparent), Offset(cx, ground - u * 0.58f), u * 0.2f), u * 0.2f, Offset(cx, ground - u * 0.58f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF4C8), Color(0xFFFFD36B)), ground - u * 0.66f, ground - u * 0.5f), Offset(cx - u * 0.065f, ground - u * 0.66f), Size(u * 0.13f, u * 0.16f), CornerRadius(u * 0.025f))
            drawLine(Iron, Offset(cx, ground - u * 0.66f), Offset(cx, ground - u * 0.5f), u * 0.01f)
            drawPath(Path().apply { moveTo(cx - u * 0.09f, ground - u * 0.66f); lineTo(cx, ground - u * 0.73f); lineTo(cx + u * 0.09f, ground - u * 0.66f); close() }, Iron)
        }
        Decor.BIRDHOUSE -> {
            plank(WoodDark, cx - u * 0.02f, ground - u * 0.36f, u * 0.04f, u * 0.36f, u * 0.01f)
            plank(Wood, cx - u * 0.11f, ground - u * 0.55f, u * 0.22f, u * 0.2f, u * 0.02f)
            drawPath(Path().apply { moveTo(cx - u * 0.15f, ground - u * 0.52f); lineTo(cx, ground - u * 0.67f); lineTo(cx + u * 0.15f, ground - u * 0.52f); close() }, side(Color(0xFFC95A35), cx - u * 0.15f, cx + u * 0.15f))
            drawCircle(Color(0xFF3E2A1C), u * 0.035f, Offset(cx, ground - u * 0.46f))
            drawLine(WoodDark, Offset(cx, ground - u * 0.4f), Offset(cx, ground - u * 0.37f), u * 0.015f, StrokeCap.Round)
        }
        Decor.BIRDBATH -> {
            plank(Stone.shade(0.12f), cx - u * 0.045f, ground - u * 0.26f, u * 0.09f, u * 0.26f, u * 0.02f)
            drawOval(side(Stone, cx - u * 0.22f, cx + u * 0.22f), Offset(cx - u * 0.22f, ground - u * 0.34f), Size(u * 0.44f, u * 0.12f))
            drawOval(Brush.radialGradient(listOf(Color(0xFFCDE8F5), Color(0xFF86BCD9)), Offset(cx - u * 0.05f, ground - u * 0.31f), u * 0.18f), Offset(cx - u * 0.16f, ground - u * 0.325f), Size(u * 0.32f, u * 0.065f))
            sphere(Color(0xFF6E8C9E), u * 0.035f, Offset(cx + u * 0.12f, ground - u * 0.38f))
            drawCircle(Color(0xFFE9A23B), u * 0.012f, Offset(cx + u * 0.155f, ground - u * 0.38f))
        }
        Decor.GNOME -> {
            drawOval(side(Color(0xFF4F7FBF), cx - u * 0.11f, cx + u * 0.11f), Offset(cx - u * 0.11f, ground - u * 0.21f), Size(u * 0.22f, u * 0.21f))
            drawPath(Path().apply { moveTo(cx - u * 0.08f, ground - u * 0.26f); quadraticTo(cx, ground - u * 0.08f, cx + u * 0.08f, ground - u * 0.26f); close() }, Brush.verticalGradient(listOf(Color.White, Color(0xFFDDE3E6)), ground - u * 0.26f, ground - u * 0.1f))
            sphere(Color(0xFFF2C9A5), u * 0.05f, Offset(cx, ground - u * 0.28f))
            sphere(Color(0xFFE59A8A), u * 0.016f, Offset(cx, ground - u * 0.27f))
            drawPath(Path().apply { moveTo(cx - u * 0.09f, ground - u * 0.3f); quadraticTo(cx - u * 0.02f, ground - u * 0.48f, cx + u * 0.05f, ground - u * 0.54f); lineTo(cx + u * 0.09f, ground - u * 0.3f); close() }, side(Color(0xFFD94A3D), cx - u * 0.09f, cx + u * 0.09f))
        }
        Decor.SCARECROW -> {
            plank(WoodDark, cx - u * 0.02f, ground - u * 0.62f, u * 0.04f, u * 0.62f, u * 0.01f)
            plank(WoodDark, cx - u * 0.24f, ground - u * 0.44f, u * 0.48f, u * 0.035f, u * 0.01f)
            drawPath(Path().apply { moveTo(cx - u * 0.13f, ground - u * 0.46f); lineTo(cx + u * 0.13f, ground - u * 0.46f); lineTo(cx + u * 0.15f, ground - u * 0.22f); lineTo(cx - u * 0.15f, ground - u * 0.22f); close() }, side(Color(0xFF6C8DB5), cx - u * 0.15f, cx + u * 0.15f))
            for (k in -1..1) drawLine(Color(0xFFE6C66E), Offset(cx + k * u * 0.06f, ground - u * 0.22f), Offset(cx + k * u * 0.08f, ground - u * 0.17f), u * 0.012f, StrokeCap.Round)
            sphere(Color(0xFFE8D29A), u * 0.075f, Offset(cx, ground - u * 0.55f))
            drawOval(side(Color(0xFF8A6A3A), cx - u * 0.13f, cx + u * 0.13f), Offset(cx - u * 0.13f, ground - u * 0.645f), Size(u * 0.26f, u * 0.04f))
            plank(Color(0xFF8A6A3A), cx - u * 0.065f, ground - u * 0.71f, u * 0.13f, u * 0.075f, u * 0.02f)
        }
        Decor.SNOWMAN -> {
            val snow = Color(0xFFF4F8FB)
            sphere(snow, u * 0.14f, Offset(cx, ground - u * 0.13f))
            sphere(snow, u * 0.1f, Offset(cx, ground - u * 0.34f))
            plank(Color(0xFFD94A3D), cx - u * 0.1f, ground - u * 0.27f, u * 0.2f, u * 0.035f, u * 0.015f)
            drawLine(Color(0xFFD94A3D), Offset(cx + u * 0.06f, ground - u * 0.25f), Offset(cx + u * 0.08f, ground - u * 0.17f), u * 0.03f, StrokeCap.Round)
            for (dx in listOf(-0.035f, 0.035f)) drawCircle(Color(0xFF2B2522), u * 0.013f, Offset(cx + u * dx, ground - u * 0.36f))
            drawPath(Path().apply { moveTo(cx, ground - u * 0.33f); lineTo(cx + u * 0.09f, ground - u * 0.315f); lineTo(cx, ground - u * 0.305f); close() }, Color(0xFFE9822E))
            for (k in 0..2) drawCircle(Color(0xFF2B2522), u * 0.011f, Offset(cx, ground - u * (0.2f - k * 0.05f)))
            drawLine(WoodDark, Offset(cx - u * 0.09f, ground - u * 0.32f), Offset(cx - u * 0.2f, ground - u * 0.4f), u * 0.014f, StrokeCap.Round)
        }
        Decor.JACK_O_LANTERN -> {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = 0.45f), Color.Transparent), Offset(cx, ground - u * 0.1f), u * 0.28f), u * 0.28f, Offset(cx, ground - u * 0.1f))
            val orange = Color(0xFFE9822E)
            for (k in listOf(-1, 1, 0)) drawOval(Brush.radialGradient(listOf(orange.lit(if (k == 0) 0.3f else 0.1f), orange, orange.shade(0.3f)), Offset(cx - u * 0.04f + k * u * 0.05f, ground - u * 0.15f), u * 0.18f), Offset(cx - u * 0.12f + k * u * 0.06f, ground - u * 0.21f), Size(u * 0.24f, u * 0.21f))
            val face = Color(0xFFFFE27A)
            drawPath(Path().apply { moveTo(cx - u * 0.08f, ground - u * 0.14f); lineTo(cx - u * 0.04f, ground - u * 0.16f); lineTo(cx - u * 0.05f, ground - u * 0.11f); close() }, face)
            drawPath(Path().apply { moveTo(cx + u * 0.08f, ground - u * 0.14f); lineTo(cx + u * 0.04f, ground - u * 0.16f); lineTo(cx + u * 0.05f, ground - u * 0.11f); close() }, face)
            drawArc(face, 10f, 160f, false, Offset(cx - u * 0.07f, ground - u * 0.11f), Size(u * 0.14f, u * 0.07f), style = Stroke(u * 0.02f))
            drawLine(Color(0xFF6B5A2E), Offset(cx, ground - u * 0.21f), Offset(cx + u * 0.02f, ground - u * 0.26f), u * 0.025f, StrokeCap.Round)
        }
        Decor.ADVENT_TREE -> {
            plank(WoodDark, cx - u * 0.03f, ground - u * 0.09f, u * 0.06f, u * 0.09f, u * 0.01f)
            val green = Color(0xFF2F6B45)
            for (k in 0..2) {
                val w = u * (0.38f - k * 0.09f); val y = ground - u * (0.08f + k * 0.15f)
                drawPath(Path().apply { moveTo(cx - w / 2, y); quadraticTo(cx - w * 0.15f, y - u * 0.1f, cx, y - u * 0.24f); quadraticTo(cx + w * 0.15f, y - u * 0.1f, cx + w / 2, y); close() }, side(green, cx - w / 2, cx + w / 2))
            }
            listOf(-0.11f to 0.13f, 0.09f to 0.19f, -0.06f to 0.31f, 0.06f to 0.39f, 0.13f to 0.1f, 0f to 0.24f).forEachIndexed { i, (dx, dy) ->
                val col = listOf(Color(0xFFFFD36B), Color(0xFFE85A4F), Color(0xFF8FD3AE))[i % 3]
                drawCircle(col.copy(alpha = 0.35f), u * 0.04f, Offset(cx + u * dx, ground - u * dy)); sphere(col, u * 0.02f, Offset(cx + u * dx, ground - u * dy))
            }
            val star = Offset(cx, ground - u * 0.56f)
            drawCircle(Color(0xFFFFE9A0).copy(alpha = 0.5f), u * 0.06f, star)
            drawPath(Path().apply { for (i in 0 until 10) { val a = -Math.PI / 2 + i * Math.PI / 5; val rr = if (i % 2 == 0) u * 0.045f else u * 0.02f; val p = star + Offset((Math.cos(a) * rr).toFloat(), (Math.sin(a) * rr).toFloat()); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }, Color(0xFFFFD36B))
        }
        Decor.FIREFLY_JAR -> {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0A0).copy(alpha = 0.45f), Color.Transparent), Offset(cx, ground - u * 0.15f), u * 0.25f), u * 0.25f, Offset(cx, ground - u * 0.15f))
            drawRoundRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.75f), Color(0xFFCFE6EA).copy(alpha = 0.6f), Color(0xFF9CC4CC).copy(alpha = 0.7f)), cx - u * 0.1f, cx + u * 0.1f), Offset(cx - u * 0.1f, ground - u * 0.28f), Size(u * 0.2f, u * 0.28f), CornerRadius(u * 0.05f))
            for ((dx, dy) in listOf(-0.03f to 0.08f, 0.04f to 0.14f, -0.02f to 0.2f)) {
                drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.6f), u * 0.032f, Offset(cx + u * dx, ground - u * dy)); drawCircle(Color(0xFFFFF6C8), u * 0.013f, Offset(cx + u * dx, ground - u * dy))
            }
            drawRoundRect(Color.White.copy(alpha = 0.5f), Offset(cx - u * 0.075f, ground - u * 0.25f), Size(u * 0.025f, u * 0.18f), CornerRadius(u * 0.012f))
            plank(Color(0xFFA8794C), cx - u * 0.085f, ground - u * 0.32f, u * 0.17f, u * 0.045f, u * 0.01f)
        }
    }
}
