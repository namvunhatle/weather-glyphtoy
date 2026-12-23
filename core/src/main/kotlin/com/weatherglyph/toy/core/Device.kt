package com.weatherglyph.toy.core

/**
 * The phones the toy draws for, each with its own drawing on its own matrix. The app finds out which one it
 * is on and passes it down.
 */
enum class Device(
    /** Dots along a side of the matrix, which is also the number of rows of a frame. */
    val size: Int,
) {
    PHONE_3(Renderer.SIZE),
    PHONE_4A_PRO(SmallRenderer.SIZE),
    ;

    /** Values in a frame, row by row, as setMatrixFrame wants them. */
    val pixels get() = size * size

    fun inCircle(x: Int, y: Int) = if (this == PHONE_3) Renderer.inCircle(x, y) else SmallRenderer.inCircle(x, y)
}
