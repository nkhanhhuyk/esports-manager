package dev.uem.em

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import java.io.File
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.ceil

/**
 * A performance log for reporting heat or lag from a phone (Settings → Performance log). While it is switched on it
 * writes a row for every simulated day (how long the day took, the rest after it, the pacing level and threads) and one
 * every ten seconds while the app is open and no day ends, each with the phone's thermal status and throttling forecast
 * (Thermal), the battery temperature and charge, battery saver, the app's processor use and memory, and the screen's
 * frame times since the row before (slow: over 16 ms; frozen: over 700 ms, as Android vitals counts them). Rows go to
 * perf-log.csv in the app's files (the newest ~3 MB are kept); Settings saves the file or shares a summary. A
 * row says how long the app took to start and one how long a career took to open. It only measures: nothing in the game reads it.
 */
object PerfLog {
    const val HEADER = "t_s,kind,date,day_ms,rest_ms,heat,status,headroom,batt_c,batt_pct,plugged,power_save,cpu_pct,threads,heap_mb,heap_max_mb,native_mb,frames,slow,frozen,p50_ms,p95_ms,max_ms,speed,detail,note"
    private const val MAX_BYTES = 3_000_000L
    private const val TICK_MS = 10_000L

    @Volatile var on = false; private set
    /** Set by the simulation loop while a run is going (rows written then without a finished day are "busy"). */
    @Volatile var simulating = false
    /** The open career's simulation detail (Full / Balanced / Fast), for the rows. */
    @Volatile var detail = ""

