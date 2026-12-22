package com.weatherglyph.toy

import android.content.SharedPreferences
import com.weatherglyph.toy.core.Fix
import com.weatherglyph.toy.core.ForecastService
import com.weatherglyph.toy.core.Refresher
import com.weatherglyph.toy.core.Locator
import com.weatherglyph.toy.core.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChosenPlaceTest {
    private val store = LiveStore(LiveStoreTest.FakePrefs())
    private val phone = object : Locator {
        override var allowed = false
        override val canLocate = false
        override fun locate() = error("a city must not ask for the location")
    }
    private val locator = ChosenLocator(store, phone) { 7 }

    @Test
    fun `a city needs no location permission`() {
        assertEquals(false, locator.allowed)
        store.city = City("Hanoi", 210, 1058)
        assertTrue(locator.allowed)
        assertTrue(locator.canLocate)
        assertEquals(Fix(Place.ofTenths(210, 1058), 7), locator.locate())
    }

    @Test
    fun `an update that finishes after the choice changed is not shown for the new one`() {
        store.city = City("Hanoi", 210, 1058)
        locator.allowed
        store.city = City("Tokyo", 357, 1397)
        store.place = Fix(Place.ofTenths(210, 1058), 1)
        store.saveReading(SAMPLE, 1, false)
        store.endUpdate()
        assertNull(store.reading)
        assertNull(store.place)

        locator.allowed
        store.saveReading(SAMPLE, 2, false)
        assertNotNull(store.reading)

        store.city = null
        assertNull(store.reading)
    }

    @Test
    fun `3 a follow update never sees the city's place, even if the choice changes midway`() {
        val tokyo = City("Tokyo", 357, 1397)
        store.city = tokyo
        locator.allowed
        store.place = Fix(tokyo.place, 1)
        store.endUpdate()
        store.city = null

        val asked = mutableListOf<Place>()
        val switching = object : Locator {
            override val allowed = true
            override val canLocate = true
            override fun locate(): Fix? {
                store.city = tokyo // Switched back while Android looks for the phone.
                return null
            }
        }
        val service = object : ForecastService {
            override val connected = true
            override fun fetch(place: Place) = SAMPLE.also { asked += place }
        }
        Refresher({ 10 }, ChosenLocator(store, switching) { 10 }, service, store).refresh()

        assertEquals(emptyList<Place>(), asked)
        store.city = null
        assertNull(store.reading)
    }

    @Test
    fun `3 the choice is read once, so tag and place agree`() {
        val inner = LiveStoreTest.FakePrefs()
        val hanoi = City("Hanoi", 210, 1058)
        var change: (() -> Unit)? = null
        // Another thread picks Tokyo right after the first look at the choice.
        fun <T> thenChange(value: T) = value.also { change?.let { change = null; it() } }
        val prefs = object : SharedPreferences by inner {
            override fun getAll() = thenChange(inner.all.toMap())
            override fun getInt(key: String, defValue: Int) =
                inner.getInt(key, defValue).also { if (key == "cityLon") thenChange(Unit) }
        }
        val racing = LiveStore(prefs)
        racing.city = hanoi
        change = { racing.city = City("Tokyo", 357, 1397) }
        val used = racing.beginUpdate()
        racing.saveReading(SAMPLE, 1, false)
        racing.city = used
        assertNotNull(racing.reading)
    }

    companion object {
        const val SAMPLE = """{"utc_offset_seconds":0,"timezone":"GMT","current":{"temperature_2m":1,"weather_code":0,"is_day":1},
            "hourly":{"time":[],"temperature_2m":[],"weather_code":[],"is_day":[]},
            "daily":{"time":[],"temperature_2m_max":[],"temperature_2m_min":[]}}"""
    }
}
