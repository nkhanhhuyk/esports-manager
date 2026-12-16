package dev.uem.em.faces

/**
 * facesjs's `display()` (src/display.ts) without a browser: places every part of a [FaceConfig] and returns the face
 * as an SVG string (viewBox 0 0 400 600), with the same transforms facesjs gives each part. The bounding boxes facesjs
 * asks the browser for are precomputed in [FaceParts].
 */
object FaceSvg {
    private class Info(val name: String, val positions: List<DoubleArray?>, val scaleFatness: Boolean = false)

    private fun at(x: Double, y: Double) = doubleArrayOf(x, y)

    private val INFOS = listOf(
        Info("hairBg", listOf(null), true),
        Info("body", listOf(null)),
        Info("jersey", listOf(null)),
        Info("ear", listOf(at(55.0, 325.0), at(345.0, 325.0)), true),
        Info("head", listOf(null), true),
        Info("eyeLine", listOf(null)),
        Info("smileLine", listOf(at(150.0, 435.0), at(250.0, 435.0))),
        Info("miscLine", listOf(null)),
        Info("facialHair", listOf(null), true),
        Info("eye", listOf(at(140.0, 310.0), at(260.0, 310.0))),
        Info("eyebrow", listOf(at(140.0, 270.0), at(260.0, 270.0))),
        Info("mouth", listOf(at(200.0, 440.0))),
        Info("nose", listOf(at(200.0, 370.0))),
        Info("hair", listOf(null), true),
        Info("glasses", listOf(null), true),
        Info("accessories", listOf(null), true),
    )

    /** facesjs's `colorRegex`: colours go into the SVG, so anything else is replaced. */
    private val COLOR = Regex("^[#a-zA-Z0-9(),.%/ +-]+$")
    fun validColor(c: String?) = c != null && COLOR.matches(c)

    private val HATS = setOf("hat", "hat2", "hat3", "santa-hat")
    private val UNDER_HAT_SHORT = setOf(
        "afro", "afro2", "curly", "curly2", "curly3", "faux-hawk", "hair", "high", "juice", "messy-short", "messy",
        "middle-part", "parted", "shaggy1", "shaggy2", "short3", "spike", "spike2", "spike3", "spike4",
    )
    private val UNDER_HAT_FADE = setOf("blowoutFade", "curlyFade1", "curlyFade2", "dreads", "fauxhawk-fade", "tall-fade")
    private val STROKE_WIDTH = Regex("stroke-width=\"([^\"]*)\"")
    private val LEADING_NUMBER = Regex("^\\s*[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?")

    /** A part's box as the browser's getBBox() gives it (x, y, width, height); an empty part has an empty box. */
    private class Box(b: DoubleArray?) {
        val x = b?.get(0) ?: 0.0
        val y = b?.get(1) ?: 0.0
        val w = if (b == null) 0.0 else b[2] - b[0]
        val h = if (b == null) 0.0 else b[3] - b[1]
        val cx get() = x + w / 2
        val cy get() = y + h / 2
    }

    /** One placed part: the transform facesjs builds and how much the stroke widths shrink. */
    private class Placed(val box: Box) {
        val transforms = ArrayList<String>()
        val strokeDivisors = ArrayList<Double>()

        fun translate(x: Double, y: Double, xAlign: String = "center", yAlign: String = "center") {
            val cx = when (xAlign) { "left" -> box.x; "right" -> box.x + box.w; else -> box.x + box.w / 2 }
            val cy = when (yAlign) { "top" -> box.y; "bottom" -> box.y + box.h; else -> box.y + box.h / 2 }
            transforms += "translate(${jsNum(x - cx)} ${jsNum(y - cy)})"
        }

        fun rotate(angle: Double) {
            transforms += "rotate(${jsNum(angle)} ${jsNum(box.cx)} ${jsNum(box.cy)})"
        }

        fun scale(x: Double, y: Double) {
            val tx = (box.cx * (1 - x)) / x
            val ty = (box.cy * (1 - y)) / y
            transforms += "scale(${jsNum(x)} ${jsNum(y)}) translate(${jsNum(tx)} ${jsNum(ty)})"
            if (kotlin.math.abs(x) != 1.0 || kotlin.math.abs(y) != 1.0) strokeDivisors += (kotlin.math.abs(x) + kotlin.math.abs(y)) / 2
        }
    }

    private fun fatScale(fatness: Double) = 0.8 + 0.2 * fatness