    private var file: File? = null
    private var appCtx: Context? = null
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "perf-log").apply { isDaemon = true } }
    private val buf = StringBuilder()
    private var rowsSinceFlush = 0
    private var flushedAt = 0L
    private var t0 = 0L
    @Volatile private var lastRowAt = 0L
    private var cpuAt = 0L
    private var cpuMs = 0L
    private var battAt = -60_000L
    private var battC = Float.NaN
    private var battPct = -1
    private var plugged = false
    private var saver = false

    // Frame times since the last row (written by the frame-metrics thread): 1 ms buckets, the last one 100 ms or more.
    private val hist = IntArray(101)
    private var frames = 0
    private var slow = 0
    private var frozen = 0
    private var maxFrameNs = 0L

    private var activity: WeakReference<Activity>? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var frameThread: HandlerThread? = null
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val tick = object : Runnable {
        override fun run() {
            val ctx = appCtx
            if (on && ctx != null && SystemClock.elapsedRealtime() - lastRowAt >= TICK_MS - 500) row(ctx, if (simulating) "busy" else "idle")
            if (on && activity?.get() != null) main.postDelayed(this, TICK_MS)
        }
    }

    /** At start-up: where the log is kept, and whether it was left recording. */
    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        file = File(ctx.filesDir, "perf-log.csv")
        on = ctx.getSharedPreferences("uem", Context.MODE_PRIVATE).getBoolean("perfLog", false)
        if (on) session(ctx)
    }

    fun setOn(ctx: Context, v: Boolean) {
        if (v == on) return
        ctx.getSharedPreferences("uem", Context.MODE_PRIVATE).edit().putBoolean("perfLog", v).apply()
        if (v) {
            on = true
            session(ctx)
            activity?.get()?.let { watch(it, true) }
        } else {
            row(ctx, "stop")
            on = false
            activity?.get()?.let { watch(it, false) }
            flush()
        }
    }

    /** The activity came to the front (MainActivity.onResume): frame times and the ten-second rows while recording. */
    fun attach(a: Activity) {
        activity = WeakReference(a)
        if (!on) return
        watch(a, true)
        row(a, "resume", note = refreshRate(a)?.let { String.format(Locale.ROOT, "%.0f Hz", it) } ?: "")
    }

    /** The activity left the front (onPause): the simulation may go on with the screen off; its days are still logged. */
    fun detach(a: Activity) {
        if (on) row(a, "pause")
        watch(a, false)
        flush()
        if (activity?.get() === a) activity = null
    }

    /** One simulated day: its work and the rest after it, at the pacing level and threads it ran with. */
    fun day(ctx: Context, day: Int, workMs: Long, restMs: Long, steps: MainSteps? = null) {
        if (!on) return
        row(ctx, "day", date = runCatching { dev.uem.em.core.Dates.date(day).toString() }.getOrDefault(""), dayMs = workMs, restMs = restMs,
            heat = dev.uem.em.game.Advance.heat, note = steps?.note().orEmpty())
    }

    /**
     * The app has started ("start") or a career is on the screen ("open"): how long it took, step by step, and whether Android has compiled the
     * app's code yet. Kept until the log is switched on: a slow start is over by then.
     */
    fun opened(ctx: Context, kind: String, ms: Long, steps: String) {
        val note = "$steps | code ${codeState(ctx)}"
        if (on) row(ctx, kind, dayMs = ms, note = note) else synchronized(waiting) { waiting[kind] = ms to note }
    }
    private val waiting = LinkedHashMap<String, Pair<Long, String>>()

    /** Android keeps the list of an app's busy parts here once it has compiled them (at installation or on the charger at night). */
    private fun codeState(ctx: Context): String = runCatching {
        fun size(dir: String) = File(File(dir, ctx.packageName), "primary.prof").length()
        when { size("/data/misc/profiles/ref") > 0 -> "compiled"; size("/data/misc/profiles/cur/0") > 0 -> "not compiled yet, list ready"; else -> "not compiled yet" }
    }.getOrDefault("unknown")

    /** Times synchronous work only. Background simulations and the scheduler's yields
     * must not be mistaken for UI stalls. Names are fixed phase labels, no save data. */
    class MainSteps {
        private var slowest = 0L
        private var phase = ""
        private var sum = 0L
        private val each = HashMap<String, Long>()
        fun record(label: String, elapsedNs: Long) {
            if (elapsedNs > slowest) { phase = label; slowest = elapsedNs }
            sum += elapsedNs
            each[label] = (each[label] ?: 0L) + elapsedNs
        }
        /** The longest stretch without a pause, the day's whole time on the main thread and what took most of it (from 10 ms). */
        fun note(): String {
            if (phase.isEmpty()) return ""
            val most = each.entries.filter { it.value >= 10_000_000 }.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }).take(5)
            return "step $slowest $phase" + MORE + "main ${sum / 1_000_000} ms" + (if (most.isEmpty()) "" else ": " + most.joinToString("; ") { "${it.key} ${it.value / 1_000_000}" })
        }
        companion object { internal const val MORE = " | " }
    }

    /** A frame drawn (frame-metrics thread): its total time in nanoseconds. */
    fun frame(ns: Long) = synchronized(this) {
        frames++
        if (ns > 16_000_000L) slow++
        if (ns > 700_000_000L) frozen++
        if (ns > maxFrameNs) maxFrameNs = ns
        hist[(ns / 1_000_000L).toInt().coerceIn(0, hist.size - 1)]++
    }

    private fun watch(a: Activity, v: Boolean) {
        if (v && listener == null) {
            val th = frameThread ?: HandlerThread("perf-frames").also { it.start(); frameThread = it }
            val l = Window.OnFrameMetricsAvailableListener { _, m, _ -> frame(m.getMetric(FrameMetrics.TOTAL_DURATION)) }
            runCatching { a.window.addOnFrameMetricsAvailableListener(l, Handler(th.looper)); listener = l }
            main.removeCallbacks(tick)
            main.postDelayed(tick, TICK_MS)
        } else if (!v) {
            listener?.let { l -> runCatching { a.window.removeOnFrameMetricsAvailableListener(l) } }
            listener = null
            main.removeCallbacks(tick)
        }
    }

    private fun refreshRate(a: Activity): Float? = runCatching {
        if (Build.VERSION.SDK_INT >= 30) a.display?.refreshRate else @Suppress("DEPRECATION") a.windowManager.defaultDisplay.refreshRate
    }.getOrNull()

    private fun session(ctx: Context) {
        synchronized(this) {
            t0 = SystemClock.elapsedRealtime(); cpuAt = t0; cpuMs = Process.getElapsedCpuTime()
            resetFrames()
        }
        val am = ctx.getSystemService(ActivityManager::class.java)
        val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
        val rt = Runtime.getRuntime()
        val note = String.format(Locale.ROOT, "%s · %s %s · Android %s (SDK %d) · app %s · %d cores · heap limit %d MB (class %s/%s MB)",
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(java.util.Date()), Build.MANUFACTURER, Build.MODEL,
            Build.VERSION.RELEASE, Build.VERSION.SDK_INT, ver, rt.availableProcessors(), rt.maxMemory() shr 20, am?.memoryClass ?: "?", am?.largeMemoryClass ?: "?")
        row(ctx, "session", note = note)
        for ((kind, v) in synchronized(waiting) { waiting.toList().also { waiting.clear() } }) row(ctx, kind, dayMs = v.first, note = v.second)
    }

    private fun resetFrames() { hist.fill(0); frames = 0; slow = 0; frozen = 0; maxFrameNs = 0L }

    private fun battery(ctx: Context, now: Long) {
        if (now - battAt < 10_000) return
        battAt = now
        runCatching {
            val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return@runCatching
            val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            battC = if (t == Int.MIN_VALUE) Float.NaN else t / 10f
            val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            battPct = if (lvl >= 0 && sc > 0) lvl * 100 / sc else -1
            plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
        saver = runCatching { ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }.getOrDefault(false)
    }

    private fun row(ctx: Context, kind: String, date: String = "", dayMs: Long = -1, restMs: Long = -1, heat: Int = -1, note: String = "") {
        if (!on) return
        val now = SystemClock.elapsedRealtime()
        battery(ctx, now)
        val lvl = Thermal.level(ctx) // also refreshes the raw status and the forecast (at most every 2 / 10 s)
        val rt = Runtime.getRuntime()
        val r: Row
        synchronized(this) {
            val cpu = Process.getElapsedCpuTime()
            val cpuPct = if (now > cpuAt) 100.0 * (cpu - cpuMs) / (now - cpuAt) else 0.0
            cpuAt = now; cpuMs = cpu
            r = Row(
                t = (now - t0) / 1000.0, kind = kind, date = date, dayMs = dayMs, restMs = restMs, heat = if (heat >= 0) heat else lvl,
                status = Thermal.status, headroom = Thermal.headroom, battC = battC, battPct = battPct, plugged = plugged, saver = saver,
                cpuPct = cpuPct, threads = dev.uem.em.game.Advance.threads(), heapMb = (rt.totalMemory() - rt.freeMemory()) shr 20,
                heapMaxMb = rt.maxMemory() shr 20, nativeMb = Debug.getNativeHeapAllocatedSize() shr 20,
                frames = frames, slow = slow, frozen = frozen, p50 = percentile(hist, 0.5), p95 = percentile(hist, 0.95),
                maxMs = (maxFrameNs / 1_000_000L).toInt(), speed = dev.uem.em.game.Advance.speedMode, detail = detail, note = note)
            resetFrames()
            lastRowAt = now
        }
        val flushNow: Boolean
        synchronized(buf) { buf.append(r.csv()).append('\n'); rowsSinceFlush++; flushNow = rowsSinceFlush >= 20 || now - flushedAt > 15_000 || kind != "day" }
        if (flushNow) flush()
    }

    /** Writes the rows kept in memory to the file (on the log's own thread). */
    fun flush() {
        val f = file ?: return
        val chunk = synchronized(buf) {
            if (buf.isEmpty()) return
            val s = buf.toString(); buf.setLength(0); rowsSinceFlush = 0; s
        }
        flushedAt = SystemClock.elapsedRealtime()
        io.execute { runCatching { append(f, chunk) } }
    }

    private fun drain() { runCatching { io.submit { }.get() } }

    /** Saves the whole log to a file the player chose (Settings → Save as file). */
    fun exportTo(ctx: Context, uri: Uri): Boolean {
        flush(); drain()
        val f = file ?: return false
        return runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { out ->
                if (f.exists()) f.inputStream().use { it.copyTo(out) } else out.write((HEADER + "\n").toByteArray())
            } != null
        }.getOrDefault(false)
    }

    /** Empties the log (a new session starts if it is recording). */
    fun clear(ctx: Context) {
        synchronized(buf) { buf.setLength(0); rowsSinceFlush = 0 }
        val f = file
        io.execute { runCatching { f?.delete() } }
        drain()
        if (on) session(ctx)
    }

    /** The summary of everything in the log since it was last cleared (Settings, and the text that is shared). */
    fun summary(): String {
        flush(); drain()
        val f = file ?: return "Nothing recorded yet."
        if (!f.exists()) return "Nothing recorded yet."
        return runCatching { f.bufferedReader().useLines { Summary.of(it).text() } }.getOrDefault("The log could not be read.")
    }

    /** Appends rows to the log file, writing the header first; over the size limit it keeps the newest rows. */
    internal fun append(f: File, chunk: String, maxBytes: Long = MAX_BYTES) {
        if (!f.exists() || f.length() == 0L) f.writeText(HEADER + "\n")
        f.appendText(chunk)
        if (f.length() > maxBytes) trim(f, maxBytes)
    }

    /** Keeps the header and the newest rows, about 60% of the limit. */
    internal fun trim(f: File, maxBytes: Long) {
        val lines = f.readLines().filter { it.isNotEmpty() }
        var size = 0L
        var from = lines.size
        while (from > 1 && size + lines[from - 1].length + 1 < maxBytes * 0.6) { from--; size += lines[from].length + 1 }
        f.writeText(HEADER + "\n" + lines.subList(maxOf(from, 1), lines.size).joinToString("\n") + "\n")
    }

    /** The q-quantile (0..1) of a 1 ms histogram, in ms (-1 without frames). */
    internal fun percentile(hist: IntArray, q: Double): Int {
        val n = hist.sum()
        if (n == 0) return -1
        val target = ceil(q * n).toInt().coerceAtLeast(1)
        var acc = 0
        for (i in hist.indices) { acc += hist[i]; if (acc >= target) return i }
        return hist.size - 1
    }

    /** One row of the log (see HEADER; -1 / NaN / empty = not measured). */
    class Row(
        val t: Double, val kind: String, val date: String = "", val dayMs: Long = -1, val restMs: Long = -1, val heat: Int = -1,
        val status: Int = -1, val headroom: Float = Float.NaN, val battC: Float = Float.NaN, val battPct: Int = -1,
        val plugged: Boolean = false, val saver: Boolean = false, val cpuPct: Double = 0.0, val threads: Int = 0,
        val heapMb: Long = 0, val heapMaxMb: Long = 0, val nativeMb: Long = 0, val frames: Int = 0, val slow: Int = 0,
        val frozen: Int = 0, val p50: Int = -1, val p95: Int = -1, val maxMs: Int = 0, val speed: String = "", val detail: String = "",
        val note: String = "",
    ) {
        fun csv(): String {
            fun f1(x: Float) = if (x.isNaN()) "" else String.format(Locale.ROOT, "%.1f", x)
            fun n(x: Long) = if (x < 0) "" else x.toString()
            fun n(x: Int) = if (x < 0) "" else x.toString()
            return listOf(
                String.format(Locale.ROOT, "%.1f", t), kind, date, n(dayMs), n(restMs), n(heat), n(status),
                if (headroom.isNaN()) "" else String.format(Locale.ROOT, "%.2f", headroom), f1(battC), n(battPct),
                if (plugged) "1" else "0", if (saver) "1" else "0", String.format(Locale.ROOT, "%.0f", cpuPct), threads.toString(),
                heapMb.toString(), heapMaxMb.toString(), nativeMb.toString(), frames.toString(), slow.toString(), frozen.toString(),
                n(p50), n(p95), maxMs.toString(), speed, detail, "\"" + note.replace("\"", "\"\"") + "\"",
            ).joinToString(",")
        }

        companion object {
            /** A row from a line of the log (null for the header or a line it cannot read). */
            fun parse(line: String): Row? {
                if (line.isBlank() || line.startsWith("t_s,")) return null
                val c = line.split(',', limit = 26)
                if (c.size < 25) return null
                return runCatching {
                    fun d(i: Int) = c[i].toDoubleOrNull()
                    fun l(i: Int) = c[i].toLongOrNull() ?: -1L
                    fun i(i: Int) = c[i].toIntOrNull() ?: -1
                    fun fl(i: Int) = c[i].toFloatOrNull() ?: Float.NaN
                    val note = c.getOrNull(25)?.trim()?.removeSurrounding("\"")?.replace("\"\"", "\"") ?: ""
                    Row(d(0) ?: return null, c[1], c[2], l(3), l(4), i(5), i(6), fl(7), fl(8), i(9), c[10] == "1", c[11] == "1",
                        d(12) ?: 0.0, i(13).coerceAtLeast(0), l(14).coerceAtLeast(0), l(15).coerceAtLeast(0), l(16).coerceAtLeast(0),
                        i(17).coerceAtLeast(0), i(18).coerceAtLeast(0), i(19).coerceAtLeast(0), i(20), i(21), i(22).coerceAtLeast(0),
                        c[23], c[24], note)
                }.getOrNull()
            }
        }
    }

    /** What the log shows: simulation speed, heat, battery, processor, frames and memory. */
    class Summary {
        var sessions = 0
        var minutes = 0.0
        var device = ""
        val dayMs = ArrayList<Long>()
        private var longestNs = 0L
        private var longest = ""
        var restMs = 0L
        var runSecs = 0.0
        var runDays = 0
        val heat = IntArray(4)
        var warmAt = Double.NaN
        var hotAt = Double.NaN
        var maxStatus = -1
        var maxHeadroom = Float.NaN
        var battFirst = Float.NaN
        var battMax = Float.NaN
        var battLast = Float.NaN
        var charging = false
        var saver = false
        var cpuSum = 0.0
        var cpuN = 0
        var frames = 0
        var slow = 0
        var frozen = 0
        val p95s = ArrayList<Int>()
        var maxFrame = 0
        var heapMax = 0L
        var heapLimit = 0L
        val speeds = LinkedHashSet<String>()
        /** The last start of the app and the last career opened: milliseconds and steps. */
        val opened = LinkedHashMap<String, Pair<Long, String>>()

        companion object {
            fun of(lines: Sequence<String>): Summary {
                val s = Summary()
                var lastT = -1.0
                var prevDayT = Double.NaN
                for (line in lines) {
                    val r = Row.parse(line) ?: continue
                    // A new session: its "session" row, or time running backwards (a log cut by the size limit).
                    if (r.kind == "session" || (lastT >= 0 && r.t < lastT)) {
                        if (lastT > 0) s.minutes += lastT / 60
                        s.sessions++
                        prevDayT = Double.NaN
                        if (r.kind == "session" && r.note.isNotBlank()) s.device = r.note
                    } else if (s.sessions == 0) s.sessions = 1
                    lastT = r.t
                    if (r.status > s.maxStatus) s.maxStatus = r.status
                    if (!r.headroom.isNaN() && (s.maxHeadroom.isNaN() || r.headroom > s.maxHeadroom)) s.maxHeadroom = r.headroom
                    if (!r.battC.isNaN()) {
                        if (s.battFirst.isNaN()) s.battFirst = r.battC
                        if (s.battMax.isNaN() || r.battC > s.battMax) s.battMax = r.battC
                        s.battLast = r.battC
                    }
                    if (r.plugged) s.charging = true
                    if (r.saver) s.saver = true
                    s.frames += r.frames; s.slow += r.slow; s.frozen += r.frozen
                    if (r.frames >= 30 && r.p95 >= 0) s.p95s.add(r.p95)
                    if (r.maxMs > s.maxFrame) s.maxFrame = r.maxMs
                    if (r.heapMb > s.heapMax) s.heapMax = r.heapMb
                    if (r.heapMaxMb > 0) s.heapLimit = r.heapMaxMb
                    if ((r.kind == "start" || r.kind == "open") && r.dayMs >= 0) s.opened[r.kind] = r.dayMs to r.note
                    if (r.kind == "day" && r.dayMs >= 0) {
                        if (r.note.startsWith("step ")) {
                            val fields = r.note.split(' ', limit = 3)
                            val ns = fields.getOrNull(1)?.toLongOrNull() ?: 0
                            if (fields.size == 3 && ns > s.longestNs) {
                                s.longestNs = ns
                                s.longest = "${fields[2].substringBefore(MainSteps.MORE)} on ${r.date}"
                            }
                        }
                        s.dayMs.add(r.dayMs)
                        s.restMs += r.restMs.coerceAtLeast(0)
                        val h = r.heat.coerceIn(0, 3); s.heat[h]++
                        if (h >= 1 && s.warmAt.isNaN()) s.warmAt = r.t / 60
                        if (h >= 2 && s.hotAt.isNaN()) s.hotAt = r.t / 60
                        s.cpuSum += r.cpuPct; s.cpuN++
                        if (r.speed.isNotBlank()) s.speeds.add(r.speed)
                        // Days per minute from consecutive days of one run (the time between their rows, saves included).
                        if (!prevDayT.isNaN() && r.t - prevDayT in 0.0..120.0) { s.runSecs += r.t - prevDayT; s.runDays++ }
                        prevDayT = r.t
                    }
                }
                if (lastT > 0) s.minutes += lastT / 60
                return s
            }

            private fun median(v: List<Long>): Long = if (v.isEmpty()) 0 else v.sorted()[v.size / 2]
            private fun quantile(v: List<Long>, q: Double): Long = if (v.isEmpty()) 0 else v.sorted()[((v.size - 1) * q).toInt()]
            private val STATUS = listOf("none", "light", "moderate", "severe", "critical", "emergency", "shutdown")
        }

        val days get() = dayMs.size
        fun daysPerMinute(): Double = when {
            runSecs > 0 -> runDays / (runSecs / 60)
            dayMs.isNotEmpty() -> dayMs.size / ((dayMs.sum() + restMs) / 60000.0)
            else -> 0.0
        }

        fun text(): String {
            if (sessions == 0) return "Nothing recorded yet."
            val sb = StringBuilder()
            fun p(x: Int, n: Int) = if (n == 0) 0 else Math.round(100.0 * x / n).toInt()
            sb.append(String.format(Locale.ROOT, "Recorded %.1f min in %d session%s.", minutes, sessions, if (sessions == 1) "" else "s"))
            if (days > 0) {
                val med = median(dayMs); val p90 = quantile(dayMs, 0.9)
                if (longestNs > 0) sb.append("\nLongest recorded main-thread step was $longest (${longestNs / 1_000_000} ms).")
                val work = dayMs.sum()
                sb.append(String.format(Locale.ROOT, "\nSimulation: %d days at %.1f days a minute; a day takes %d ms (slowest tenth %d ms or more); rests %d%% of the time%s.",
                    days, daysPerMinute(), med, p90, if (work + restMs > 0) Math.round(100.0 * restMs / (work + restMs)).toInt() else 0,
                    if (speeds.isEmpty()) "" else " (speed: " + speeds.joinToString("/") + ")"))
                sb.append(String.format(Locale.ROOT, "\nPacing while simulating: cool %d%%, warm %d%%, hot %d%%, very hot %d%%", p(heat[0], days), p(heat[1], days), p(heat[2], days), p(heat[3], days)))
                if (!warmAt.isNaN()) sb.append(String.format(Locale.ROOT, "; warm after %.1f min", warmAt))
                if (!hotAt.isNaN()) sb.append(String.format(Locale.ROOT, "; hot after %.1f min", hotAt))
                sb.append('.')
                if (cpuN > 0) sb.append(String.format(Locale.ROOT, "\nProcessor: the game used %.1f cores on average while simulating.", cpuSum / cpuN / 100))
            }
            for ((kind, v) in opened) sb.append(String.format(Locale.ROOT, "\n%s took %.1f s (%s).", if (kind == "start") "Starting the app" else "Opening the career", v.first / 1000.0, v.second))
            sb.append("\nThermal status: highest ").append(if (maxStatus < 0) "not reported (Android 10+)" else STATUS.getOrElse(maxStatus) { "$maxStatus" })
            sb.append(if (maxHeadroom.isNaN()) "; no throttling forecast (Android 11+)." else String.format(Locale.ROOT, "; throttling forecast up to %.2f (1.0 = throttling).", maxHeadroom))
            if (!battFirst.isNaN()) sb.append(String.format(Locale.ROOT, "\nBattery: %.1f → %.1f °C (highest %.1f)%s%s.", battFirst, battLast, battMax,
                if (charging) ", charging part of the time" else ", not charging", if (saver) ", battery saver on" else ""))
            if (frames > 0) sb.append(String.format(Locale.ROOT, "\nScreen: %d frames, %d%% slow (over 16 ms), %d frozen (over 700 ms); typical 95th percentile %s ms; worst %d ms.",
                frames, p(slow, frames), frozen, if (p95s.isEmpty()) "–" else p95s.sorted()[p95s.size / 2].let { if (it >= 100) "100+" else "$it" }, maxFrame))
            if (heapLimit > 0) sb.append(String.format(Locale.ROOT, "\nMemory: up to %d of %d MB.", heapMax, heapLimit))
            if (device.isNotBlank()) sb.append("\nPhone: ").append(device)
            return sb.toString()
        }
    }
}
