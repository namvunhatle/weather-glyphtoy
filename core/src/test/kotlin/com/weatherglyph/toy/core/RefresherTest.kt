package com.weatherglyph.toy.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.ZoneOffset

class RefresherTest {
    private var time = 1_800_000_000_000L
    private val here = Place.near(35.68, 139.77)
    private val there = Place.near(-34.93, 138.6)

    private val locator = object : Locator {
        override var allowed = true
        override var canLocate = true
        var place: Place? = here
        var age = 0L
        var asked = 0
        override fun locate() = place?.let { Fix(it, time - age) }.also { asked++ }
    }
    private val service = object : ForecastService {
        override var connected = true
        var failure: Exception? = null
        val requests = mutableListOf<Place>()
        override fun fetch(place: Place): String {
            requests += place
            failure?.let { throw it }
            return "answer ${requests.size}"
        }
    }
    private val store = object : WeatherStore {
        var answer: String? = null
        override var reading: Reading? = null
        override fun saveReading(answer: String, fetchedAt: Long, oldPlace: Boolean) {
            this.answer = answer
            reading = Reading(fetchedAt, 20.0, Condition.CLEAR, emptyList(), emptyList(), ZoneOffset.UTC, oldPlace)
        }
        override var place: Fix? = null
        override var attempts = Attempts()
    }
    private val refresher = Refresher({ time }, locator, service, store)

    /** Always-on: one tick a minute. Returns the minutes at which a request went out. */
    private fun ticks(minutes: Int): List<Int> = (0 until minutes).filter {
        val before = service.requests.size
        if (refresher.isDue()) refresher.refresh()
        time += MINUTE_MS
        service.requests.size > before
    }

    @Test
    fun savesTheReadingAndThePlace() {
        assertTrue(refresher.isDue())
        assertNull(refresher.refresh())
        assertEquals("answer 1", store.answer)
        assertEquals(time, store.reading!!.fetchedAt)
        assertEquals(Fix(here, time), store.place)
        assertFalse(store.reading!!.oldPlace)
        assertEquals(Attempts(), store.attempts)
        assertFalse(refresher.isDue())
    }

    @Test
    fun alwaysOnTicksUpdateEvery30Minutes() {
        assertEquals(listOf(0, 30, 60, 90), ticks(120))
    }

    @Test
    fun failuresBackOffAndKeepTheLastReading() {
        refresher.refresh()
        time += Refresher.DUE_MS
        service.failure = IOException("no route")
        assertEquals(listOf(0, 2, 6, 14, 30, 60, 90), ticks(100))
        assertEquals(Problem.OFFLINE, store.attempts.problem)
        assertEquals("answer 1", store.answer)

        service.failure = null
        assertEquals(1, ticks(30).size)
        assertEquals(Attempts(), store.attempts)
    }

    @Test
    fun backOffStopsAt30Minutes() {
        assertEquals(listOf(0, 2, 4, 8, 16, 30, 30), (0..6).map { (Refresher.backOff(it) / MINUTE_MS).toInt() })
        assertEquals(30 * MINUTE_MS, Refresher.backOff(Int.MAX_VALUE))
    }

    @Test
    fun withoutANetworkNothingIsTriedAndTheNextTickAfterItReturnsUpdates() {
        service.connected = false
        assertEquals(emptyList<Int>(), ticks(300))
        assertEquals(0, locator.asked)
        assertEquals(Attempts(problem = Problem.OFFLINE), store.attempts)
        service.connected = true
        assertEquals(listOf(0), ticks(5))
    }

    @Test
    fun withoutPermissionNoPlaceIsUsedNotEvenTheSavedOne() {
        store.place = Fix(here, time)
        locator.allowed = false
        assertEquals(Problem.NO_PERMISSION, refresher.refresh())
        assertEquals(0, locator.asked)
        assertTrue(service.requests.isEmpty())
        locator.allowed = true
        assertTrue("allowed again: no waiting", refresher.isDue())
    }

    @Test
    fun withoutALocationTheLastPlaceIsUsed() {
        refresher.refresh()
        locator.place = null
        assertEquals(Problem.OLD_PLACE, refresher.refresh())
        assertEquals(listOf(here, here), service.requests)
        assertEquals("answer 2", store.answer)
        assertEquals(Attempts(problem = Problem.OLD_PLACE), store.attempts)
        assertTrue(store.reading!!.oldPlace)
        time += Refresher.DUE_MS
        assertTrue(refresher.isDue())
    }

