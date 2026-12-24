package dev.uem.em.ui

import android.app.Application
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.network.HttpException
import coil.request.ErrorResult
import coil.request.SuccessResult
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * The owner, 24 Dec 2026: "sometimes player pictures dont show up until i tap into the player page and go back then it shows up".
 * A photo that could not be loaded was only asked for again when its list was opened again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PictureRetryTest {
    @get:Rule val rule = createComposeRule()
    private val asked = ArrayList<String>()
    private var answer: (Interceptor.Chain) -> Throwable? = { null }

    private fun start(url: String = "https://pictures.test/a.png") {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        Coil.setImageLoader(ImageLoader.Builder(ctx).components {
            add(Interceptor { chain ->
                asked.add("${chain.request.data}")
                answer(chain)?.let { ErrorResult(null, chain.request, it) } ?: SuccessResult(ColorDrawable(Color.RED), chain.request, DataSource.NETWORK)
            })
        }.build())
        Pics.online = true
        rule.mainClock.autoAdvance = false
        rule.setContent { Pic(url, "A", 40.dp) }
        after(500)
    }

    private fun after(ms: Long) { rule.mainClock.advanceTimeBy(ms); rule.waitForIdle() }

    private fun code(n: Int) = HttpException(Response.Builder().request(Request.Builder().url("https://pictures.test/a.png").build()).protocol(Protocol.HTTP_1_1).code(n).message("").build())

    @After fun down() { Pics.online = false; PictureStore.dir = null; Coil.reset() }

    @Test fun aPictureThatFailedIsAskedForAgain() {
        answer = { IOException("no signal") }
        start()
        assertEquals("both addresses", 2, asked.size)
        after(2_000); assertEquals("not at once", 2, asked.size)
        after(2_000); assertEquals("a second round", 4, asked.size)
        // The signal is back.
        answer = { null }
        after(13_000); assertEquals("a third round, answered by the first address", 5, asked.size)
        after(120_000); assertEquals("it is there", 5, asked.size)
    }

    @Test fun aPictureThatDoesNotExistIsNot() {
        answer = { code(404) }
        start()
        after(120_000)
        assertEquals("both addresses, once", 2, asked.size)
        assertTrue(pictureGone(code(404)) && pictureGone(code(403)))
        assertTrue(!pictureGone(code(429)) && !pictureGone(code(503)) && !pictureGone(IOException("slow")) && !pictureGone(null))
    }

    @Test fun nobodyAsksForEver() {
        answer = { code(503) }
        start()
        after(600_000)
        assertEquals("four rounds", 8, asked.size)
    }

    /** A photo of League's site has 400 KB, a small copy of it 9 KB: a team page's photos took many seconds to come in. */
    @Test fun aLargePhotoComesAsASmallCopy() {
        val photo = "https://static.lolesports.com/players/a.png"
        answer = { if ("wsrv.nl" in "${it.request.data}") code(503) else code(403) }
        start(photo)
        assertEquals("the copy, then its own address", 2, asked.size)
        assertTrue(asked[0], asked[0].startsWith("https://wsrv.nl/?url=https%3A%2F%2Fstatic.lolesports.com%2Fplayers%2Fa.png&w="))
        assertEquals(photo, asked[1])
        // The site turned us away, but the proxy was only busy: that says nothing about the picture.
        answer = { null }
        after(4_000); assertEquals(3, asked.size)
        after(120_000); assertEquals(3, asked.size)
    }

    @Test fun aStoredFileThatIsNoPictureIsLoadedAgain() {
        val url = "https://pictures.test/a.png"
        val dir = File(ApplicationProvider.getApplicationContext<Application>().filesDir, "stored").apply { mkdirs() }
        val file = File(dir, MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)).apply { writeText("no picture") }
        PictureStore.dir = dir
        assertEquals(file, PictureStore.local(url))
        answer = { if (it.request.data is File) IOException("not a picture") else null }
        start(url)
        assertEquals(listOf(file.path, url), asked)
    }
}
