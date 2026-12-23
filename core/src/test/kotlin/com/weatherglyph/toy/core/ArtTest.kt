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
    fun centresTheLastFramesLitAreaOnColumn12Row8() {
        // Rows 4..10 have their middle at 7, whatever the earlier frames do; all 12 columns have theirs at 6.
        val art = Art.parse(gwf(12, 12, 96, rows(0), rows(4, 10)))!!
        assertEquals(6 to 1, art.left to art.top)
        // An even number of rows leaves the extra one above.
        assertEquals(5, Art.parse(gwf(12, 12, 96, rows(0, 5)))!!.top)
        // Faint pixels are part of the area too.
        assertEquals(3, Art.parse(gwf(12, 12, 96, rows(4, 10).also { it[0] = 20 }))!!.top)
    }

    @Test
    fun centresANarrowPictureSideways() {
        // Only columns 0..8 of the last frame are lit, with their middle at 4, whatever the earlier frames do.
        val narrow = IntArray(144) { if (it % 12 <= 8) 255 else 0 }
        val art = Art.parse(gwf(12, 12, 96, IntArray(144) { 255 }, narrow))!!
        assertEquals(8, art.left)
        val frame = Renderer.frame(sampleWeather(Condition.RAIN, 24, false), art = art)
        val columns = (0 until 15 * 25).filter { frame[it] > 0 }.map { it % 25 }
        assertEquals(8 to 16, columns.min() to columns.max())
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
        assertNull("only faint", Art.parse(gwf(12, 12, 96, IntArray(144) { 20 })))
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
        // Lit columns 1..11 and rows 0..11, both with their middle rounded up to 6.
        assertEquals(1f, frame[2 * 25 + 7], 0f)
        assertEquals(128 / 255f, frame[13 * 25 + 17], 1e-6f)
        val lit = (0 until 15 * 25).count { frame[it] > 0 }
        assertEquals(2, lit)
        // The temperature below is untouched, and the other views ignore the picture.
        val ours = Renderer.frame(weather)
        assertArrayEquals(ours.copyOfRange(15 * 25, 625), frame.copyOfRange(15 * 25, 625), 0f)
        for (view in listOf(View.NEXT, View.HILO)) {
            assertArrayEquals(Renderer.frame(weather, view), Renderer.frame(weather, view, art = art), 0f)
        }
        assertEquals(0.36f, Renderer.frame(weather.copy(old = true), art = art)[2 * 25 + 7], 1e-6f)
    }

    @Test
    fun aPictureTooTallForItsPlaceStopsAboveTheTemperature() {
        // The last frame puts the file's first row on matrix row 8, so rows 7 to 11 of the file have no place.
        val art = Art.parse(gwf(12, 12, 96, IntArray(144) { 255 }, rows(0)))!!
        val frame = Renderer.frame(sampleWeather(Condition.RAIN, 24, false), art = art, artFrame = 0)
        assertEquals(setOf(8, 9, 10, 11, 12, 13, 14, 16, 17, 18, 19, 20), (0 until 625).filter { frame[it] > 0 }.map { it / 25 }.toSet())
    }

    @Test
    fun everyConditionHasItsOwnFileName() {
        assertEquals(14, Condition.entries.map { it.artName }.toSet().size)
    }
}
