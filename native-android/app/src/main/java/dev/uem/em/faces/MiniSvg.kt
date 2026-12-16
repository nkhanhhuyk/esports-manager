package dev.uem.em.faces

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import kotlin.math.PI
import kotlin.math.tan

/**
 * A small SVG renderer for facesjs faces: `svg`, `g`, `path`, `circle`, `ellipse`, `rect`, `line`, `polyline`,
 * `polygon`, linear and radial gradients, presentation attributes and `style`, transforms, `opacity`,
 * `fill-opacity`/`stroke-opacity`, `fill-rule`, line caps and joins, `display:none` and `mix-blend-mode`. That covers
 * every facesjs part (checked by `FacesTest`); anything else is skipped rather than drawn wrong.
 */
object MiniSvg {
    class Node(val tag: String, val attrs: Map<String, String>) {
        val children = ArrayList<Node>()
        /** `style` declarations, which win over presentation attributes. */
        val style: Map<String, String> by lazy {
            attrs["style"]?.split(';')?.mapNotNull { d ->
                val k = d.substringBefore(':', "").trim()
                if (k.isEmpty()) null else k to d.substringAfter(':').trim().removeSuffix("!important").trim()
            }?.toMap() ?: emptyMap()
        }
        fun prop(name: String): String? = (style[name] ?: attrs[name])?.takeIf { it.isNotEmpty() && it != "inherit" }
    }

    // ------------------------------------------------------------------ parsing

    private val ATTR = Regex("([A-Za-z_:][\\w:.-]*)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")

    private fun unescape(s: String) = if ('&' !in s) s else
        s.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&#39;", "'").replace("&amp;", "&")

    /** The document's root element (the `svg`), or an empty `svg` when there is none. */
    fun parse(xml: String): Node {
        val root = Node("#document", emptyMap())
        val stack = ArrayList<Node>().apply { add(root) }
        var i = 0
        val n = xml.length
        while (i < n) {
            val lt = xml.indexOf('<', i)
            if (lt < 0) break
            if (xml.startsWith("<!--", lt)) { val e = xml.indexOf("-->", lt + 4); i = if (e < 0) n else e + 3; continue }
            if (xml.startsWith("<![CDATA[", lt)) { val e = xml.indexOf("]]>", lt); i = if (e < 0) n else e + 3; continue }
            if (lt + 1 < n && (xml[lt + 1] == '?' || xml[lt + 1] == '!')) { val e = xml.indexOf('>', lt); i = if (e < 0) n else e + 1; continue }
            // The closing '>' outside quotes.
            var j = lt + 1
            var q = 0.toChar()
            while (j < n) {
                val c = xml[j]
                if (q != 0.toChar()) { if (c == q) q = 0.toChar() } else if (c == '"' || c == '\'') q = c else if (c == '>') break
                j++
            }
            if (j >= n) break
            if (xml[lt + 1] == '/') { if (stack.size > 1) stack.removeAt(stack.size - 1); i = j + 1; continue }
            val selfClosing = xml[j - 1] == '/'
            val body = xml.substring(lt + 1, if (selfClosing) j - 1 else j)
            val name = body.takeWhile { !it.isWhitespace() }
            val attrs = HashMap<String, String>()
            for (m in ATTR.findAll(body, name.length)) attrs[m.groupValues[1]] = unescape(m.groups[3]?.value ?: m.groups[4]?.value ?: "")
            val node = Node(name, attrs)
            stack.last().children.add(node)
            if (!selfClosing) stack.add(node)
            i = j + 1
        }
        return root.children.firstOrNull { it.tag == "svg" } ?: Node("svg", emptyMap())
    }

    // ------------------------------------------------------------------ values

    private sealed class Pnt {
        object None : Pnt()
        class Col(val argb: Int) : Pnt()
        class Url(val id: String, val fallback: Pnt?) : Pnt()
    }

