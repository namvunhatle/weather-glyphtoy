package com.weatherglyph.toy.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The toy's timing with a picture. */
class ToyArtTest {
    private val scheduler = ToyControllerTest.FakeScheduler()
    private val drawn = mutableListOf<Pair<Long, IntArray>>()
    private var data = sampleWeather(Condition.SNOW, -4, false)

    /** 40 frames of 96 ms like the snow picture, each different. */
    private val snow = Art.parse(
        gwf(12, 12, 96, *Array(40) { n -> IntArray(144) { if (it == 0 || it == 143 || it == n + 1) 255 else 0 } }),
    )!!
    private var picture: Art? = snow
    private var animations = true
    private val toy = ToyController(
        scheduler, { data }, { animations }, { drawn += scheduler.time to it }, art = { picture },
    )

    private fun frame(index: Int) = Renderer.toLed(Renderer.frame(data, art = picture, artFrame = index))
    private fun last() = frame(picture!!.frames.lastIndex)

    @Test
    fun introPlaysOnceAtTheFilesSpeedAndHoldsTheLastFrame() {
        toy.start()
        scheduler.advance(10_000)
        assertTrue(scheduler.queue.isEmpty())
        val start = drawn.first().first
        // 40 frames, then the last one again as the held frame after the full 3840 ms.
        assertEquals(List(41) { start + it * 96L }, drawn.map { it.first })
        for (i in 0 until 40) assertArrayEquals("frame $i", frame(i), drawn[i].second)
        assertArrayEquals(last(), drawn.last().second)
    }

    @Test
    fun alwaysOnShowsOnlyTheLastFrame() {
        toy.aod()
        toy.start()
        assertArrayEquals(last(), drawn.single().second)
        toy.aod()
        assertArrayEquals(last(), drawn.last().second)
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun animationsOffShowsTheLastFrame() {
        animations = false
        toy.start()
        assertArrayEquals(last(), drawn.single().second)
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun oneFramePictureDoesNotAnimate() {
        picture = Art.parse(gwf(12, 12, 96, IntArray(144) { 255 }))
        toy.start()
        assertArrayEquals(last(), drawn.single().second)
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun otherViewsIgnoreThePictureAndReturningReplaysIt() {
        toy.start()
        toy.nextView()
        assertArrayEquals(Renderer.ledFrame(data, View.NEXT), drawn.last().second)
        assertTrue(scheduler.queue.isEmpty())
        toy.nextView()
        toy.nextView()
        assertArrayEquals(frame(0), drawn.last().second)
    }

    @Test
    fun withoutAPictureOurDrawingKeepsItsTwoSeconds() {
        picture = null
        toy.start()
        scheduler.advance(10_000)
        assertTrue(drawn.last().first - drawn.first().first in 2000..2000 + ToyController.FRAME_MS)
        assertArrayEquals(Renderer.ledFrame(data), drawn.last().second)
    }
}
