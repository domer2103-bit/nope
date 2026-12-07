package io.github.domer2103bit.nope

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Turns NOPE back on after the phone restarts or the app updates. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (Prefs(ctx).enabled && Perms.ready(ctx)) {
            try {
                NopeService.start(ctx)
            } catch (e: Exception) {
                Log.w("NOPE", "Could not start after boot", e)
            }
        }
    }
}
