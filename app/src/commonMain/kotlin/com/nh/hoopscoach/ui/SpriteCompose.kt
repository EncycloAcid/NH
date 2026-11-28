package com.nh.hoopscoach.ui

import com.nh.hoopscoach.ArgbBitmap
import com.nh.hoopscoach.game.Face
import com.nh.hoopscoach.game.Gear

/** Full-canvas source-over composition with jersey-specific number clearance, and a team-colored jersey for teams without art. */
object SpriteCompose {
    const val N = 512
    private val EMBEDDED_BAND_COLORS = setOf(0xFFAE1C24.toInt(), 0xFFCE3137.toInt(), 0xFF71121A.toInt(), 0xFF301217.toInt())

    fun lookLayers(look: PlayerLook, jerseyKey: String?, number: Int): List<String> {
        fun path(folder: String, file: String?) = file?.let { "character/$folder/$it.png" }
        return listOfNotNull(
            path("bodies", PlayerLook.skinTones.getOrElse(look.skinToneIndex) { "04_medium_brown" }),
            SpriteSheets.jerseyPath(jerseyKey),
            "character/numbers/${number.coerceIn(0, 99)}.png",
            path("beards", PlayerLook.beards.getOrNull(look.beardIndex)),
            path("mouths", PlayerLook.mouths.getOrNull(look.mouthIndex)),
            path("eyes", PlayerLook.eyes.getOrNull(look.eyeIndex)),
            path("hairstyles", PlayerLook.hairstyles.getOrNull(look.hairIndex)),
            path("headbands", PlayerLook.headbands.getOrNull(look.headbandIndex)),
            path("eyewear", PlayerLook.eyewear.getOrNull(look.eyewearIndex)),
        )
    }

    /**
     * One portrait. A team with jersey art ([jerseyKey]) wears it; any other team wears a jersey in its own
     * [primary] and [secondary] colors with [label] (its abbreviation) across the chest.
     */
    fun render(
        f: Face,
        primary: Int,
        secondary: Int,
        number: Int,
        gear: Gear = Gear(),
        jerseyKey: String? = null,
        label: String? = null,
    ): IntArray {
        val beard = SpriteSheets.beard(f.beard)
        val rawHair = if (f.hair == 1 && f.hairColor >= 4)
            SpriteSheets.bitmap("character/hairstyles/bleached_blonde_crop.png") else SpriteSheets.hair(f.hair)
        val headband = SpriteSheets.headband(if (f.hair == 7 && f.acc == 0) 3 else f.acc)
        val hair = if (f.hair == 7 && rawHair != null) occludeEmbeddedBand(rawHair, headband) else rawHair
        val body = SpriteSheets.body(f.skin)?.let { base ->
            SpriteSheets.derived("bodyface:${f.skin}:${f.shade}:${f.brows}") { browed(shaded(softenCheekHighlights(base), f.shade), f.brows) }
        }
        val art = SpriteSheets.jerseyArt(jerseyKey)
        // No art for this team: its own colors, not another school's jersey.
        val jersey = art?.let { SpriteSheets.bitmap(it) } ?: teamJersey(primary, secondary, label)
        val jerseyPath = if (art != null) art else if (jersey != null) SpriteSheets.TEAM_JERSEY else SpriteSheets.jerseyPath(null)
        val mouth = SpriteSheets.mouth(f.mouth)?.let { if (body != null) tintMouth(body, it) else it }
        return composite(listOfNotNull(
            body,
            if (f.hair == 0) SpriteSheets.baldCrown(f.skin)?.let { crown ->
                if (f.shade == 1) crown else SpriteSheets.derived("crown:${f.skin}:${f.shade}") { shaded(crown, f.shade) }
            } else null,
            jersey ?: SpriteSheets.bitmap(jerseyPath),
            SpriteSheets.chestNumber(number)?.let { positionNumber(it, jerseyPath) },
            beard,
            mouth,
            SpriteSheets.eyes(f.eyes)?.let { if (body != null) tintEyes(body, it) else it },
            hair,
            headband?.let { occludeHeadband(it, rawHair, body) },
            SpriteSheets.eyewear(f.acc),
        ), f.hairColor, setOfNotNull(beard, hair), setOfNotNull(hair), body?.let { skinTone(it) } ?: 0).let { shaped(it, f.head, f.build) }
    }

