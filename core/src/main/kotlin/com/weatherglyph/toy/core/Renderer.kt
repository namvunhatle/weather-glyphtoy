package com.weatherglyph.toy.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Port of frame() in design/weather-glyph-ui-v1.html. Keep the two in step. It differs on purpose in two
 * things: the digits and degree ring have the look of 0xProto ([D5], [BIG], [TALL], [DEGREE]), and the now view
 * follows the "Show" setting instead: the picture leads over a small dim temperature, or one of the two is shown
 * alone and large. Partly cloudy night is only here too.
 *
 * This is the drawing for the Phone (3). [frame] also hands out [SmallRenderer]'s for [Device.PHONE_4A_PRO].
 */
object Renderer {
    const val SIZE = 25

    /** Time of the still frame: what the toy holds and what always-on shows. */
    const val STILL_TIME = 0.35

    /**
     * Full LED brightness, confirmed by a Nothing collaborator in SDK issue 8. SDK 2.0 itself accepts
     * up to 4095, so the debug screen can still choose that until a phone settles it.
     */
    const val MAX_LED = 2047
    val MAX_LED_CHOICES = listOf(MAX_LED, 4095)

    private val W = intArrayOf(7, 11, 15, 17, 19, 21, 21, 23, 23, 25, 25, 25, 25, 25, 25, 25, 23, 23, 21, 21, 19, 17, 15, 11, 7)

    fun inCircle(x: Int, y: Int) = y in 0 until SIZE && abs(x - 12) <= (W[y] - 1) / 2

    private val D5 = arrayOf(
        "01110100011001110101110011000101110",
        "010110010010010010111",
        "01110100010000100110010001000011111",
        "01110100010000100110000011000101110",
        "00100010000101010010111110001000010",
        "11111100001111000001000011000101110",
        "00010001000100011110100011000101110",
        "11111100010001000010001000010000100",
        "01110100011000101110100011000101110",
        "01110100011000101111000100010001000",
    )
    internal val D3 = mapOf(
        '0' to "111101101101111", '1' to "010110010010111", '2' to "111001111100111",
        '3' to "111001111001111", '4' to "101101111001001", '5' to "111100111001111",
        '6' to "111100111101111", '7' to "111001001010010", '8' to "111101111101111",
        '9' to "111101111001111", '-' to "000000111000000",
    )
    // The temperature alone: digits 11 rows tall with 2-dot strokes, 7 wide, or 5 when there are three.
    private val BIG = arrayOf(
        "01111101111111110001111001111100111110101111100111110011110001111111110111110",
        "00011000011100011110000011000001100000110000011000001100000110001111110111111",
        "01111101111111110001100000110000111000111000111000111000111000011111111111111",
        "01111101111111110001100000110011110001111000000110000011110001111111110111110",
        "00110000011000011000001101100110110110011011001101111111111111100001100000110",
        "11111111111111110000011000001111110111111100000110000011110001111111110111110",
        "00001100001100001100001100000111110111111111000111100011110001111111110111110",
        "11111111111111110001111001100000110000011000011000001100000110000110000011000",
        "01111101111111110001111000110111110011111011000111100011110001111111110111110",
        "01111101111111110001111000111100011111111101111100000110000110000110000110000",
    )
    private val TALL = arrayOf(
        "0111011011100011001110011101011100111001100011101101110",
        "0011001110111100011000110001100011000110001101111111111",
        "0111011111110110001100011001100110011000110001111111111",
        "0111011111110110001101110011100001100011110111111101110",
        "0110001100011001100011011110111101111111111110001100011",
        "1111111111110001100011110111110001100011110111111101110",
        "0001100110011000110011110111111101111011110111111101110",
        "1111111111110110001100011001100011000110011000110001100",
        "0111011111110111101101110011101101111011110111111101110",
        "0111011111110111101111011111110111100110001100110011000",
    )
    private const val DEGREE = "010101010"

    /** The temperature under the picture. */
    private const val QUIET = 0.55

    /** Rows of a picture from this one down are dropped: row 15 stays empty above the temperature in row 16. */
    private const val PICTURE_ROWS = 15
    private const val ARROW_UP = "001000111011111"
    private const val ARROW_DOWN = "111110111000100"

