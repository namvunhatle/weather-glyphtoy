package com.weatherglyph.toy.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The two still pictures of the toy that are files: design/toy-preview.svg in the README and the one Android shows
 * in the Glyph settings. Both are the renderer's output with our own drawings, never with Nothing's pictures.
 * After a change to the drawing this fails; copy the new files from build/preview/.
 */
class PreviewPicturesTest {
    private fun check(path: String, text: String) {
        val built = File("../build/preview/${File(path).name}")
        built.parentFile.mkdirs()
        built.writeText(text)
        assertEquals("$path is out of date, copy it from build/preview/", text, File("../$path").readText())
    }

    private fun number(value: Double) = "%.2f".format(Locale.ROOT, value)

    @Test
    fun `the README shows the toy as it is drawn`() {
        val hours = listOf(Forecast(Condition.RAIN, 24), Forecast(Condition.CLOUDY, 23), Forecast(Condition.PARTLY, 25))
        fun weather(condition: Condition, temp: Int) = Weather(condition, temp, hours, high = 28, low = 21)
        val pictures = listOf(
            Renderer.frame(weather(Condition.CLEAR, 31)),
            Renderer.frame(weather(Condition.RAIN, 22)),
            Renderer.frame(weather(Condition.SNOW, -3)),
            Renderer.frame(weather(Condition.RAIN, 24), View.NEXT),
            Renderer.frame(weather(Condition.RAIN, 24), View.HILO),
        )
        val dots = StringBuilder()
        pictures.forEachIndexed { n, frame ->
            val left = n * 29 + 2
            dots.append("""<circle cx="${left + 12.5}" cy="14.5" r="13.6" fill="#000"/>""")
            frame.forEachIndexed { i, value ->
                val x = i % Renderer.SIZE
                val y = i / Renderer.SIZE
                if (Renderer.inCircle(x, y)) {
                    val opacity = number(0.13 + 0.87 * value)
                    dots.append("""<circle cx="${left + x + 0.5}" cy="${y + 2.5}" r=".4" opacity="$opacity"/>""")
                }
            }
        }
        check(
            "design/toy-preview.svg",
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 145 29" width="1160" height="232" fill="#fff" """ +
                """role="img"><title>The toy: clear, rain, snow, the next 3 hours, high and low</title>""" +
                """<rect width="145" height="29" rx="3" fill="#111"/>$dots</svg>""" + "\n",
        )
    }

    /** Square dots on a black disc, a path for each grey: 25 cells of 17.6 in 512, each dot 13.05 wide. */
    @Test
    fun `the Glyph settings show the toy as it is drawn`() {
        val frame = Renderer.frame(sampleWeather(Condition.PARTLY, 24, false))
        val paths = linkedMapOf(28 to StringBuilder())
        frame.forEachIndexed { i, value ->
            val x = i % Renderer.SIZE
            val y = i / Renderer.SIZE
            if (Renderer.inCircle(x, y)) {
                paths.getOrPut((28 + value * 227).roundToInt()) { StringBuilder() }
                    .append("M${number(38.275 + x * 17.6)},${number(38.275 + y * 17.6)}h13.05v13.05h-13.05z")
            }
        }
        fun path(grey: String, data: CharSequence) = """    <path android:fillColor="#$grey" android:pathData="$data" />"""
        val lines = listOf(
            """<?xml version="1.0" encoding="utf-8"?>""",
            """<vector xmlns:android="http://schemas.android.com/apk/res/android"""",
            """    android:width="96dp"""",
            """    android:height="96dp"""",
            """    android:viewportWidth="512"""",
            """    android:viewportHeight="512">""",
            path("000000", "M256,0a256,256 0,1 1,0 512a256,256 0,1 1,0 -512z"),
        ) + paths.map { (level, data) -> path("%02x".format(level).repeat(3), data) } + "</vector>"
        check("app/src/main/res/drawable/toy_preview.xml", lines.joinToString("\n", postfix = "\n"))
    }
}
