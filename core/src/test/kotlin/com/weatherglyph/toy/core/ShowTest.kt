package com.weatherglyph.toy.core

import com.weatherglyph.toy.core.ToyControllerTest.FakeScheduler
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.imageio.ImageIO

/** The three choices of "Show". The checks on Nothing's pictures only run with local-art/. */
class ShowTest {
    private val temps = -99..199

    private fun picture(condition: Condition) =
        File("../local-art/${condition.artName}.gwf").takeIf { it.exists() }?.let { Art.parse(it.readBytes()) }

    /** A full 12x12 picture whose first frame is larger than its last, to hold without local-art/. */
    private val standIn = Art.parse(gwf(12, 12, 96, IntArray(144) { 255 }, IntArray(144) { if (it % 13 == 0) 255 else 0 }))!!

    private fun weather(condition: Condition, temp: Int, old: Boolean = false) = sampleWeather(condition, temp, old)

    private fun lit(frame: FloatArray) = frame.indices.filter { frame[it] > 0 }

    /** The pictures a condition can have: none, so our drawing, the stand-in, and Nothing's. */
    private fun pictures(condition: Condition) = listOfNotNull(null, standIn, picture(condition)).distinct() +
        if (picture(condition) == null) emptyList() else listOf(null)

    /** Lit dots of the 3x5 digits and the degree dot. */
    private fun dots(temp: Int) = temp.toString().sumOf { ch -> Renderer.D3.getValue(ch).count { it == '1' } } + 1

    private fun iconDots(condition: Condition) = SmallRenderer.iconDots(condition).size

    @Test
    fun `Both keeps the picture at full brightness above a whole, dim temperature that nothing touches`() {
        for (condition in Condition.entries) for (art in pictures(condition).distinct()) {
            val frames = if (art == null) {
                (0..20).map { Renderer.STILL_TIME + it / 10.0 to 0 }
            } else {
                art.frames.indices.map { Renderer.STILL_TIME to it }
            }
            for ((t, index) in frames) {
                for (temp in if (index == frames.last().second && t == frames.last().first) temps else listOf(-99, 24)) {
                    val frame = Renderer.frame(weather(condition, temp), t = t, art = art, artFrame = index)
                    val name = "$condition $temp frame $index at $t"
                    val below = lit(frame).filter { it / 25 >= 15 }
                    // Row 15 is empty, so that no dot of the picture touches one of the digits.
                    assertTrue(name, below.all { it / 25 in 16..20 })
                    assertEquals(name, dots(temp), below.size)
                    assertTrue(name, below.all { frame[it] == 0.55f && Renderer.inCircle(it % 25, it / 25) })
                    assertTrue(name, lit(frame).all { Renderer.inCircle(it % 25, it / 25) })
                }
            }
            // The held frame: the picture is brighter than the temperature.
            val held = Renderer.frame(weather(condition, 24), art = art)
            assertTrue("$condition", (0 until 15 * 25).maxOf { held[it] } > 0.9f || art == null)
            assertTrue("$condition", (0 until 15 * 25).maxOf { held[it] } > 0.55f)
            // An old reading is dimmed as before, and the dim part can still be seen.
            val old = Renderer.ledFrame(weather(condition, 24, old = true), art = art)
            assertTrue("$condition", (16 * 25 until 21 * 25).filter { old[it] > 0 }.all { old[it] == 405 })
            assertEquals("$condition", dots(24), (16 * 25 until 21 * 25).count { old[it] > 0 })
        }
    }

    @Test
    fun `the temperature is centred in rows 16 to 20 with the degree dot after it`() {
        val frame = Renderer.frame(weather(Condition.CLEAR, 24))
        val below = lit(frame).filter { it >= 15 * 25 }.map { it % 25 to it / 25 }
        // Two digits from column 9 to 15, and the dot after one empty column.
        assertEquals(9, below.minOf { it.first })
        assertEquals(17, below.maxOf { it.first })
        assertEquals(listOf(17 to 16), below.filter { it.first > 15 })
    }