    @Test
    fun aPositionOfUpToTwoHoursAgoCountsAsCurrent() {
        store.place = Fix(there, time - MINUTE_MS)
        locator.age = 2 * HOUR_MS
        assertNull(refresher.refresh())
        assertEquals(listOf(here), service.requests)
        assertEquals(Fix(here, time - 2 * HOUR_MS), store.place)
    }

    @Test
    fun anOlderPositionNeverReplacesANewerSavedPlace() {
        val saved = Fix(there, time - 3 * HOUR_MS)
        store.place = saved
        locator.age = 5 * HOUR_MS
        assertEquals(Problem.OLD_PLACE, refresher.refresh())
        assertEquals(listOf(there), service.requests)
        assertEquals(saved, store.place)
    }

    @Test
    fun anOlderPositionIsStillBetterThanNoneOrAnEvenOlderPlace() {
        locator.age = 5 * HOUR_MS
        for (saved in listOf(null, Fix(there, time - 9 * HOUR_MS))) {
            store.place = saved
            assertEquals(Problem.OLD_PLACE, refresher.refresh())
            assertEquals(here, service.requests.last())
            assertEquals(Fix(here, time - 5 * HOUR_MS), store.place)
            assertTrue(store.reading!!.oldPlace)
        }
    }

    @Test
    fun withTheAppClosedAndNoPermissionForThatItSaysSo() {
        refresher.refresh()
        locator.canLocate = false
        assertEquals(Problem.ONLY_WHILE_OPEN, refresher.refresh())
        assertEquals("Android is not asked in vain", 1, locator.asked)
        assertEquals("the last place still gets its weather", listOf(here, here), service.requests)
        assertEquals(Attempts(problem = Problem.ONLY_WHILE_OPEN), store.attempts)
        assertTrue(store.reading!!.oldPlace)

        locator.canLocate = true
        assertNull(refresher.refresh())
        assertFalse(store.reading!!.oldPlace)
    }

    @Test
    fun withTheAppClosedAndNoPlaceYetNothingIsTriedUntilItOpens() {
        locator.canLocate = false
        assertEquals(emptyList<Int>(), ticks(60))
        assertEquals(Attempts(problem = Problem.ONLY_WHILE_OPEN), store.attempts)
        locator.canLocate = true
        assertEquals(listOf(0), ticks(5))
    }

    @Test
    fun tellsHowLongToWait() {
        assertEquals(0, refresher.dueIn())
        refresher.refresh()
        time += 26 * MINUTE_MS
        assertEquals(4 * MINUTE_MS, refresher.dueIn())
        time += 4 * MINUTE_MS
        assertEquals(0, refresher.dueIn())
        service.failure = IOException()
        refresher.refresh()
        time += 30_000
        assertEquals(90_000, refresher.dueIn())
    }

    @Test
    fun withoutAnyPlaceItBacksOff() {
        locator.place = null
        assertEquals(Problem.NO_LOCATION, refresher.refresh())
        assertTrue(service.requests.isEmpty())
        assertFalse(refresher.isDue())
        time += 2 * MINUTE_MS
        assertTrue(refresher.isDue())
    }

    @Test
    fun aBadAnswerIsReportedAndNotSaved() {
        service.failure = BadAnswerException()
        assertEquals(Problem.BAD_ANSWER, refresher.refresh())
        assertNull(store.answer)
        assertEquals(1, store.attempts.failures)
    }

    @Test
    fun anAttemptThatNeverFinishedCountsAsAFailure() {
        service.failure = IllegalStateException("killed")
        runCatching { refresher.refresh() }
        assertEquals(1, store.attempts.failures)
        assertFalse(refresher.isDue())
    }

    @Test
    fun aClockSetBackDoesNotBlockUpdates() {
        refresher.refresh()
        time -= 24 * HOUR_MS
        assertTrue(refresher.isDue())
        store.attempts = Attempts(5, time + 24 * HOUR_MS, Problem.OFFLINE)
        assertTrue(refresher.isDue())
    }

    @Test
    fun placesAreRoundedAndNeverPrinted() {
        fun text(lat: Double, lon: Double) = Place.near(lat, lon).run { "$latitude $longitude" }
        assertEquals("35.7 139.8", text(35.6812, 139.7671))
        assertEquals("-34.9 -0.1", text(-34.9285, -0.1276))
        assertEquals("0.0 180.0", text(0.04, 179.96))
        assertEquals("Place(hidden)", here.toString())
    }
}
