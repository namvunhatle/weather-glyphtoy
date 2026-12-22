package com.weatherglyph.toy.core

/**
 * A dot picture from a .gwf file: "GWF2", width and height in one byte each, then the frame count and the
 * milliseconds per frame in two bytes each (big-endian), then one brightness byte per pixel per frame.
 */
class Art private constructor(
    val width: Int,
    val height: Int,
    val frameMs: Int,
    val frames: List<ByteArray>,
    /** Matrix row of the file's first row: the last frame's lit rows end up centred on [CENTRE_ROW]. */
    val top: Int,
) {
    val durationMs get() = frames.size.toLong() * frameMs

    companion object {
        private const val HEADER = 10
        private const val CENTRE_ROW = 7

        /** Fainter pixels do not count towards the picture's height. */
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
            val lit = frames.last().indices.filter { (frames.last()[it].toInt() and 0xFF) > LIT }.map { it / width }
            if (lit.isEmpty()) return null
            val top = CENTRE_ROW - (lit.last() - lit.first() + 1) / 2 - lit.first()
            return Art(width, height, frameMs, frames, top)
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
