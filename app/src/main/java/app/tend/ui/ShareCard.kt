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
 * A card of the garden to share: the stretch's island on a sky-to-meadow background, its name and dates,
 * what grew and how long the phone was down, and tend's name with Bo at the foot. Nothing else: no apps,
 * no minutes per app.
 */
object ShareCard {
    private const val W = 1080
    private const val H = 1350

    fun draw(context: Context, avatar: Avatar, title: String, dates: String, plants: List<Plant>, date: LocalDate, line: String, sub: String?): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0xFFE3F1F8.toInt(), 0xFFE9F4E1.toInt(), Shader.TileMode.CLAMP) })
        val round = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.fredoka) }.getOrNull() ?: Typeface.DEFAULT
        fun text(s: String, y: Float, size: Float, color: Int, bold: Boolean = false, face: Typeface = Typeface.DEFAULT) =
            c.drawText(s, W / 2f, y, Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = size; this.color = color; typeface = Typeface.create(face, if (bold) Typeface.BOLD else Typeface.NORMAL) })
        text(title, 150f, 78f, 0xFF316849.toInt(), bold = true, face = round)
        text(dates, 215f, 40f, 0xFF6B756F.toInt())
        val island = gardenBitmap(context, plants, date, 940)
        c.drawBitmap(island, (W - island.width) / 2f, 250f, Paint(Paint.FILTER_BITMAP_FLAG))
        text(line, 1130f, 46f, 0xFF1D2A23.toInt(), bold = true)
        sub?.let { text(it, 1190f, 38f, 0xFF6B756F.toInt()) }
        // The foot: Bo, and where it's from.
        val bo = CharacterPainter.bitmap(avatar, app.tend.core.Mood.HAPPY, 120)
        c.drawBitmap(Bitmap.createScaledBitmap(bo, 96, 96, true), W / 2f - 150f, 1222f, Paint(Paint.FILTER_BITMAP_FLAG))
        c.drawText("tend.hu", W / 2f - 40f, 1285f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 44f; color = 0xFF316849.toInt(); typeface = Typeface.create(round, Typeface.BOLD) })
        return bmp
    }

    /** Draws the card and opens the share sheet with it (and a line of text for apps that take text too). */
    fun share(context: Context, avatar: Avatar, title: String, dates: String, plants: List<Plant>, date: LocalDate, line: String, sub: String?) {
        val bmp = draw(context, avatar, title, dates, plants, date, line, sub)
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
