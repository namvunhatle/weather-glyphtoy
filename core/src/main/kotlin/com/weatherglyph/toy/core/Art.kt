package com.weatherglyph.toy.core

import kotlin.math.abs

/**
 * A dot picture from a .gwf file: "GWF2", width and height in one byte each, then the frame count and the
 * milliseconds per frame in two bytes each (big-endian), then one brightness byte per pixel per frame.
 */
class Art private constructor(
    val width: Int,
    val height: Int,
    val frameMs: Int,
    val frames: List<ByteArray>,
) {
    val durationMs get() = frames.size.toLong() * frameMs

    /**
     * Matrix column and row of the file's first pixel above the temperature: the last frame's lit area ends up
     * centred on [CENTRE_COLUMN] and [CENTRE_ROW].
     */
    val left: Int
    val top: Int

    init {
        val (xs, ys) = litArea(frames.takeLast(1))
        left = CENTRE_COLUMN - (xs.first + xs.last + 1) / 2
        top = CENTRE_ROW - (ys.first + ys.last + 1) / 2
    }

    /**
     * Matrix column and row of the file's first pixel when the picture is shown alone at double size, the same
     * for every frame: the last frame loses as few dots to the circle as possible, then all frames together do,
     * and of those the place nearest the middle wins.
     */
    val wide: Pair<Int, Int> by lazy(::placeWide)

    private fun litArea(of: List<ByteArray>): Pair<IntRange, IntRange> {
        val lit = (0 until width * height).filter { i -> of.any { it[i].toInt() != 0 } }
        return lit.minOf { it % width }..lit.maxOf { it % width } to lit.minOf { it / width }..lit.maxOf { it / width }
    }

    private fun placeWide(): Pair<Int, Int> {
        // In how many frames each pixel is lit: all of them, and the last.
        val all = IntArray(width * height) { i -> frames.count { it[i].toInt() != 0 } }
        val last = IntArray(width * height) { if (frames.last()[it].toInt() != 0) 1 else 0 }
        val lit = all.indices.filter { all[it] > 0 }
        val (xs, ys) = litArea(frames)
        val middleX = Math.floorDiv(Renderer.SIZE - 2 * (xs.last - xs.first + 1) + 1, 2) - 2 * xs.first
        val middleY = Math.floorDiv(Renderer.SIZE - 2 * (ys.last - ys.first + 1) + 1, 2) - 2 * ys.first
        var best = 0 to 0
        var bestScore = Long.MAX_VALUE
        for (x in 1 - 2 * width until Renderer.SIZE) for (y in 1 - 2 * height until Renderer.SIZE) {
            var lostLast = 0L
            var lostAll = 0L
            for (i in lit) {
                for (dot in 0 until 4) {
                    if (!Renderer.inCircle(x + 2 * (i % width) + dot % 2, y + 2 * (i / width) + dot / 2)) {
                        lostLast += last[i]
                        lostAll += all[i]
                    }
                }
            }
            // All three in one number, the most important highest.
            val score = (lostLast shl 40) + (lostAll shl 8) + abs(x - middleX) + abs(y - middleY)
            if (score < bestScore) {
                bestScore = score
                best = x to y
            }
        }
        return best
    }

    companion object {
        private const val HEADER = 10
        private const val CENTRE_COLUMN = 12
        private const val CENTRE_ROW = 8

        /** A picture with nothing brighter than this in its last frame cannot be seen. */
        private const val LIT = 20

        /** Null for anything that is not a whole, visible picture. */
        fun parse(bytes: ByteArray): Art? {
            if (bytes.size < HEADER || !bytes.copyOf(4).contentEquals("GWF2".toByteArray())) return null
            fun u8(i: Int) = bytes[i].toInt() and 0xFF
            fun u16(i: Int) = u8(i) * 256 + u8(i + 1)
            val width = u8(4)
            val height = u8(5)
            val count = u16(6)
            val frameMs = u16(8)
            if (width !in 1..Renderer.SIZE || height !in 1..Renderer.SIZE || count == 0 || frameMs == 0) return null
            val size = width * height
            if (bytes.size.toLong() != HEADER + size.toLong() * count) return null
            val frames = List(count) { bytes.copyOfRange(HEADER + it * size, HEADER + (it + 1) * size) }
            if (frames.last().none { (it.toInt() and 0xFF) > LIT }) return null
            return Art(width, height, frameMs, frames)
        }
    }
}

/** The file in local-art/ that draws this condition, without its extension. */
val Condition.artName
    get() = when (this) {
        Condition.CLEAR -> "clearday"
        Condition.NIGHT -> "clearnight"
        Condition.PARTLY -> "partlycloudy"
        Condition.PARTLY_NIGHT -> "cloudynight"
        Condition.CLOUDY -> "cloudy"
        Condition.OVERCAST -> "overcast"
        Condition.FOG -> "fog"
        Condition.RAIN -> "rainy"
        Condition.STORM -> "thunderstorm"
        Condition.SLEET -> "sleet"
        Condition.SNOW -> "snow"
        Condition.WINDY -> "windy"
        Condition.HOT -> "extremeheat"
        Condition.COLD -> "extremecold"
    }
