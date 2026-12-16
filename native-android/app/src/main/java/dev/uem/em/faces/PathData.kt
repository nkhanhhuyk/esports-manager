package dev.uem.em.faces

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Where parsed path segments go (an Android Path in the app, a list in tests). */
interface PathSink {
    fun moveTo(x: Double, y: Double)
    fun lineTo(x: Double, y: Double)
    fun cubicTo(x1: Double, y1: Double, x2: Double, y2: Double, x: Double, y: Double)
    fun quadTo(x1: Double, y1: Double, x: Double, y: Double)
    fun close()
}

/**
 * SVG path data (the `d` attribute) per SVG 1.1 §8.3: every command, implicit repeats, numbers written without
 * separators ("1.5.5", "-.5", "1e-3") and packed arc flags ("a1 1 0 011 1"). Arcs become cubic Béziers.
 * Parsing stops at the first error and keeps what came before, as browsers do.
 */
object PathData {
    fun parse(d: String, sink: PathSink) {
        val p = Reader(d)
        var cx = 0.0; var cy = 0.0          // current point
        var sx = 0.0; var sy = 0.0          // start of the subpath
        var lcx = 0.0; var lcy = 0.0        // last control point (for S/T)
        var prev = ' '
        var cmd = ' '
        while (true) {
            p.skipSeparators()
            if (p.end()) return
            val c = p.peek()
            if (c.isLetter()) { cmd = c; p.i++ } else if (cmd == ' ') return
            else if (cmd == 'M') cmd = 'L' else if (cmd == 'm') cmd = 'l'
            else if (cmd == 'Z' || cmd == 'z') return
            val rel = cmd.isLowerCase()
            val ox = if (rel) cx else 0.0
            val oy = if (rel) cy else 0.0
            when (cmd.uppercaseChar()) {
                'M' -> {
                    val x = p.num() ?: return; val y = p.num() ?: return
                    cx = ox + x; cy = oy + y; sx = cx; sy = cy
                    sink.moveTo(cx, cy)
                }
                'L' -> {
                    val x = p.num() ?: return; val y = p.num() ?: return
                    cx = ox + x; cy = oy + y; sink.lineTo(cx, cy)
                }
                'H' -> { val x = p.num() ?: return; cx = ox + x; sink.lineTo(cx, cy) }
                'V' -> { val y = p.num() ?: return; cy = oy + y; sink.lineTo(cx, cy) }
                'C' -> {
                    val x1 = p.num() ?: return; val y1 = p.num() ?: return
                    val x2 = p.num() ?: return; val y2 = p.num() ?: return
                    val x = p.num() ?: return; val y = p.num() ?: return
                    sink.cubicTo(ox + x1, oy + y1, ox + x2, oy + y2, ox + x, oy + y)
                    lcx = ox + x2; lcy = oy + y2; cx = ox + x; cy = oy + y
                }
                'S' -> {
                    val x2 = p.num() ?: return; val y2 = p.num() ?: return
                    val x = p.num() ?: return; val y = p.num() ?: return
                    val smooth = prev.uppercaseChar() == 'C' || prev.uppercaseChar() == 'S'
                    val x1 = if (smooth) 2 * cx - lcx else cx
                    val y1 = if (smooth) 2 * cy - lcy else cy
                    sink.cubicTo(x1, y1, ox + x2, oy + y2, ox + x, oy + y)
                    lcx = ox + x2; lcy = oy + y2; cx = ox + x; cy = oy + y
                }
                'Q' -> {
                    val x1 = p.num() ?: return; val y1 = p.num() ?: return
                    val x = p.num() ?: return; val y = p.num() ?: return
                    sink.quadTo(ox + x1, oy + y1, ox + x, oy + y)
                    lcx = ox + x1; lcy = oy + y1; cx = ox + x; cy = oy + y
                }
                'T' -> {
                    val x = p.num() ?: return; val y = p.num() ?: return
                    val smooth = prev.uppercaseChar() == 'Q' || prev.uppercaseChar() == 'T'
                    val x1 = if (smooth) 2 * cx - lcx else cx
                    val y1 = if (smooth) 2 * cy - lcy else cy
                    sink.quadTo(x1, y1, ox + x, oy + y)
                    lcx = x1; lcy = y1; cx = ox + x; cy = oy + y
                }
                'A' -> {
                    val rx = p.num() ?: return; val ry = p.num() ?: return; val rot = p.num() ?: return
                    val large = p.flag() ?: return; val sweep = p.flag() ?: return
                    val x = p.num() ?: return; val y = p.num() ?: return
                    arc(sink, cx, cy, rx, ry, rot, large, sweep, ox + x, oy + y)
                    cx = ox + x; cy = oy + y
                }
                'Z' -> { sink.close(); cx = sx; cy = sy }
                else -> return
            }
            prev = cmd
        }
    }