    private val NAMED = mapOf(
        "black" to 0xFF000000.toInt(), "white" to 0xFFFFFFFF.toInt(), "red" to 0xFFFF0000.toInt(), "green" to 0xFF008000.toInt(),
        "blue" to 0xFF0000FF.toInt(), "yellow" to 0xFFFFFF00.toInt(), "orange" to 0xFFFFA500.toInt(), "purple" to 0xFF800080.toInt(),
        "gray" to 0xFF808080.toInt(), "grey" to 0xFF808080.toInt(), "silver" to 0xFFC0C0C0.toInt(), "maroon" to 0xFF800000.toInt(),
        "navy" to 0xFF000080.toInt(), "teal" to 0xFF008080.toInt(), "olive" to 0xFF808000.toInt(), "lime" to 0xFF00FF00.toInt(),
        "aqua" to 0xFF00FFFF.toInt(), "cyan" to 0xFF00FFFF.toInt(), "fuchsia" to 0xFFFF00FF.toInt(), "magenta" to 0xFFFF00FF.toInt(),
        "pink" to 0xFFFFC0CB.toInt(), "brown" to 0xFFA52A2A.toInt(), "gold" to 0xFFFFD700.toInt(), "transparent" to 0,
        "darkgray" to 0xFFA9A9A9.toInt(), "darkgrey" to 0xFFA9A9A9.toInt(), "lightgray" to 0xFFD3D3D3.toInt(), "lightgrey" to 0xFFD3D3D3.toInt(),
        "darkblue" to 0xFF00008B.toInt(), "darkred" to 0xFF8B0000.toInt(), "darkgreen" to 0xFF006400.toInt(), "crimson" to 0xFFDC143C.toInt(),
    )

    private fun unit(s: String): Double? {
        val t = s.trim()
        return if (t.endsWith("%")) t.dropLast(1).trim().toDoubleOrNull()?.div(100) else t.toDoubleOrNull()
    }

    private fun channel(s: String): Int? {
        val t = s.trim()
        val v = if (t.endsWith("%")) t.dropLast(1).toDoubleOrNull()?.times(2.55) else t.toDoubleOrNull()
        return v?.let { Math.round(it).toInt().coerceIn(0, 255) }
    }

    private fun hsl(h: Double, s: Double, l: Double): Int {
        fun f(n: Double): Int {
            val k = (n + h / 30) % 12
            val a = s * minOf(l, 1 - l)
            return Math.round(255 * (l - a * maxOf(-1.0, minOf(k - 3, 9 - k, 1.0)))).toInt().coerceIn(0, 255)
        }
        return (f(0.0) shl 16) or (f(8.0) shl 8) or f(4.0)
    }

    /** A CSS colour as ARGB, or null if it is not one (an invalid value is ignored, as in browsers). */
    fun color(v: String): Int? {
        val s = v.trim()
        if (s.startsWith("#")) {
            val h = s.substring(1)
            if (h.any { Character.digit(it, 16) < 0 }) return null
            fun d(c: Char) = Character.digit(c, 16)
            return when (h.length) {
                3 -> (0xFF shl 24) or ((d(h[0]) * 17) shl 16) or ((d(h[1]) * 17) shl 8) or (d(h[2]) * 17)
                4 -> ((d(h[3]) * 17) shl 24) or ((d(h[0]) * 17) shl 16) or ((d(h[1]) * 17) shl 8) or (d(h[2]) * 17)
                6 -> (0xFF shl 24) or h.toInt(16)
                8 -> (h.substring(6).toInt(16) shl 24) or h.substring(0, 6).toInt(16)
                else -> null
            }
        }
        val low = s.lowercase()
        NAMED[low]?.let { return it }
        if (low == "currentcolor") return 0xFF000000.toInt()
        val open = low.indexOf('(')
        if (open > 0 && low.endsWith(")")) {
            val fn = low.substring(0, open).trim()
            val args = low.substring(open + 1, low.length - 1).replace("/", " ").split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
            val alpha = args.getOrNull(3)?.let { unit(it) }?.coerceIn(0.0, 1.0) ?: 1.0
            val a = Math.round(alpha * 255).toInt() shl 24
            when (fn) {
                "rgb", "rgba" -> {
                    if (args.size < 3) return null
                    val r = channel(args[0]) ?: return null; val g = channel(args[1]) ?: return null; val b = channel(args[2]) ?: return null
                    return a or (r shl 16) or (g shl 8) or b
                }
                "hsl", "hsla" -> {
                    if (args.size < 3) return null
                    val h = args[0].removeSuffix("deg").toDoubleOrNull() ?: return null
                    val sat = unit(args[1]) ?: return null; val l = unit(args[2]) ?: return null
                    return a or hsl(((h % 360) + 360) % 360, sat.coerceIn(0.0, 1.0), l.coerceIn(0.0, 1.0))
                }
            }
        }
        return null
    }

