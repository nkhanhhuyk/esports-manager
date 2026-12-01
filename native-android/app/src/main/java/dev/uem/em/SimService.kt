package dev.uem.em

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/**
 * Keeps a running simulation alive while the screen is off or another app is in front: a foreground service
 * (Android then does not stop the app's process to save memory or battery) holding a partial wake lock (the CPU
 * keeps running with the screen off), with a notification showing the progress. The simulation itself runs in the
 * app as usual; the service only starts with it and stops when it ends, so nothing restarts.
 */
class SimService : Service() {
    private var lock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        // At most 6 hours per start (a run longer than that renews it on its next progress update).
        lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "esportsmanager:simulation").apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Simulating…"
        val n = notification(this, text, intent?.getIntExtra(EXTRA_DONE, 0) ?: 0, intent?.getIntExtra(EXTRA_TOTAL, 0) ?: 0)
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
        lock?.let { if (!it.isHeld) it.acquire(6 * 60 * 60 * 1000L) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        lock?.let { if (it.isHeld) it.release() }
        lock = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "simulation"
        private const val ID = 4201
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_DONE = "done"
        private const val EXTRA_TOTAL = "total"
        @Volatile private var running = false
        private var lastUpdate = 0L

        private fun channel(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(NotificationChannel(CHANNEL, "Simulation", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }

        private fun notification(ctx: Context, text: String, done: Int, total: Int): Notification {
            channel(ctx)
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(ctx)
            b.setContentTitle("Esports Manager").setContentText(text).setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open)
            if (total > 0) b.setProgress(total, done.coerceIn(0, total), false) else b.setProgress(0, 0, true)
            return b.build()
        }

        /** Start (or update) the service for a running simulation; throttled to about one update a second. */
        fun update(ctx: Context, text: String, done: Int, total: Int) {
            val now = System.currentTimeMillis()
            if (running && now - lastUpdate < 1000) return
            lastUpdate = now
            val i = Intent(ctx, SimService::class.java).putExtra(EXTRA_TEXT, text).putExtra(EXTRA_DONE, done).putExtra(EXTRA_TOTAL, total)
            runCatching {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
                running = true
            }
        }

        fun stop(ctx: Context) {
            if (!running) return
            running = false
            runCatching { ctx.stopService(Intent(ctx, SimService::class.java)) }
        }
    }
}
