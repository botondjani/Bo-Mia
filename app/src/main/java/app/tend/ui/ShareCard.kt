package app.tend.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import app.tend.R
import app.tend.core.Avatar
import app.tend.core.Plant
import app.tend.core.tr
import java.io.File
import java.time.LocalDate

/**
 * A card of the garden to share: tend's name with Bo, the stretch's name and dates, its island on a
 * sky-to-meadow background, up to three numbers (value, what it is) as tiles, and one line under them.
 * Nothing else: no apps, no minutes per app.
 */
object ShareCard {
    private const val W = 1080
    private const val H = 1350
    private const val GREEN = 0xFF316849.toInt()
    private const val INK = 0xFF1D2A23.toInt()
    private const val MUTED = 0xFF6B756F.toInt()

    fun draw(context: Context, avatar: Avatar, title: String, dates: String, plants: List<Plant>, date: LocalDate, stats: List<Pair<String, String>>, line: String?): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0xFFDCEEF7.toInt(), 0xFFE7F3DD.toInt(), Shader.TileMode.CLAMP) })
        // A soft light behind the island.
        c.drawCircle(W / 2f, 700f, 520f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.RadialGradient(W / 2f, 700f, 520f, 0x99FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        val round = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.fredoka) }.getOrNull() ?: Typeface.DEFAULT
        fun paint(size: Float, color: Int, bold: Boolean = false, face: Typeface = Typeface.DEFAULT, align: Paint.Align = Paint.Align.CENTER) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = align; textSize = size; this.color = color; typeface = Typeface.create(face, if (bold) Typeface.BOLD else Typeface.NORMAL) }
        /** Draws [s] at [x],[y], smaller when it would be wider than [max]. */
        fun text(s: String, x: Float, y: Float, p: Paint, max: Float) {
            while (p.measureText(s) > max && p.textSize > 20f) p.textSize -= 2f
            c.drawText(s, x, y, p)
        }
        // The top: Bo and tend, and where it's from.
        val bo = CharacterPainter.bitmap(avatar, app.tend.core.Mood.HAPPY, 120)
        c.drawBitmap(Bitmap.createScaledBitmap(bo, 92, 92, true), 70f, 52f, Paint(Paint.FILTER_BITMAP_FLAG))
        c.drawText("tend", 176f, 118f, paint(56f, GREEN, bold = true, face = round, align = Paint.Align.LEFT))
        c.drawText("tend.hu", W - 80f, 114f, paint(34f, MUTED, align = Paint.Align.RIGHT))
        text(title, W / 2f, 280f, paint(96f, INK, bold = true, face = round), W - 160f)
        text(dates, W / 2f, 345f, paint(40f, MUTED), W - 160f)
        // The island, as large as fits between the title and the numbers.
        val island = gardenBitmap(context, plants, date, 940).let { b -> val k = minOf(1f, 660f / b.height); if (k < 1f) Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true) else b }
        c.drawBitmap(island, (W - island.width) / 2f, 385f + (660f - island.height) / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
        // The numbers, as tiles.
        val shown = stats.take(3)
        if (shown.isNotEmpty()) {
            val gap = 22f; val left = 80f; val w = (W - 2 * left - gap * (shown.size - 1)) / shown.size
            val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9FFFFFF.toInt() }
            shown.forEachIndexed { i, (value, label) ->
                val x = left + i * (w + gap)
                c.drawRoundRect(android.graphics.RectF(x, 1070f, x + w, 1215f), 40f, 40f, tile)
                text(value, x + w / 2, 1148f, paint(62f, GREEN, bold = true, face = round), w - 36f)
                text(label, x + w / 2, 1190f, paint(30f, MUTED), w - 36f)
            }
        }
        line?.let { text(it, W / 2f, 1282f, paint(36f, INK), W - 140f) }
        return bmp
    }

    /** Draws the card and opens the share sheet with it (and a line of text for apps that take text too). */
    fun share(context: Context, avatar: Avatar, title: String, dates: String, plants: List<Plant>, date: LocalDate, stats: List<Pair<String, String>>, line: String?) {
        val bmp = draw(context, avatar, title, dates, plants, date, stats, line)
        val file = File(File(context.cacheDir, "share").apply { mkdirs() }, "tend-garden.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, tr("This grew in my garden while I put the phone down. tend.hu", "Ez nőtt a kertemben, amíg letettem a telefont. tend.hu"))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, tr("Share your garden", "A kerted megosztása")))
    }
}
