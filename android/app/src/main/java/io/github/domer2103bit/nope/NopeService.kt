package io.github.domer2103bit.nope

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.widget.Toast

/**
 * Runs quietly in the background. Once a second it checks which app is open
 * (via Android's usage access), counts time in watched apps, and shows the
 * NOPE stages and lock screen on top of them.
 */
class NopeService : Service() {

    companion object {
        private const val CHANNEL = "nope"
        /** Leave an app for this long and your session starts again from zero. */
        private const val GAP_MS = 3 * 60_000L
        private const val BREAK_MS = 2 * 60_000L
        private const val GENTLE_WAIT_MS = 60_000L
        private const val COMMIT_WAIT_MS = 5 * 60_000L

        @Volatile
        var running = false
            private set

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, NopeService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, NopeService::class.java))
        }
    }

    private class Session {
        var ms = 0L
        var lastSeen = 0L
        var shown = 0
        var breakUntil = 0L

        fun reset() {
            ms = 0L
            shown = 0
            breakUntil = 0L
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var usm: UsageStatsManager
    private lateinit var power: PowerManager
    private lateinit var overlay: Overlay

    private var fgPkg: String? = null
    private var lastQuery = 0L
    private var lastTick = 0L
    private var ticks = 0
    private val sessions = HashMap<String, Session>()
    private val pendingUsed = HashMap<String, Long>()
    /** Allowed back into this locked app for this one visit (Gentle mode). */
    private var visitPass: String? = null

    private val tick = object : Runnable {
        override fun run() {
            try {
                step()
            } catch (t: Throwable) {
                Log.e("NOPE", "tick failed", t)
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        usm = getSystemService(UsageStatsManager::class.java)
        power = getSystemService(PowerManager::class.java)
        overlay = Overlay(this)
        goForeground()
        running = true
        lastQuery = System.currentTimeMillis() - 60 * 60_000L
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!prefs.enabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        flushUsed()
        overlay.hide()
        super.onDestroy()
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL, "NOPE is on", NotificationManager.IMPORTANCE_MIN).apply {
            description = "Shows while NOPE is watching your watchlist."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("NOPE is on")
            .setContentText("Watching your watchlist. Your data stays on your phone.")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    // ---------------------------------------------------------------- the loop

    private fun step() {
        val now = System.currentTimeMillis()
        val dt = if (lastTick == 0L) 0L else (now - lastTick).coerceIn(0L, 5_000L)
        lastTick = now
        if (++ticks % 15 == 0) flushUsed()
        if (!power.isInteractive) return

        updateForeground(now)
        val pkg = fgPkg
        if (visitPass != null && visitPass != pkg) visitPass = null
        // You left the app: NOPE's screen for it goes away too.
        if (overlay.showing && overlay.pkg != pkg) overlay.hide()
        if (pkg == null || pkg == packageName || pkg !in prefs.watched) return

        val s = sessions.getOrPut(pkg) { Session() }
        if (now - s.lastSeen > GAP_MS) s.reset()
        s.lastSeen = now

        val lockedUntil = prefs.lockUntil(pkg)
        if (lockedUntil > now && visitPass != pkg) {
            if (!overlay.showing) showLock(pkg, lockedUntil)
            return
        }
        if (overlay.showing) return // time doesn't count while NOPE is on screen
        if (s.breakUntil > now) {
            showBreak(pkg, s)
            return
        }

        s.ms += dt
        pendingUsed[pkg] = (pendingUsed[pkg] ?: 0L) + dt
        val stage = stageFor(s.ms)
        if (stage > s.shown) {
            s.shown = stage
            showStage(pkg, stage, s)
        }
    }

    @Suppress("DEPRECATION")
    private fun updateForeground(now: Long) {
        val events = usm.queryEvents(lastQuery, now) ?: return
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> fgPkg = e.packageName
                UsageEvents.Event.MOVE_TO_BACKGROUND -> if (e.packageName == fgPkg) fgPkg = null
            }
        }
        // Small overlap so late-arriving events aren't missed.
        lastQuery = now - 2_000L
    }

    private fun stageFor(ms: Long): Int {
        val min = ms / 60_000.0
        val first = prefs.firstMin
        if (min < first) return 0
        return minOf(5, 1 + ((min - first) / prefs.repeatMin).toInt())
    }

    private fun flushUsed() {
        if (pendingUsed.isEmpty()) return
        prefs.rollDay()
        for ((pkg, ms) in pendingUsed) prefs.addUsed(pkg, ms)
        pendingUsed.clear()
    }

    // ---------------------------------------------------------------- screens

    private fun showStage(pkg: String, stage: Int, s: Session) {
        val minutes = (s.ms / 60_000L).toInt()
        when (stage) {
            4 -> {
                s.breakUntil = System.currentTimeMillis() + BREAK_MS
                showBreak(pkg, s)
            }
            5 -> {
                val until = System.currentTimeMillis() + prefs.lockMin * 60_000L
                prefs.setLock(pkg, until)
                s.reset()
                val t = Stages.text(5, prefs.voice, minutes, "")
                val note = "${Apps.name(this, pkg)} is locked until ${Fmt.time(this, until)}. " + modeLine()
                val b = nopeScreen(5, t, note, false, listOf(Btn(t.go, true) { leave(pkg) }))
                overlay.show("stage5", pkg, b.root)
            }
            else -> {
                prefs.rollDay()
                val dayMs = maxOf(prefs.usedMs(pkg) + (pendingUsed[pkg] ?: 0L), s.ms)
                val t = Stages.text(stage, prefs.voice, minutes, Fmt.weekly((dayMs / 60_000L).toInt()))
                val note = if (stage == 3) "That’s if you scroll like today, every day." else ""
                val b = nopeScreen(
                    stage, t, note, false,
                    listOf(
                        Btn(t.go, true) { leave(pkg) },
                        Btn(t.stay ?: "Keep going", false) { overlay.hide() },
                    ),
                )
                overlay.show("stage$stage", pkg, b.root)
            }
        }
    }

    private fun showBreak(pkg: String, s: Session) {
        val t = Stages.text(4, prefs.voice, (s.ms / 60_000L).toInt(), "")
        val b = nopeScreen(
            4, t, Fmt.clock(BREAK_MS), true,
            listOf(
                Btn(t.go, true) { leave(pkg) },
                Btn("Back to it", false) { overlay.hide() },
            ),
        )
        val back = b.buttons[1]
        back.setEnabledLook(false)
        overlay.show("break", pkg, b.root)
        overlay.everySecond {
            val left = s.breakUntil - System.currentTimeMillis()
            if (left > 0) {
                b.note.text = Fmt.clock(left)
                true
            } else {
                b.note.text = "0:00"
                back.setEnabledLook(true)
                false
            }
        }
    }

    private fun modeLine(): String = when (prefs.lockMode) {
        "strict" -> "You picked Strict, so there’s no way in until then."
        "commit" -> "You can break your promise, but it’ll cost you a 5 minute wait."
        else -> "If you really need it, you can go back in after a 1 minute wait."
    }

    private fun showLock(pkg: String, until: Long) {
        val name = Apps.name(this, pkg)
        val mode = prefs.lockMode
        val t = StageText("Locked", "Not now.", "No $name until ${Fmt.time(this, until)}.", null, "Okay, take me home")
        val buttons = mutableListOf(Btn(t.go, true) { leave(pkg) })
        if (mode != "strict") buttons += Btn("", false) {}
        val b = nopeScreen(5, t, modeLine(), false, buttons)
        overlay.show("lock", pkg, b.root)
        if (mode == "strict") return

        val btn = b.buttons[1]
        val waitMs = if (mode == "commit") COMMIT_WAIT_MS else GENTLE_WAIT_MS
        var waitEnd = 0L
        var done = false

        fun startWait() {
            waitEnd = System.currentTimeMillis() + waitMs
            btn.setEnabledLook(false)
            overlay.everySecond {
                val left = waitEnd - System.currentTimeMillis()
                if (left > 0) {
                    btn.text = (if (mode == "commit") "Breaking your promise in " else "Go back in after ") + Fmt.clock(left)
                    true
                } else {
                    done = true
                    btn.text = "Go back in"
                    btn.setEnabledLook(true)
                    false
                }
            }
        }

        btn.setOnClickListener {
            if (!done) return@setOnClickListener startWait()
            if (mode == "commit") {
                prefs.setLock(pkg, 0L)
                prefs.broken = prefs.broken + 1
            } else {
                visitPass = pkg
            }
            sessions[pkg]?.reset()
            overlay.hide()
        }

        if (mode == "commit") btn.text = "Break my promise" else startWait()
    }

    /** "I'm out": go to the home screen and count it as a win. */
    private fun leave(pkg: String) {
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            Log.w("NOPE", "Could not go home", e)
        }
        overlay.hide()
        if (prefs.lockUntil(pkg) <= System.currentTimeMillis()) sessions[pkg]?.reset()
        prefs.rollDay()
        prefs.nopes = prefs.nopes + 1
        Toast.makeText(this, "Good call. That’s one less scroll.", Toast.LENGTH_SHORT).show()
    }
}