    /**
     * The face as an SVG string. [browserStrokes]: shrink the parts' `stroke-width` attributes when a part is scaled, as
     * facesjs does in a browser (the editor); facesjs's own server-side `faceToSvgString` leaves them, and so does
     * false here.
     */
    fun compose(source: FaceConfig, browserStrokes: Boolean = true): String {
        val face = source.copy()
        // facesjs's safeColor(): colours that could break the SVG are replaced by its defaults.
        val body = face["body"]
        if (body != null && !validColor(body.color)) body.color = FaceGen.WHITE_SKIN
        face["hair"]?.let { if (!validColor(it.color)) it.color = FaceGen.WHITE_HAIR }
        face["head"]?.let { if (!validColor(it.shave)) it.shave = "rgba(0,0,0,0)" }
        face.teamColors = FaceConfig.DEFAULT_COLORS.mapIndexed { i, d -> face.teamColors.getOrNull(i)?.takeIf { validColor(it) } ?: d }

        val sb = StringBuilder(16_000)
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" version=\"1.2\" baseProfile=\"tiny\" width=\"100%\" height=\"100%\" ")
            .append("viewBox=\"0 0 400 600\" preserveAspectRatio=\"xMinYMin meet\">\n")
        for (info in INFOS) drawFeature(sb, face, info, browserStrokes)
        sb.append("</svg>")
        return sb.toString()
    }

    private fun drawFeature(sb: StringBuilder, face: FaceConfig, info: Info, browserStrokes: Boolean) {
        val feature = face[info.name] ?: return
        if (!FaceParts.has(info.name)) return
        if (info.name == "hair" && face["accessories"]?.id in HATS) {
            feature.id = when (feature.id) {
                in UNDER_HAT_SHORT -> "short"
                in UNDER_HAT_FADE -> "short-fade"
                else -> return
            }
        }
        val part = FaceParts.part(info.name, feature.id) ?: return
        var svg = part.svg
        val shave = feature.shave
        if (!shave.isNullOrEmpty()) svg = svg.replace("\$[faceShave]", shave).replace("\$[headShave]", shave)
        svg = svg.replace("\$[skinColor]", face["body"]?.color ?: "undefined")
            .replace("\$[hairColor]", face["hair"]?.color ?: "undefined")
            .replace("\$[primary]", face.teamColors[0])
            .replace("\$[secondary]", face.teamColors[1])
            .replace("\$[accent]", face.teamColors[2])
        val bodySize = face["body"]?.size ?: 1.0

        var last: Placed? = null
        var lastSvg = svg
        for (i in info.positions.indices) {
            val placed = Placed(Box(part.bbox))
            val position = info.positions[i]
            if (position != null) {
                // The Pinocchio noses stick out to one side instead of being centred.
                val xAlign = if (feature.id == "nose4" || feature.id == "pinocchio") (if (feature.flip == true) "right" else "left") else "center"
                placed.translate(position[0], position[1], xAlign)
            }
            feature.angle?.let { placed.rotate((if (i == 0) 1 else -1) * it) }
            val scale = feature.size ?: 1.0
            if (info.name == "body" || info.name == "jersey") placed.scale(bodySize, 1.0)
            else if (feature.flip == true || i == 1) placed.scale(-scale, scale)
            else if (scale != 1.0) placed.scale(scale, scale)
            if (info.scaleFatness && info.positions[0] != null) {
                // Relative to the edge of the head: 47 px each side at fatness 1, 78 px at fatness 0.
                placed.translate((78 - 47) * (1 - face.fatness), 0.0, "left", "top")
            }
            if (last != null) emit(sb, last, lastSvg, browserStrokes)
            last = placed
            lastSvg = svg
        }
        if (info.scaleFatness && info.positions.size == 1 && info.positions[0] == null) last?.scale(fatScale(face.fatness), 1.0)
        last?.let { emit(sb, it, lastSvg, browserStrokes) }
    }

    private fun emit(sb: StringBuilder, placed: Placed, svg: String, browserStrokes: Boolean) {
        var body = svg
        if (browserStrokes && placed.strokeDivisors.isNotEmpty()) {
            body = STROKE_WIDTH.replace(svg) { m ->
                var v = LEADING_NUMBER.find(m.groupValues[1])?.value?.trim()?.toDoubleOrNull() ?: Double.NaN
                for (d in placed.strokeDivisors) v /= d
                "stroke-width=\"${jsNum(v)}\""
            }
        }
        if (placed.transforms.isEmpty()) sb.append("<g>\n") else sb.append("<g transform=\"").append(placed.transforms.joinToString(" ")).append("\">\n")
        sb.append(body).append("\n</g>\n")
    }
}
