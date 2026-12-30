package dev.uem.v3

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.webkit.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val origin="https://studio.invalid/"
private val scripts=setOf("three.min.js","stage.js","sculpt.js","clips.js","motion.js","atelier.js","figures.js","pigment.js","terrain.js","overview.js","combat.js","perspective.js","show.js")

/** The only browser content is the bundled renderer. No network, file access,
 * app bridge or navigation. Recorded numbers and labels travel one way. */
@SuppressLint("SetJavaScriptEnabled")
internal class StudioView(context:Context):WebView(context) {
    private var ready=false
    private var sending=false
    private var closed=false
    private var data:String?=null
    private var loaded:String?=null
    private var newest=""
    private var drawn=""
    private var scheduled=false
    private var nextDraw=0L
    private var interval=33L
    var report:(String?)->Unit={}
    init {
        settings.apply {
            allowFileAccess=false
            allowContentAccess=false
            blockNetworkLoads=true
            javaScriptEnabled=true
            javaScriptCanOpenWindowsAutomatically=false
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=true
            override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest):WebResourceResponse {
                val path=request.url.lastPathSegment
                if(path!=null && request.url==Uri.parse(origin+path) && (path=="index.html" || path in scripts)) {
                    return WebResourceResponse(if(path=="index.html") "text/html" else "text/javascript",
                        "utf-8",context.assets.open("studio/$path"))
                }
                return WebResourceResponse("text/plain","utf-8",ByteArrayInputStream(byteArrayOf()))
            }
            override fun onReceivedError(view:WebView,request:WebResourceRequest,error:WebResourceError) {
                if(!closed && request.isForMainFrame) {
                    ready=false
                    report("3D was unable to load. The map is still available.")
                }
            }
            override fun onPageFinished(view:WebView,url:String) {
                if(!closed && url==origin+"index.html") { ready=true; pump() }
            }
            override fun onRenderProcessGone(view:WebView,detail:RenderProcessGoneDetail):Boolean {
                ready=false
                report("3D closed. The match is still available on the map.")
                return true
            }
        }
        loadUrl(origin+"index.html")
    }

    fun frame(payload:String?, state:String, fps:Int) {
        data=payload
        newest=state
        interval=1000L/fps
        pump()
    }
    // Coalesce updates if Android delivers more ticks than the GPU can display.
    // Old chapter callbacks must never publish readiness for a different scene.
    private fun pump() {
        val payload=data ?: return
        if(closed || !ready || scheduled || sending || newest.isEmpty()) return
        val init=loaded!==payload
        if(!init && drawn==newest)return
        val now=SystemClock.uptimeMillis()
        if(now<nextDraw) {
            scheduled=true
            postDelayed({ scheduled=false; pump() },nextDraw-now)
            return
        }
        nextDraw=now+interval
        sending=true
        val request=newest
        val script=if(init) "loadGame($payload);$request" else request
        evaluateJavascript(script) { result ->
            sending=false
            if(!closed) {
                if(result!="true") {
                    ready=false
                    report("3D needs WebGL. Use the map or update Android System WebView.")
                }else{
                    drawn=request
                    loaded=payload
                    if(init && data===payload)report(null)
                    pump()
                }
            }
        }
    }
    fun release() {
        closed=true
        report={}
        data=null
        loaded=null
        destroy()
    }
}

@Composable
internal fun StudioSurface(scene:Scene,players:List<Player>,t:Float,mode:String,id:Int,vision:Int,
                           zoom:Float,pan:StudioPan,rotation:Int,quality:Int,fps:Int,size:Float,font:Float,fx:Float,
                           names:Boolean,characters:Boolean,sight:Boolean,rim:Boolean,alternate:Boolean,detailed:Boolean,
                           report:(String?)->Unit) {
    val payload=key(scene.index) {
        produceState<String?>(null,scene.index) {
            value=withContext(Dispatchers.Default) { StudioFeed.scene(scene,players) }
        }.value
    }
    val request="seek($t,{mode:'$mode',id:$id,vision:$vision,zoom:$zoom,panX:${pan.x},panY:${pan.y},rotation:$rotation,"+
        "quality:$quality,size:$size,font:$font,fx:$fx,names:$names,characters:$characters,"+
        "sight:$sight,rim:$rim,alternate:$alternate,details:$detailed});true"
    AndroidView(factory={ StudioView(it) },modifier=Modifier.fillMaxSize().testTag("arena"),
        onRelease={ it.release() },update={
            it.report=report
            it.frame(payload,request,fps)
        })
}
