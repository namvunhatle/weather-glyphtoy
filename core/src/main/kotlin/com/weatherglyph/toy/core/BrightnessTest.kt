package com.weatherglyph.toy.core

/**
 * Raw LED values for finding the real maximum on a phone. Page 0 shows every step as a stripe, dimmest
 * on the left; each following page shows one step as a block with its number below. These values are
 * sent as they are: the maximum chosen on the debug screen does not scale them. The Phone (4a) Pro, with no
 * button to turn pages and no room for the numbers, only has page 0.
 */
object BrightnessTest {
    val STEPS = listOf(0, 512, 1023, 2047, 3071, 4095)
    val PAGES = STEPS.size + 1

    /** Bright enough to read whether the real maximum is 2047 or 4095. */
    const val LABEL = 1023

    fun frame(page: Int, device: Device = Device.PHONE_3): IntArray {
        val b = IntArray(device.pixels)
        fun fill(xs: IntRange, ys: IntRange, v: Int) {
            for (y in ys) for (x in xs) if (device.inCircle(x, y)) b[y * device.size + x] = v
        }
        if (device == Device.PHONE_4A_PRO) {
            STEPS.forEachIndexed { i, v -> fill(1 + i * 2..1 + i * 2, 4..8, v) }
        } else if (page == 0) {
            STEPS.forEachIndexed { i, v -> fill(1 + i * 4..3 + i * 4, 9..15, v) }
        } else {
            val step = STEPS[page - 1]
            fill(5..19, 4..11, step)
            val text = step.toString()
            val left = (Renderer.SIZE - (text.length * 4 - 1)) / 2
            text.forEachIndexed { i, ch ->
                Renderer.D3.getValue(ch).forEachIndexed { p, bit ->
                    if (bit == '1') {
                        val x = left + i * 4 + p % 3
                        fill(x..x, 15 + p / 3..15 + p / 3, LABEL)
                    }
                }
            }
        }
        return b
    }
}
