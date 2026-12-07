package io.github.domer2103bit.nope

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/** The NOPE home screen: setup, today, rules and watchlist. */
class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var scroll: ScrollView
    private lateinit var body: LinearLayout
    private var apps: List<Apps.Entry> = emptyList()
    private var demo: Overlay? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        apps = Apps.launchable(this)
        if (!prefs.watchedSet) {
            prefs.watched = apps.map { it.pkg }.filter { it in Apps.KNOWN }.toSet()
        }
        body = column().apply { setPadding(dp(20), dp(16), dp(20), dp(48)) }
        scroll = ScrollView(this).apply {
            setBackgroundColor(Col.BG)
            isFillViewport = true
            addView(body)
        }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val i = insets.getInsets(WindowInsets.Type.systemBars())
                v.setPadding(0, i.top, 0, i.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            }
            insets
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        if (prefs.enabled && Perms.ready(this) && !NopeService.running) {
            try {
                NopeService.start(this)
            } catch (e: Exception) {
                // try again next time
            }
        }
        render()
    }

    override fun onDestroy() {
        demo?.hide()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ screen

    private fun render() {
        val y = scroll.scrollY
        body.removeAllViews()
        prefs.rollDay()

        body.addView(logo(Col.INK, Col.LIME, 44f))
        body.addView(label("Less scrolling. More living.", 16f, Col.DIM), lp(top = dp(2)))

        val usage = Perms.usage(this)
        val over = Perms.overlay(this)
        val ready = usage && over
        val on = prefs.enabled && ready

        // On / off
        val status = card()
        status.addView(label(if (on) "NOPE is on" else "NOPE is off", 24f, if (on) Col.LIME else Col.INK, display = true))
        status.addView(
            label(
                when {
                    !ready -> "Finish the two setup steps below, then turn NOPE on."
                    on -> "NOPE steps in after ${prefs.firstMin} minutes in any app on your watchlist."
                    else -> "Turn it on and NOPE starts keeping an eye on your watchlist."
                },
                15f, Col.DIM,
            ),
            lp(top = dp(4)),
        )
        val toggle = if (on) pill("Pause NOPE", Color.TRANSPARENT, Col.INK, Col.LINE) { toggle() }
        else pill("Turn NOPE on", Col.LIME, Col.BG) { toggle() }
        if (!ready) toggle.setEnabledLook(false)
        status.addView(toggle, lp(top = dp(14)))
        body.addView(status, lp(top = dp(20)))

        // Setup
        section("Set up")
        body.addView(stepRow("1. Usage access", "So NOPE can see which app is open and for how long. It never sees what you look at.", usage) { openUsage() })
        body.addView(stepRow("2. Display over other apps", "So NOPE can pop up on top of TikTok and friends.", over) { openOverlay() })
        body.addView(stepRow("3. Keep NOPE running (recommended)", "Some phones close apps in the background. Find NOPE and choose Unrestricted or Don’t optimise.", null) { openBattery() })
        body.addView(pill("Try the popup", Color.TRANSPARENT, Col.INK, Col.LINE) { startDemo() }, lp(top = dp(12)))

        // Today
        section("Today")
        val nopes = prefs.nopes
        body.addView(label(if (nopes == 1) "You said NOPE once today." else "You said NOPE $nopes times today.", 17f, Col.INK, bold = true))
        val watched = prefs.watched
        val now = System.currentTimeMillis()
        val mine = apps.filter { it.pkg in watched }
        if (mine.isEmpty()) body.addView(label("Your watchlist is empty. Pick some apps below.", 15f, Col.DIM), lp(top = dp(6)))
        for (a in mine) {
            val lock = prefs.lockUntil(a.pkg)
            val right = Fmt.minutes(prefs.usedMs(a.pkg)) + if (lock > now) " · locked till ${Fmt.time(this, lock)}" else ""
            body.addView(twoCol(a.label, right), lp(top = dp(8)))
        }

        // Rules
        section("Your rules")
        setting("First check-in after", "How long you can scroll before NOPE says hi.")
        seg(listOf(5, 10, 15, 20, 30).map { it to "${it}m" }, prefs.firstMin) { prefs.firstMin = it }
        setting("Then again every", "Check-in 2, the reality check, a forced break, then the lock.")
        seg(listOf(3, 5, 10).map { it to "${it}m" }, prefs.repeatMin) { prefs.repeatMin = it }
        body.addView(label("After ${prefs.sessionLimitMin} minutes in one go, NOPE locks the app.", 14f, Col.LIME), lp(top = dp(10)))
        setting("Lock it for", "How long the app stays locked after that.")
        seg(listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 240 to "4h"), prefs.lockMin) { prefs.lockMin = it }
        setting("Lock mode", null)
        seg(listOf("gentle" to "Gentle", "commit" to "Commitment", "strict" to "Strict"), prefs.lockMode) { prefs.lockMode = it }
        body.addView(
            label(
                when (prefs.lockMode) {
                    "gentle" -> "Gentle: a one-minute wait, then you can go back in."
                    "strict" -> "Strict: locked for the full time. No way round it."
                    else -> "Commitment: a promise. You can break it, but only after a 5 minute wait."
                },
                14f, Col.DIM,
            ),
            lp(top = dp(8)),
        )
        setting("How should NOPE talk to you?", null)
        seg(listOf("funny" to "Funny", "tough" to "Tough love", "emotional" to "Emotional"), prefs.voice) { prefs.voice = it }

        // Watchlist
        section("Your watchlist")
        body.addView(label("Tick the apps that steal your time. Be honest. Nobody’s watching. (Well, NOPE is.)", 15f, Col.DIM))
        for (a in apps.sortedByDescending { it.pkg in watched }) body.addView(appRow(a, a.pkg in watched), lp(top = dp(4)))

        body.addView(label("🔒 Your data stays on your phone. No ads. No selling. Ever.", 14f, Col.DIM), lp(top = dp(28)))
        body.addView(label("NOPE. test build ${appVersion()}", 12f, Col.DIM), lp(top = dp(6)))

        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun card(): LinearLayout = column().apply {
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Col.CARD)
        }
    }

    private fun section(title: String) {
        body.addView(label(title.uppercase(), 13f, Col.LIME, bold = true).apply { letterSpacing = 0.08f }, lp(top = dp(30)))
        body.addView(View(this).apply { setBackgroundColor(Col.LINE) }, lp(h = dp(1), top = dp(8)))
    }

    private fun setting(title: String, desc: String?) {
        body.addView(label(title, 17f, Col.INK, bold = true), lp(top = dp(18)))
        if (desc != null) body.addView(label(desc, 14f, Col.DIM), lp(top = dp(2)))
    }

    private fun <T> seg(options: List<Pair<T, String>>, current: T, set: (T) -> Unit) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        options.forEachIndexed { i, (value, text) ->
            val sel = value == current
            val b = pill(text, if (sel) Col.LIME else Col.CARD, if (sel) Col.BG else Col.INK, if (sel) null else Col.LINE) {
                set(value)
                render()
            }
            b.textSize = 14f
            b.setPadding(dp(4), dp(11), dp(4), dp(11))
            row.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f).apply { if (i > 0) marginStart = dp(6) })
        }
        body.addView(row, lp(top = dp(10)))
    }

    private fun stepRow(title: String, desc: String, done: Boolean?, onClick: () -> Unit): View {
        val c = card()
        c.addView(label(title, 17f, Col.INK, bold = true))
        c.addView(label(desc, 14f, Col.DIM), lp(top = dp(4)))
        val b = when (done) {
            true -> pill("✓ Done", Color.TRANSPARENT, Col.LIME, Col.LINE, onClick)
            false -> pill("Allow", Col.LIME, Col.BG, null, onClick)
            null -> pill("Open settings", Color.TRANSPARENT, Col.INK, Col.LINE, onClick)
        }
        c.addView(b, lp(top = dp(12)))
        return c.also { it.layoutParams = lp(top = dp(10)) }
    }

    private fun twoCol(left: String, right: String): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(label(left, 16f, Col.INK), LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(label(right, 16f, Col.DIM).apply { gravity = Gravity.END })
        return row
    }

    private fun appRow(a: Apps.Entry, checked: Boolean): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val icon = ImageView(this).apply { setImageDrawable(a.icon) }
        row.addView(icon, LinearLayout.LayoutParams(dp(36), dp(36)))
        row.addView(label(a.label, 16f, Col.INK), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(14) })
        val box = CheckBox(this).apply {
            isChecked = checked
            buttonTintList = ColorStateList.valueOf(Col.LIME)
            setOnCheckedChangeListener { _, on ->
                prefs.watched = if (on) prefs.watched + a.pkg else prefs.watched - a.pkg
            }
        }
        row.addView(box)
        row.setOnClickListener { box.toggle() }
        return row
    }

    private fun appVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }

    // ----------------------------------------------------------------- actions

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun toggle() {
        if (prefs.enabled) {
            prefs.enabled = false
            NopeService.stop(this)
        } else {
            if (prefs.watched.isEmpty()) toast("Tick at least one app in your watchlist below.")
            prefs.enabled = true
            NopeService.start(this)
        }
        render()
    }

    private fun open(vararg intents: Intent) {
        for (i in intents) {
            try {
                startActivity(i)
                return
            } catch (e: Exception) {
                // try the next one
            }
        }
        toast("Couldn’t open that setting. Look for it in your phone’s Settings.")
    }

    private fun appDetails() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))

    private fun openUsage() {
        toast("Find NOPE. in the list and switch it on.")
        open(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            appDetails(),
        )
    }

    private fun openOverlay() = open(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
        appDetails(),
    )

    private fun openBattery() = open(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        appDetails(),
    )

    // -------------------------------------------------------------------- demo

    private fun startDemo() {
        if (!Perms.overlay(this)) {
            toast("First allow “Display over other apps”.")
            openOverlay()
            return
        }
        val o = demo ?: Overlay(this).also { demo = it }
        showDemoStage(o, 1)
    }

    private fun showDemoStage(o: Overlay, stage: Int) {
        val minutes = prefs.firstMin + (stage - 1) * prefs.repeatMin
        val t = Stages.text(stage, prefs.voice, minutes, Fmt.weekly(minutes))
        val close = {
            o.hide()
            render()
        }
        val next = { showDemoStage(o, stage + 1) }
        val (note, buttons) = when (stage) {
            4 -> "2:00" to listOf(Btn(t.go, true, close), Btn("Next stage (demo)", false, next))
            5 -> "This is a demo, so nothing is locked." to listOf(Btn(t.go, true, close))
            else -> "Demo: tap “${t.stay}” to see the next stage." to listOf(Btn(t.go, true, close), Btn(t.stay ?: "Next", false, next))
        }
        val b = nopeScreen(stage, t, note, stage == 4, buttons)
        o.show("demo", null, b.root)
    }
}
