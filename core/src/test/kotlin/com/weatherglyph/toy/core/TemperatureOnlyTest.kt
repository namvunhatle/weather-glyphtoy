package com.weatherglyph.toy.core

import com.weatherglyph.toy.core.ToyControllerTest.FakeScheduler
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** "Weather picture: Off": the temperature alone. */
class TemperatureOnlyTest {
    private val size = Renderer.SIZE

    private fun weather(temp: Int, old: Boolean = false) = sampleWeather(Condition.RAIN, temp, old)
    private fun off(weather: Weather?, view: View = View.NOW) = Renderer.frame(weather, view, picture = false)
    private fun lit(frame: FloatArray) = frame.indices.filter { frame[it] > 0 }.map { it % size to it / size }

    /** Every dot the group should have: digits, minus and ring, whether or not the circle would cut them. */
    private fun dots(temp: Int): Int {
        val text = temp.toString()
        val three = text.length > 2
        val glyphs = if (three) Glyphs.TALL else Glyphs.BIG
        val minus = if (three) 10 else 14
        return Glyphs.count(Glyphs.DEGREE) + text.sumOf { if (it == '-') minus else Glyphs.count(glyphs[it - '0']) }
    }

    /** The empty columns at the left of the first digit: BIG's 1 has one. The group is centred by its cells. */
    private fun blank(temp: Int): Int {
        val text = temp.toString()
        if (text.startsWith('-')) return 0
        val glyph = (if (text.length > 2) Glyphs.TALL else Glyphs.BIG)[text[0] - '0']
        return glyph.minOf { row -> row.indexOf('#').takeIf { it >= 0 } ?: row.length }
    }

    @Test
    fun everyValueIsWholeInsideTheCircleAndCentred() {
        for (temp in -40..125) {
            val frame = off(weather(temp))
            val lit = lit(frame)
            // Nothing is lost outside the round matrix.
            assertEquals("$temp", dots(temp), lit.size)
            assertTrue("$temp", lit.all { (x, y) -> Renderer.inCircle(x, y) })
            assertEquals("$temp rows", 7 to 17, lit.minOf { it.second } to lit.maxOf { it.second })
            val left = lit.minOf { it.first } - blank(temp)
            val right = size - 1 - lit.maxOf { it.first }
            assertTrue("$temp: $left and $right", abs(left - right) <= 1)
        }
    }

    @Test
    fun digitsAreSevenWideOrFiveForThreeCharactersAndTheRingFollowsOneDotAfter() {
        for ((temp, width) in listOf(4 to 11, 24 to 20, -5 to 20, -12 to 23, 104 to 23)) {
            val frame = off(weather(temp))
            val lit = lit(frame)
            val left = lit.minOf { it.first }
            assertEquals("$temp", width, lit.maxOf { it.first } - left + 1)
            val ring = left + width - 3
            // The column between the last digit and the ring is empty, and the ring is at the top.
            assertTrue("$temp", lit.none { it.first == ring - 1 })
            val inRing = lit.filter { it.first >= ring }
            assertEquals("$temp", 4, inRing.size)
            assertEquals("$temp", 7 to 9, inRing.minOf { it.second } to inRing.maxOf { it.second })
            assertTrue("$temp", inRing.all { (x, y) -> frame[y * size + x] == 0.7f })
        }
    }

    @Test
    fun thereIsNoPictureAndTheOtherViewsAreUnchanged() {
        val data = weather(24)
        for (condition in Condition.entries) {
            assertArrayEquals(off(data), off(data.copy(condition = condition)), 0f)
        }
        for (view in listOf(View.NEXT, View.HILO)) assertArrayEquals(Renderer.frame(data, view), off(data, view), 0f)
        assertArrayEquals(Renderer.frame(null), off(null), 0f)
    }

    @Test
    fun anOldReadingDims() {
        val bright = off(weather(24))
        val old = off(weather(24, old = true))
        for (i in bright.indices) assertEquals(bright[i] * 0.36f, old[i], 1e-6f)
    }

    private val scheduler = FakeScheduler()
    private val drawn = mutableListOf<IntArray>()
    private var data: Weather? = weather(24)
    private var picture = false
    private val art = Art.parse("GWF2".toByteArray() + byteArrayOf(2, 1, 0, 2, 0, 100) + byteArrayOf(-1, 0, 0, -1))!!
    private val toy = ToyController(
        scheduler, { data }, { true }, { drawn += it }, art = { art }, picture = { picture },
    )

    private fun shown() = Renderer.ledFrame(data, toy.view, picture = false)

    @Test
    fun nothingIsScheduledOnSelectionLongPressOrAlwaysOn() {
        for (reading in listOf(data, null)) {
            data = reading
            drawn.clear()
            toy.start()
            repeat(View.entries.size + 1) {
                assertTrue(scheduler.queue.isEmpty())
                assertArrayEquals(shown(), drawn.last())
                toy.nextView()
            }
            toy.stop()
            toy.aod()
            toy.start()
            assertTrue(scheduler.queue.isEmpty())
            assertArrayEquals(shown(), drawn.last())
            toy.stop()
        }
    }

    @Test
    fun turningThePictureOffCutsAnIntroAndOnAgainShowsIt() {
        picture = true
        toy.start()
        assertTrue(scheduler.queue.isNotEmpty())
        picture = false
        toy.dataChanged()
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(shown(), drawn.last())
        picture = true
        toy.dataChanged()
        assertArrayEquals(Renderer.ledFrame(data, art = art), drawn.last())
    }
}