    // ---------- what makes one player not look like the next ----------

    /** The tone a shade lighter or deeper: [shade] 0 lighter, 1 as drawn, 2 deeper. Outlines stay as they are. */
    internal fun shaded(src: ArgbBitmap, shade: Int): ArgbBitmap {
        if (shade == 1) return src
        val px = IntArray(N * N)
        src.getPixels(px, 0, N, 0, 0, N, N)
        val k = if (shade == 0) 1.09f else 0.9f
        for (i in px.indices) {
            val c = px[i]
            if (c ushr 24 == 0) continue
            val r = (c ushr 16) and 255; val g = (c ushr 8) and 255; val b = c and 255
            if (r + g + b < 60) continue
            fun ch(v: Int, warm: Float) = (v * k * warm).toInt().coerceIn(0, 255)
            // Lighter leans a touch warmer, deeper a touch richer, so the shades read as skin and not as a filter.
            val warmR = if (shade == 0) 1.0f else 1.02f
            px[i] = (c and 0xFF000000.toInt()) or (ch(r, warmR) shl 16) or (ch(g, 1f) shl 8) or ch(b, if (shade == 0) 1.01f else 0.97f)
        }
        return ArgbBitmap.create(px, N, N)
    }

    /**
     * Brows over the ones drawn on the body: [brows] 0 as drawn, 1 thick (taller), 2 fierce (taller and
     * angled down toward the nose).
     */
    internal fun browed(src: ArgbBitmap, brows: Int): ArgbBitmap {
        if (brows == 0) return src
        val px = IntArray(N * N)
        src.getPixels(px, 0, N, 0, 0, N, N)
        val skin = skinTone(src)
        fun lum(c: Int) = ((c ushr 16) and 255) * 3 + ((c ushr 8) and 255) * 6 + (c and 255)
        val skinLum = lum(skin)
        if (skinLum == 0) return src
        val brow = mutableListOf<Pair<Int, Int>>()
        for (y in 112..134) for (x in 196..316) {
            if (x in 250..262) continue
            val c = px[y * N + x]
            if (c ushr 24 == 255 && lum(c) < skinLum * 0.55) brow.add(x to y)
        }
        if (brow.size < 12) return src
        // The brow color: the darkest of what's there, so a thick brow is the same hair as the thin one.
        val ink = brow.minBy { lum(px[it.second * N + it.first]) }.let { px[it.second * N + it.first] }
        val top = brow.groupBy { it.first }.mapValues { e -> e.value.minOf { it.second } }
        val bottom = brow.groupBy { it.first }.mapValues { e -> e.value.maxOf { it.second } }
        fun paint(x: Int, y: Int) { if (y in 0 until N && px[y * N + x] ushr 24 == 255) px[y * N + x] = ink }
        for ((x, y) in top) { paint(x, y - 1); paint(x, y - 2) }
        if (brows == 2) for ((x, y) in bottom) {
            val inner = 1f - (kotlin.math.abs(x - 256) - 8) / 44f
            if (inner > 0.35f) { paint(x, y + 1); if (inner > 0.7f) paint(x, y + 2) }
        }
        return ArgbBitmap.create(px, N, N)
    }

    /** How wide a face shape draws the head at row [y]: 0 oval, 1 round, 2 square, 3 long. */
    private fun headWidth(head: Int, y: Int): Float {
        val t = ((y - 60) / 165f).coerceIn(0f, 1f)   // 0 at the crown, 1 at the chin
        return when (head) {
            1 -> 1.07f - 0.02f * t
            2 -> 1.0f + 0.08f * t
            3 -> 0.93f
            else -> 1.0f - 0.04f * t * t
        }
    }