    private fun paintValue(v: String): Pnt? {
        val s = v.trim()
        if (s == "none") return Pnt.None
        if (s.startsWith("url(")) {
            val close = s.indexOf(')')
            if (close < 0) return null
            val id = s.substring(4, close).trim().trim('"', '\'').removePrefix("#")
            val rest = s.substring(close + 1).trim()
            return Pnt.Url(id, if (rest.isEmpty()) null else paintValue(rest))
        }
        return color(s)?.let { Pnt.Col(it) }
    }

    private fun opacity(v: String?): Float? = v?.let { unit(it) }?.toFloat()?.coerceIn(0f, 1f)

    /** An SVG transform list as a matrix (later transforms apply first, as in SVG). */
    fun transform(v: String?): Matrix? {
        if (v.isNullOrBlank()) return null
        val m = Matrix()
        val num = Regex("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?")
        for (t in Regex("(\\w+)\\s*\\(([^)]*)\\)").findAll(v)) {
            val a = num.findAll(t.groupValues[2]).map { it.value.toFloat() }.toList()
            val step = Matrix()
            when (t.groupValues[1]) {
                "matrix" -> if (a.size == 6) step.setValues(floatArrayOf(a[0], a[2], a[4], a[1], a[3], a[5], 0f, 0f, 1f)) else continue
                "translate" -> step.setTranslate(a.getOrElse(0) { 0f }, a.getOrElse(1) { 0f })
                "scale" -> { val sx = a.getOrElse(0) { 1f }; step.setScale(sx, a.getOrElse(1) { sx }) }
                "rotate" -> step.setRotate(a.getOrElse(0) { 0f }, a.getOrElse(1) { 0f }, a.getOrElse(2) { 0f })
                "skewX" -> step.setSkew(tan(a.getOrElse(0) { 0f } * PI / 180).toFloat(), 0f)
                "skewY" -> step.setSkew(0f, tan(a.getOrElse(0) { 0f } * PI / 180).toFloat())
                else -> continue
            }
            m.preConcat(step)
        }
        return m
    }

    // ------------------------------------------------------------------ drawing

    /** Inherited properties. */
    private class St(
        var fill: Pnt = Pnt.Col(0xFF000000.toInt()),
        var fillOpacity: Float = 1f,
        var evenOdd: Boolean = false,
        var stroke: Pnt = Pnt.None,
        var strokeOpacity: Float = 1f,
        var strokeWidth: Float = 1f,
        var cap: Paint.Cap = Paint.Cap.BUTT,
        var join: Paint.Join = Paint.Join.MITER,
        var miter: Float = 4f,
    ) {
        fun copy() = St(fill, fillOpacity, evenOdd, stroke, strokeOpacity, strokeWidth, cap, join, miter)
    }

    private fun St.apply(n: Node) {
        n.prop("fill")?.let { paintValue(it) }?.let { fill = it }
        opacity(n.prop("fill-opacity"))?.let { fillOpacity = it }
        n.prop("fill-rule")?.let { evenOdd = it.trim() == "evenodd" }
        n.prop("stroke")?.let { paintValue(it) }?.let { stroke = it }
        opacity(n.prop("stroke-opacity"))?.let { strokeOpacity = it }
        n.prop("stroke-width")?.let { unit(it.removeSuffix("px")) }?.let { if (it >= 0) strokeWidth = it.toFloat() }
        when (n.prop("stroke-linecap")?.trim()) { "round" -> cap = Paint.Cap.ROUND; "square" -> cap = Paint.Cap.SQUARE; "butt" -> cap = Paint.Cap.BUTT }
        when (n.prop("stroke-linejoin")?.trim()) { "round" -> join = Paint.Join.ROUND; "bevel" -> join = Paint.Join.BEVEL; "miter", "miter-clip", "arcs" -> join = Paint.Join.MITER }
        n.prop("stroke-miterlimit")?.toFloatOrNull()?.let { if (it >= 1) miter = it }
    }

