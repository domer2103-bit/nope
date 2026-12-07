package io.github.domer2103bit.nope

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** NOPE colours, taken from the web prototype. */
object Col {
    const val BG = 0xFF0B0B0B.toInt()
    const val CARD = 0xFF161616.toInt()
    const val LINE = 0xFF2A2A2A.toInt()
    const val INK = 0xFFF4F1EA.toInt()
    const val DIM = 0xFF8D8A83.toInt()
    const val LIME = 0xFFD4F57A.toInt()
    const val AMBER = 0xFFFFB23E.toInt()
    const val RED = 0xFFFF4B4B.toInt()
}

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

val DISPLAY: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun lp(w: Int = MATCH, h: Int = WRAP, top: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(w, h).apply { topMargin = top }

fun Context.label(
    text: CharSequence,
    sp: Float = 16f,
    color: Int = Col.INK,
    bold: Boolean = false,
    display: Boolean = false,
): TextView = TextView(this).apply {
    this.text = text
    textSize = sp
    setTextColor(color)
    typeface = when {
        display -> DISPLAY
        bold -> Typeface.DEFAULT_BOLD
        else -> Typeface.DEFAULT
    }
    setLineSpacing(0f, 1.15f)
}

fun Context.logo(ink: Int, acc: Int, sp: Float): TextView {
    val s = SpannableString("NOPE.")
    s.setSpan(ForegroundColorSpan(acc), 4, 5, 0)
    return label(s, sp, ink, display = true)
}

fun Context.column(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.pill(text: String, bg: Int, fg: Int, stroke: Int? = null, onClick: () -> Unit): TextView =
    TextView(this).apply {
        this.text = text
        textSize = 17f
        setTextColor(fg)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(15), dp(18), dp(15))
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(bg)
            if (stroke != null) setStroke(dp(1), stroke)
        }
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

fun TextView.setEnabledLook(on: Boolean) {
    isEnabled = on
    alpha = if (on) 1f else 0.45f
}

/** A full-screen layout that swallows the Back button, so NOPE can't be swiped away. */
class BackBlocker(ctx: Context) : FrameLayout(ctx) {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        if (event.keyCode == KeyEvent.KEYCODE_BACK) true else super.dispatchKeyEvent(event)
}

class Btn(val text: String, val primary: Boolean, val onClick: () -> Unit)
class Built(val root: View, val note: TextView, val buttons: List<TextView>)

/** One NOPE interruption screen (stages 1 to 5, and the lock screen). */
fun Context.nopeScreen(
    stage: Int,
    t: StageText,
    note: String,
    noteBig: Boolean,
    buttons: List<Btn>,
): Built {
    val red = stage >= 5
    val bg = if (red) Col.RED else Col.BG
    val acc = if (red) Col.BG else Stages.accent(stage)
    val ink = if (red) Col.BG else Col.INK
    val dim = if (red) 0xB30B0B0B.toInt() else Col.DIM

    val root = BackBlocker(this).apply {
        setBackgroundColor(bg)
        isFocusable = true
        isFocusableInTouchMode = true
    }
    val col = column().apply { setPadding(dp(28), dp(64), dp(28), dp(40)) }
    root.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))

    col.addView(logo(ink, acc, 22f))
    val dots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    for (i in 1..5) {
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(
                    when {
                        i <= stage -> acc
                        red -> 0x330B0B0B
                        else -> Col.LINE
                    }
                )
            }
        }
        dots.addView(dot, LinearLayout.LayoutParams(dp(22), dp(6)).apply { marginEnd = dp(6) })
    }
    col.addView(dots, lp(top = dp(24)))
    col.addView(label(t.kicker.uppercase(), 14f, acc, bold = true).apply { letterSpacing = 0.06f }, lp(top = dp(22)))
    col.addView(label(t.head, 40f, ink, display = true).apply { setLineSpacing(0f, 0.95f) }, lp(top = dp(10)))
    col.addView(label(t.msg, 19f, ink, bold = true), lp(top = dp(14)))
    val noteView = if (noteBig) label(note, 64f, acc, display = true) else label(note, 16f, dim)
    col.addView(noteView, lp(top = dp(18)))
    col.addView(View(this), LinearLayout.LayoutParams(MATCH, 0, 1f))

    val views = buttons.map { b ->
        val v = if (b.primary) pill(b.text, acc, bg, null, b.onClick)
        else pill(b.text, Color.TRANSPARENT, ink, if (red) 0x660B0B0B else Col.LINE, b.onClick)
        col.addView(v, lp(top = dp(10)))
        v
    }
    return Built(root, noteView, views)
}
