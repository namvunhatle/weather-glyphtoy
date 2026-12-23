package com.weatherglyph.toy

import com.weatherglyph.toy.core.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The names, from the list that is bundled and from small made-up ones for the rules. */
class CityNamesTest {
    private val bundled = CityNames { File("src/main/assets/cities.tsv").inputStream() }

    private fun list(vararg cities: String) = CityNames { cities.joinToString("\n") { it.replace(' ', '\t') }.byteInputStream() }

    private fun near(latitude: Double, longitude: Double) = Place.near(latitude, longitude)

    @Test
    fun `Hanoi and a suburb of it are Hanoi`() {
        assertEquals("Hanoi", bundled.name(near(21.0245, 105.8412)))
        // Gia Lam, across the river.
        assertEquals("Hanoi", bundled.name(near(21.02, 105.94)))
    }

    @Test
    fun `the outskirts of a large city have its name, not that of another district`() {
        assertEquals("Ho Chi Minh City", bundled.name(near(10.83, 106.77))) // Thu Duc
        // A little further north the rounded place is 5 km from the middle of the next city.
        assertEquals("Biên Hòa", bundled.name(near(10.86, 106.80)))
        assertEquals("Ho Chi Minh City", bundled.name(near(10.73, 106.72))) // District 7
        assertEquals("Paris", bundled.name(near(48.80, 2.13))) // Versailles
        assertEquals("New York City", bundled.name(near(40.65, -73.95))) // Brooklyn
    }

    @Test
    fun `the open sea has no name`() {
        assertNull(bundled.name(near(-40.0, -130.0)))
    }

    @Test
    fun `the most populous within 20 km wins over a nearer small one`() {
        val names = list("Small 10.00 20.00 20000", "Big 10.17 20.00 900000", "Beyond 10.19 20.00 1000000", "Huge 10.50 20.00 9000000")
        assertEquals("Big", names.name(near(10.0, 20.0)))
    }

    @Test
    fun `with none within 20 km, the nearest within 100 km`() {
        val names = list("Near 10.50 20.00 20000", "Far 10.80 20.00 900000")
        assertEquals("Near", names.name(near(10.0, 20.0)))
        assertNull(list("Away 11.00 20.00 900000").name(near(10.0, 20.0)))
    }

    @Test
    fun `of two equally large ones the nearer wins, in either order`() {
        val a = "Nearer 10.02 20.00 50000"
        val b = "Further 10.10 20.00 50000"
        assertEquals("Nearer", list(a, b).name(near(10.0, 20.0)))
        assertEquals("Nearer", list(b, a).name(near(10.0, 20.0)))
    }

    @Test
    fun `across the 180 degree line is near`() {
        val names = list("East 0.00 -179.95 50000")
        assertEquals("East", names.name(near(0.0, 179.9)))
        assertEquals("East", names.name(near(0.0, -180.0)))
    }

    @Test
    fun `at a pole every longitude is near`() {
        assertEquals("North", list("North 89.95 100.00 50000").name(near(90.0, -80.0)))
        assertEquals("South", list("South -89.95 -100.00 50000").name(near(-90.0, 80.0)))
    }

    @Test
    fun `a looked-up name is known without asking again`() {
        var opened = 0
        val names = CityNames { opened++; "A\t0.00\t0.00\t1".byteInputStream() }
        assertNull(names.known(near(0.0, 0.0)))
        names.name(near(0.0, 0.0))
        names.name(near(1.0, 0.0))
        assertEquals("A", names.known(near(0.0, 0.0)))
        assertEquals(1, opened)
    }

    @Test
    fun `the bundled list has a name, a place and a population on every line`() {
        val rows = File("src/main/assets/cities.tsv").readLines()
        assertTrue(rows.size > 30_000)
        rows.forEach {
            val (name, latitude, longitude, population) = it.split('\t')
            assertTrue(it, name.isNotBlank() && latitude.toDouble() in -90.0..90.0)
            assertTrue(it, longitude.toDouble() in -180.0..180.0 && population.toInt() >= 0)
        }
    }
}