    private class Doc(val ids: Map<String, Node>)

    private fun collectIds(n: Node, out: HashMap<String, Node>) {
        n.attrs["id"]?.let { out.putIfAbsent(it, n) }
        for (c in n.children) collectIds(c, out)
    }

    /**
     * Draws [root] onto [canvas]: the part [view] of the SVG's user space (null: its viewBox, else 0 0 400 600) fitted
     * into [dst] (uniform scale, top-left aligned like facesjs's "xMinYMin meet", centred when [center]).
     */
    fun draw(root: Node, canvas: Canvas, dst: RectF, view: RectF? = null, center: Boolean = false) {
        val vb = view ?: root.attrs["viewBox"]?.split(' ', ',')?.mapNotNull { it.trim().toFloatOrNull() }?.takeIf { it.size == 4 }
            ?.let { RectF(it[0], it[1], it[0] + it[2], it[1] + it[3]) } ?: RectF(0f, 0f, 400f, 600f)
        if (vb.width() <= 0 || vb.height() <= 0) return
        val s = minOf(dst.width() / vb.width(), dst.height() / vb.height())
        val ox = if (center) (dst.width() - vb.width() * s) / 2 else 0f
        val oy = if (center) (dst.height() - vb.height() * s) / 2 else 0f
        val ids = HashMap<String, Node>()
        collectIds(root, ids)
        val save = canvas.save()
        canvas.clipRect(dst)
        canvas.translate(dst.left + ox, dst.top + oy)
        canvas.scale(s, s)
        canvas.translate(-vb.left, -vb.top)
        val doc = Doc(ids)
        val st = St()
        for (c in root.children) drawNode(c, canvas, st, doc)
        canvas.restoreToCount(save)
    }

    private val SKIP = setOf("defs", "linearGradient", "radialGradient", "stop", "style", "title", "desc", "metadata", "clipPath", "mask", "pattern", "symbol", "marker", "filter", "script")

    private fun drawNode(n: Node, canvas: Canvas, parent: St, doc: Doc) {
        if (n.tag in SKIP) return
        if (n.prop("display")?.trim() == "none") return
        val shape = n.tag in setOf("path", "circle", "ellipse", "rect", "line", "polyline", "polygon")
        if (!shape && n.tag != "g" && n.tag != "svg" && n.tag != "a" && n.tag != "switch") return
        val st = parent.copy().also { it.apply(n) }
        val alpha = opacity(n.prop("opacity")) ?: 1f
        if (alpha <= 0f) return
        val blend = n.prop("mix-blend-mode")?.trim()?.takeIf { it != "normal" }
        val save = canvas.save()
        transform(n.attrs["transform"])?.let { canvas.concat(it) }
        if (alpha < 1f || blend != null) {
            val lp = Paint()
            lp.alpha = Math.round(alpha * 255)
            if (blend != null) setBlend(lp, blend)
            canvas.saveLayer(null, lp)
        }
        if (shape) drawShape(n, canvas, st, doc) else for (c in n.children) drawNode(c, canvas, st, doc)
        canvas.restoreToCount(save)
    }

