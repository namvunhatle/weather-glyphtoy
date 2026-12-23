package com.weatherglyph.toy.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.sin

class RendererTest {
    // The values hard-coded in the design for the next-3-hours and high-low views.
    private val hours = listOf(
        Forecast(Condition.RAIN, 24), Forecast(Condition.CLOUDY, 23), Forecast(Condition.PARTLY, 25),
    )

    private val borrowed = mapOf(
        Condition.OVERCAST to Condition.CLOUDY, Condition.SLEET to Condition.SNOW, Condition.WINDY to Condition.FOG,
        Condition.HOT to Condition.CLEAR, Condition.COLD to Condition.SNOW,
    )

    @Test
    fun newConditionsBorrowOurDrawings() {
        for ((condition, drawing) in borrowed) for (t in listOf(0.0, 0.35, 1.3)) {
            assertArrayEquals("$condition", Renderer.frame(weather(drawing), t = t), Renderer.frame(weather(condition), t = t), 0f)
        }
    }

    @Test
    fun newForecastIconsAreAsSpecified() {
        val icons = mapOf(
            Condition.OVERCAST to "0110011110000000011001111", Condition.SLEET to "0111011111000001010101010",
            Condition.WINDY to "0001011101000001111000010", Condition.HOT to "0010001100011101101101110",
            Condition.COLD to "1010101110111110111010101",
        )
        for ((condition, bits) in icons) {
            val frame = Renderer.frame(weather().copy(next = listOf(Forecast(condition, 24))), View.NEXT)
            val drawn = (0 until 25).joinToString("") { if (frame[(3 + it / 5) * 25 + 5 + it % 5] > 0) "1" else "0" }
            assertEquals("$condition", bits, drawn)
        }
    }

    private fun weather(condition: Condition = Condition.RAIN, temp: Int = 24, old: Boolean = false) =
        Weather(condition, temp, hours, high = 28, low = 21, old = old)

    @Test
    fun matchesTheDesignFrames() {
        val rows = javaClass.getResource("/frames.txt")!!.readText().trim().lines()
        val covered = mutableSetOf<String>()
        for (row in rows) {
            val (v, c, temp, old, t, values) = row.split(' ').let { Row(it) }
            val condition = if (c == "-") Condition.RAIN else Condition.valueOf(c.uppercase())
            val data = if (v == "none") null else weather(condition, temp.toIntOrNull() ?: 24, old == "1")
            val view = when (v) {
                "next" -> View.NEXT
                "hilo" -> View.HILO
                else -> View.NOW
            }
            val expected = values.split(',').map(String::toFloat).toFloatArray()
            assertEquals(row.take(30), 625, expected.size)
            // Under the picture the app's temperature is small and dim, on purpose unlike the design's: with a
            // reading, the now view follows the design down to row 13 and ShowTest has the rows below.
            val rows = if (v == "now") 14 * 25 else 625
            val drawn = Renderer.frame(data, view, t.toDouble())
            assertArrayEquals(row.take(30), expected.copyOf(rows), drawn.copyOf(rows), 1e-5f)
            covered += "$v $c"
        }
        // The design has no partly cloudy night; partlyCloudyNight() below covers it.
        // The design only has these; the later conditions borrow their drawings.
        (Condition.entries - Condition.PARTLY_NIGHT - borrowed.keys).forEach { assertTrue("no fixture for $it", "now ${it.name.lowercase()}" in covered) }
        listOf("none -", "next -", "hilo -").forEach { assertTrue("no fixture for $it", it in covered) }
    }

    private class Row(private val f: List<String>) {
        operator fun component1() = f[0]
        operator fun component2() = f[1]
        operator fun component3() = f[2]
        operator fun component4() = f[3]
        operator fun component5() = f[4]
        operator fun component6() = f[5]
    }

    @Test
    fun ledFrameUsesTheSdkRange() {
        val led = Renderer.ledFrame(weather(Condition.CLEAR))
        assertEquals(625, led.size)
        assertEquals(2047, led.max())
        assertEquals(0, led.min())
        assertArrayEquals(intArrayOf(0, 0, 1024, 2047, 2047), Renderer.toLed(floatArrayOf(-1f, 0f, 0.5f, 1f, 2f)))
    }

    @Test
    fun oldDataIsDimmed() {
        for (view in View.entries) {
            val max = Renderer.frame(weather(old = true), view).max()
            assertEquals(0.36f, max, 1e-6f)
        }
    }

    @Test
    fun everyViewStaysInsideTheCircle() {
        // The Phone (3) matrix, written out again so this does not depend on the renderer's own mask.
        val widths = listOf(7, 11, 15, 17, 19, 21, 21, 23, 23, 25, 25, 25, 25, 25, 25, 25, 23, 23, 21, 21, 19, 17, 15, 11, 7)
        fun check(frame: IntArray) = frame.forEachIndexed { i, v ->
            val margin = (25 - widths[i / 25]) / 2
            if (v != 0) assertTrue("LED outside the matrix at ${i % 25},${i / 25}", i % 25 in margin until 25 - margin)
        }
        for (condition in Condition.entries) for (view in View.entries) for (temp in listOf(-40, -9, 0, 7, 24, 111, 130)) {
            for (t in listOf(0.0, 0.35, 1.3, 3.9)) check(Renderer.ledFrame(sampleWeather(condition, temp, false), view, t))
        }
        check(Renderer.ledFrame(null))
        for (page in 0 until BrightnessTest.PAGES) check(BrightnessTest.frame(page))
    }

