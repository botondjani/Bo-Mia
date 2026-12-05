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
 * The companion peeking in from the edge of the screen after a long stretch in a paused app: a
 * small face and the minutes, then gone again. Tapped, it opens into a little card: come along, or
 * a bit more. Kind, never in the way: no focus taken, gone by itself after a few seconds.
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
    private val heading = runCatching { context.resources.getFont(app.tend.R.font.fredoka) }.getOrNull()
    private val body = runCatching { context.resources.getFont(app.tend.R.font.nunito).let { if (android.os.Build.VERSION.SDK_INT >= 28) android.graphics.Typeface.create(it, 600, false) else it } }.getOrNull()

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics)

    /**
     * Peek in after [minutes] in [label]: just a small face, tilted, half round the screen's edge. With
     * [total] (every half hour), a little bubble beside it too: today's minutes in the apps so far.
     * Gone again after a few seconds unless tapped.
     */
    fun show(avatar: Avatar, worn: Set<Accessory>, minutes: Int, label: String, total: Int? = null, onCome: () -> Unit, onMore: () -> Unit, onIgnored: () -> Unit = {}) {
        if (root != null) return
        val (frame, slide, face) = build(avatar, worn, minutes, label, total)
        frame.getChildAt(0).setOnClickListener { open(frame, avatar, minutes, label, onCome, onMore) }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            y = (context.resources.displayMetrics.heightPixels * 0.28f).toInt()
        }
        runCatching { wm.addView(frame, params) }.onFailure { return }
        root = frame
        // In from the edge, a curious lean further in, and back.
        val rest = slide.translationX
        slide.translationX = rest + dp(80f)
        slide.animate().translationX(rest).setDuration(520).setInterpolator(OvershootInterpolator(1.2f)).withEndAction {
            face.animate().rotation(face.rotation - 8f).setDuration(220).withEndAction { face.animate().rotation(face.rotation + 8f).setDuration(320).start() }.start()
        }.start()
        hideLater = Runnable { hide(); onIgnored() }.also { handler.postDelayed(it, SHOW_MS) }
    }

    /** The peek itself, laid out: the frame, the part that slides in, and the face. */
    internal fun build(avatar: Avatar, worn: Set<Accessory>, minutes: Int, label: String, total: Int?): Triple<FrameLayout, android.view.View, ImageView> {
        val mood = if (minutes >= 20) Mood.SLEEPY else Mood.HAPPY
        val size = dp(FACE_DP).toInt()
        val face = ImageView(context).apply {
            // No ground under it, eyes turned in towards the screen.
            setImageBitmap(android.graphics.Bitmap.createBitmap(size * 2, size * 2, android.graphics.Bitmap.Config.ARGB_8888).also {
                CharacterPainter.draw(android.graphics.Canvas(it), avatar, mood, size * 2f, CharacterPainter.Pose(look = -1f, shadow = false), worn)
            })
            layoutParams = LinearLayout.LayoutParams(size, size)
            // Leaning in from the right edge, head tilted, looking in.
            rotation = -32f
            pivotX = size * 0.8f; pivotY = size * 0.9f
            elevation = dp(3f)
        }
        val slide = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            if (total != null) addView(TextView(context).apply {
                text = tr("$total min today", "Ma eddig $total perc")
                setTextColor(ink)
                textSize = 12f
                typeface = heading ?: android.graphics.Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply { setColor(card); cornerRadius = dp(16f) }
                elevation = dp(6f)
                setPadding(dp(10f).toInt(), dp(5f).toInt(), dp(10f).toInt(), dp(5f).toInt())
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(2f).toInt() }
            })
            addView(face)
            // Partly round the edge: only the face's left side shows.
            translationX = size * 0.32f
            contentDescription = (total?.let { tr("$it minutes in your apps today. ", "Ma eddig $it perc az appokban. ") } ?: "") +
                tr("${avatar.displayName}: $minutes minutes in $label. Tap for a break.", "${avatar.displayName}: $minutes perce megy ez: $label. Koppints, és megállunk egy kicsit.")
        }
        val frame = FrameLayout(context).apply {
            setPadding(dp(8f).toInt(), dp(10f).toInt(), 0, dp(10f).toInt())
            clipToPadding = false
            clipChildren = false
            addView(slide)
        }
        return Triple(frame, slide, face)
    }

    /** Tapped: the little card, with the two ways on. */
    private fun open(frame: FrameLayout, avatar: Avatar, minutes: Int, label: String, onCome: () -> Unit, onMore: () -> Unit) {
        hideLater?.let { handler.removeCallbacks(it) }
        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(card); cornerRadius = dp(26f) }
            elevation = dp(12f)
            setPadding(dp(18f).toInt(), dp(16f).toInt(), dp(18f).toInt(), dp(16f).toInt())
            layoutParams = FrameLayout.LayoutParams(dp(280f).toInt(), FrameLayout.LayoutParams.WRAP_CONTENT)
        }
        // Who's talking: Bo's face and name, then what he says, like his bubbles in the app.
        sheet.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val size = dp(40f).toInt()
            addView(ImageView(context).apply {
                setImageBitmap(android.graphics.Bitmap.createBitmap(size * 2, size * 2, android.graphics.Bitmap.Config.ARGB_8888).also {
                    CharacterPainter.draw(android.graphics.Canvas(it), avatar, if (minutes >= 20) Mood.SLEEPY else Mood.HAPPY, size * 2f, CharacterPainter.Pose(shadow = false), emptySet())
                })
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(tonal) }
                setPadding(dp(3f).toInt(), dp(3f).toInt(), dp(3f).toInt(), dp(3f).toInt())
                layoutParams = LinearLayout.LayoutParams(size, size)
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10f).toInt(), 0, 0, 0)
                addView(TextView(context).apply { text = avatar.displayName; setTextColor(ink); textSize = 16f; typeface = heading ?: android.graphics.Typeface.DEFAULT_BOLD })
                addView(TextView(context).apply { text = tr("$minutes min in $label", "$minutes perc · $label"); setTextColor(muted); textSize = 13f; typeface = body; maxLines = 1 })
            })
        })
        sheet.addView(TextView(context).apply {
            text = when {
                minutes >= 30 -> tr("I could use a walk. You?", "Rám férne egy séta. Rád is?")
                minutes >= 20 -> tr("I'm getting sleepy here. A break?", "Kezdek elálmosodni. Szünet?")
                else -> tr("Psst. Still the plan?", "Pszt. Még mindig ez a terv?")
            }
            setTextColor(ink); textSize = 17f; typeface = heading ?: android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, dp(12f).toInt(), 0, 0)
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
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8f).toInt() }
            setOnClickListener { hide(); onTap() }
        }
        sheet.addView(android.widget.Space(context).apply { layoutParams = LinearLayout.LayoutParams(1, dp(6f).toInt()) })
        sheet.addView(button(tr("Come with ${avatar.displayName}", "Gyere, ${avatar.displayName} vár"), true, onCome))
        sheet.addView(button(tr("A bit more", "Még egy kicsit"), false, onMore))
        val card = sheet
        frame.removeAllViews()
        frame.setPadding(0, dp(8f).toInt(), dp(12f).toInt(), dp(8f).toInt())
        frame.addView(card)
        card.alpha = 0f
        card.scaleX = 0.85f; card.scaleY = 0.85f
        card.pivotX = dp(280f); card.pivotY = 0f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(1.1f)).start()
        hideLater = Runnable { hide() }.also { handler.postDelayed(it, OPEN_MS) }
    }

    /** Out to the edge again, then gone. */
    fun hide() {
        val frame = root ?: return
        root = null
        hideLater?.let { handler.removeCallbacks(it) }
        val child = frame.getChildAt(0)
        val remove = { runCatching { wm.removeView(frame) }; Unit }
        if (child == null || !frame.isAttachedToWindow) { remove(); return }
        child.animate().translationX(dp(300f)).alpha(0.4f).setDuration(260).setInterpolator(AccelerateInterpolator()).withEndAction(remove).start()
    }

    companion object {
        private const val SHOW_MS = 7_000L
        /** The face's size: small, a glance in, not a card. */
        private const val FACE_DP = 48f
        private const val OPEN_MS = 15_000L

        /** How long in a row in picked apps before a peek: Easy 20, Balanced 15, Strict 10 minutes. */
        fun everyMs(level: app.tend.core.StrictLevel) = when (level) {
            app.tend.core.StrictLevel.EASY -> 20; app.tend.core.StrictLevel.BALANCED -> 15; app.tend.core.StrictLevel.STRICT -> 10
        } * 60_000L
    }
}