    // The design has clear, partly, cloudy and rain; the others are drawn to match.
    private fun mini(c: Condition) = when (c) {
        Condition.CLEAR -> "0010001110111110111000100"
        Condition.NIGHT -> "0110011000110001110101110"
        Condition.PARTLY, Condition.PARTLY_NIGHT -> "0001100110011101111100000"
        Condition.CLOUDY -> "0000001110111111111100000"
        Condition.RAIN -> "0111011111000000101010100"
        Condition.STORM -> "0111011111001100110000100"
        Condition.SNOW, Condition.COLD -> "1010101110111110111010101"
        Condition.FOG -> "1111000000111110000001111"
        Condition.OVERCAST -> "0110011110000000011001111"
        Condition.SLEET -> "0111011111000001010101010"
        Condition.WINDY -> "0001011101000001111000010"
        Condition.HOT -> "0010001100011101101101110"
    }

    /** Our own animated drawing for a condition that has none of its own. */
    private fun drawnAs(c: Condition) = when (c) {
        Condition.OVERCAST -> Condition.CLOUDY
        Condition.SLEET, Condition.COLD -> Condition.SNOW
        Condition.WINDY -> Condition.FOG
        Condition.HOT -> Condition.CLEAR
        else -> c
    }

    private class Canvas {
        val b = FloatArray(SIZE * SIZE)

        fun set(x: Double, y: Double, v: Double) {
            // floor(n + 0.5) is JavaScript's Math.round.
            val xi = floor(x + 0.5).toInt()
            val yi = floor(y + 0.5).toInt()
            if (inCircle(xi, yi)) b[yi * SIZE + xi] = v.toFloat()
        }

        fun set(x: Int, y: Int, v: Double) = set(x.toDouble(), y.toDouble(), v)

        fun bmp(bits: String, w: Int, x0: Int, y0: Int, v: Double) {
            bits.forEachIndexed { i, c -> if (c == '1') set(x0 + i % w, y0 + i / w, v) }
        }

        fun disc(cx: Int, cy: Int, r: Double, v: Double) {
            for (y in 0 until SIZE) for (x in 0 until SIZE) {
                if (hypot((x - cx).toDouble(), (y - cy).toDouble()) <= r) set(x, y, v)
            }
        }

        fun cloud(cx: Int, cy: Int, hi: Double, lo: Double, gap: Boolean = false) {
            val puffs = arrayOf(doubleArrayOf(-3.4, 1.0, 2.5), doubleArrayOf(0.4, -0.6, 3.3), doubleArrayOf(4.0, 1.0, 2.5))
            // With a gap, first cut a dark outline so the cloud reads against what is behind it.
            for (g in if (gap) intArrayOf(1, 0) else intArrayOf(0)) {
                for (y in 0 until 14) for (x in 0 until SIZE) {
                    if (y <= cy + 2 + g && puffs.any { (px, py, pr) -> hypot(x - cx - px, y - cy - py) <= pr + g }) {
                        set(x, y, if (g != 0) 0.0 else if (y >= cy + 1) lo else hi)
                    }
                }
            }
        }

        fun sun(cx: Int, cy: Int, r: Double, v: Double, p: Double) {
            disc(cx, cy, r, v)
            for (i in 0 until 8) {
                val a = i * PI / 4
                val q = 0.45 + 0.4 * sin(p + i % 2 * PI)
                for (d in doubleArrayOf(r + 2, r + 3)) set(cx + cos(a) * d, cy + sin(a) * d, v * max(0.25, q))
            }
        }
    }

    /**
     * [Device.pixels] values in 0..1, row by row. [weather] is null while there is no reading yet. With [art],
     * the now view shows its frame [artFrame] instead of our drawing at time [t]. [show] picks what the now view
     * has: both, the picture alone at double size, or the temperature alone. The Phone (4a) Pro has only the
     * still now view: [view], [t] and [art] do not count there.
     */
    fun frame(
        weather: Weather?,
        view: View = View.NOW,
        t: Double = STILL_TIME,
        art: Art? = null,
        artFrame: Int = art?.frames?.lastIndex ?: 0,
        show: Show = Show.BOTH,
        device: Device = Device.PHONE_3,
    ): FloatArray {
        if (device == Device.PHONE_4A_PRO) return dimmed(SmallRenderer.frame(weather, show), weather)
        val c = Canvas()
        when {
            weather == null -> c.noReading(t)
            view == View.NOW && show == Show.TEMP -> c.largeTemperature(weather.temp)
            view == View.NOW && show == Show.WEATHER ->
                if (art != null) c.widePicture(art, artFrame) else c.wideIcon(weather.condition)
            view == View.NOW -> {
                if (art != null) c.picture(art, artFrame) else c.illustration(drawnAs(weather.condition), t)
                c.smallTemperature(weather.temp)
            }
            view == View.NEXT -> if (weather.next.isEmpty()) c.noReading(t) else c.next(weather.next)
            weather.high == null || weather.low == null -> c.noReading(t)
            else -> c.highLow(weather.high, weather.low)
        }
        return dimmed(c.b, weather)
    }

