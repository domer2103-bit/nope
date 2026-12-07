package io.github.domer2103bit.nope

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Everything NOPE remembers. Stored only on the phone. */
class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("nope", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = p.getBoolean("enabled", false)
        set(v) = p.edit().putBoolean("enabled", v).apply()

    var watched: Set<String>
        get() = p.getStringSet("watched", null)?.toSet() ?: emptySet()
        set(v) = p.edit().putStringSet("watched", HashSet(v)).putBoolean("watchedSet", true).apply()

    val watchedSet: Boolean get() = p.getBoolean("watchedSet", false)

    /** Minutes in a watched app before the first check-in. */
    var firstMin: Int
        get() = p.getInt("firstMin", 10)
        set(v) = p.edit().putInt("firstMin", v).apply()

    /** Minutes between the following stages. */
    var repeatMin: Int
        get() = p.getInt("repeatMin", 5)
        set(v) = p.edit().putInt("repeatMin", v).apply()

    /** How long an app stays locked after stage 5. */
    var lockMin: Int
        get() = p.getInt("lockMin", 60)
        set(v) = p.edit().putInt("lockMin", v).apply()

    /** gentle, commit or strict. */
    var lockMode: String
        get() = p.getString("lockMode", "commit") ?: "commit"
        set(v) = p.edit().putString("lockMode", v).apply()

    /** funny, tough or emotional. */
    var voice: String
        get() = p.getString("voice", "funny") ?: "funny"
        set(v) = p.edit().putString("voice", v).apply()

    /** Stage 5 (lock) comes after this many minutes in one go. */
    val sessionLimitMin: Int get() = firstMin + 4 * repeatMin

    fun lockUntil(pkg: String): Long = p.getLong("lock_$pkg", 0L)
    fun setLock(pkg: String, until: Long) = p.edit().putLong("lock_$pkg", until).apply()

    // ---- today's numbers ----
    private fun today(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun rollDay() {
        val t = today()
        if (p.getString("day", "") == t) return
        val e = p.edit()
        p.all.keys.filter { it.startsWith("used_") }.forEach { e.remove(it) }
        e.putInt("nopes", 0).putInt("broken", 0).putString("day", t).apply()
    }

    fun usedMs(pkg: String): Long = p.getLong("used_$pkg", 0L)
    fun addUsed(pkg: String, ms: Long) = p.edit().putLong("used_$pkg", usedMs(pkg) + ms).apply()

    var nopes: Int
        get() = p.getInt("nopes", 0)
        set(v) = p.edit().putInt("nopes", v).apply()

    var broken: Int
        get() = p.getInt("broken", 0)
        set(v) = p.edit().putInt("broken", v).apply()
}
