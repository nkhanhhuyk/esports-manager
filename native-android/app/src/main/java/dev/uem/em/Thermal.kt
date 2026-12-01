package dev.uem.em

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock

/**
 * How warm the phone is, for pacing a simulation (see game.Advance.heat): Android's thermal status (Android 10+)
 * and, on Android 11+, its forecast of the headroom left before the phone starts throttling, so the simulation
 * slows down before the phone gets hot rather than after. 0 cool, 1 warm, 2 hot (throttling), 3+ very hot.
 * Read at most every two seconds; the forecast at most every ten (Android limits how often it may be asked).
 */
object Thermal {
    private var readAt = -10_000L
    private var forecastAt = -60_000L
    private var forecast = Float.NaN
    private var last = 0

    fun level(ctx: Context): Int {
        if (Build.VERSION.SDK_INT < 29) return 0
        val now = SystemClock.elapsedRealtime()
        if (now - readAt < 2_000) return last
        readAt = now
        last = runCatching {
            val pm = ctx.getSystemService(PowerManager::class.java) ?: return@runCatching 0
            var lvl = pm.currentThermalStatus.coerceIn(0, 4)
            if (Build.VERSION.SDK_INT >= 30) {
                if (now - forecastAt >= 10_000) { forecastAt = now; forecast = pm.getThermalHeadroom(10) }
                val hr = forecast
                // 1.0 = the phone expects to throttle hard within ten seconds.
                if (!hr.isNaN()) lvl = maxOf(lvl, when { hr >= 1.0f -> 3; hr >= 0.85f -> 2; hr >= 0.7f -> 1; else -> 0 })
            }
            lvl
        }.getOrDefault(0)
        return last
    }
}