    private fun dimmed(b: FloatArray, weather: Weather?): FloatArray {
        if (weather?.old == true) for (i in b.indices) b[i] = (b[i] * 0.36).toFloat()
        return b
    }

    /** The frame as the SDK's setMatrixFrame(int[]) wants it: brightness values in 0..[maxLed]. */
    fun ledFrame(
        weather: Weather?,
        view: View = View.NOW,
        t: Double = STILL_TIME,
        maxLed: Int = MAX_LED,
        art: Art? = null,
        show: Show = Show.BOTH,
        device: Device = Device.PHONE_3,
    ): IntArray = toLed(frame(weather, view, t, art, show = show, device = device), maxLed)

    fun toLed(frame: FloatArray, maxLed: Int = MAX_LED) =
        IntArray(frame.size) { floor(frame[it].coerceIn(0f, 1f) * maxLed + 0.5).toInt() }

    /** Calls [dot] for every lit pixel of a frame of the picture, with its column, row and brightness. */
    private fun Art.lit(frame: Int, dot: (Int, Int, Double) -> Unit) {
        frames[frame.coerceIn(frames.indices)].forEachIndexed { i, byte ->
            val value = byte.toInt() and 0xFF
            if (value > 0) dot(i % width, i / width, value / 255.0)
        }
    }

    private fun Canvas.picture(art: Art, frame: Int) {
        art.lit(frame) { x, y, v -> if (art.top + y < PICTURE_ROWS) set(art.left + x, art.top + y, v) }
    }

    /** Each pixel as 2x2 dots. */
    private fun Canvas.doubled(x: Int, y: Int, v: Double) {
        for (dot in 0 until 4) set(x + dot % 2, y + dot / 2, v)
    }

    private fun Canvas.widePicture(art: Art, frame: Int) {
        val (left, top) = art.wide
        art.lit(frame) { x, y, v -> doubled(left + 2 * x, top + 2 * y, v) }
    }

    /** The Phone (4a) Pro's icon at double size, its lit area centred, for a condition without a picture file. */
    private fun Canvas.wideIcon(condition: Condition) {
        val dots = SmallRenderer.iconDots(condition)
        val x0 = dots.minOf { it.x }
        val y0 = dots.minOf { it.y }
        val left = (SIZE - 2 * (dots.maxOf { it.x } - x0 + 1) + 1) / 2
        val top = (SIZE - 2 * (dots.maxOf { it.y } - y0 + 1) + 1) / 2
        for (dot in dots) doubled(left + 2 * (dot.x - x0), top + 2 * (dot.y - y0), dot.v.toDouble())
    }

    private fun Canvas.illustration(condition: Condition, t: Double) {
        val dr = floor(sin(t * 0.9) + 0.5).toInt()
        when (condition) {
            Condition.CLEAR -> sun(12, 6, 2.3, 1.0, t * 2.4 + 0.9)
            Condition.NIGHT -> {
                for (y in 1 until 13) for (x in 5 until 19) {
                    if (hypot(x - 11.0, y - 7.0) <= 4.6 && hypot(x - 13.4, y - 5.4) > 4) set(x, y, 1.0)
                }
                set(17, 4, 0.55 + 0.4 * sin(t * 3 + 1))
                set(15, 8, 0.5 + 0.4 * sin(t * 2.3 + 2.5))
            }
            Condition.PARTLY -> {
                sun(15, 5, 2.3, 0.5, t * 2 + 0.9)
                cloud(10 + dr, 9, 1.0, 0.7, gap = true)
            }
            Condition.PARTLY_NIGHT -> {
                for (y in 0 until SIZE) for (x in 0 until SIZE) {
                    if (hypot(x - 16.0, y - 5.0) <= 4 && hypot(x - 18.6, y - 3.4) > 3.3) set(x, y, 0.7)
                }
                cloud(10 + dr, 9, 1.0, 0.7, gap = true)
            }
            Condition.CLOUDY -> {
                cloud(15 - dr, 5, 0.32, 0.22)
                cloud(10 + dr, 9, 1.0, 0.7, gap = true)
            }
            Condition.RAIN -> {
                cloud(12, 4, 1.0, 0.7)
                val drops = arrayOf(8 to 0.0, 11 to 2.4, 14 to 0.9, 17 to 3.2, 9 to 3.4, 15 to 1.7)
                for ((x, p) in drops) {
                    val y = 8 + floor((t * 7 + p) % 5).toInt()
                    for (j in 0 until 2) {
                        if (y - j in 8..12) set(x - (y - j - 8) / 2, y - j, if (j != 0) 0.35 else 0.8)
                    }
                }
            }
            Condition.STORM -> {
                cloud(12, 4, 0.6, 0.4)
                val f = t % 2.4
                val on = f < 0.12 || (f > 0.22 && f < 0.9)
                bmp("001100110011111001100110001000", 5, 10, 7, if (on) 1.0 else 0.5)
            }
            Condition.SNOW -> {
                cloud(12, 4, 1.0, 0.7)
                arrayOf(8 to 0.0, 11 to 2.6, 14 to 1.2, 17 to 3.6).forEachIndexed { i, (x, p) ->
                    val k = (t * 1.6 + p) % 5
                    set(x + (if (sin(t * 1.5 + i) > 0.3) 1 else 0), 8 + floor(k).toInt(), 0.85)
                }
            }
            Condition.FOG -> {
                val bars = arrayOf(
                    Bar(2, 8, 9, 0.35), Bar(4, 6, 13, 0.6), Bar(6, 5, 11, 1.0), Bar(8, 8, 12, 0.7), Bar(10, 6, 10, 0.4),
                )
                bars.forEachIndexed { i, bar ->
                    val o = floor(sin(t * 0.8 + i * 1.3) * 2 + 0.5).toInt()
                    for (k in 0 until bar.width) set(bar.x + o + k, bar.y, bar.v)
                }
            }
            Condition.OVERCAST, Condition.SLEET, Condition.WINDY, Condition.HOT, Condition.COLD ->
                error("$condition is drawn as ${drawnAs(condition)}")
        }
    }