    @Test
    fun chosenMaximumScalesTheFrame() {
        assertEquals(4095, Renderer.ledFrame(weather(), maxLed = 4095).max())
        assertEquals(listOf(2047, 4095), Renderer.MAX_LED_CHOICES)
    }

    @Test
    fun brightnessTestShowsRawSteps() {
        assertEquals(listOf(0, 512, 1023, 2047, 3071, 4095), BrightnessTest.STEPS)
        assertEquals(BrightnessTest.STEPS.toSet(), BrightnessTest.frame(0).toSet())
        BrightnessTest.STEPS.forEachIndexed { i, step ->
            val frame = BrightnessTest.frame(i + 1)
            assertEquals(step, frame[8 * 25 + 12])
            assertTrue(frame.drop(15 * 25).any { it == BrightnessTest.LABEL })
        }
        val pages = (0 until BrightnessTest.PAGES).map { BrightnessTest.frame(it).toList() }
        assertEquals(BrightnessTest.PAGES, pages.toSet().size)
    }

    /** Clipping silently drops pixels, so count them: long forecasts and highs must be complete. */
    @Test
    fun longNumbersAreNotClipped() {
        val lit = mapOf('0' to 12, '1' to 8, '2' to 11, '4' to 9, '-' to 3)
        for (temp in listOf(-12, 104)) {
            val data = Weather(
                Condition.CLEAR, temp, List(3) { Forecast(Condition.CLEAR, temp) }, high = temp, low = temp,
            )
            val digits = temp.toString().sumOf { lit.getValue(it) }
            val sunIcon = "0010001110111110111000100".count { it == '1' }
            assertEquals(3 * (digits + sunIcon), Renderer.frame(data, View.NEXT).count { it > 0 })
            val arrows = 2 * "001000111011111".count { it == '1' }
            assertEquals(arrows + 2 * digits, Renderer.frame(data, View.HILO).count { it > 0 })
        }
    }

    @Test
    fun everyConditionHasItsOwnForecastIcon() {
        val icons = Condition.entries.associateWith { c ->
            Renderer.frame(weather().copy(next = List(3) { Forecast(c, 24) }), View.NEXT).toList()
        }
        assertEquals(icons[Condition.PARTLY], icons[Condition.PARTLY_NIGHT])
        assertEquals(icons[Condition.SNOW], icons[Condition.COLD])
        assertEquals(Condition.entries.size - 2, icons.values.toSet().size)
    }

    /** Same cloud and drift as by day; where the cloud is not, a dim moon instead of the sun. */
    @Test
    fun partlyCloudyNight() {
        // Rows 1 to 9 of the moon alone.
        val moon = listOf(
            "................m........",
            "..............mm.........",
            ".............mmm.........",
            ".............mmm.........",
            "............mmmm.........",
            ".............mmmm........",
            ".............mmmmmmm.....",
            "..............mmmmm......",
            "................m........",
        )
        val puffs = listOf(Triple(-3.4, 1.0, 2.5), Triple(0.4, -0.6, 3.3), Triple(4.0, 1.0, 2.5))
        val drifts = mutableSetOf<Int>()
        for (t in listOf(0.0, 0.35, 1.3, 1.75, 3.9, 5.2)) {
            val day = Renderer.frame(weather(Condition.PARTLY), t = t)
            val night = Renderer.frame(weather(Condition.PARTLY_NIGHT), t = t)
            val drift = Math.round(sin(t * 0.9)).toInt()
            drifts += drift
            for (y in 0 until 25) for (x in 0 until 25) {
                val i = y * 25 + x
                // The cloud with the dark line around it, and the temperature below.
                val cloud = y <= 12 && puffs.any { (px, py, r) -> hypot(x - 10 - drift - px, y - 9 - py) <= r + 1 }
                val expected = when {
                    cloud || y >= 14 -> day[i]
                    moon.getOrNull(y - 1)?.get(x) == 'm' -> 0.7f
                    else -> 0f
                }
                assertEquals("t=$t at $x,$y", expected, night[i], 0f)
            }
            assertTrue("the moon shows at t=$t", night.count { it == 0.7f } >= 4)
        }
        assertEquals(setOf(-1, 0, 1), drifts)
    }

    @Test
    fun sampleWeatherMatchesTheDesignAt24() {
        val sample = sampleWeather(Condition.RAIN, 24, false)
        for (view in View.entries) assertArrayEquals(Renderer.frame(weather(), view), Renderer.frame(sample, view), 0f)
        assertFalse(sample.old)
    }
}
