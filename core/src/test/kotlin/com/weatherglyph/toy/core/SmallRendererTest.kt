package com.weatherglyph.toy.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * The 13x13 drawing of the Phone (4a) Pro. resources/frames13.txt was made from the approved drawings
 * (glyph13.json for icons and digits, small13.py for positions and brightness), not from the Kotlin: a
 * condition (OFF for "Show: Temp"), a temperature and 169 dots, '#' full, 'o' 0.6 and '+' 0.35. Since then the
 * temperature under the icon, from row 7 down, has been dimmed to 0.5.
 */
class SmallRendererTest {
    private val values = mapOf('.' to 0f, '#' to 1f, 'o' to 0.6f, '+' to 0.35f)

    private fun weather(condition: Condition, temp: Int, old: Boolean = false) = sampleWeather(condition, temp, old)

    private fun draw(weather: Weather?, picture: Boolean = true) =
        Renderer.frame(weather, show = if (picture) Show.BOTH else Show.TEMP, device = Device.PHONE_4A_PRO)

    private fun lit(frame: FloatArray) = frame.indices.filter { frame[it] > 0f }
    private fun rows(frame: FloatArray) = lit(frame).map { it / 13 }.toSet()

    @Test
    fun `every frame is as approved`() {
        val lines = javaClass.getResource("/frames13.txt")!!.readText().lines().filter { it.isNotEmpty() }
        val seen = mutableSetOf<String>()
        for (line in lines) {
            val (name, temp, dots) = line.split(" ")
            val picture = name != "OFF"
            val condition = if (picture) Condition.valueOf(name) else Condition.RAIN
            seen += name
            assertArrayEquals(
                "$name $temp",
                FloatArray(169) { values.getValue(dots[it]).let { v -> if (picture && it >= 7 * 13 && v > 0) 0.5f else v } },
                draw(weather(condition, temp.toInt()), picture), 0f,
            )
        }
        assertEquals(Condition.entries.map { it.name }.toSet() + "OFF", seen)
    }

    @Test
    fun `the circle has the rows of the matrix`() {
        val widths = (0 until 13).map { y -> (0 until 13).count { Device.PHONE_4A_PRO.inCircle(it, y) } }
        assertEquals(listOf(5, 9, 11, 11, 13, 13, 13, 13, 13, 11, 11, 9, 5), widths)
    }

    @Test
    fun `no temperature loses a dot to the circle, and row 6 stays empty under the icon`() {
        // A lost dot would make the count differ from the same characters alone, which are counted per glyph.
        val small = mapOf(
            '0' to 12, '1' to 6, '2' to 11, '3' to 11, '4' to 9, '5' to 11, '6' to 12, '7' to 7, '8' to 13,
            '9' to 12, '-' to 2,
        )
        for (condition in Condition.entries) {
            val icon = lit(draw(weather(condition, 0))).count { it / 13 < 6 }
            for (temp in -99..199) {
                val frame = draw(weather(condition, temp))
                val expected = icon + temp.toString().sumOf { small.getValue(it) } + 1
                assertEquals("$condition $temp", expected, lit(frame).size)
                assertTrue("$condition $temp", 6 !in rows(frame))
                lit(frame).forEach { assertTrue(Device.PHONE_4A_PRO.inCircle(it % 13, it / 13)) }
            }
        }
    }

    @Test
    fun `an old reading is dimmed as on the Phone (3)`() {
        for (picture in listOf(true, false)) {
            val fresh = draw(weather(Condition.OVERCAST, -12), picture)
            val old = draw(weather(Condition.OVERCAST, -12, old = true), picture)
            assertArrayEquals(FloatArray(169) { (fresh[it] * 0.36).toFloat() }, old, 0f)
        }
    }

    @Test
    fun `with no reading quiet dashes stand where the digits would`() {
        val digits = rows(draw(weather(Condition.CLEAR, 88))).filter { it > 6 }
        val pictured = draw(null)
        assertTrue(rows(pictured).all { it in digits })
        val alone = draw(null, picture = false)
        assertEquals(setOf(6), rows(alone))
        for (frame in listOf(pictured, alone)) {
            assertTrue(lit(frame).isNotEmpty())
            assertTrue(frame.all { it == 0f || it == 0.6f })
            lit(frame).forEach { assertTrue(Device.PHONE_4A_PRO.inCircle(it % 13, it / 13)) }
        }
    }

    @Test
    fun `neither a picture file nor the view or the time changes the drawing`() {
        val art = Art.parse("GWF2".toByteArray() + byteArrayOf(2, 1, 0, 1, 0, 100) + byteArrayOf(-1, -1))!!
        val data = weather(Condition.RAIN, 24)
        val still = draw(data)
        for (view in View.entries) {
            assertArrayEquals(still, Renderer.frame(data, view, t = 7.0, art = art, device = Device.PHONE_4A_PRO), 0f)
        }
        assertEquals(169, Renderer.ledFrame(data, device = Device.PHONE_4A_PRO).size)
    }

    @Test
    fun `the Phone (3) is what is drawn unless another is named`() {
        val data = weather(Condition.RAIN, 24)
        assertArrayEquals(Renderer.ledFrame(data), Renderer.ledFrame(data, device = Device.PHONE_3))
        assertEquals(625, Renderer.ledFrame(data).size)
        assertEquals(625 to 169, Device.PHONE_3.pixels to Device.PHONE_4A_PRO.pixels)
    }

