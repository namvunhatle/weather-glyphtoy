package com.weatherglyph.toy.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Writes build/toy-states.png: the held frame of every state, with local-art/ when it is there. */
class StateSheetTest {
    @Test
    fun drawsEveryState() {
        val temps = listOf(31, 24, 27, 21, 16, 18, 12, 22, 26, 1, -4, 19, 41, -15)
        val cell = 260
        val columns = 5
        val rows = (Condition.entries.size + columns - 1) / columns
        val image = BufferedImage(columns * cell, rows * (cell + 30), BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 15)
        Condition.entries.forEachIndexed { n, condition ->
            val file = File("../local-art/${condition.artName}.gwf")
            val art = if (file.exists()) Art.parse(file.readBytes()) else null
            val frame = Renderer.frame(sampleWeather(condition, temps[n], false), art = art)
            val left = n % columns * cell
            val top = n / columns * (cell + 30)
            g.color = Color.BLACK
            g.fillOval(left + 5, top + 5, cell - 10, cell - 10)
            val unit = (cell - 36) / 25.0
            for (i in frame.indices) {
                if (!Renderer.inCircle(i % 25, i / 25)) continue
                val level = (30 + frame[i] * 222).toInt()
                g.color = Color(level, level, level)
                g.fillOval((left + 18 + i % 25 * unit).toInt(), (top + 18 + i / 25 * unit).toInt(), 7, 7)
            }
            g.color = Color.WHITE
            g.drawString("$condition ${temps[n]}°" + if (art == null) " (ours)" else "", left + 30, top + cell + 18)
        }
        g.dispose()
        val out = File("../build/toy-states.png")
        out.parentFile.mkdirs()
        assertTrue(ImageIO.write(image, "png", out))
    }

    /** Writes build/toy-temperature.png: "Weather picture: Off", as the Renderer draws it. */
    @Test
    fun drawsTheTemperatureAlone() {
        val states = listOf(4, 24, 38, -5, -12, 104).map { "$it°" to sampleWeather(Condition.RAIN, it, false) } +
            ("old 24°" to sampleWeather(Condition.RAIN, 24, true)) + ("no reading" to null)
        val cell = 260
        val columns = 4
        val image = BufferedImage(columns * cell, 2 * (cell + 30), BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 15)
        states.forEachIndexed { n, (name, weather) ->
            val frame = Renderer.frame(weather, picture = false)
            val left = n % columns * cell
            val top = n / columns * (cell + 30)
            g.color = Color.BLACK
            g.fillOval(left + 5, top + 5, cell - 10, cell - 10)
            val unit = (cell - 36) / 25.0
            for (i in frame.indices) {
                if (!Renderer.inCircle(i % 25, i / 25)) continue
                val level = (30 + frame[i] * 222).toInt()
                g.color = Color(level, level, level)
                g.fillOval((left + 18 + i % 25 * unit).toInt(), (top + 18 + i / 25 * unit).toInt(), 7, 7)
            }
            g.color = Color.WHITE
            g.drawString(name, left + 30, top + cell + 18)
        }
        g.dispose()
        val out = File("../build/toy-temperature.png")
        out.parentFile.mkdirs()
        assertTrue(ImageIO.write(image, "png", out))
    }

    /** Writes build/toy-digits.png: every place the toy shows a number, from our own drawings. */
    @Test
    fun drawsTheDigits() {
        fun now(temp: Int, picture: Boolean) =
            Renderer.frame(sampleWeather(Condition.CLOUDY, temp, false), picture = picture)
        val shown = listOf(24, 10, 36, 47, 89, 5, -6, -10, 104, 97).map { "$it°" to now(it, false) } +
            listOf(24, 10, 36, 47, 89).map { "$it° with picture" to now(it, true) } +
            listOf(24, 9, 77).map { "high and low, $it°" to Renderer.frame(sampleWeather(Condition.RAIN, it, false), View.HILO) } +
            listOf(24, -12).map { "next 3 hours, $it°" to Renderer.frame(sampleWeather(Condition.RAIN, it, false), View.NEXT) }
        val cell = 260
        val columns = 5
        val rows = (shown.size + columns - 1) / columns
        val image = BufferedImage(columns * cell, rows * (cell + 30), BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 15)
        shown.forEachIndexed { n, (name, frame) ->
            val left = n % columns * cell
            val top = n / columns * (cell + 30)
            g.color = Color.BLACK
            g.fillOval(left + 5, top + 5, cell - 10, cell - 10)
            val unit = (cell - 36) / 25.0
            for (i in frame.indices) {
                if (!Renderer.inCircle(i % 25, i / 25)) continue
                val level = (30 + frame[i] * 222).toInt()
                g.color = Color(level, level, level)
                g.fillOval((left + 18 + i % 25 * unit).toInt(), (top + 18 + i / 25 * unit).toInt(), 7, 7)
            }
            g.color = Color.WHITE
            g.drawString(name, left + 30, top + cell + 18)
        }
        g.dispose()
        val out = File("../build/toy-digits.png")
        out.parentFile.mkdirs()
        assertTrue(ImageIO.write(image, "png", out))
    }
}
