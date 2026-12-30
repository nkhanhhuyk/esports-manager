package dev.uem.v3

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android host and asset checks only. Real JS execution is tested in Chromium. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class StudioHostTest {
    @Test fun pinchKeepsTheFingerAnchorAndZoomOutRecentres() {
        val focus=StudioPan().at(1f,4f,.75f,.25f,0f,0f)
        assertEquals(StudioPan(.1875f,-.1875f),focus)
        val moved=focus.at(4f,4f,.5f,.5f,.25f,-.25f)
        assertEquals(StudioPan(.125f,-.125f),moved)
        assertEquals(StudioPan(.25f,-.25f),moved.at(4f,2f,.5f,.5f,-6f,6f))
        assertEquals(StudioPan(),moved.at(4f,1f,.2f,.8f,.31f,.04f))
    }

    private class Request(val address:String):WebResourceRequest {
        override fun getUrl()=Uri.parse(address)
        override fun getMethod()="GET"
        override fun getRequestHeaders()=mutableMapOf<String,String>()
        override fun hasGesture()=false
        override fun isForMainFrame()=false
        override fun isRedirect()=false
    }
    @Test fun onlyServeTheBundledViewer() {
        val host=StudioView(ApplicationProvider.getApplicationContext<Context>())
        try {
            assertTrue(host.settings.javaScriptEnabled)
            assertFalse(host.settings.allowFileAccess)
            assertFalse(host.settings.allowContentAccess)
            assertTrue(host.settings.blockNetworkLoads)
            fun read(address:String)=host.webViewClient.shouldInterceptRequest(host,Request(address))!!
                .data.bufferedReader().use { it.readText() }
            val base="https://studio.invalid/"
            val page=read(base+"index.html")
            assertTrue(page.contains("Content-Security-Policy"))
            val files=Regex("""script src="([^"]+)"""").findAll(page).map { it.groupValues[1] }.toList()
            assertEquals(listOf("three.min.js","stage.js","sculpt.js","clips.js","motion.js","atelier.js","figures.js","pigment.js","terrain.js","overview.js","combat.js","perspective.js","show.js"),files)
            for(name in files) assertTrue(read(base+name).isNotEmpty())
            for(address in listOf("file:///sdcard/index.html","https://example.invalid/show.js",
                base+"show.js?x",base+"../names.json",base+"folder/index.html"))
                assertEquals("",read(address))
        } finally { host.release() }
    }
}