    @Test
    fun `Weather shows the picture alone at double size, or our icon`() {
        for (condition in Condition.entries) {
            val data = weather(condition, 24)
            val icon = Renderer.frame(data, show = Show.WEATHER)
            assertEquals("$condition", 4 * iconDots(condition), lit(icon).size)
            // Its lit area is in the middle, the same however long the temperature is.
            val xs = lit(icon).map { it % 25 }
            val ys = lit(icon).map { it / 25 }
            assertTrue("$condition", xs.min() - (24 - xs.max()) in 0..1)
            assertTrue("$condition", ys.min() - (24 - ys.max()) in 0..1)
            assertArrayEquals(icon, Renderer.frame(weather(condition, -99), t = 9.0, show = Show.WEATHER), 0f)

            val art = picture(condition) ?: continue
            for (index in art.frames.indices) {
                val frame = Renderer.frame(data, art = art, artFrame = index, show = Show.WEATHER)
                assertTrue(lit(frame).all { Renderer.inCircle(it % 25, it / 25) })
                assertArrayEquals(frame, Renderer.frame(weather(condition, 188), art = art, artFrame = index, show = Show.WEATHER), 0f)
            }
            val last = art.frames.last().count { it.toInt() != 0 }
            assertEquals("$condition: the last frame loses no dot", 4 * last, lit(Renderer.frame(data, art = art, show = Show.WEATHER)).size)
        }
    }

    @Test
    fun `one offset serves every frame, keeping the last whole and losing as little as it can`() {
        // A dot in each corner of the last frame cannot be whole at double size in the middle of a circle.
        val art = Art.parse(gwf(12, 12, 96, IntArray(144) { 255 }, IntArray(144) { if (it == 0 || it == 11) 255 else 0 }))!!
        val frame = Renderer.frame(weather(Condition.RAIN, 24), art = art, artFrame = 1, show = Show.WEATHER)
        assertEquals(8, lit(frame).size)
    }

    /** As on the approved page. */
    @Test
    fun `the offsets are those of the approved drawings`() {
        assumeTrue(File("../local-art").isDirectory)
        val approved = mapOf(
            Condition.CLEAR to (0 to 0), Condition.NIGHT to (0 to 1), Condition.PARTLY to (-3 to 0),
            Condition.PARTLY_NIGHT to (0 to -1), Condition.CLOUDY to (0 to 0), Condition.OVERCAST to (-1 to -1),
            Condition.FOG to (-2 to -2), Condition.RAIN to (0 to -1), Condition.STORM to (0 to 0),
            Condition.SLEET to (-1 to -2), Condition.SNOW to (0 to 1), Condition.WINDY to (0 to 0),
            Condition.HOT to (0 to 0), Condition.COLD to (0 to 0),
        )
        assertEquals(approved, Condition.entries.associateWith { picture(it)!!.wide })
    }

    /** Writes build/weather-lost-dots.txt: what the circle cuts from each moving picture at double size. */
    @Test
    fun `lists the dots lost by the moving pictures`() {
        assumeTrue(File("../local-art").isDirectory)
        val lines = Condition.entries.mapNotNull { condition ->
            val art = picture(condition)!!
            if (art.frames.size == 1) return@mapNotNull null
            val lost = art.frames.indices.map { i ->
                val drawn = Renderer.frame(weather(condition, 24), art = art, artFrame = i, show = Show.WEATHER)
                4 * art.frames[i].count { it.toInt() != 0 } - lit(drawn).size
            }
            assertEquals("$condition", 0, lost.last())
            "${condition.artName}: ${lost.sum()} dots over ${lost.count { it > 0 }} of ${lost.size} frames, " +
                "at most ${lost.max()} in one, last frame ${lost.last()}"
        }
        File("../build").mkdirs()
        File("../build/weather-lost-dots.txt").writeText(lines.joinToString("\n", postfix = "\n"))
    }

    @Test
    fun `on the (4a) Pro every choice stays in the circle, Weather is the icon alone in the middle`() {
        val device = Device.PHONE_4A_PRO
        for (condition in Condition.entries) {
            val alone = Renderer.frame(weather(condition, 24), show = Show.WEATHER, device = device)
            assertEquals("$condition", iconDots(condition), lit(alone).size)
            assertTrue(lit(alone).all { device.inCircle(it % 13, it / 13) })
            val xs = lit(alone).map { it % 13 }
            val ys = lit(alone).map { it / 13 }
            assertTrue("$condition", (12 - xs.max()) - xs.min() in 0..1)
            assertTrue("$condition", (12 - ys.max()) - ys.min() in 0..1)
            for (temp in temps) {
                val data = weather(condition, temp)
                assertArrayEquals(alone, Renderer.frame(data, show = Show.WEATHER, device = device), 0f)
                val both = Renderer.frame(data, device = device)
                val below = lit(both).filter { it / 13 > 6 }
                assertTrue("$condition $temp", lit(both).none { it / 13 == 6 })
                assertTrue("$condition $temp", below.all { both[it] == 0.5f })
                assertTrue("$condition $temp", lit(both).filter { it / 13 < 6 }.maxOf { both[it] } > 0.5f)
                for (show in Show.entries) {
                    val frame = Renderer.frame(data, show = show, device = device)
                    assertTrue(lit(frame).all { device.inCircle(it % 13, it / 13) })
                }
            }
            val old = Renderer.ledFrame(weather(condition, 24, old = true), device = device)
            assertEquals(368, (7 * 13 until 169).maxOf { old[it] })
        }
    }