    private val BUILD_WIDTH = floatArrayOf(0.92f, 1f, 1.05f, 1.09f)

    /**
     * The head drawn in its shape and the body in its frame: each row scaled out from the middle, the head
     * by face shape (and a long face taller, a round one shorter), the shoulders and jersey by build, the
     * neck easing from one to the other.
     */
    internal fun shaped(src: IntArray, head: Int, build: Int): IntArray {
        val body = BUILD_WIDTH[build.coerceIn(0, 3)]
        if (head == 0 && body == 1f) return src
        val chin = 225f
        val stretch = when (head) { 3 -> 1.05f; 1 -> 0.97f; else -> 1f }
        val out = IntArray(N * N)
        val cx = N / 2f
        for (y in 0 until N) {
            val sy = if (y < chin) (chin - (chin - y) / stretch).toInt() else y
            if (sy < 0) continue
            val w = when {
                y <= 222 -> headWidth(head, sy)
                y >= 248 -> body
                else -> { val t = (y - 222) / 26f; headWidth(head, 222) * (1 - t) + body * t }
            }
            val row = sy * N
            val o = y * N
            for (x in 0 until N) {
                val sx = (cx + (x + 0.5f - cx) / w).toInt()
                if (sx in 0 until N) out[o + x] = src[row + sx]
            }
        }
        return out
    }

    // ---------- a jersey in the team's own colors ----------