    private fun setBlend(p: Paint, mode: String) {
        if (Build.VERSION.SDK_INT >= 29) {
            val b = when (mode) {
                "multiply" -> BlendMode.MULTIPLY; "screen" -> BlendMode.SCREEN; "overlay" -> BlendMode.OVERLAY
                "darken" -> BlendMode.DARKEN; "lighten" -> BlendMode.LIGHTEN; "color-dodge" -> BlendMode.COLOR_DODGE
                "color-burn" -> BlendMode.COLOR_BURN; "hard-light" -> BlendMode.HARD_LIGHT; "soft-light" -> BlendMode.SOFT_LIGHT
                "difference" -> BlendMode.DIFFERENCE; "exclusion" -> BlendMode.EXCLUSION; "hue" -> BlendMode.HUE
                "saturation" -> BlendMode.SATURATION; "color" -> BlendMode.COLOR; "luminosity" -> BlendMode.LUMINOSITY
                else -> null
            }
            if (b != null) p.blendMode = b
        } else {
            val m = when (mode) {
                "multiply" -> PorterDuff.Mode.MULTIPLY; "screen" -> PorterDuff.Mode.SCREEN; "overlay" -> PorterDuff.Mode.OVERLAY
                "darken" -> PorterDuff.Mode.DARKEN; "lighten" -> PorterDuff.Mode.LIGHTEN; else -> null
            }
            if (m != null) p.xfermode = PorterDuffXfermode(m)
        }
    }

    private fun f(n: Node, k: String): Float = n.attrs[k]?.trim()?.removeSuffix("px")?.toFloatOrNull() ?: 0f

