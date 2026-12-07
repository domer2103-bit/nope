package io.github.domer2103bit.nope

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.text.format.DateFormat as AndroidDateFormat

object Perms {
    fun usage(ctx: Context): Boolean {
        val aom = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            aom.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun overlay(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun ready(ctx: Context): Boolean = usage(ctx) && overlay(ctx)
}

object Apps {
    /** Apps ticked for you the first time you open NOPE. */
    val KNOWN = setOf(
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", // TikTok
        "com.instagram.android", "com.instagram.barcelona", // Instagram, Threads
        "com.facebook.katana", "com.facebook.lite",
        "com.google.android.youtube",
        "com.snapchat.android",
        "com.twitter.android", // X
        "com.reddit.frontpage",
        "com.pinterest",
        "tv.twitch.android.app",
        "com.tumblr",
    )

    class Entry(val pkg: String, val label: String, val icon: Drawable)

    fun launchable(ctx: Context): List<Entry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val pkgs = pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.distinct()
        return pkgs.filter { it != ctx.packageName }.mapNotNull { pkg ->
            try {
                @Suppress("DEPRECATION")
                val ai = pm.getApplicationInfo(pkg, 0)
                Entry(pkg, pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai))
            } catch (e: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }

    fun name(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        "this app"
    }
}

object Fmt {
    private fun day(at: Long) = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(at))

    /** "21:30", or "tomorrow, 07:00". */
    fun time(ctx: Context, at: Long): String {
        val t = AndroidDateFormat.getTimeFormat(ctx).format(Date(at))
        return if (day(at) == day(System.currentTimeMillis())) t else "tomorrow, $t"
    }

    /** "1:59" */
    fun clock(ms: Long): String {
        val s = ((ms + 999) / 1000).toInt().coerceAtLeast(0)
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }

    /** "12 min" or "1h 5m" */
    fun minutes(ms: Long): String {
        val m = ms / 60_000
        return if (m < 60) "$m min" else "${m / 60}h ${m % 60}m"
    }

    /** What a daily habit adds up to over a week: "70 minutes" or "7.5 hours". */
    fun weekly(dayMin: Int): String {
        val w = dayMin * 7
        if (w < 60) return "$w minutes"
        val h = w / 60.0
        return if (w % 60 == 0) "${w / 60} hours" else String.format(Locale.US, "%.1f hours", h)
    }
}
