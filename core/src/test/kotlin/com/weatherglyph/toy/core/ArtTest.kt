package com.weatherglyph.toy.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

/** A .gwf file as bytes. Each frame is [width] * [height] brightness values. */
internal fun gwf(width: Int, height: Int, frameMs: Int, vararg frames: IntArray): ByteArray =
    "GWF2".toByteArray() +
        byteArrayOf(width.toByte(), height.toByte(), 0, frames.size.toByte(), (frameMs shr 8).toByte(), frameMs.toByte()) +
        frames.flatMap { frame -> frame.map { it.toByte() } }.toByteArray()

class ArtTest {
    private fun rows(vararg lit: Int) = IntArray(144) { if (it / 12 in lit) 255 else 0 }

    @Test
    fun readsTheHeaderAndFrames() {
        val art = Art.parse(gwf(12, 12, 300, rows(0), rows(4, 5, 6)))!!
        assertEquals(12, art.width)
        assertEquals(12, art.height)
        assertEquals(300, art.frameMs)
        assertEquals(2, art.frames.size)
        assertEquals(600L, art.durationMs)
    }

    @Test
    fun centresTheLastFramesLitRowsOnRow7() {
        // Lit rows 4..10 are 7 high: they start at 7 - 3 = 4 on the matrix, whatever the earlier frames do.
        assertEquals(0, Art.parse(gwf(12, 12, 96, rows(0), rows(4, 10)))!!.top)
        // Lit rows 0..5 are 6 high and start at 7 - 3 = 4.
        assertEquals(4, Art.parse(gwf(12, 12, 96, rows(0, 5)))!!.top)
        // Very faint pixels do not count.
        val faint = rows(4, 10).also { it[0] = 20 }
        assertEquals(0, Art.parse(gwf(12, 12, 96, faint))!!.top)
    }

    @Test
    fun damagedFilesAreRefused() {
        val good = gwf(12, 12, 96, rows(5), rows(6))
        assertNotNull(Art.parse(good))
        for (length in 0 until good.size) assertNull("cut at $length", Art.parse(good.copyOf(length)))
        assertNull(Art.parse(good + 0))
        fun with(index: Int, value: Int) = good.copyOf().also { it[index] = value.toByte() }
        assertNull("magic", Art.parse(with(3, '1'.code)))
        assertNull("width 0", Art.parse(with(4, 0)))
        assertNull("too wide", Art.parse(with(4, 200)))
        assertNull("height 0", Art.parse(with(5, 0)))
        assertNull("huge frame count", Art.parse(with(6, 255)))
        assertNull("no frames", Art.parse(good.copyOf(10).also { it[7] = 0 }))
        assertNull("no duration", Art.parse(with(9, 0)))
        assertNull("nothing visible", Art.parse(gwf(12, 12, 96, rows(5), rows())))
        val random = Random(1)
        repeat(2000) { Art.parse("GWF2".toByteArray() + random.nextBytes(random.nextInt(0, 300))) }
    }

    @Test
    fun nowViewPlacesThePictureAboveTheTemperature() {
        val pixels = IntArray(144) { 0 }.also {
            it[1] = 255
            it[11 * 12 + 11] = 128
        }
        val art = Art.parse(gwf(12, 12, 96, pixels))!!
        val weather = sampleWeather(Condition.RAIN, 24, false)
        val frame = Renderer.frame(weather, art = art)
        // Lit rows 0..11 are 12 high, so they start at row 1.
        assertEquals(1f, frame[1 * 25 + 7], 0f)
        assertEquals(128 / 255f, frame[12 * 25 + 17], 1e-6f)
        val lit = (0 until 13 * 25).count { frame[it] > 0 }
        assertEquals(2, lit)
        // The temperature below is untouched, and the other views ignore the picture.
        val ours = Renderer.frame(weather)
        assertArrayEquals(ours.copyOfRange(14 * 25, 625), frame.copyOfRange(14 * 25, 625), 0f)
        for (view in listOf(View.NEXT, View.HILO)) {
            assertArrayEquals(Renderer.frame(weather, view), Renderer.frame(weather, view, art = art), 0f)
        }
        assertEquals(0.36f, Renderer.frame(weather.copy(old = true), art = art)[1 * 25 + 7], 1e-6f)
    }

    @Test
    fun everyConditionHasItsOwnFileName() {
        assertEquals(14, Condition.entries.map { it.artName }.toSet().size)
    }
}
