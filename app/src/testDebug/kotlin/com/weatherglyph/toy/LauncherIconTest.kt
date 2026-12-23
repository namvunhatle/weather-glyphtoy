package com.weatherglyph.toy

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.weatherglyph.toy.core.Art
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The app icon. It is made from local-art/partlycloudy.gwf when that is there and from icon-own.json when not,
 * so running the tests with and without local-art/ checks both.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LauncherIconTest {
    private val app = RuntimeEnvironment.getApplication()
    private val picture = File("../local-art/partlycloudy.gwf")

    private fun icon() = app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable

    /** The dots the icon should have, as columns and rows of the source drawing. */
    private fun source(): List<Pair<Int, Int>> {
        if (picture.exists()) {
            val art = Art.parse(picture.readBytes())!!
            val frame = art.frames.last()
            return frame.indices.filter { frame[it].toInt() != 0 }.map { it % art.width to it / art.width }
        }
        val rows = JSONArray(File("icon-own.json").readText())
        return (0 until rows.length()).flatMap { y ->
            rows.getString(y).mapIndexedNotNull { x, c -> (x to y).takeIf { c == '#' } }
        }
    }

    /** A layer on its own, all 108dp of it, at 10 pixels to the dp. */
    private fun layer(drawable: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, 1080, 1080)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    @Test
    fun `the icon is adaptive, with a monochrome layer`() {
        val icon = icon()
        assertNotNull(icon.background)
        assertNotNull(icon.foreground)
        assertNotNull(icon.monochrome)
        assertEquals(Color.BLACK, layer(icon.background).getPixel(540, 540))
    }

    @Test
    fun `the foreground is the source drawing, inside the safe circle`() {
        val dots = source()
        val left = dots.minOf { it.first }
        val right = dots.maxOf { it.first }
        val top = dots.minOf { it.second }
        val bottom = dots.maxOf { it.second }
        val cell = 0.62 * 720 / maxOf(right - left + 1, bottom - top + 1)
        for (drawable in listOf(icon().foreground, icon().monochrome!!)) {
            val bitmap = layer(drawable)
            // Every lit pixel belongs to a dot of the source, and every dot is there.
            val seen = mutableSetOf<Pair<Int, Int>>()
            for (y in 0 until 1080) for (x in 0 until 1080) {
                if (Color.alpha(bitmap.getPixel(x, y)) < 128) continue
                assertTrue("outside the 66dp safe circle", hypot(x + 0.5 - 540, y + 0.5 - 540) <= 330)
                val column = (x + 0.5 - 540) / cell + (left + right) / 2.0
                val row = (y + 0.5 - 540) / cell + (top + bottom) / 2.0
                val dot = column.roundToInt() to row.roundToInt()
                assertTrue("no dot at $dot", dot in dots)
                assertTrue("not round", hypot(column - dot.first, row - dot.second) <= 0.45)
                seen += dot
            }
            assertEquals(dots.toSet(), seen)
        }
    }

    /**
     * Writes build/screens/icon-nothing.png or icon-own.png: circle and rounded square, large and 48dp, then
     * themed in the same four.
     */
    @Test
    fun drawsTheIcon() {
        val icon = icon()
        val themed = icon.monochrome!!.mutate().apply { setTint(Color.rgb(210, 232, 255)) }
        val sheet = Bitmap.createBitmap(1400, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(216, 216, 216))

        fun draw(left: Float, top: Float, size: Int, round: Boolean, themedIcon: Boolean) {
            val visible = Path()
            if (round) {
                visible.addOval(0f, 0f, size.toFloat(), size.toFloat(), Path.Direction.CW)
            } else {
                visible.addRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.24f, size * 0.24f, Path.Direction.CW)
            }
            canvas.save()
            canvas.translate(left, top)
            canvas.clipPath(visible)
            // The layers reach a quarter of the visible size past each edge.
            val layers = if (themedIcon) listOf(themed) else listOf(icon.background, icon.foreground)
            if (themedIcon) canvas.drawPaint(Paint().apply { color = Color.rgb(38, 62, 92) })
            for (drawable in layers) {
                drawable.setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4)
                drawable.draw(canvas)
            }
            canvas.restore()
        }
        for ((row, themedIcon) in listOf(false, true).withIndex()) {
            val top = 40f + row * 480
            draw(40f, top, 400, true, themedIcon)
            draw(480f, top, 400, false, themedIcon)
            // 48dp at xxhdpi.
            draw(940f, top + 128, 144, true, themedIcon)
            draw(1140f, top + 128, 144, false, themedIcon)
        }
        val name = if (picture.exists()) "icon-nothing" else "icon-own"
        val out = File(System.getProperty("screens.dir"), "$name.png").apply { parentFile!!.mkdirs() }
        out.outputStream().use { assertTrue(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }
}