    @Test
    fun `with no reading every choice shows the quiet dashes`() {
        for (device in Device.entries) for (show in Show.entries) {
            val frame = Renderer.frame(null, show = show, device = device)
            assertTrue("$device $show", lit(frame).isNotEmpty())
            if (device == Device.PHONE_3) assertArrayEquals(Renderer.frame(null), frame, 0f)
        }
        val pro = Device.PHONE_4A_PRO
        assertArrayEquals(
            Renderer.frame(null, show = Show.TEMP, device = pro),
            Renderer.frame(null, show = Show.WEATHER, device = pro), 0f,
        )
    }

    /** Taken from main at 9e73b8b, before "Show": the temperature alone and the other two views. */
    @Test
    fun `Temp and the other two views are as they were`() {
        fun hash(frames: (add: (IntArray) -> Unit) -> Unit): String {
            val digest = MessageDigest.getInstance("SHA-256")
            frames { frame ->
                val bytes = ByteBuffer.allocate(frame.size * 4)
                frame.forEach { bytes.putInt(it) }
                digest.update(bytes.array())
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
        fun every(run: (Weather) -> Unit) {
            for (c in Condition.entries) for (t in temps) for (old in listOf(false, true)) run(weather(c, t, old))
        }
        fun temp(device: Device) = hash { add ->
            every { add(Renderer.ledFrame(it, show = Show.TEMP, device = device)) }
            add(Renderer.ledFrame(null, show = Show.TEMP, device = device))
        }
        assertEquals("a83e8dc24827094a224f2c7d13402e9815aa02152ba1831cd7aa6af058d185d8", temp(Device.PHONE_3))
        assertEquals("bff4116e51db12327672520d544c82fd00ebc215faa0fa70af52386d171f3a9c", temp(Device.PHONE_4A_PRO))
        for (show in Show.entries) {
            fun view(view: View) = hash { add -> every { add(Renderer.ledFrame(it, view, show = show)) } }
            assertEquals("e607040b56de9a2d7e296883dd2774e35686bf5d6f3e85b3617fffc13273ea0d", view(View.NEXT))
            assertEquals("5c9634846240e6b71943757438eaa4628552890da1d6fa3fad0a9b98913d2d6b", view(View.HILO))
        }
    }

    private val scheduler = FakeScheduler()
    private val drawn = mutableListOf<IntArray>()
    private var data: Weather? = weather(Condition.RAIN, 24)
    private var show = Show.BOTH

    private fun toy(art: Art?, device: Device = Device.PHONE_3) = ToyController(
        scheduler, { data }, { true }, { drawn += it }, art = { art }, show = { show }, device = device,
    )

    private fun held(art: Art?, device: Device = Device.PHONE_3) =
        Renderer.ledFrame(data, art = art, show = show, device = device)

    private fun moving(frames: Int = 10) = Art.parse(
        gwf(12, 12, 96, *Array(frames) { n -> IntArray(144) { if (it == 0 || it == 77 + n) 255 else 0 } }),
    )!!

    @Test
    fun `an always-on tick holds a still frame in every choice, on both phones`() {
        for (device in Device.entries) for (art in listOf(null, moving())) for (reading in listOf(data, null)) {
            for (choice in Show.entries) {
                data = reading
                show = choice
                val toy = toy(art, device)
                toy.aod()
                toy.start()
                toy.aod()
                assertTrue(scheduler.queue.isEmpty())
                val own = art.takeIf { device == Device.PHONE_3 && choice != Show.TEMP }
                assertArrayEquals("$device $choice", held(own, device), drawn.last())
                toy.stop()
            }
        }
    }

    @Test
    fun `Both and Weather play the intro of a picture, and Temp never moves`() {
        val art = moving()
        for (choice in Show.entries) {
            show = choice
            drawn.clear()
            val toy = toy(art)
            toy.start()
            scheduler.advance(10_000)
            assertEquals("$choice", if (choice == Show.TEMP) 1 else art.frames.size + 1, drawn.size)
            if (choice != Show.TEMP) {
                assertArrayEquals(Renderer.toLed(Renderer.frame(data, art = art, artFrame = 0, show = choice)), drawn[0])
            }
            assertArrayEquals(held(art.takeIf { choice != Show.TEMP }), drawn.last())
            toy.stop()
        }
    }

    @Test
    fun `without a picture Weather stands still and Both plays our drawing under a still temperature`() {
        show = Show.WEATHER
        toy(null).start()
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(held(null), drawn.single())

        show = Show.BOTH
        drawn.clear()
        toy(null).start()
        scheduler.advance(10_000)
        assertTrue(drawn.size > 20)
        for (frame in drawn) assertArrayEquals(held(null).copyOfRange(16 * 25, 625), frame.copyOfRange(16 * 25, 625))

        // The dashes of "no reading" pulse in Weather too.
        data = null
        show = Show.WEATHER
        toy(null).start()
        assertTrue(scheduler.queue.isNotEmpty())
    }

    @Test
    fun `changing the choice while an intro plays is followed at once or with the next frame`() {
        val art = moving()
        val toy = toy(art)
        toy.start()
        scheduler.advance(200)
        show = Show.WEATHER
        toy.dataChanged()
        scheduler.advance(96)
        assertArrayEquals(Renderer.toLed(Renderer.frame(data, art = art, artFrame = 3, show = show)), drawn.last())
        show = Show.TEMP
        toy.dataChanged()
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(held(null), drawn.last())
        // Once still, another choice only redraws the held frame.
        for (choice in listOf(Show.BOTH, Show.WEATHER, Show.TEMP, Show.BOTH)) {
            show = choice
            toy.dataChanged()
            assertTrue(scheduler.queue.isEmpty())
            assertArrayEquals("$choice", held(art.takeIf { choice != Show.TEMP }), drawn.last())
        }
    }

    @Test
    fun `turning to Weather without a picture stops our drawing`() {
        val toy = toy(null)
        toy.start()
        scheduler.advance(200)
        show = Show.WEATHER
        toy.dataChanged()
        assertTrue(scheduler.queue.isEmpty())
        assertArrayEquals(held(null), drawn.last())
    }

    /** Writes build/toy-show.png: every condition in Both and Weather on both phones, held frames. */
    @Test
    fun drawsBothAndWeather() {
        val temps = listOf(18, 18, 18, 18, 18, 18, 18, 18, 18, 18, -3, 18, 41, -12)
        val rows = listOf(
            "Phone (3), Both" to (Device.PHONE_3 to Show.BOTH), "Phone (3), Weather" to (Device.PHONE_3 to Show.WEATHER),
            "(4a) Pro, Both" to (Device.PHONE_4A_PRO to Show.BOTH), "(4a) Pro, Weather" to (Device.PHONE_4A_PRO to Show.WEATHER),
        )
        val cell = 220
        val columns = 7
        val lines = (Condition.entries.size + columns - 1) / columns
        val block = lines * (cell + 24) + 30
        val image = BufferedImage(columns * cell, rows.size * block, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = Color(0x1C1C1E)
        g.fillRect(0, 0, image.width, image.height)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        rows.forEachIndexed { r, (title, choice) ->
            val (device, shown) = choice
            g.color = Color.WHITE
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 17)
            g.drawString(title, 10, r * block + 22)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 14)
            Condition.entries.forEachIndexed { n, condition ->
                val art = if (device == Device.PHONE_3) picture(condition) else null
                val frame = Renderer.frame(weather(condition, temps[n]), art = art, show = shown, device = device)
                val left = n % columns * cell
                val top = r * block + 30 + n / columns * (cell + 24)
                g.color = Color.BLACK
                g.fillOval(left + 5, top + 5, cell - 10, cell - 10)
                val unit = (cell - 32) / device.size.toDouble()
                for (i in frame.indices) {
                    if (!device.inCircle(i % device.size, i / device.size)) continue
                    val level = (30 + frame[i] * 222).toInt()
                    g.color = Color(level, level, level)
                    val x = (left + 16 + i % device.size * unit).toInt()
                    val y = (top + 16 + i / device.size * unit).toInt()
                    val side = (unit * 0.84).toInt()
                    if (device == Device.PHONE_3) g.fillOval(x, y, side, side) else g.fillRect(x, y, side, side)
                }
                g.color = Color.WHITE
                val ours = if (device == Device.PHONE_3 && art == null) " (ours)" else ""
                g.drawString("$condition ${temps[n]}°$ours", left + 30, top + cell + 16)
            }
        }
        g.dispose()
        val out = File("../build/toy-show.png")
        out.parentFile.mkdirs()
        assertTrue(ImageIO.write(image, "png", out))
    }
}