    private fun shapePath(n: Node): Path? {
        val p = Path()
        when (n.tag) {
            "path" -> {
                val d = n.attrs["d"] ?: return null
                PathData.parse(d, object : PathSink {
                    override fun moveTo(x: Double, y: Double) = p.moveTo(x.toFloat(), y.toFloat())
                    override fun lineTo(x: Double, y: Double) = p.lineTo(x.toFloat(), y.toFloat())
                    override fun cubicTo(x1: Double, y1: Double, x2: Double, y2: Double, x: Double, y: Double) =
                        p.cubicTo(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), x.toFloat(), y.toFloat())
                    override fun quadTo(x1: Double, y1: Double, x: Double, y: Double) = p.quadTo(x1.toFloat(), y1.toFloat(), x.toFloat(), y.toFloat())
                    override fun close() = p.close()
                })
            }
            "circle" -> { val r = f(n, "r"); if (r <= 0) return null; p.addCircle(f(n, "cx"), f(n, "cy"), r, Path.Direction.CW) }
            "ellipse" -> {
                val rx = f(n, "rx"); val ry = f(n, "ry")
                if (rx <= 0 || ry <= 0) return null
                p.addOval(RectF(f(n, "cx") - rx, f(n, "cy") - ry, f(n, "cx") + rx, f(n, "cy") + ry), Path.Direction.CW)
            }
            "rect" -> {
                val w = f(n, "width"); val h = f(n, "height")
                if (w <= 0 || h <= 0) return null
                val r = RectF(f(n, "x"), f(n, "y"), f(n, "x") + w, f(n, "y") + h)
                val rx = n.attrs["rx"]?.toFloatOrNull(); val ry = n.attrs["ry"]?.toFloatOrNull()
                if (rx != null || ry != null) p.addRoundRect(r, (rx ?: ry!!).coerceAtMost(w / 2), (ry ?: rx!!).coerceAtMost(h / 2), Path.Direction.CW)
                else p.addRect(r, Path.Direction.CW)
            }
            "line" -> { p.moveTo(f(n, "x1"), f(n, "y1")); p.lineTo(f(n, "x2"), f(n, "y2")) }
            "polyline", "polygon" -> {
                val pts = n.attrs["points"]?.split(' ', ',', '\n', '\t')?.mapNotNull { it.trim().toFloatOrNull() } ?: return null
                if (pts.size < 4) return null
                p.moveTo(pts[0], pts[1])
                var i = 2
                while (i + 1 < pts.size) { p.lineTo(pts[i], pts[i + 1]); i += 2 }
                if (n.tag == "polygon") p.close()
            }
            else -> return null
        }
        return p
    }

    private fun drawShape(n: Node, canvas: Canvas, st: St, doc: Doc) {
        val path = shapePath(n) ?: return
        path.fillType = if (st.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
        if (n.tag != "line" && n.tag != "polyline") paintFor(st.fill, st.fillOpacity, path, doc)?.let { p ->
            p.style = Paint.Style.FILL
            canvas.drawPath(path, p)
        }
        if (st.strokeWidth > 0f) paintFor(st.stroke, st.strokeOpacity, path, doc)?.let { p ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = st.strokeWidth
            p.strokeCap = st.cap
            p.strokeJoin = st.join
            p.strokeMiter = st.miter
            canvas.drawPath(path, p)
        }
    }

    private fun paintFor(v: Pnt, opacity: Float, path: Path, doc: Doc): Paint? {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (v) {
            is Pnt.None -> return null
            is Pnt.Col -> {
                val a = ((v.argb ushr 24) * opacity).let { Math.round(it) }
                if (a <= 0) return null
                p.color = (v.argb and 0xFFFFFF) or (a shl 24)
            }
            is Pnt.Url -> {
                val g = doc.ids[v.id]
                val shader = g?.let { gradient(it, path, doc) }
                if (shader == null) return v.fallback?.let { paintFor(it, opacity, path, doc) }
                if (shader is Int) { p.color = shader; p.alpha = Math.round((shader ushr 24) * opacity) }
                else { p.shader = shader as Shader; p.alpha = Math.round(opacity * 255) }
            }
        }
        return p
    }

    /** A gradient's stops, following `href` to the gradient they come from. */
    private fun stops(g: Node, doc: Doc, depth: Int = 0): List<Node> {
        val own = g.children.filter { it.tag == "stop" }
        if (own.isNotEmpty() || depth > 4) return own
        val ref = (g.attrs["href"] ?: g.attrs["xlink:href"])?.removePrefix("#") ?: return own
        return doc.ids[ref]?.let { stops(it, doc, depth + 1) } ?: own
    }

    /** A shader for a gradient, a plain colour (as an Int) when it has a single stop, or null. */
    private fun gradient(g: Node, path: Path, doc: Doc): Any? {
        if (g.tag != "linearGradient" && g.tag != "radialGradient") return null
        val stopNodes = stops(g, doc)
        if (stopNodes.isEmpty()) return null
        var last = 0f
        val offsets = FloatArray(stopNodes.size)
        val colors = IntArray(stopNodes.size)
        for ((i, s) in stopNodes.withIndex()) {
            val o = (s.prop("offset")?.let { unit(it) }?.toFloat() ?: 0f).coerceIn(0f, 1f).coerceAtLeast(last)
            last = o
            offsets[i] = o
            val c = s.prop("stop-color")?.let { color(it) } ?: 0xFF000000.toInt()
            val a = opacity(s.prop("stop-opacity")) ?: 1f
            colors[i] = (c and 0xFFFFFF) or (Math.round((c ushr 24) * a) shl 24)
        }
        if (stopNodes.size == 1) return colors[0]
        val bbox = g.attrs["gradientUnits"] != "userSpaceOnUse"
        val b = RectF().also { path.computeBounds(it, true) }
        fun coord(k: String, def: String, horizontal: Boolean): Float {
            val raw = g.attrs[k] ?: def
            val v = unit(raw)?.toFloat() ?: 0f
            return if (bbox) (if (horizontal) b.left + v * b.width() else b.top + v * b.height())
            else if (raw.trim().endsWith("%")) v * (if (horizontal) 400f else 600f) else v
        }
        val shader: Shader = if (g.tag == "linearGradient") {
            LinearGradient(coord("x1", "0%", true), coord("y1", "0%", false), coord("x2", "100%", true), coord("y2", "0%", false), colors, offsets, Shader.TileMode.CLAMP)
        } else {
            val r = (g.attrs["r"] ?: "50%").let { unit(it)?.toFloat() ?: 0.5f }.let { if (bbox) it * maxOf(b.width(), b.height()) else it }
            if (r <= 0f) return colors.last()
            RadialGradient(coord("cx", "50%", true), coord("cy", "50%", false), r, colors, offsets, Shader.TileMode.CLAMP)
        }
        transform(g.attrs["gradientTransform"])?.let { shader.setLocalMatrix(it) }
        return shader
    }
}