    private class Bar(val y: Int, val x: Int, val width: Int, val v: Double)

    private fun Canvas.noReading(t: Double) {
        val q = 0.55 + 0.35 * sin(t * 2)
        for (x in intArrayOf(6, 7, 8, 9, 12, 13, 14, 15)) set(x, 12, q)
        bmp(DEGREE, 3, 17, 8, q)
    }

    /** Rows 16 to 20 in the 3x5 digits, centred, with one dot for the degree after them. */
    private fun Canvas.smallTemperature(temp: Int) {
        val text = temp.toString()
        var x = (SIZE - (text.length * 4 - 1)) / 2
        for (ch in text) {
            bmp(D3.getValue(ch), 3, x, 16, QUIET)
            x += 4
        }
        set(x, 16, QUIET)
    }

    /** Rows 7 to 17, with the degree ring at the top, centred as one group. */
    private fun Canvas.largeTemperature(temp: Int) {
        val text = temp.toString()
        val glyphs = if (text.length > 2) TALL else BIG
        val w = if (text.length > 2) 5 else 7
        // The digits with 2 dots between them, 1 dot, then the ring.
        val width = text.length * (w + 2) - 2 + 1 + 3
        // An odd dot goes to the left: the small dim ring weighs less than the digits.
        var x = (SIZE - width + 1) / 2
        for (ch in text) {
            if (ch == '-') {
                for (y in 11..12) for (i in 0 until w) set(x + i, y, 1.0)
            } else {
                bmp(glyphs[ch - '0'], w, x, 7, 1.0)
            }
            x += w + 2
        }
        bmp(DEGREE, 3, x - 1, 7, 0.7)
    }

    private fun Canvas.next(hours: List<Forecast>) {
        val shown = hours.take(3)
        // The design only draws two digits. Three characters (-12, 104) move left to stay in the circle.
        val wide = shown.any { it.temp.toString().length > 2 }
        shown.forEachIndexed { i, hour ->
            val y = 3 + i * 7
            val v = doubleArrayOf(1.0, 0.7, 0.45)[i]
            bmp(mini(hour.condition), 5, if (wide) 4 else 5, y, v)
            hour.temp.toString().forEachIndexed { j, ch ->
                bmp(D3.getValue(ch), 3, (if (wide) 10 else 13) + j * 4, y, v)
            }
        }
    }

    private fun Canvas.highLow(high: Int, low: Int) {
        bmp(ARROW_UP, 5, 3, 6, 1.0)
        bmp(ARROW_DOWN, 5, 3, 16, 0.5)
        number(high, 4, 1.0)
        number(low, 14, 0.5)
    }

    private fun Canvas.number(value: Int, y: Int, v: Double) {
        val text = value.toString()
        if (value >= 0 && text.length <= 2) {
            text.forEachIndexed { i, d -> bmp(D5[d - '0'], if (d == '1') 3 else 5, 10 + i * 6, y, v) }
        } else {
            // Not in the design: a minus sign or a third digit only fits in the small font.
            text.forEachIndexed { i, ch -> bmp(D3.getValue(ch), 3, 10 + i * 4, y + 1, v) }
        }
    }
}
