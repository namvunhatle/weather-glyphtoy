package com.weatherglyph.toy

import com.weatherglyph.toy.core.Fix
import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLocatorTest {
    private val now = 1_800_000_000_000L
    private val here = Place.ofTenths(357, 1397)
    private val there = Place.ofTenths(-349, 1386)

    private val android = object : Positions {
        override var providers = listOf("passive", "gps", "network", "fused")
        val last = mutableMapOf<String, Fix>()
        val current = mutableMapOf<String, Fix>()
        val refuses = mutableSetOf<String>()
        val asked = mutableListOf<String>()
        override fun lastKnown(provider: String) = last[provider]
        override fun current(provider: String, timeoutMs: Long): Fix? {
            asked += provider
            if (provider in refuses) throw SecurityException()
            return current[provider]
        }
    }
    private var always = true
    private var open = false
    private val locator = PhoneLocator(android, { true }, { always }, { open }, { now })

    @Test
    fun `a position of the last minutes is used without asking for a new one`() {
        android.last["fused"] = Fix(there, now - 20 * MINUTE_MS)
        android.last["passive"] = Fix(here, now - 14 * MINUTE_MS)
        assertEquals(here, locator.locate()!!.place)
        assertTrue(android.asked.isEmpty())
    }

    @Test
    fun `the next provider is tried when one gives nothing or refuses`() {
        android.current["gps"] = Fix(here, now)
        android.refuses += "network"
        assertEquals(Fix(here, now), locator.locate())
        assertEquals(listOf("fused", "network", "gps"), android.asked)
    }

    @Test
    fun `providers that are off are not asked and the first answer is enough`() {
        android.providers = listOf("gps", "network")
        android.current["network"] = Fix(here, now)
        locator.locate()
        assertEquals(listOf("network"), android.asked)
    }

    @Test
    fun `without a new position the last one comes with its real age`() {
        assertNull(locator.locate())
        android.last["gps"] = Fix(here, now - 30 * HOUR_MS)
        assertEquals(Fix(here, now - 30 * HOUR_MS), locator.locate())
    }

    @Test
    fun `all providers together stay within a minute`() =
        assertEquals(60_000L, PhoneLocator.TIMEOUTS.values.sum())

    @Test
    fun `without all the time it can only locate while the app is open`() {
        assertTrue(locator.canLocate)
        always = false
        assertFalse(locator.canLocate)
        open = true
        assertTrue(locator.canLocate)
    }
}