    @Test
    fun `the toy shows the still view only and ignores the button`() {
        val scheduler = ToyControllerTest.FakeScheduler()
        val drawn = mutableListOf<IntArray>()
        var data: Weather? = weather(Condition.RAIN, 24)
        var show = Show.BOTH
        val toy = ToyController(
            scheduler, { data }, { true }, { drawn += it },
            art = { error("Nothing's pictures are not for this matrix") },
            show = { show },
            device = Device.PHONE_4A_PRO,
        )
        fun still() = Renderer.ledFrame(data, show = show, device = Device.PHONE_4A_PRO)
        toy.start()
        assertArrayEquals(still(), drawn.single())
        assertTrue(scheduler.queue.isEmpty())
        toy.nextView()
        assertEquals(View.NOW, toy.view)
        assertEquals(1, drawn.size)
        data = null
        toy.aod()
        assertArrayEquals(still(), drawn.last())
        show = Show.TEMP
        data = weather(Condition.SNOW, -4)
        toy.dataChanged()
        assertArrayEquals(still(), drawn.last())
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun `the brightness test fits the small matrix`() {
        val drawn = mutableListOf<IntArray>()
        val toy = ToyController(
            ToyControllerTest.FakeScheduler(), { null }, { true }, { drawn += it },
            brightnessTest = { true }, device = Device.PHONE_4A_PRO,
        )
        toy.start()
        toy.nextView()
        val page = drawn.single()
        assertEquals(169, page.size)
        assertEquals(BrightnessTest.STEPS.toSet(), page.toSet())
        page.indices.filter { page[it] > 0 }.forEach { assertTrue(Device.PHONE_4A_PRO.inCircle(it % 13, it / 13)) }
    }

    @Test
    fun `a session binds, ticks and unbinds with 169 values`() {
        val drawn = mutableListOf<IntArray>()
        var opened: DetachableCallback? = null
        var closed = 0
        val link = object : GlyphLink {
            override fun open(callback: DetachableCallback) {
                opened = callback
            }
            override fun register() = true
            override fun draw(frame: IntArray) {
                drawn += frame
            }
            override fun close() {
                closed++
            }
        }
        var temp = 24
        var refreshes = 0
        val session = ToySession(
            link = link,
            newController = { draw ->
                ToyController(
                    ToyControllerTest.FakeScheduler(), { weather(Condition.RAIN, temp) }, { true }, draw,
                    device = Device.PHONE_4A_PRO,
                )
            },
            watchData = { {} },
            log = {},
            refresh = { refreshes++ },
            device = Device.PHONE_4A_PRO,
        )
        fun still() = Renderer.ledFrame(weather(Condition.RAIN, temp), device = Device.PHONE_4A_PRO)

        session.bind()
        session.onEvent(ToySession.EVENT_AOD)
        opened!!.onConnected()
        assertArrayEquals(still(), drawn.single())
        temp = 25
        session.onEvent(ToySession.EVENT_AOD)
        assertArrayEquals(still(), drawn.last())
        session.onEvent(ToySession.EVENT_CHANGE)
        assertEquals(2, drawn.size)
        assertEquals(3, refreshes)
        session.unbind()
        assertArrayEquals(IntArray(169), drawn.last())
        assertEquals(1, closed)
        assertTrue(drawn.all { it.size == 169 })
    }

    /** Writes build/toy-4a-pro.png: every condition and temperature shape on the 13x13 matrix. */
    @Test
    fun drawsTheSmallMatrix() {
        val temps = listOf(18, 19, 24, 21, 22, 18, 23, 19, -2, 1, 12, 17, 41, -12)
        val shown = Condition.entries.mapIndexed { i, c -> "$c ${temps[i]}°" to draw(weather(c, temps[i])) } +
            listOf(7, -4, -12, 100, -10).map { "RAIN $it°" to draw(weather(Condition.RAIN, it)) } +
            listOf(24, 31, 10, 58, 90, 7, -4, -12, 104, 111).map { "off $it°" to draw(weather(Condition.RAIN, it), false) } +
            listOf(
                "no reading" to draw(null), "no reading, off" to draw(null, false),
                "old 24°" to draw(weather(Condition.RAIN, 24, old = true)),
                "old, off 24°" to draw(weather(Condition.RAIN, 24, old = true), false),
            )
        val cell = 210
        val columns = 7
        val rows = (shown.size + columns - 1) / columns
        val image = BufferedImage(columns * cell, rows * (cell + 26), BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = Color(0x1C1C1E)
        g.fillRect(0, 0, image.width, image.height)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 15)
        val unit = 12
        shown.forEachIndexed { n, (name, frame) ->
            val left = n % columns * cell + (cell - 13 * unit) / 2
            val top = n / columns * (cell + 26) + (cell - 13 * unit) / 2
            g.color = Color.BLACK
            g.fillOval(left - 14, top - 14, 13 * unit + 28, 13 * unit + 28)
            for (i in frame.indices) {
                if (!Device.PHONE_4A_PRO.inCircle(i % 13, i / 13)) continue
                val level = (28 + frame[i] * 227).toInt()
                g.color = Color(level, level, level)
                g.fillRect(left + i % 13 * unit + 1, top + i / 13 * unit + 1, unit - 2, unit - 2)
            }
            g.color = Color.WHITE
            g.drawString(name, left, top + 13 * unit + 36)
        }
        g.dispose()
        val out = File("../build/toy-4a-pro.png")
        out.parentFile.mkdirs()
        assertTrue(ImageIO.write(image, "png", out))
    }
}
