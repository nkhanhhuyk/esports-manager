package dev.uem.em

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * The notification that drops down when a simulation is over (the owner, 30 Dec 2026: "once its done simulating, it sends a pop down notification to
 * inform me that its done"), over the game or whatever else is on the screen. A channel of its own: Android only lets one of high importance drop down, and
 * the progress of a running simulation ([SimService]) stays silent.
 */
object SimNotice {
    private const val CHANNEL = "simulation-done"
    const val ID = 4202
    /** A shorter run is over before anybody looks away; with the game in the background every run counts. */
    const val LONG_MS = 8_000L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("uem", Context.MODE_PRIVATE)
    fun wanted(ctx: Context): Boolean = prefs(ctx).getBoolean("simNotice", true)
    fun want(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean("simNotice", on).apply(); if (!on) clear(ctx) }

    private fun manager(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    /** Android does not show it: the app's notifications, or this one, are switched off in the phone's settings. */
    fun blocked(ctx: Context): Boolean {
        val nm = manager(ctx) ?: return true
        if (!nm.areNotificationsEnabled()) return true
        return nm.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
    }

    /** The phone's page where the app's notifications are switched on. */
    fun settings(ctx: Context): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Is this run worth a word: it took a while, or nobody is looking at the game. */
    fun due(ctx: Context, tookMs: Long): Boolean = wanted(ctx) && (tookMs >= LONG_MS || !App.inFront)

    fun show(ctx: Context, title: String, lines: List<String>) {
        val nm = manager(ctx) ?: return
        runCatching {
            if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(NotificationChannel(CHANNEL, "Simulation finished", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Drops down when a simulation is over"; setShowBadge(true) })
            val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = Notification.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_stat_done).setContentTitle(title).setContentText(lines.firstOrNull().orEmpty())
                .setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n"))).setContentIntent(open).setAutoCancel(true)
                .setCategory(Notification.CATEGORY_STATUS).setShowWhen(true)
            // With the game on the screen it has done its work once it was seen.
            if (App.inFront) b.setTimeoutAfter(60_000)
            nm.notify(ID, b.build())
        }
    }

    fun clear(ctx: Context) { runCatching { manager(ctx)?.cancel(ID) } }
}