    /** How bright a color looks (0 black to 1 white). */
    private fun brightness(c: Int): Double {
        fun channel(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel((c ushr 16) and 255) + 0.7152 * channel((c ushr 8) and 255) + 0.0722 * channel(c and 255)
    }

    private fun contrast(a: Int, b: Int): Double {
        val x = brightness(a) + 0.05
        val y = brightness(b) + 0.05
        return maxOf(x, y) / minOf(x, y)
    }

    /** The cloth and trim colors of a team's jersey, as opaque RGB. */
    internal fun teamColors(primary: Int, secondary: Int): Pair<Int, Int> {
        var cloth = primary or 0xFF000000.toInt()
        var trim = secondary or 0xFF000000.toInt()
        // The chest number is white, so a near-white school color goes on the trim and the other one makes the cloth.
        if (brightness(cloth) > 0.8 && contrast(cloth, trim) >= 2.0) cloth = trim.also { trim = cloth }
        // Two colors too alike to tell apart: white piping on a dark jersey, dark piping on a light one.
        if (contrast(cloth, trim) < 1.6) trim = if (brightness(cloth) < 0.4) 0xFFFFFFFF.toInt() else 0xFF14161C.toInt()
        return cloth to trim
    }

    /** One channel of a base color at a template shade: 128 is the color itself, below it folds, above it highlights. */
    private fun shaded(base: Int, shade: Int): Int =
        if (shade <= 128) base * shade / 128 else base + (255 - base) * ((shade - 128) * 55 / 100) / 128

    /**
     * The jersey of a team with no art of its own: the neutral template in the team's colors, with its
     * abbreviation across the chest in the trim color. Cached per colors and wording.
     */
    internal fun teamJersey(primary: Int, secondary: Int, label: String?): ArgbBitmap? {
        val template = SpriteSheets.bitmap(SpriteSheets.TEAM_JERSEY) ?: return null
        if (template.width != N || template.height != N) return null
        val word = label.orEmpty().uppercase().filter { it in LETTERS }.take(5)
        return SpriteSheets.derived("team2:${primary and 0xFFFFFF}:${secondary and 0xFFFFFF}:$word") {
            val (cloth, trim) = teamColors(primary, secondary)
            // Black cloth is lifted to charcoal so its folds still show.
            val clothRgb = intArrayOf(maxOf((cloth ushr 16) and 255, 30), maxOf((cloth ushr 8) and 255, 30), maxOf(cloth and 255, 30))
            val trimRgb = intArrayOf((trim ushr 16) and 255, (trim ushr 8) and 255, trim and 255)
            val px = template.pixels.copyOf()
            fun isTrim(t: Int) = ((t ushr 8) and 255) > 127
            // The strip of cloth between the piping and the outline at the straps and armholes. On dark cloth it
            // reads as an edge, but on light cloth it looks like fabric spilling onto the shoulders, with the
            // piping set in from it; it takes the trim color, so the piping runs to the edge like real jerseys.
            val band = BooleanArray(N * N)
            for (y in 0 until N) {
                val row = y * N
                var left = -1; var right = -1
                for (x in 0 until N) if (px[row + x] ushr 24 != 0) { if (left < 0) left = x; right = x }
                if (left < 0) continue
                for ((edge, step) in listOf(left to 1, right to -1)) {
                    for (k in 0 until 24) {
                        val x = edge + step * k
                        if (x !in 0 until N || px[row + x] ushr 24 == 0) break
                        if (isTrim(px[row + x])) { for (j in 0 until k) band[row + edge + step * j] = true; break }
                    }
                }
            }
            for (i in px.indices) {
                val t = px[i]
                if (t ushr 24 == 0) { px[i] = 0; continue }
                val shade = (t ushr 16) and 255
                // The outline stays a clean near-black, not a muddy dark version of the cloth.
                if (shade < 60 && !isTrim(t)) { px[i] = 0xFF121216.toInt(); continue }
                val base = if (isTrim(t) || band[i]) trimRgb else clothRgb
                px[i] = 0xFF000000.toInt() or (shaded(base[0], shade) shl 16) or (shaded(base[1], shade) shl 8) or shaded(base[2], shade)
            }
            if (word.isNotEmpty()) {
                val scale = if (word.length <= 3) 5 else 4
                val gap = if (word.length <= 4) scale else 3
                val width = word.length * 5 * scale + (word.length - 1) * gap
                val left = N / 2 - width / 2 + 1
                val top = 332
                val shadow = 0xFF000000.toInt() or ((clothRgb[0] * 45 / 100) shl 16) or ((clothRgb[1] * 45 / 100) shl 8) or (clothRgb[2] * 45 / 100)
                val ink = 0xFF000000.toInt() or (trimRgb[0] shl 16) or (trimRgb[1] shl 8) or trimRgb[2]
                // A drop shadow first, then the letters on top of it.
                for ((offset, color) in listOf(scale / 2 + 1 to shadow, 0 to ink)) {
                    var x = left + offset
                    for (ch in word) {
                        val rows = LETTERS.getValue(ch)
                        for (ry in 0 until 7) for (rx in 0 until 5) {
                            if (rows[ry][rx] != '1') continue
                            for (dy in 0 until scale) for (dx in 0 until scale) {
                                val yy = top + offset + ry * scale + dy
                                val xx = x + rx * scale + dx
                                if (xx !in 0 until N || yy !in 0 until N) continue
                                val i = yy * N + xx
                                if (px[i] ushr 24 != 0) px[i] = color      // never outside the jersey
                            }
                        }
                        x += 5 * scale + gap
                    }
                }
            }
            ArgbBitmap(N, N, px)
        }
    }

    /** Block capitals and digits on a 5x7 grid, for the chest of a team-colored jersey. */
    private val LETTERS: Map<Char, List<String>> = mapOf(
        'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
        'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
        'C' to listOf("01111", "10000", "10000", "10000", "10000", "10000", "01111"),
        'D' to listOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
        'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
        'F' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
        'G' to listOf("01111", "10000", "10000", "10011", "10001", "10001", "01111"),
        'H' to listOf("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
        'I' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "11111"),
        'J' to listOf("00111", "00010", "00010", "00010", "00010", "10010", "01100"),
        'K' to listOf("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
        'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
        'M' to listOf("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
        'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
        'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
        'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
        'Q' to listOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
        'R' to listOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
        'S' to listOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
        'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
        'U' to listOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
        'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
        'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
        'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
        'Y' to listOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
        'Z' to listOf("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
        '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
        '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    )

    /**
     * A portrait at half size for rows and cards: each pixel is the average of a 2x2 block, weighted by
     * alpha so the silhouette's edge doesn't darken. A quarter of the memory of the full picture.
     */
    fun half(px: IntArray): IntArray {
        require(px.size == N * N) { "A portrait is ${N}x$N" }
        val h = N / 2
        val out = IntArray(h * h)
        for (y in 0 until h) for (x in 0 until h) {
            val i = y * 2 * N + x * 2
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (k in 0..3) {
                val c = px[i + (k and 1) + (k shr 1) * N]
                val alpha = c ushr 24
                a += alpha
                r += ((c ushr 16) and 255) * alpha
                g += ((c ushr 8) and 255) * alpha
                b += (c and 255) * alpha
            }
            out[y * h + x] = if (a == 0) 0 else (((a + 2) / 4) shl 24) or ((r / a) shl 16) or ((g / a) shl 8) or (b / a)
        }
        return out
    }

    fun renderLook(look: PlayerLook, jerseyKey: String?, number: Int): IntArray {
        val layers = lookLayers(look, jerseyKey, number).mapNotNull { path ->
            SpriteSheets.bitmap(path)?.let { path to it }
        }
        val body = layers.firstOrNull { it.first.startsWith("character/bodies/") }?.second?.let { softenCheekHighlights(it) }
        val rawHair = layers.firstOrNull { it.first.startsWith("character/hairstyles/") }?.second
        val headband = layers.firstOrNull { it.first.startsWith("character/headbands/") }?.second
        val hair = if (look.hairIndex == PlayerLook.hairstyles.indexOf("headband_with_curls") && rawHair != null)
            occludeEmbeddedBand(rawHair, headband) else rawHair
        val colored = layers.filter { it.first.startsWith("character/hairstyles/") || it.first.startsWith("character/beards/") }
            .map { it.second }.toSet() + listOfNotNull(hair)
        val jerseyPath = SpriteSheets.jerseyPath(jerseyKey)
        return composite(layers.map { (path, bitmap) ->
            when {
                body != null && path.startsWith("character/bodies/") -> body
                body != null && path.startsWith("character/mouths/") -> tintMouth(body, bitmap)
                body != null && path.startsWith("character/eyes/") -> tintEyes(body, bitmap)
                path.startsWith("character/numbers/") -> positionNumber(bitmap, jerseyPath)
                path.startsWith("character/hairstyles/") -> hair ?: bitmap
                path.startsWith("character/headbands/") -> occludeHeadband(bitmap, rawHair, body)
                else -> bitmap
            }
        }, look.hairColorIndex, colored, setOfNotNull(hair), body?.let { skinTone(it) } ?: 0)
    }

    internal fun softenCheekHighlights(body: ArgbBitmap): ArgbBitmap {
        require(body.width == N && body.height == N) { "Avatar layers must be ${N}x$N" }
        val highlight = body.getPixel(212, 160)
        if (highlight ushr 24 == 0) return body
        val pixels = IntArray(N * N)
        body.getPixels(pixels, 0, N, 0, 0, N, N)
        val mask = IntArray(N * N)
        for (y in 155..165) for (x in (201..223) + (288..310)) {
            if (pixels[y * N + x] == highlight) mask[y * N + x] = -1
        }
        for (y in 155..165) for (x in (201..223) + (288..310)) {
            if (mask[y * N + x] == 0) continue
            val skin = surroundingSkin(body, mask, x, y)
            fun channel(shift: Int) = (((highlight ushr shift) and 255) + ((skin ushr shift) and 255) * 7) / 8
            pixels[y * N + x] = (highlight and 0xFF000000.toInt()) or
                (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
        return ArgbBitmap.create(pixels, N, N)
    }

    internal fun tintEyes(body: ArgbBitmap, eyes: ArgbBitmap): ArgbBitmap {
        require(body.width == N && body.height == N && eyes.width == N && eyes.height == N) {
            "Avatar layers must be ${N}x$N"
        }
        val pixels = IntArray(N * N)
        eyes.getPixels(pixels, 0, N, 0, 0, N, N)
        val result = pixels.copyOf()
        val skinPixels = eyeSkin(body)
        for (i in pixels.indices) {
            val value = pixels[i]
            val shade = (value ushr 16) and 255
            if (value ushr 24 == 0 || (value and 0xFFFF) != shade) continue
            val skin = skinPixels[i]
            fun channel(shift: Int) = (((skin ushr shift) and 255) * shade / 224).coerceAtMost(255)
            result[i] = (value and 0xFF000000.toInt()) or
                (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
        return ArgbBitmap.create(result, N, N)
    }

    private fun eyeSkin(body: ArgbBitmap): IntArray {
        val result = IntArray(N * N)
        for (left in listOf(197, 262)) {
            val channels = Array(3) { IntArray(53 * 42) }
            for (y in 0..41) for (x in 0..52) {
                val value = body.getPixel(left + x, 114 + y)
                for (c in 0..2) channels[c][y * 53 + x] = ((value ushr (16 - c * 8)) and 255) * 256
            }
            for (channel in channels) {
                for (y in 1..40) for (x in 1..51) {
                    channel[y * 53 + x] = (channel[x] * (41 - y) + channel[41 * 53 + x] * y) / 41
                }
                repeat(96) {
                    for (y in 1..40) for (x in 1..51) {
                        val i = y * 53 + x
                        channel[i] = (channel[i - 1] + channel[i + 1] + channel[i - 53] + channel[i + 53]) / 4
                    }
                }
            }
            for (y in 1..40) for (x in 1..51) {
                val i = y * 53 + x
                result[(114 + y) * N + left + x] = 0xFF000000.toInt() or
                    ((channels[0][i] / 256) shl 16) or ((channels[1][i] / 256) shl 8) or (channels[2][i] / 256)
            }
        }
        return result
    }

    private fun surroundingSkin(body: ArgbBitmap, mask: IntArray, x: Int, y: Int): Int {
        val left = if (x < 256) 198 else 261
        val right = if (x < 256) 250 else 313
        var red = 0
        var green = 0
        var blue = 0
        var total = 0
        for ((dx, dy) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
            for (distance in 1..56) {
                val xx = x + dx * distance
                val yy = y + dy * distance
                if (xx !in left..right || yy !in 112..167) break
                if (mask[yy * N + xx] ushr 24 != 0) continue
                val sample = body.getPixel(xx, yy)
                if (sample ushr 24 == 0) continue
                val weight = maxOf(1, 1024 / (distance * distance))
                red += ((sample ushr 16) and 255) * weight
                green += ((sample ushr 8) and 255) * weight
                blue += (sample and 255) * weight
                total += weight
                break
            }
        }
        return if (total == 0) body.getPixel(x, y) else
            0xFF000000.toInt() or ((red / total) shl 16) or ((green / total) shl 8) or (blue / total)
    }

    internal fun occludeEmbeddedBand(hair: ArgbBitmap, band: ArgbBitmap?): ArgbBitmap {
        require(hair.width == N && hair.height == N && (band == null || band.width == N && band.height == N)) {
            "Avatar layers must be ${N}x$N"
        }
        if (band == null) return hair
        val pixels = IntArray(N * N)
        hair.getPixels(pixels, 0, N, 0, 0, N, N)
        for (i in pixels.indices) if (pixels[i] in EMBEDDED_BAND_COLORS) pixels[i] = 0
        return ArgbBitmap.create(pixels, N, N)
    }

    internal fun occludeHeadband(band: ArgbBitmap, hair: ArgbBitmap?, body: ArgbBitmap? = null): ArgbBitmap {
        require(band.width == N && band.height == N && (hair == null || hair.width == N && hair.height == N) &&
            (body == null || body.width == N && body.height == N)) {
            "Avatar layers must be ${N}x$N"
        }
        if (hair == null && body == null) return band
        val pixels = IntArray(N * N)
        val hairPixels = IntArray(N * N)
        band.getPixels(pixels, 0, N, 0, 0, N, N)
        hair?.getPixels(hairPixels, 0, N, 0, 0, N, N)
        val bodyPixels = body?.let { IntArray(N * N).also { pixels -> it.getPixels(pixels, 0, N, 0, 0, N, N) } }
        for (i in pixels.indices) {
            if (bodyPixels != null && bodyPixels[i] ushr 24 == 0 ||
                hairPixels[i] ushr 24 == 255 && hairPixels[i] !in EMBEDDED_BAND_COLORS) pixels[i] = 0
        }
        return ArgbBitmap.create(pixels, N, N)
    }

    internal fun positionNumber(number: ArgbBitmap, jerseyPath: String): ArgbBitmap {
        require(number.width == N && number.height == N) { "Avatar layers must be ${N}x$N" }
        val offset = when (jerseyPath.removePrefix("character/")) {
            "nba_jerseys/grizzlies_retro.png" -> 48
            "nba_jerseys/jazz.png" -> 24
            "nba_jerseys/supersonics.png" -> 40
            "nba_jerseys/wizards.png" -> 16
            "nba_jerseys/bulls.png" -> 12
            "nba_jerseys/hawks.png" -> 16
            "nba_jerseys/warriors.png" -> 16
            "college_jerseys/23_ohio_state.png" -> 12
            else -> return number
        }
        val pixels = IntArray(N * (N - offset))
        number.getPixels(pixels, 0, N, 0, 0, N, N - offset)
        return ArgbBitmap.create(N, N).apply {
            setPixels(pixels, 0, N, 0, offset, N, N - offset)
        }
    }

    internal fun tintMouth(body: ArgbBitmap, mouth: ArgbBitmap): ArgbBitmap {
        require(body.width == N && body.height == N && mouth.width == N && mouth.height == N) {
            "Avatar layers must be ${N}x$N"
        }
        val pixels = IntArray(N * N)
        mouth.getPixels(pixels, 0, N, 0, 0, N, N)
        for (y in 193..218) {
            val left = body.getPixel(226, y)
            val right = body.getPixel(286, y)
            for (x in 229..282) {
                val value = pixels[y * N + x]
                val shade = (value ushr 16) and 255
                if (value ushr 24 == 0 || (value and 0xFFFF) != shade) continue
                fun channel(shift: Int): Int {
                    val skin = (((left ushr shift) and 255) * (286 - x) + ((right ushr shift) and 255) * (x - 226)) / 60
                    return skin * shade / (if (shift == 16) 192 else 224)
                }
                pixels[y * N + x] = (value and 0xFF000000.toInt()) or
                    (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
            }
        }
        return ArgbBitmap.create(pixels, N, N)
    }

    private val hairColors = intArrayOf(
        0x2E2A2A, 0x4A2E1E, 0x6E4628, 0xA2562A, 0xDAB458, 0xECE6D4, 0x8E9096, 0xC22E2E,
    )

    /** The cheek's color, averaged over a small patch: what a faded haircut blends down into. */
    internal fun skinTone(body: ArgbBitmap): Int {
        var r = 0; var g = 0; var b = 0; var n = 0
        for (y in 172..184) for (x in 222..236) {
            val p = body.getPixel(x, y)
            if (p ushr 24 == 0) continue
            r += (p ushr 16) and 255; g += (p ushr 8) and 255; b += p and 255; n++
        }
        return if (n == 0) 0 else 0xFF000000.toInt() or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
    }

    internal fun composite(
        layers: List<ArgbBitmap>, hairColor: Int = 0, coloredLayers: Set<ArgbBitmap> = emptySet(),
        /** Hair whose lighter pixels are a fade: they blend into [skin] instead of brightening the color. */
        fadeLayers: Set<ArgbBitmap> = emptySet(), skin: Int = 0,
    ): IntArray {
        val out = IntArray(N * N)
        val src = IntArray(N * N)
        for (layer in layers) {
            require(layer.width == N && layer.height == N) { "Avatar layers must be ${N}x$N" }
            layer.getPixels(src, 0, N, 0, 0, N, N)
            val colorHair = hairColor in 1..hairColors.lastIndex && layer in coloredLayers
            val fades = colorHair && skin != 0 && layer in fadeLayers
            var hairReference = 80f
            if (colorHair) {
                val histogram = IntArray(256)
                var count = 0
                for (pixel in src) {
                    if (pixel ushr 24 == 0) continue
                    val r = (pixel ushr 16) and 255
                    val g = (pixel ushr 8) and 255
                    val b = pixel and 255
                    if (r + g + b < 40) continue
                    histogram[(r * 35 + g * 45 + b * 20) / 100]++
                    count++
                }
                var accumulated = 0
                for (value in histogram.indices) {
                    accumulated += histogram[value]
                    if (count > 0 && accumulated * 10 >= count * 9) {
                        hairReference = maxOf(80f, value.toFloat())
                        break
                    }
                }
            }
            for (i in src.indices) {
                var s = src[i]
                if (s ushr 24 == 0) continue
                if (colorHair) {
                    val r = (s ushr 16) and 255
                    val g = (s ushr 8) and 255
                    val b = s and 255
                    val color = hairColors[hairColor]
                    // Light colors (blond, platinum, gray, red) read as patchy when the darkest strands stay black
                    // and the texture keeps its full contrast: there, outlines take a deep shade of the color itself
                    // and the strands are evened out a little.
                    val light = ((color ushr 16 and 255) * 35 + (color ushr 8 and 255) * 45 + (color and 255) * 20) / 100 > 110
                    val shade = if (r + g + b >= 40) {
                        val raw = ((r * 0.35f + g * 0.45f + b * 0.2f) / hairReference).coerceAtMost(1.5f)
                        if (light) (0.42f + raw * 0.58f).coerceAtMost(1.3f) else raw
                    } else (if (light) 0.3f else 0.22f) + (r + g + b) / 40f * 0.3f   // near-black strands: a deep shade of the color, not plain black
                    // A fade: strands lighter than the hair's own range are skin showing through the short sides,
                    // so they ease from the color into the cheek's tone instead of glowing brighter than the hair.
                    val raw = if (r + g + b >= 40) (r * 0.35f + g * 0.45f + b * 0.2f) / hairReference else 0f
                    if (fades && raw > 1.05f) {
                        val k = ((raw - 1.05f) / 0.5f).coerceIn(0f, 0.85f)
                        fun mix(shift: Int): Int {
                            val hc = ((color ushr shift) and 255) * 0.8f
                            val sk = ((skin ushr shift) and 255) * 0.82f
                            return (hc + (sk - hc) * k).toInt().coerceIn(0, 255)
                        }
                        s = (s and 0xFF000000.toInt()) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
                    } else if (shade >= 0f) {
                        fun tinted(shift: Int) = (((color ushr shift) and 255) * shade).toInt().coerceIn(0, 255)
                        s = (s and 0xFF000000.toInt()) or (tinted(16) shl 16) or (tinted(8) shl 8) or tinted(0)
                    }
                }
                val sa = s ushr 24
                if (sa == 0) continue
                if (sa == 255) { out[i] = s; continue }
                val d = out[i]
                val da = d ushr 24
                val inv = 255 - sa
                val a = sa + da * inv / 255
                fun channel(shift: Int) =
                    ((((s ushr shift) and 255) * sa + ((d ushr shift) and 255) * da * inv / 255) / a)
                out[i] = (a shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
            }
        }
        return out
    }
}