    private class Reader(val s: String) {
        var i = 0
        fun end() = i >= s.length
        fun peek() = s[i]
        fun skipSeparators() { while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++ }

        fun num(): Double? {
            skipSeparators()
            val start = i
            if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
            var digits = false
            while (i < s.length && s[i].isDigit()) { i++; digits = true }
            if (i < s.length && s[i] == '.') { i++; while (i < s.length && s[i].isDigit()) { i++; digits = true } }
            if (!digits) { i = start; return null }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                val e = i
                i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                if (i < s.length && s[i].isDigit()) { while (i < s.length && s[i].isDigit()) i++ } else i = e
            }
            return s.substring(start, i).toDoubleOrNull()
        }

        fun flag(): Boolean? {
            skipSeparators()
            if (i >= s.length) return null
            return when (s[i]) { '0' -> { i++; false }; '1' -> { i++; true }; else -> null }
        }
    }

    /** An elliptical arc as cubic Béziers (SVG 1.1 implementation notes F.6.5–F.6.6). */
    fun arc(sink: PathSink, x0: Double, y0: Double, rx0: Double, ry0: Double, angle: Double, large: Boolean, sweep: Boolean, x: Double, y: Double) {
        if (x0 == x && y0 == y) return
        var rx = abs(rx0); var ry = abs(ry0)
        if (rx == 0.0 || ry == 0.0) { sink.lineTo(x, y); return }
        val phi = Math.toRadians(angle % 360.0)
        val cosP = cos(phi); val sinP = sin(phi)
        val dx2 = (x0 - x) / 2; val dy2 = (y0 - y) / 2
        val x1p = cosP * dx2 + sinP * dy2
        val y1p = -sinP * dx2 + cosP * dy2
        val lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
        if (lambda > 1) { val k = sqrt(lambda); rx *= k; ry *= k }
        val num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
        val den = rx * rx * y1p * y1p + ry * ry * x1p * x1p
        val coef = (if (large == sweep) -1 else 1) * sqrt((num / den).coerceAtLeast(0.0))
        val cxp = coef * rx * y1p / ry
        val cyp = coef * -ry * x1p / rx
        val ccx = cosP * cxp - sinP * cyp + (x0 + x) / 2
        val ccy = sinP * cxp + cosP * cyp + (y0 + y) / 2
        fun ang(ux: Double, uy: Double, vx: Double, vy: Double) = atan2(ux * vy - uy * vx, ux * vx + uy * vy)
        val ux = (x1p - cxp) / rx; val uy = (y1p - cyp) / ry
        val vx = (-x1p - cxp) / rx; val vy = (-y1p - cyp) / ry
        val theta1 = ang(1.0, 0.0, ux, uy)
        var delta = ang(ux, uy, vx, vy)
        if (!sweep && delta > 0) delta -= 2 * Math.PI else if (sweep && delta < 0) delta += 2 * Math.PI
        val n = ceil(abs(delta) / (Math.PI / 2) - 1e-9).toInt().coerceAtLeast(1)
        val step = delta / n
        val t = 4.0 / 3.0 * tan(step / 4)
        fun px(th: Double) = ccx + rx * cos(th) * cosP - ry * sin(th) * sinP
        fun py(th: Double) = ccy + rx * cos(th) * sinP + ry * sin(th) * cosP
        fun dx(th: Double) = -rx * sin(th) * cosP - ry * cos(th) * sinP
        fun dy(th: Double) = -rx * sin(th) * sinP + ry * cos(th) * cosP
        var th = theta1
        for (k in 0 until n) {
            val th2 = th + step
            val ex = if (k == n - 1) x else px(th2)
            val ey = if (k == n - 1) y else py(th2)
            sink.cubicTo(px(th) + t * dx(th), py(th) + t * dy(th), px(th2) - t * dx(th2), py(th2) - t * dy(th2), ex, ey)
            th = th2
        }
    }
}
