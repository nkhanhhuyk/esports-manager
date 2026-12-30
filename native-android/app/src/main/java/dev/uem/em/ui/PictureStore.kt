package dev.uem.em.ui

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Turns at a server that allows so many requests in a time: one every [gapMs] milliseconds, without catching up on turns nobody took. */
internal class Turns(private val gapMs: Long) {
    private var next = 0L
    /** Takes the next turn: how long to wait for it. */
    @Synchronized fun take(now: Long): Long { val at = maxOf(now, next); next = at + gapMs; return at - now }
    /** The last request did not count. */
    @Synchronized fun giveBack() { next -= gapMs }
}

/**
 * Permanent offline pictures: downloaded once into the app's own storage (not a cache, so the
 * phone never clears them) and shown from there with or without internet. Covers characters,
 * weapons, team and league logos, player photos, flags and every picture link set in the database
 * editor.
 */
object PictureStore {
    @Volatile var dir: File? = null
    /** Small sites that hold many logos: at most two pictures at a time from each. */
    private val FEW = listOf("gol.gg", "ensigame.com", "res.edata.qq.com")
    /**
     * The image proxy blocks a phone for an hour after 2,500 pictures in ten minutes that it did not have at hand (its FAQ on 24 Dec
     * 2026). A full download asks it for as many: about 210 a minute leave room for the pages that are open meanwhile.
     */
    private val proxy = Turns(280)
    /** The proxy asked for a break in the last download: the rest of its pictures were left for another time. */
    @Volatile var paused = false; private set
    private const val UA = "EsportsManagerOfflineSnapshot/1.0 (personal non-commercial game; offline data snapshot)"

    private fun key(url: String): String = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)

    /** The stored copy of a picture link, if it has been downloaded. */
    fun local(url: String?): File? {
        if (url == null) return null
        val d = dir ?: return null
        return File(d, key(url)).takeIf { it.isFile && it.length() > 0 }
    }

    fun count(): Int = dir?.listFiles()?.count { it.isFile } ?: 0
    fun bytes(): Long = dir?.listFiles()?.sumOf { it.length() } ?: 0L
    fun clear() { dir?.listFiles()?.forEach { it.delete() } }

    /** A picture the last download did not get: where it should be, and why not. */
    class Missed(val url: String, val why: String) { val site = url.substringAfter("://").substringBefore('/') }
    @Volatile var missed: List<Missed> = emptyList(); private set
    private const val GONE = "no longer has"
    private const val LATER = "asks for a break before it sends"
    private const val SILENT = "did not answer for"

    private fun why(code: Int) = when (code) { 404, 410 -> GONE; 0 -> SILENT; 429, PAUSE -> LATER; else -> "refused (code $code)" }

    /** What the last download did not get, a sentence for each site and reason: "files.bo3.gg no longer has 58 pictures". */
    fun missedLines(of: List<Missed> = missed): List<String> = of.groupBy { it.site to it.why }.entries.sortedByDescending { it.value.size }
        .map { (k, l) -> "${k.first} ${k.second} ${dev.uem.em.core.counted(l.size, "picture")}" }

    private const val PAUSE = -1
    private const val OK = 200

    /** Gets one picture: [OK], the server's answer otherwise, 0 without one. */
    private fun fetch(url: String, target: File): Int {
        val proxied = Pics.isProxy(url)
        if (proxied) {
            if (paused) return PAUSE
            proxy.take(System.currentTimeMillis()).let { if (it > 0) Thread.sleep(it) }
        }
        var u = URL(url)
        repeat(4) {
            val c = (u.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
            }
            try {
                val code = c.responseCode
                if (proxied && code == 429) paused = true
                if (proxied && c.getHeaderField("cf-cache-status") == "HIT") proxy.giveBack()
                if (code in 300..399) { val loc = c.getHeaderField("Location") ?: return code; u = URL(u, loc); return@repeat }
                if (code != 200) return code
                val tmp = File(target.path + ".part")
                c.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                if (tmp.length() < 64) { tmp.delete(); return 404 }
                return if (tmp.renameTo(target)) OK else 0
            } catch (e: Exception) { return 0 } finally { c.disconnect() }
        }
        return 0
    }

    /**
     * Download every link not stored yet (8 at a time; beside them 4 through the image proxy, see [proxy], and 2 from each small site).
     * Returns (downloaded now, failed); [missed] has what failed and why.
     * The picture's original link is the key; hotlink-protected hosts and very large pictures are fetched through the image proxy.
     */
    fun download(urls: Collection<String>, progress: (done: Int, total: Int) -> Unit, cancelled: AtomicBoolean): Pair<Int, Int> {
        val d = dir ?: return 0 to 0
        d.mkdirs()
        paused = false; missed = emptyList()
        val not = java.util.concurrent.ConcurrentLinkedQueue<Missed>()
        val todo = urls.distinct().filter { local(it) == null }
        val ok = AtomicInteger(); val fail = AtomicInteger(); val done = AtomicInteger()
        val pool = Executors.newFixedThreadPool(8); val slow = Executors.newFixedThreadPool(4)
        val small = FEW.associateWith { Executors.newFixedThreadPool(2) }
        try {
            val futures = todo.map { url ->
                (small.entries.firstOrNull { url.startsWith("https://${it.key}/") }?.value ?: if (Pics.isProxy(Pics.display(url))) slow else pool).submit {
                    if (cancelled.get()) return@submit
                    val target = File(d, key(url))
                    val first = fetch(Pics.display(url), target)
                    val second = if (first == OK) OK else fetch(Pics.other(url), target)
                    // (The answer of the picture's own site says more than the proxy's.)
                    if (second == OK) ok.incrementAndGet() else { fail.incrementAndGet(); not.add(Missed(url, why(if (Pics.isProxy(Pics.display(url)) && second != 0) second else first))) }
                    val n = done.incrementAndGet()
                    if (n % 10 == 0 || n == todo.size) progress(n, todo.size)
                }
            }
            for (f in futures) runCatching { f.get() }
        } finally { pool.shutdownNow(); slow.shutdownNow(); small.values.forEach { it.shutdownNow() }; missed = not.toList() }
        return ok.get() to fail.get()
    }
}
