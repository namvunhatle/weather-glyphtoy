package com.weatherglyph.toy.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Every digit, dot for dot, where the toy draws it. */
class DigitsTest {
    private val size = Renderer.SIZE

    /** The [width] by [height] dots from ([x], [y]), as drawn. */
    private fun read(frame: FloatArray, x: Int, y: Int, width: Int, height: Int) = List(height) { row ->
        String(CharArray(width) { if (frame[(y + row) * size + x + it] > 0) '#' else '.' })
    }

    private fun frame(temp: Int, view: View = View.NOW, picture: Boolean = false) =
        Renderer.frame(sampleWeather(Condition.RAIN, temp, false), view, picture = picture)

    @Test
    fun largeDigitsAndRing() {
        for (d in 0..9) {
            val one = frame(d)
            assertEquals("$d", Glyphs.BIG[d], read(one, 7, 7, 7, 11))
            assertEquals(Glyphs.DEGREE, read(one, 15, 7, 3, 3))
        }
    }

    @Test
    fun tallDigits() {
        for (d in 0..9) {
            // 100 to 109: three digits from x = 1, 7 apart.
            val three = frame(100 + d)
            assertEquals("1", Glyphs.TALL[1], read(three, 1, 7, 5, 11))
            assertEquals("0", Glyphs.TALL[0], read(three, 8, 7, 5, 11))
            assertEquals("$d", Glyphs.TALL[d], read(three, 15, 7, 5, 11))
        }
    }

    @Test
    fun smallDigitsUnderThePictureAndInHighAndLow() {
        for (d in 0..9) {
            val width = if (d == 1) 3 else 5
            assertEquals(width, Glyphs.D5[d][0].length)
            val now = frame(d, picture = true)
            val x = if (d == 1) 10 else 9
            assertEquals("$d", Glyphs.D5[d], read(now, x, 14, width, 7))
            assertEquals(Glyphs.DEGREE, read(now, x + width + 1, 14, 3, 3))
            // High is the temperature and 4, low is it less 3.
            val views = Renderer.frame(Weather(Condition.RAIN, 0, emptyList(), high = d, low = d), View.HILO)
            assertEquals("$d", Glyphs.D5[d], read(views, 10, 4, width, 7))
            assertEquals("$d", Glyphs.D5[d], read(views, 10, 14, width, 7))
        }
    }

    @Test
    fun noReadingHasTheSameRing() {
        assertEquals(Glyphs.DEGREE, read(Renderer.frame(null), 17, 8, 3, 3))
    }

    /** Clipping drops dots silently, so count them, for every temperature. */
    @Test
    fun smallNumbersAreNeverClipped() {
        fun dots(temp: Int) = temp.toString().sumOf { if (it == '-') 3 else Glyphs.count(Glyphs.D5[it - '0']) }
        val arrows = 2 * "001000111011111".count { it == '1' }
        for (temp in -40..125) {
            val now = frame(temp, picture = true)
            // Rows from 14 down are the temperature's.
            assertEquals("$temp", dots(temp) + Glyphs.count(Glyphs.DEGREE), now.drop(14 * size).count { it > 0 })
            // Two digits are drawn large enough to use these; others use the little font, checked elsewhere.
            if (temp in 0..99) {
                val both = Renderer.frame(Weather(Condition.RAIN, 0, emptyList(), high = temp, low = temp), View.HILO)
                assertEquals("$temp", arrows + 2 * dots(temp), both.count { it > 0 })
            }
        }
    }
}
