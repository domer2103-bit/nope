package io.github.domer2103bit.nope

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager

/** Shows one full-screen NOPE window on top of whatever app is open. */
class Overlay(ctx: Context) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var ticker: Runnable? = null

    /** The app this screen is about, or null for the demo. */
    var pkg: String? = null
        private set
    var kind: String = ""
        private set
    val showing: Boolean get() = view != null

    fun show(kind: String, pkg: String?, v: View) {
        hide()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        wm.addView(v, params)
        v.requestFocus()
        view = v
        this.pkg = pkg
        this.kind = kind
    }

    /** Runs [block] now and then every second, until it returns false or the screen closes. */
    fun everySecond(block: () -> Boolean) {
        ticker?.let { handler.removeCallbacks(it) }
        val r = object : Runnable {
            override fun run() {
                if (view == null) return
                if (block()) handler.postDelayed(this, 1000)
            }
        }
        ticker = r
        r.run()
    }

    fun hide() {
        ticker?.let { handler.removeCallbacks(it) }
        ticker = null
        view?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // already gone
            }
        }
        view = null
        pkg = null
        kind = ""
    }
}
