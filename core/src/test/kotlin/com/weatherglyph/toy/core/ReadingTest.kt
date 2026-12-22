package com.weatherglyph.toy.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ReadingTest {
    private val zone = ZoneOffset.ofHours(-8)
    private val date = LocalDate.of(2027, 1, 15)
    private val midnight = date.atStartOfDay(zone).toInstant().toEpochMilli()
    private val fetched = midnight + 9 * HOUR_MS + 41 * MINUTE_MS
    private val reading = Reading(
        fetchedAt = fetched,
        temp = 24.4,
        condition = Condition.RAIN,
        // The temperature of each hour is its number, counted from the first midnight.
        hours = List(48) { Hour(midnight + it * HOUR_MS, it.toDouble(), Condition.CLOUDY) },
        days = listOf(Day(date, 28.0, 21.0), Day(date.plusDays(1), 18.0, 11.0)),
        zone = zone,
    )

    private fun at(now: Long) = reading.weather(now, TempUnit.CELSIUS)
    private fun nextAt(now: Long) = at(now).next.map { it.temp }

    @Test
    fun everyWeatherCodeHasItsIllustration() {
        val expected = mapOf(
            Condition.CLEAR to listOf(0, 1),
            Condition.PARTLY to listOf(2),
            Condition.CLOUDY to listOf(3),
            Condition.FOG to listOf(45, 48),
            Condition.RAIN to listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82),
            Condition.SNOW to listOf(71, 73, 75, 77, 85, 86),
            Condition.STORM to listOf(95, 96, 99),
        )
        for ((condition, codes) in expected) for (code in codes) {
            assertEquals("day $code", condition, conditionOf(code, day = true))
            val night = when (condition) {
                Condition.CLEAR -> Condition.NIGHT
                Condition.PARTLY -> Condition.PARTLY_NIGHT
                else -> condition
            }
            assertEquals("night $code", night, conditionOf(code, day = false))
        }
    }

    @Test
    fun temperaturesAreConvertedBeforeRounding() {
        assertEquals(listOf(-40, 32, 212), listOf(-40.0, 0.0, 100.0).map(TempUnit.FAHRENHEIT::show))
        // 24.4 is 75.92. Rounding first would give 75.
        assertEquals(76, TempUnit.FAHRENHEIT.show(24.4))
        assertEquals(listOf(24, 25, 0, -1), listOf(24.4, 24.5, -0.4, -0.6).map(TempUnit.CELSIUS::show))
        val weather = reading.weather(fetched, TempUnit.FAHRENHEIT)
        assertEquals(listOf(76, 82, 70), listOf(weather.temp, weather.high, weather.low))
        assertEquals(listOf(50, 52, 54), weather.next.map { it.temp })
    }

    @Test
    fun nextHoursMoveOnAsTheReadingAges() {
        assertEquals(listOf(10, 11, 12), nextAt(fetched))
        assertEquals(listOf(10, 11, 12), nextAt(midnight + 10 * HOUR_MS - 1))
        assertEquals(listOf(11, 12, 13), nextAt(midnight + 10 * HOUR_MS))
        assertEquals(listOf(24, 25, 26), nextAt(midnight + 23 * HOUR_MS + 1))
        assertEquals("the reading itself stays", 24, at(midnight + 23 * HOUR_MS).temp)
    }

    @Test
    fun highAndLowChangeAtMidnight() {
        val next = midnight + 24 * HOUR_MS
        assertEquals(28 to 21, at(next - 1).run { high to low })
        assertEquals(18 to 11, at(next).run { high to low })
    }

    @Test
    fun todayIsTheLocalDateOnBothSidesOfAClockChange() {
        // New York: 25 hours on 1 November 2026, 23 hours on 14 March 2027.
        for (change in listOf(LocalDate.of(2026, 11, 1), LocalDate.of(2027, 3, 14))) {
            val days = listOf(Day(change.minusDays(1), 1.0, 0.0), Day(change, 2.0, 0.0), Day(change.plusDays(1), 3.0, 0.0))
            val place = reading.copy(days = days, zone = ZoneId.of("America/New_York"))
            fun high(date: LocalDate, hour: Int, minute: Int): Int? {
                val time = ZonedDateTime.of(date, LocalTime.of(hour, minute), place.zone).toInstant()
                return place.weather(time.toEpochMilli(), TempUnit.CELSIUS).high
            }
            assertEquals(1, high(change.minusDays(1), 23, 59))
            assertEquals(2, high(change, 0, 0))
            assertEquals(2, high(change, 23, 59))
            assertEquals(3, high(change.plusDays(1), 0, 0))
        }
    }

    @Test
    fun aForecastThatRanOutShowsDashesInsteadOfWrongNumbers() {
        val end = midnight + 48 * HOUR_MS
        assertEquals(listOf(47), nextAt(end - HOUR_MS - 1))
        val after = at(end)
        assertEquals(emptyList<Forecast>(), after.next)
        assertEquals(null to null, after.high to after.low)
        for (view in listOf(View.NEXT, View.HILO)) {
            val dashes = Renderer.frame(null).map { (it * 0.36).toFloat() }
            assertEquals(dashes, Renderer.frame(after, view).toList())
        }
        assertTrue(Renderer.frame(after, View.NOW).toList() != Renderer.frame(null).toList())
    }

    @Test
    fun aMissingHourIsNotReplacedByALaterOne() {
        val gap = reading.copy(hours = reading.hours.filter { it.temp != 11.0 })
        assertEquals(listOf(10, 12), gap.weather(fetched, TempUnit.CELSIUS).next.map { it.temp })
    }

    @Test
    fun dimsAfterTwoHours() {
        assertFalse(at(fetched).old)
        assertFalse(at(fetched + 2 * HOUR_MS - 1).old)
        assertTrue(at(fetched + 2 * HOUR_MS).old)
    }

    @Test
    fun aClockSetBackMakesTheAgeUnknown() {
        assertEquals(0, reading.age(fetched - 1000))
        assertFalse(at(fetched - 1000).old)
        assertTrue(at(fetched - HOUR_MS).old)
    }
}
