package app.tend.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import app.tend.core.Accessory
import app.tend.core.Avatar
import app.tend.core.Mood

/**
 * Placeholder for the Rive rig: draws Bo in one of the four states on a plain
 * android.graphics.Canvas, so the same drawing serves Compose and the home screen widget.
 * Coordinates are in a 100x100 box.
 */
/** What the companion holds or wears during a timer; the number is the rig's "prop" input. */
enum class Prop { NONE, DUMBBELL, HEARTS, PALETTE, BROOM, CHEF_HAT, /** Few minutes left today: a little sand left at the top. */ HOURGLASS }

object CharacterPainter {
    private const val MINT = 0xFF7ECAA3.toInt()
    private const val MINT_LIGHT = 0xFFA9DDC1.toInt()
    private const val INK = 0xFF1D2A23.toInt()
    private const val CHEEK = 0xFFC9937A.toInt()
    private const val HAIR = 0xFF5A3A2A.toInt()
    private const val CORAL = 0xFFE76649.toInt()
    private const val SUNNY = 0xFFF6D673.toInt()
    private const val SKY = 0xFF8EC4E8.toInt()
    private const val SHADOW = 0x221D2A23
    private const val COAT = 0xFFFDFDFB.toInt()
    private const val WEIGHT = 0xFF4A5852.toInt()
    private const val NIGHTCAP = 0xFF5B7FC0.toInt()
    private const val SCARF_RUST = 0xFFC9652E.toInt()
    private const val SCARF_STRIPE = 0xFFF2D27A.toInt()
    private const val HAT_RED = 0xFFD2483F.toInt()
    private const val HAT_RED_DARK = 0xFFB23A33.toInt()
    private const val LEAF_GREEN = 0xFF4FA36F.toInt()
    private const val LEAF_STEM = 0xFF316849.toInt()
    private const val BOW_KNOT = 0xFF5B8FC0.toInt()
    private const val PALETTE = 0xFFEAD2A8.toInt()
    private const val STRAW = 0xFFD9B45A.toInt()
    private const val COAT_LINE = 0xFFD5DCD6.toInt()
    private const val NAVY = 0xFF2E4A7A.toInt()
    private const val GOLD = 0xFFF2C14E.toInt()
    private const val TAN = 0xFFA0673A.toInt()
    private const val TAN_DARK = 0xFF6F4424.toInt()
    private const val WIZARD = 0xFF6A4FB0.toInt()
    private const val WIZARD_DARK = 0xFF513B8C.toInt()
    private const val WITCH = 0xFF34343F.toInt()
    private const val WITCH_DARK = 0xFF24242C.toInt()
    private const val SANTA = 0xFFD2483F.toInt()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 2.6f; color = INK
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 9f; isFakeBoldText = true }

    fun bitmap(avatar: Avatar, mood: Mood, sizePx: Int, accessories: Set<Accessory> = emptySet(), prop: Prop = Prop.NONE): Bitmap =
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also {
            draw(Canvas(it), avatar, mood, sizePx.toFloat(), pose = Pose(prop = prop), accessories = accessories)
        }

    /** Animation pose for the fallback character; the widget uses the resting pose. */
    data class Pose(
        /** 0 eyes open, 1 closed. */
        val blink: Float = 0f,
        /** -1..1, squash and stretch from the feet. */
        val breathe: Float = 0f,
        /** -1..1, pupils glance left or right. */
        val look: Float = 0f,
        /** Holds an open book and reads (focus timer). */
        val book: Boolean = false,
        /** Lab coat, glasses and a pointer: Bo explaining things (onboarding, tour). */
        val scientist: Boolean = false,
        /** Pointer angle in degrees around the hand, for a little wave while explaining. */
        val point: Float = 0f,
        /** Something to hold or wear during a timer: [Prop]. */
        val prop: Prop = Prop.NONE,
        /** The shadow on the ground (off when peeking in from the screen's edge). */
        val shadow: Boolean = true,
    )

    @Synchronized
    fun draw(c: Canvas, avatar: Avatar, mood: Mood, size: Float, pose: Pose = Pose(), accessories: Set<Accessory> = emptySet()) {
        c.save()
        c.scale(size / 100f, size / 100f)
        c.scale(1f + 0.025f * pose.breathe, 1f - 0.025f * pose.breathe, 50f, 92f)
        // Never grey or glum: every state is Bo doing something (reading, holding a seedling, asleep).
        val body = MINT
        val belly = MINT_LIGHT

        // Ground shadow
        if (pose.shadow) { fill.color = SHADOW; c.drawOval(RectF(26f, 90f, 74f, 97f), fill) }

        // Hair / ears behind the body
        fill.color = HAIR
        c.drawOval(RectF(43f, 12f, 50f, 24f), fill)
        c.drawOval(RectF(49f, 12f, 56f, 24f), fill)

        // Body: soft egg-shaped blob
        fill.color = body
        val blob = Path().apply {
            moveTo(50f, 18f)
            cubicTo(76f, 18f, 84f, 48f, 82f, 68f)
            cubicTo(80f, 86f, 66f, 92f, 50f, 92f)
            cubicTo(34f, 92f, 20f, 86f, 18f, 68f)
            cubicTo(16f, 48f, 24f, 18f, 50f, 18f)
            close()
        }
        c.drawPath(blob, fill)
        fill.color = belly; c.drawOval(RectF(32f, 62f, 68f, 90f), fill)

        // Cheeks
        fill.color = CHEEK; fill.alpha = 150
        c.drawCircle(30f, 60f, 5f, fill); c.drawCircle(70f, 60f, 5f, fill)
        fill.alpha = 255

        if (pose.scientist) drawCoat(c, belly)
        drawEyes(c, mood, body, pose)
        drawMouth(c, mood)
        drawExtras(c, mood)
        if (pose.book || mood == Mood.TIRED) drawBook(c)
        if (mood == Mood.SCROLLING) drawSeedling(c, body)
        drawAccessories(c, if (pose.scientist) accessories + Accessory.GLASSES else accessories)
        if (pose.scientist) drawPointer(c, pose.point)
        drawProp(c, pose.prop, body)
        c.restore()
    }

    /** Same shapes as the Rive rig's props (tools/rive/make_character.py). */
    private fun drawProp(c: Canvas, prop: Prop, body: Int) {
        when (prop) {
            Prop.NONE -> Unit
            Prop.DUMBBELL -> {
                stroke.strokeWidth = 2.4f; c.drawLine(70f, 74f, 92f, 74f, stroke); stroke.strokeWidth = 2.6f
                fill.color = WEIGHT
                c.drawRoundRect(RectF(66f, 66f, 72f, 82f), 2f, 2f, fill); c.drawRoundRect(RectF(90f, 66f, 96f, 82f), 2f, 2f, fill)
                fill.color = body; c.drawCircle(81f, 76f, 4.2f, fill)
            }
            Prop.HEARTS -> { heart(c, 80f, 20f, 10f, CORAL); heart(c, 90f, 33f, 6f, CORAL) }
            Prop.PALETTE -> {
                fill.color = PALETTE; c.drawOval(RectF(8f, 64f, 32f, 82f), fill)
                for ((x, y, col) in listOf(Triple(14f, 70f, CORAL), Triple(20f, 68f, SKY), Triple(26f, 70f, SUNNY), Triple(14f, 76f, MINT))) {
                    fill.color = col; c.drawCircle(x, y, 2f, fill)
                }
                stroke.color = HAIR; stroke.strokeWidth = 2.2f; c.drawLine(80f, 78f, 92f, 58f, stroke)
                stroke.color = INK; stroke.strokeWidth = 2.6f
                fill.color = SKY; c.drawCircle(92f, 58f, 2.2f, fill)
                fill.color = body; c.drawCircle(80f, 78f, 4.2f, fill)
            }
            Prop.BROOM -> {
                stroke.color = HAIR; stroke.strokeWidth = 2.4f; c.drawLine(88f, 40f, 76f, 84f, stroke)
                fill.color = STRAW
                c.drawPath(Path().apply { moveTo(70f, 82f); lineTo(82f, 82f); lineTo(86f, 96f); lineTo(66f, 96f); close() }, fill)
                stroke.color = CORAL; stroke.strokeWidth = 1.6f; c.drawLine(70f, 84f, 82f, 84f, stroke)
                stroke.color = INK; stroke.strokeWidth = 2.6f
                fill.color = body; c.drawCircle(82f, 64f, 4.2f, fill)
            }
            Prop.HOURGLASS -> {
                // Held in front, a little to the side: wooden caps, the glass, the sand nearly all run down.
                val wood = 0xFFB07E4A.toInt()
                val glass = Path().apply { moveTo(64f, 60f); lineTo(84f, 60f); lineTo(76f, 74f); lineTo(84f, 88f); lineTo(64f, 88f); lineTo(72f, 74f); close() }
                fill.color = 0x55E3F1F8; c.drawPath(glass, fill)
                fill.color = SUNNY
                c.drawPath(Path().apply { moveTo(71f, 66f); lineTo(77f, 66f); lineTo(74.6f, 71f); lineTo(73.4f, 71f); close() }, fill)
                c.drawPath(Path().apply { moveTo(66f, 88f); lineTo(82f, 88f); lineTo(78.5f, 80f); lineTo(69.5f, 80f); close() }, fill)
                c.drawLine(74f, 72f, 74f, 80f, Paint(fill).apply { strokeWidth = 0.9f })
                stroke.color = 0xAA5A7D8C.toInt(); stroke.strokeWidth = 1.2f; c.drawPath(glass, stroke)
                fill.color = wood; c.drawRoundRect(RectF(61f, 56f, 87f, 61f), 1.5f, 1.5f, fill); c.drawRoundRect(RectF(61f, 87f, 87f, 92f), 1.5f, 1.5f, fill)
                stroke.color = INK; stroke.strokeWidth = 2.6f
                fill.color = body; c.drawCircle(62f, 74f, 4.2f, fill)
            }
            Prop.CHEF_HAT -> {
                fill.color = COAT
                c.drawCircle(40f, 15f, 8f, fill); c.drawCircle(50f, 11f, 9f, fill); c.drawCircle(60f, 15f, 8f, fill)
                c.drawRoundRect(RectF(37f, 16f, 63f, 26f), 2f, 2f, fill)
                stroke.color = COAT_LINE; stroke.strokeWidth = 1.2f; c.drawLine(37f, 21f, 63f, 21f, stroke)
                stroke.color = INK; stroke.strokeWidth = 2.6f
            }
        }
    }

    private fun heart(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        fill.color = color
        c.drawCircle(cx - 0.25f * s, cy - 0.1f * s, 0.3f * s, fill)
        c.drawCircle(cx + 0.25f * s, cy - 0.1f * s, 0.3f * s, fill)
        c.drawPath(Path().apply { moveTo(cx - 0.53f * s, cy + 0.02f * s); lineTo(cx + 0.53f * s, cy + 0.02f * s); lineTo(cx, cy + 0.62f * s); close() }, fill)
    }

    /** White lab coat over the lower body, open at the front, with lapels and a pen in the pocket. */
    private fun drawCoat(c: Canvas, belly: Int) {
        fill.color = COAT
        c.drawPath(Path().apply {
            moveTo(44f, 66f); lineTo(18.3f, 64f); lineTo(18f, 68f); cubicTo(20f, 86f, 34f, 92f, 50f, 92f); lineTo(40f, 92f); close()
        }, fill)
        c.drawPath(Path().apply {
            moveTo(56f, 66f); lineTo(81.7f, 64f); lineTo(82f, 68f); cubicTo(80f, 86f, 66f, 92f, 50f, 92f); lineTo(60f, 92f); close()
        }, fill)
        stroke.color = COAT_LINE; stroke.strokeWidth = 1.4f
        c.drawLine(44f, 66f, 40.5f, 76f, stroke); c.drawLine(56f, 66f, 59.5f, 76f, stroke)
        c.drawRoundRect(RectF(26.5f, 75.5f, 35.5f, 82.5f), 1.5f, 1.5f, stroke)
        stroke.color = CORAL; stroke.strokeWidth = 1.8f
        c.drawLine(33f, 75.5f, 33f, 71.5f, stroke)
        stroke.color = INK; stroke.strokeWidth = 2.6f
        fill.color = belly
    }

    /** A pointer held at the right side, turning [angle] degrees around the hand. */
    private fun drawPointer(c: Canvas, angle: Float) {
        c.save()
        c.rotate(angle, 80f, 78f)
        stroke.color = HAIR; stroke.strokeWidth = 2.2f
        c.drawLine(80f, 78f, 92f, 49f, stroke)
        fill.color = CORAL; c.drawCircle(92f, 49f, 2.4f, fill)
        stroke.color = INK; stroke.strokeWidth = 2.6f
        c.restore()
        fill.color = MINT; c.drawCircle(80f, 78f, 4.2f, fill) // the hand
    }

    private fun drawEyes(c: Canvas, mood: Mood, body: Int, pose: Pose) {
        for (x in floatArrayOf(39f, 61f)) {
            fill.color = 0xFFFFFFFF.toInt(); c.drawCircle(x, 46f, 8f, fill)
            fill.color = INK
            // Reading looks down at the book; the seedling is looked at, down and to the side.
            val py = if (mood == Mood.SCROLLING || mood == Mood.TIRED || pose.book) 49f else 47f
            val px = x + 1f + 2f * (if (mood == Mood.SCROLLING) 0.8f else pose.look)
            c.drawCircle(px, py, 4.6f, fill)
            fill.color = 0xFFFFFFFF.toInt(); c.drawCircle(px + 1.5f, py - 2f, 1.5f, fill)
            if (mood == Mood.SLEEPING) { // closed: lid all the way down
                fill.color = body
                c.drawRect(x - 9f, 37f, x + 9f, 54f, fill)
                c.drawArc(RectF(x - 6f, 44f, x + 6f, 52f), 20f, 140f, false, stroke)
                continue
            }
            if (mood == Mood.SLEEPY) { // heavy lids
                fill.color = body
                val lid = 46f
                c.drawRect(x - 9f, 37f, x + 9f, lid, fill)
                c.drawLine(x - 7f, lid, x + 7f, lid, stroke)
            }
            if (pose.blink > 0.05f) { // lid comes down over the eye
                val lid = 37f + 17f * pose.blink
                fill.color = body
                c.drawRect(x - 9f, 37f, x + 9f, lid, fill)
                c.drawLine(x - 7f, lid, x + 7f, lid, stroke)
            }
        }
    }

    private fun drawMouth(c: Canvas, mood: Mood) {
        when (mood) {
            Mood.HAPPY -> c.drawArc(RectF(42f, 56f, 58f, 68f), 20f, 140f, false, stroke)
            Mood.TIRED, Mood.SLEEPING, Mood.SLEEPY -> c.drawArc(RectF(45f, 58f, 55f, 66f), 20f, 140f, false, stroke)
            Mood.SCROLLING -> c.drawArc(RectF(42f, 56f, 58f, 68f), 20f, 140f, false, stroke)
            Mood.OUTSIDE -> {
                fill.color = INK
                c.drawPath(Path().apply {
                    moveTo(41f, 61f); quadTo(50f, 64f, 59f, 61f); quadTo(57f, 75f, 50f, 75f); quadTo(43f, 75f, 41f, 61f); close()
                }, fill)
                fill.color = CORAL; c.drawOval(RectF(45f, 69f, 55f, 75f), fill)
            }
        }
    }

    /** Same shapes as the Rive rig (tools/rive/make_character.py), drawn back to front. */
    private fun drawAccessories(c: Canvas, all: Set<Accessory>) {
        // An outfit wins over a habit's thing in the same place: one hat at a time, one pair of glasses.
        val shown = app.tend.core.Accessories.shown(all)
        val a = shown
        if (Accessory.HEADBAND in a) {
            stroke.color = CORAL; stroke.strokeWidth = 4.5f
            c.drawPath(Path().apply { moveTo(25f, 37f); quadTo(50f, 25f, 75f, 37f) }, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
        }
        if (Accessory.GLASSES in a) {
            stroke.strokeWidth = 1.8f
            c.drawCircle(39f, 46f, 9.5f, stroke); c.drawCircle(61f, 46f, 9.5f, stroke)
            c.drawLine(48.5f, 45f, 51.5f, 45f, stroke)
            stroke.strokeWidth = 2.6f
        }
        if (Accessory.FLOWER in a) {
            fill.color = 0xFFFFFFFF.toInt()
            for (k in 0 until 5) {
                val ang = Math.toRadians(k * 72.0 - 90)
                c.drawCircle(71f + 3.2f * Math.cos(ang).toFloat(), 31f + 3.2f * Math.sin(ang).toFloat(), 2.6f, fill)
            }
            fill.color = SUNNY; c.drawCircle(71f, 31f, 2.2f, fill)
        }
        if (Accessory.BOWTIE in a) {
            fill.color = SKY
            c.drawPath(Path().apply { moveTo(50f, 73f); lineTo(42f, 68f); lineTo(42f, 78f); close() }, fill)
            c.drawPath(Path().apply { moveTo(50f, 73f); lineTo(58f, 68f); lineTo(58f, 78f); close() }, fill)
            fill.color = BOW_KNOT; c.drawCircle(50f, 73f, 2.4f, fill)
        }
        if (Accessory.LEAF in a) {
            stroke.color = LEAF_STEM; stroke.strokeWidth = 1.6f; c.drawLine(52f, 21f, 55.5f, 18f, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
            fill.color = LEAF_GREEN
            c.drawPath(Path().apply { moveTo(54f, 19f); cubicTo(55f, 11f, 61f, 9f, 67f, 10f); cubicTo(66f, 17f, 60f, 20f, 54f, 19f); close() }, fill)
        }
        if (Accessory.NIGHTCAP in a) { // a soft blue cone flopping to the right, with a pom-pom
            fill.color = NIGHTCAP
            c.drawPath(Path().apply { moveTo(34f, 22f); quadTo(48f, 0f, 70f, 12f); lineTo(64f, 17f); quadTo(54f, 12f, 66f, 22f); close() }, fill)
            fill.color = COAT; c.drawRoundRect(RectF(32f, 19f, 68f, 25f), 3f, 3f, fill)
            c.drawCircle(71f, 13f, 3.6f, fill)
        }
        if (Accessory.HAT in a) {
            fill.color = SUNNY
            c.drawRoundRect(RectF(36f, 8f, 64f, 22f), 6f, 6f, fill)
            c.drawOval(RectF(20f, 18f, 80f, 27f), fill)
            fill.color = CORAL; c.drawRect(36f, 16f, 64f, 20f, fill)
        }
        drawOutfits(c, a)
        drawAnytime(c, a)
    }

    /** The seasons' outfits: a flower crown, sunglasses, a knitted scarf, a bobble hat. */
    private fun drawOutfits(c: Canvas, a: Set<Accessory>) {
        if (Accessory.SCARF in a) {
            // Wrapped round under the face, one end hanging down the front.
            fill.color = SCARF_RUST
            c.drawRoundRect(RectF(25f, 74f, 75f, 84f), 5f, 5f, fill)
            c.drawPath(Path().apply { moveTo(58f, 79f); lineTo(67f, 79f); lineTo(69f, 95f); lineTo(60f, 96f); close() }, fill)
            fill.color = SCARF_STRIPE
            for (x in floatArrayOf(33f, 43f, 53f)) c.drawRect(x, 74.5f, x + 3f, 83.5f, fill)
            c.drawRect(60f, 87f, 68.3f, 89.5f, fill)
            stroke.color = SCARF_STRIPE; stroke.strokeWidth = 1.2f
            for (x in floatArrayOf(61f, 63.3f, 65.6f, 67.9f)) c.drawLine(x, 95.5f, x + 0.4f, 98.5f, stroke) // fringe
            stroke.color = INK; stroke.strokeWidth = 2.6f
        }
        if (Accessory.SUNGLASSES in a) {
            fill.color = INK
            c.drawRoundRect(RectF(29f, 39f, 48f, 53f), 6f, 6f, fill)
            c.drawRoundRect(RectF(52f, 39f, 71f, 53f), 6f, 6f, fill)
            stroke.strokeWidth = 2f; c.drawLine(47f, 43f, 53f, 43f, stroke); stroke.strokeWidth = 2.6f
            fill.color = 0x66FFFFFF; c.drawOval(RectF(32f, 41f, 38f, 45f), fill); c.drawOval(RectF(55f, 41f, 61f, 45f), fill)
        }
        if (Accessory.FLOWER_CROWN in a) {
            // Leaves along the top of the head, flowers between them.
            fill.color = LEAF_GREEN
            stroke.color = LEAF_STEM; stroke.strokeWidth = 1.8f
            c.drawPath(Path().apply { moveTo(26f, 27f); quadTo(50f, 13f, 74f, 27f) }, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
            val colors = intArrayOf(0xFFF2A0B8.toInt(), 0xFFFFFFFF.toInt(), SUNNY, 0xFFF2A0B8.toInt(), 0xFFFFFFFF.toInt())
            for (k in 0 until 5) {
                val t = k / 4f
                val x = 28f + 44f * t
                val y = 26f - 10f * (1 - (2 * t - 1) * (2 * t - 1))
                fill.color = LEAF_GREEN; c.drawOval(RectF(x - 6f, y - 1.5f, x - 1f, y + 2f), fill)
                fill.color = colors[k]
                for (p in 0 until 5) {
                    val ang = Math.toRadians(p * 72.0 - 90)
                    c.drawCircle(x + 2.4f * Math.cos(ang).toFloat(), y + 2.4f * Math.sin(ang).toFloat(), 2.1f, fill)
                }
                fill.color = 0xFFF2C14E.toInt(); c.drawCircle(x, y, 1.5f, fill)
            }
        }
        if (Accessory.BOBBLE_HAT in a) {
            fill.color = HAT_RED
            c.drawPath(Path().apply { moveTo(26f, 28f); cubicTo(26f, 6f, 74f, 6f, 74f, 28f); close() }, fill)
            fill.color = HAT_RED_DARK
            c.drawRoundRect(RectF(23f, 23f, 77f, 33f), 4f, 4f, fill)
            stroke.color = HAT_RED; stroke.strokeWidth = 1.2f
            for (x in 27..73 step 5) c.drawLine(x.toFloat(), 24.5f, x.toFloat(), 31.5f, stroke) // the knit
            stroke.color = INK; stroke.strokeWidth = 2.6f
            fill.color = 0xFFF7F3E8.toInt(); c.drawCircle(50f, 9f, 5.5f, fill)
        }
    }

    /** The outfits for any time of year. */
    private fun drawAnytime(c: Canvas, a: Set<Accessory>) {
        if (Accessory.BANDANA in a) {
            // A kerchief knotted round the neck, its point down the front, white dots on red.
            fill.color = CORAL
            c.drawRoundRect(RectF(28f, 72f, 72f, 78f), 3f, 3f, fill)
            c.drawPath(Path().apply { moveTo(33f, 75f); lineTo(67f, 75f); lineTo(50f, 92f); close() }, fill)
            fill.color = 0xFFFFFFFF.toInt()
            for ((x, y) in listOf(42f to 79f, 50f to 81f, 58f to 79f, 46f to 85f, 54f to 85f, 50f to 89f)) c.drawCircle(x, y, 1.1f, fill)
        }
        if (Accessory.HEADPHONES in a) {
            stroke.strokeWidth = 4f
            c.drawPath(Path().apply { moveTo(23f, 44f); cubicTo(22f, 6f, 78f, 6f, 77f, 44f) }, stroke)
            stroke.strokeWidth = 2.6f
            fill.color = SKY
            c.drawRoundRect(RectF(17f, 37f, 29f, 55f), 5f, 5f, fill); c.drawRoundRect(RectF(71f, 37f, 83f, 55f), 5f, 5f, fill)
            c.drawRoundRect(RectF(17f, 37f, 29f, 55f), 5f, 5f, stroke); c.drawRoundRect(RectF(71f, 37f, 83f, 55f), 5f, 5f, stroke)
        }
        if (Accessory.BERET in a) {
            c.save(); c.rotate(-12f, 50f, 20f)
            fill.color = 0xFFB5523B.toInt()
            c.drawOval(RectF(26f, 12f, 74f, 28f), fill)
            fill.color = 0xFF8E3A27.toInt(); c.drawRoundRect(RectF(32f, 23f, 68f, 28f), 3f, 3f, fill)
            fill.color = 0xFFB5523B.toInt(); c.drawCircle(50f, 11.5f, 2.3f, fill)
            c.restore()
        }
        if (Accessory.PARTY_HAT in a) {
            c.save(); c.rotate(10f, 50f, 24f)
            fill.color = SKY
            c.drawPath(Path().apply { moveTo(38f, 25f); lineTo(50f, 1f); lineTo(62f, 25f); close() }, fill)
            stroke.color = CORAL; stroke.strokeWidth = 2.2f
            c.drawLine(41.5f, 18f, 58.5f, 18f, stroke); c.drawLine(45f, 11f, 55f, 11f, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
            fill.color = SUNNY; c.drawCircle(50f, 1.5f, 3.6f, fill)
            c.restore()
        }
        if (Accessory.CROWN in a) {
            fill.color = 0xFFF2C14E.toInt()
            c.drawPath(Path().apply { moveTo(35f, 24f); lineTo(34f, 9f); lineTo(42f, 16f); lineTo(50f, 5f); lineTo(58f, 16f); lineTo(66f, 9f); lineTo(65f, 24f); close() }, fill)
            fill.color = CORAL; c.drawCircle(50f, 19f, 2.2f, fill)
            fill.color = SKY; c.drawCircle(41f, 20f, 1.6f, fill); c.drawCircle(59f, 20f, 1.6f, fill)
        }
        if (Accessory.HAIR_BOW in a) {
            fill.color = 0xFFF2A0B8.toInt()
            c.drawPath(Path().apply { moveTo(68f, 18f); lineTo(58f, 10f); lineTo(58f, 26f); close() }, fill)
            c.drawPath(Path().apply { moveTo(68f, 18f); lineTo(78f, 10f); lineTo(78f, 26f); close() }, fill)
            fill.color = 0xFFD96C9C.toInt(); c.drawCircle(68f, 18f, 2.6f, fill)
        }
        if (Accessory.CHEF_HAT in a) {
            fill.color = COAT
            c.drawCircle(40f, 15f, 8f, fill); c.drawCircle(50f, 11f, 9f, fill); c.drawCircle(60f, 15f, 8f, fill)
            c.drawRoundRect(RectF(37f, 16f, 63f, 26f), 2f, 2f, fill)
            stroke.color = COAT_LINE; stroke.strokeWidth = 1.2f; c.drawLine(37f, 21f, 63f, 21f, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
        }
        if (Accessory.CAPTAIN_HAT in a) {
            // A white top, a navy band, a black peak and a gold anchor badge.
            fill.color = COAT; c.drawRoundRect(RectF(27f, 8f, 73f, 22f), 8f, 8f, fill)
            fill.color = NAVY; c.drawRect(31f, 18f, 69f, 25f, fill)
            fill.color = INK; c.drawPath(Path().apply { moveTo(33f, 24f); quadTo(50f, 31f, 67f, 24f); quadTo(50f, 27f, 33f, 24f); close() }, fill)
            fill.color = GOLD; c.drawCircle(50f, 15f, 2.8f, fill)
        }
        if (Accessory.COWBOY_HAT in a) {
            fill.color = TAN
            c.drawPath(Path().apply { moveTo(14f, 20f); quadTo(22f, 29f, 50f, 29f); quadTo(78f, 29f, 86f, 20f); quadTo(80f, 33f, 50f, 33f); quadTo(20f, 33f, 14f, 20f); close() }, fill)
            c.drawPath(Path().apply { moveTo(34f, 27f); lineTo(36f, 8f); quadTo(43f, 4f, 50f, 9f); quadTo(57f, 4f, 64f, 8f); lineTo(66f, 27f); close() }, fill)
            fill.color = TAN_DARK; c.drawRect(35f, 21f, 65f, 25f, fill)
        }
        if (Accessory.WIZARD_HAT in a) {
            fill.color = WIZARD_DARK; c.drawOval(RectF(24f, 21f, 76f, 29f), fill)
            fill.color = WIZARD
            c.drawPath(Path().apply { moveTo(32f, 25f); quadTo(46f, 6f, 61f, -4f); quadTo(57f, 8f, 68f, 25f); close() }, fill)
            fill.color = SUNNY
            c.drawPath(star(46f, 16f, 3.2f, 1.4f), fill); c.drawPath(star(56f, 9f, 2.4f, 1f), fill); c.drawPath(star(56f, 20f, 2f, 0.9f), fill)
        }
        if (Accessory.MUSTACHE in a) {
            fill.color = HAIR
            c.drawPath(Path().apply { moveTo(50f, 56f); cubicTo(46f, 52f, 37f, 52f, 34f, 58f); cubicTo(38f, 57f, 40f, 61f, 44f, 61f); cubicTo(47f, 61f, 49f, 59f, 50f, 57.5f); close() }, fill)
            c.drawPath(Path().apply { moveTo(50f, 56f); cubicTo(54f, 52f, 63f, 52f, 66f, 58f); cubicTo(62f, 57f, 60f, 61f, 56f, 61f); cubicTo(53f, 61f, 51f, 59f, 50f, 57.5f); close() }, fill)
        }
        if (Accessory.WITCH_HAT in a) {
            // A black cone, bent at the tip, an orange band with a gold buckle.
            fill.color = WITCH_DARK; c.drawOval(RectF(22f, 21f, 78f, 29f), fill)
            fill.color = WITCH
            c.drawPath(Path().apply { moveTo(33f, 25f); quadTo(44f, 8f, 50f, -1f); quadTo(58f, -4f, 62f, 3f); quadTo(56f, 6f, 59f, 12f); quadTo(63f, 18f, 67f, 25f); close() }, fill)
            fill.color = 0xFFE8892B.toInt(); c.drawRect(35f, 19f, 65f, 23.5f, fill)
            fill.color = GOLD; c.drawRect(47.5f, 18.5f, 52.5f, 24f, fill)
        }
        if (Accessory.SANTA_HAT in a) {
            // The nightcap's shape in red, white fur round it and on the tip.
            fill.color = SANTA
            c.drawPath(Path().apply { moveTo(34f, 22f); quadTo(48f, 0f, 70f, 12f); lineTo(64f, 17f); quadTo(54f, 12f, 66f, 22f); close() }, fill)
            fill.color = COAT; c.drawRoundRect(RectF(31f, 18.5f, 69f, 26f), 3.5f, 3.5f, fill)
            c.drawCircle(71f, 13f, 4.2f, fill)
        }
        if (Accessory.GARLAND in a) {
            // Small flowers on a green string round the neck.
            stroke.color = LEAF_GREEN; stroke.strokeWidth = 1.6f
            c.drawPath(Path().apply { moveTo(28f, 71f); quadTo(50f, 84f, 72f, 71f) }, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
            for ((k, color) in listOf(0xFFF2A0B8.toInt(), 0xFFFFFFFF.toInt(), SUNNY, 0xFFF2A0B8.toInt(), 0xFFFFFFFF.toInt()).withIndex()) {
                val t = k / 4f
                val x = 30f + 40f * t
                val y = 72f + 5.5f * (1f - (2f * t - 1f) * (2f * t - 1f))
                fill.color = color
                for (q in 0 until 5) {
                    val ang = Math.toRadians(q * 72.0 - 90)
                    c.drawCircle(x + 2.2f * Math.cos(ang).toFloat(), y + 2.2f * Math.sin(ang).toFloat(), 1.9f, fill)
                }
                fill.color = 0xFFF2C14E.toInt(); c.drawCircle(x, y, 1.4f, fill)
            }
        }
        if (Accessory.MONOCLE in a) {
            fill.color = 0x33FFFFFF; c.drawCircle(61f, 46f, 10.5f, fill)
            stroke.color = GOLD; stroke.strokeWidth = 2f; c.drawCircle(61f, 46f, 10.5f, stroke)
            stroke.strokeWidth = 1f; c.drawPath(Path().apply { moveTo(70f, 52f); quadTo(77f, 64f, 72f, 75f) }, stroke)
            stroke.color = INK; stroke.strokeWidth = 2.6f
        }
        if (Accessory.STAR_GLASSES in a) {
            fill.color = 0xFFF2A0B8.toInt()
            c.drawPath(star(39f, 46f, 12f, 6.5f), fill); c.drawPath(star(61f, 46f, 12f, 6.5f), fill)
            stroke.strokeWidth = 2f; c.drawLine(46f, 44f, 54f, 44f, stroke); stroke.strokeWidth = 2.6f
            fill.color = 0xCC1D2A23.toInt(); c.drawCircle(39f, 46f, 5f, fill); c.drawCircle(61f, 46f, 5f, fill)
        }
    }

    /** A five-pointed star around ([cx], [cy]), point up. */
    private fun star(cx: Float, cy: Float, outer: Float, inner: Float) = Path().apply {
        for (k in 0 until 10) {
            val r = if (k % 2 == 0) outer else inner
            val ang = Math.toRadians(k * 36.0 - 90)
            val x = cx + r * Math.cos(ang).toFloat()
            val y = cy + r * Math.sin(ang).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** A seedling in a little pot, held up on the right: "let's plant something instead". */
    private fun drawSeedling(c: Canvas, body: Int) {
        // The pot.
        fill.color = 0xFFD9825B.toInt()
        c.drawPath(Path().apply { moveTo(66f, 70f); lineTo(88f, 70f); lineTo(85f, 88f); lineTo(69f, 88f); close() }, fill)
        fill.color = 0xFFC46D48.toInt(); c.drawRoundRect(RectF(64f, 67f, 90f, 73f), 2f, 2f, fill)
        fill.color = 0xFF6B4A33.toInt(); c.drawOval(RectF(67f, 66f, 87f, 70f), fill)
        // The sprout: a stem and two leaves.
        stroke.color = 0xFF316849.toInt(); stroke.strokeWidth = 2f
        c.drawLine(77f, 68f, 77f, 55f, stroke)
        fill.color = 0xFF5DAF7E.toInt()
        c.drawPath(Path().apply { moveTo(77f, 58f); quadTo(68f, 50f, 66f, 54f); quadTo(69f, 61f, 77f, 58f); close() }, fill)
        c.drawPath(Path().apply { moveTo(77f, 55f); quadTo(86f, 46f, 89f, 50f); quadTo(86f, 58f, 77f, 55f); close() }, fill)
        stroke.color = INK; stroke.strokeWidth = 2.6f
        // The hands holding it.
        fill.color = body; c.drawCircle(66f, 78f, 4.2f, fill); c.drawCircle(88f, 78f, 4.2f, fill)
    }

    private fun drawBook(c: Canvas) {
        fill.color = CORAL
        c.drawPath(Path().apply { moveTo(28f, 70f); lineTo(50f, 74f); lineTo(72f, 70f); lineTo(72f, 90f); lineTo(50f, 94f); lineTo(28f, 90f); close() }, fill)
        fill.color = 0xFFFFF8EC.toInt()
        c.drawPath(Path().apply { moveTo(31f, 70f); lineTo(49f, 73f); lineTo(49f, 90f); lineTo(31f, 87f); close() }, fill)
        c.drawPath(Path().apply { moveTo(69f, 70f); lineTo(51f, 73f); lineTo(51f, 90f); lineTo(69f, 87f); close() }, fill)
        stroke.strokeWidth = 1f; stroke.color = 0x551D2A23
        for (y in floatArrayOf(77f, 81f, 85f)) { c.drawLine(34f, y, 46f, y + 1.5f, stroke); c.drawLine(54f, y + 1.5f, 66f, y, stroke) }
        stroke.strokeWidth = 2.6f; stroke.color = INK
    }

    private fun drawExtras(c: Canvas, mood: Mood) {
        when (mood) {
            Mood.SLEEPING, Mood.SLEEPY -> { c.drawText("z", 78f, 22f, text); text.textSize = 7f; c.drawText("z", 85f, 15f, text); text.textSize = 9f }
            Mood.TIRED, Mood.SCROLLING -> Unit
            Mood.OUTSIDE -> { // sun + grass
                fill.color = SUNNY; c.drawCircle(84f, 14f, 6f, fill)
                stroke.color = 0xFF316849.toInt(); stroke.strokeWidth = 1.8f
                for (x in floatArrayOf(22f, 26f, 74f, 78f)) c.drawLine(x, 92f, x + if (x < 50) -2f else 2f, 86f, stroke)
                stroke.color = INK; stroke.strokeWidth = 2.6f
            }
            Mood.HAPPY -> Unit
        }
    }
}
