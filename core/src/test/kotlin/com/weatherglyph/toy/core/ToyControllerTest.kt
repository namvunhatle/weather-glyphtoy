package com.weatherglyph.toy.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ToyControllerTest {
    internal class FakeScheduler : Scheduler {
        var time = 1000L
        val queue = mutableListOf<Pair<Long, () -> Unit>>()
        override fun now() = time
        override fun post(delayMs: Long, action: () -> Unit) {
            queue += time + delayMs to action
        }
        override fun cancel() = queue.clear()

        fun advance(ms: Long) {
            val end = time + ms
            while (true) {
                val next = queue.filter { it.first <= end }.minByOrNull { it.first } ?: break
                queue.remove(next)
                time = next.first
                next.second()
            }
            time = end
        }
    }

    private val scheduler = FakeScheduler()
    private val drawn = mutableListOf<Pair<Long, IntArray>>()
    private var data: Weather? = sampleWeather(Condition.RAIN, 24, false)
    private var animations = true
    private var maxLed = Renderer.MAX_LED
    private var test = false
    private val toy = ToyController(
        scheduler, { data }, { animations }, { drawn += scheduler.time to it }, { maxLed }, { test },
    )

    private fun still(view: View = View.NOW) = Renderer.ledFrame(data, view, Renderer.STILL_TIME)

    @Test
    fun animatesForTwoSecondsThenHoldsTheStillFrame() {
        toy.start()
        scheduler.advance(1900)
        assertTrue(scheduler.queue.isNotEmpty())
        assertTrue(drawn.size > 20)
        assertFalse(drawn.first().second.contentEquals(drawn[5].second))

        scheduler.advance(200)
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(still(), drawn.last().second)
        assertTrue(drawn.last().first - 1000 in 2000..2000 + ToyController.FRAME_MS)

        val count = drawn.size
        scheduler.advance(60_000)
        assertEquals(count, drawn.size)
    }

    @Test
    fun longPressCyclesNowNextHighLow() {
        toy.start()
        val seen = List(4) { toy.view.also { toy.nextView() } }
        assertEquals(listOf(View.NOW, View.NEXT, View.HILO, View.NOW), seen)
    }

    @Test
    fun forecastViewsAreStillAndReturningToNowAnimatesAgain() {
        toy.start()
        for (view in listOf(View.NEXT, View.HILO)) {
            toy.nextView()
            assertTrue(scheduler.queue.isEmpty())
            assertArrayEquals(still(view), drawn.last().second)
        }
        toy.nextView()
        assertTrue(scheduler.queue.isNotEmpty())
        scheduler.advance(2100)
        assertArrayEquals(still(), drawn.last().second)
    }

    @Test
    fun noReadingBreathesThenHolds() {
        data = null
        toy.start()
        scheduler.advance(500)
        assertFalse(drawn.first().second.contentEquals(drawn.last().second))
        scheduler.advance(2000)
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(still(), drawn.last().second)
    }

    @Test
    fun aodDrawsOneStillFrame() {
        toy.start()
        scheduler.advance(300)
        val count = drawn.size
        toy.aod()
        assertEquals(count + 1, drawn.size)
        assertArrayEquals(still(), drawn.last().second)
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun animationsOffShowsTheStillFrameAtOnce() {
        animations = false
        toy.start()
        assertEquals(1, drawn.size)
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun savedChangeRedrawsAHeldFrameButDoesNotCutTheAnimation() {
        toy.start()
        toy.dataChanged()
        assertTrue(scheduler.queue.isNotEmpty())
        scheduler.advance(2100)
        data = sampleWeather(Condition.FOG, -5, true)
        toy.dataChanged()
        assertArrayEquals(still(), drawn.last().second)
    }

    @Test
    fun lastPartCrossfadesIntoTheStillFrame() {
        for (condition in Condition.entries) {
            data = sampleWeather(condition, 24, false)
            drawn.clear()
            toy.start()
            scheduler.advance(2100)
            val (previous, last) = drawn.takeLast(2).map { it.second }
            assertArrayEquals(still(), last)
            // The final animated frame is at least 90% of the way there.
            last.indices.forEach { assertTrue("$condition", abs(last[it] - previous[it]) <= 410) }
            toy.stop()
        }
    }

    @Test
    fun fadeStartsOnlyInTheLast300Ms() {
        toy.start()
        scheduler.advance(2100)
        val start = drawn.first().first
        for ((time, frame) in drawn.dropLast(1)) {
            val elapsed = time - start
            val plain = Renderer.ledFrame(data, View.NOW, Renderer.STILL_TIME + elapsed / 1000.0)
            if (elapsed <= 1700) assertArrayEquals(plain, frame)
        }
    }

    @Test
    fun aodBeforeStartDrawsOnlyTheStillFrame() {
        toy.aod()
        assertTrue(drawn.isEmpty())
        toy.start()
        assertEquals(1, drawn.size)
        assertArrayEquals(still(), drawn.last().second)
        assertTrue(scheduler.queue.isEmpty())

        // Remembered once only.
        toy.stop()
        toy.start()
        assertTrue(scheduler.queue.isNotEmpty())
    }

    @Test
    fun chosenMaximumAppliesToAnimationAndStill() {
        maxLed = 4095
        toy.start()
        scheduler.advance(2100)
        assertTrue(drawn.all { it.second.max() > 2047 })
        assertEquals(4095, drawn.last().second.max())
    }

    @Test
    fun brightnessTestIsStillAndLongPressStepsThroughIt() {
        test = true
        maxLed = 2047
        toy.start()
        assertTrue(scheduler.queue.isEmpty())
        for (page in 1..BrightnessTest.PAGES) {
            toy.nextView()
            assertArrayEquals(BrightnessTest.frame(page % BrightnessTest.PAGES), drawn.last().second)
        }
        assertEquals(View.NOW, toy.view)
    }

    @Test
    fun switchingTheBrightnessTestOnCutsTheAnimation() {
        toy.start()
        test = true
        toy.dataChanged()
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(BrightnessTest.frame(0), drawn.last().second)
    }

    @Test
    fun stopEndsAllWorkAndResetsTheView() {
        toy.start()
        toy.nextView()
        toy.stop()
        assertEquals(View.NOW, toy.view)
        assertTrue(scheduler.queue.isEmpty())
        val count = drawn.size
        toy.aod()
        toy.dataChanged()
        scheduler.advance(5000)
        assertEquals(count, drawn.size)
    }
}
