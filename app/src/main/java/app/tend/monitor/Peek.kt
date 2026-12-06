package app.tend.monitor

import app.tend.core.tr

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.tend.core.Accessory
import app.tend.core.Avatar
import app.tend.core.Mood
import app.tend.ui.CharacterPainter

/**
 * The companion peeking in from the edge of the screen after a stretch in a picked app: a small face and,
 * beside it, only the minutes ("12 min"). Gone again by itself; a tap opens tend. And in strict mode,
 * after a quarter of an hour in a row: back to the home screen, with a small card to plant instead.
 */
class Peek(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var hideLater: Runnable? = null

    val showing: Boolean get() = root != null

    /** The app's own look over other apps: its colours (light or dark, as chosen in tend) and its fonts. */
    private val dark = app.tend.data.TendStore(context).themeMode.let { it == "dark" || (it == "system" && (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES) }
    private val ink = if (dark) 0xFFE9EBEA.toInt() else 0xFF1D2A23.toInt()
    private val muted = if (dark) 0xFF9DA19F.toInt() else 0xFF646E68.toInt()
    private val moss = if (dark) 0xFF74BC96.toInt() else 0xFF316849.toInt()
    private val onMoss = if (dark) 0xFF0E1A13.toInt() else 0xFFFFFFFF.toInt()
    private val tonal = if (dark) 0xFF233029.toInt() else 0xFFE8F5EE.toInt()
    private val card = if (dark) 0xFF1E201F.toInt() else 0xFFFFFFFF.toInt()
    private val heading = runCatching { context.resources.getFont(app.tend.R.font.fredoka).let { if (android.os.Build.VERSION.SDK_INT >= 28) android.graphics.Typeface.create(it, 600, false) else it } }.getOrNull()
    private val body = runCatching { context.resources.getFont(app.tend.R.font.nunito).let { if (android.os.Build.VERSION.SDK_INT >= 28) android.graphics.Typeface.create(it, 600, false) else it } }.getOrNull()

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics)

    private fun face(avatar: Avatar, worn: Set<Accessory>, mood: Mood, sizeDp: Float, look: Float) = ImageView(context).apply {
        val size = dp(sizeDp).toInt()
        setImageBitmap(android.graphics.Bitmap.createBitmap(size * 2, size * 2, android.graphics.Bitmap.Config.ARGB_8888).also {
            CharacterPainter.draw(android.graphics.Canvas(it), avatar, mood, size * 2f, CharacterPainter.Pose(look = look, shadow = false), worn)
        })
        layoutParams = LinearLayout.LayoutParams(size, size)
    }

    private fun params(gravity: Int, y: Int) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply { this.gravity = gravity; this.y = y }

    /**
     * Peek in after [minutes] in a row: a small face, tilted, half round the screen's edge, and a little
     * bubble with just the minutes. Gone after a few seconds; a tap opens tend ([onTap]).
     */
    fun show(avatar: Avatar, worn: Set<Accessory>, minutes: Int, onTap: () -> Unit, onIgnored: () -> Unit = {}) {
        if (root != null) return
        val size = dp(FACE_DP)
        val face = face(avatar, worn, Mood.HAPPY, FACE_DP, -1f).apply {
            // Leaning in from the right edge, head tilted, looking in.
            rotation = -28f
            pivotX = size * 0.8f; pivotY = size * 0.9f
            elevation = dp(3f)
        }
        val bubble = TextView(context).apply {
            text = tr("$minutes min", "$minutes perc")
            setTextColor(moss); textSize = 15f
            typeface = heading ?: android.graphics.Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { setColor(card); cornerRadius = dp(18f) }
            elevation = dp(6f)
            setPadding(dp(12f).toInt(), dp(6f).toInt(), dp(12f).toInt(), dp(6f).toInt())
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4f).toInt() }
            scaleX = 0f; scaleY = 0f
        }
        val slide = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            addView(bubble); addView(face)
            // Partly round the edge: only the face's left side shows.
            translationX = size * 0.3f
            contentDescription = tr("${avatar.displayName}: $minutes minutes in a row. Tap to open tend.", "${avatar.displayName}: $minutes perce egyhuzamban. Koppints, és megnyílik a tend.")
            setOnClickListener { hide(); onTap() }
        }
        val frame = FrameLayout(context).apply {
            setPadding(dp(8f).toInt(), dp(10f).toInt(), 0, dp(10f).toInt())
            clipToPadding = false; clipChildren = false
            addView(slide)
        }
        runCatching { wm.addView(frame, params(Gravity.TOP or Gravity.END, (context.resources.displayMetrics.heightPixels * 0.28f).toInt())) }.onFailure { return }
        root = frame
        // In from the edge, the bubble pops, a curious lean, and back.
        val rest = slide.translationX
        slide.translationX = rest + dp(90f)
        slide.animate().translationX(rest).setDuration(480).setInterpolator(OvershootInterpolator(1.2f)).withEndAction {
            bubble.pivotX = bubble.width.toFloat(); bubble.pivotY = bubble.height / 2f
            bubble.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(OvershootInterpolator(2f)).start()
            face.animate().rotation(face.rotation - 8f).setDuration(220).withEndAction { face.animate().rotation(face.rotation + 8f).setDuration(320).start() }.start()
        }.start()
        hideLater = Runnable { hide(); onIgnored() }.also { handler.postDelayed(it, SHOW_MS) }
    }

    /**
     * Strict mode, a quarter of an hour in a row: the app is left (the caller goes home), and this small
     * card drops in from the top: Bo, the minutes, and a quick way to plant instead. Gone by itself.
     */
    fun kick(avatar: Avatar, worn: Set<Accessory>, minutes: Int, onPlant: () -> Unit) {
        hide()
        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(card); cornerRadius = dp(26f) }
            elevation = dp(12f)
            setPadding(dp(16f).toInt(), dp(14f).toInt(), dp(16f).toInt(), dp(14f).toInt())
            layoutParams = FrameLayout.LayoutParams(dp(320f).toInt(), FrameLayout.LayoutParams.WRAP_CONTENT)
        }
        sheet.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(face(avatar, worn, Mood.SCROLLING, 46f, 0f).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(tonal) }
                setPadding(dp(3f).toInt(), dp(3f).toInt(), dp(3f).toInt(), dp(3f).toInt())
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12f).toInt(), 0, 0, 0)
                addView(TextView(context).apply { text = tr("$minutes minutes in a row", "$minutes perc egyhuzamban"); setTextColor(ink); textSize = 17f; typeface = heading ?: android.graphics.Typeface.DEFAULT_BOLD })
                addView(TextView(context).apply { text = tr("Strict mode: a break now. Plant something meanwhile?", "Szigorú mód: most szünet. Ültetsz addig valamit?"); setTextColor(muted); textSize = 14f; typeface = body })
            })
        })
        fun button(text: String, filled: Boolean, onTap: () -> Unit) = TextView(context).apply {
            this.text = text
            gravity = Gravity.CENTER
            textSize = 15f
            typeface = heading ?: android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(if (filled) onMoss else moss)
            background = GradientDrawable().apply { setColor(if (filled) moss else tonal); cornerRadius = dp(16f) }
            minHeight = dp(48f).toInt()
            setPadding(dp(8f).toInt(), dp(12f).toInt(), dp(8f).toInt(), dp(12f).toInt())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, if (filled) 1.4f else 1f).apply { if (!filled) marginStart = dp(8f).toInt() }
            setOnClickListener { hide(); onTap() }
        }
        sheet.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12f).toInt(), 0, 0)
            addView(button(tr("Plant", "Ültetek"), true, onPlant))
            addView(button(tr("OK", "Rendben"), false) {})
        })
        val frame = FrameLayout(context).apply {
            setPadding(dp(12f).toInt(), dp(12f).toInt(), dp(12f).toInt(), dp(12f).toInt())
            clipToPadding = false; clipChildren = false
            addView(sheet)
        }
        runCatching { wm.addView(frame, params(Gravity.TOP or Gravity.CENTER_HORIZONTAL, dp(36f).toInt())) }.onFailure { return }
        root = frame
        sheet.translationY = -dp(160f); sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(360).setInterpolator(OvershootInterpolator(1.05f)).start()
        hideLater = Runnable { hide() }.also { handler.postDelayed(it, KICK_MS) }
    }

    /** Away again (to the edge, or up), then gone. */
    fun hide() {
        val frame = root ?: return
        root = null
        hideLater?.let { handler.removeCallbacks(it) }
        val child = frame.getChildAt(0)
        val remove = { runCatching { wm.removeView(frame) }; Unit }
        if (child == null || !frame.isAttachedToWindow) { remove(); return }
        val up = (frame.layoutParams as? WindowManager.LayoutParams)?.gravity?.and(Gravity.CENTER_HORIZONTAL) == Gravity.CENTER_HORIZONTAL
        (if (up) child.animate().translationY(-dp(160f)) else child.animate().translationX(dp(300f))).alpha(0f).setDuration(240).setInterpolator(AccelerateInterpolator()).withEndAction(remove).start()
    }

    companion object {
        private const val SHOW_MS = 5_000L
        /** How long the strict mode's card stays. */
        private const val KICK_MS = 9_000L
        /** The face's size: small, a glance in, not a card. */
        private const val FACE_DP = 48f

        /** How long in a row in picked apps between peeks: 10 minutes, the same in every mode. */
        const val EVERY_MS = 10 * 60_000L
    }
}
