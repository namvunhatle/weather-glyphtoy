package com.weatherglyph.toy

import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Locale

class ScreenLogicTest {
    private val reading = Reading(0, 20.0, Condition.RAIN, emptyList(), emptyList(), ZoneId.of("Asia/Tokyo"))

    @Test
    fun `first run opens Welcome and later runs open Home`() {
        assertEquals(listOf(Screen.WELCOME), startStack(onboarded = false))
        assertEquals(listOf(Screen.HOME), startStack(onboarded = true))
    }

    @Test
    fun `permission outcomes`() {
        fun step(approximate: Boolean, always: Boolean, asked: Boolean, rationale: Boolean, askedAlways: Boolean, forGood: Boolean = false) =
            locationStep(approximate, always, asked, rationale, askedAlways, forGood)
        assertEquals(LocationStep.NOT_ASKED, step(false, false, false, false, false))
        assertEquals(LocationStep.DENIED, step(false, false, true, true, false))
        assertEquals(LocationStep.DENIED_FOR_GOOD, step(false, false, true, false, false, forGood = true))
        // Closed without an answer, or reset by Android: it can be asked again.
        assertEquals(LocationStep.DENIED, step(false, false, true, false, false))
        assertEquals(true, refusedForGood(rationaleBefore = true, rationaleAfter = false))
        assertEquals(false, refusedForGood(rationaleBefore = false, rationaleAfter = false))
        assertEquals(false, refusedForGood(rationaleBefore = false, rationaleAfter = true))
        assertEquals(LocationStep.NEEDS_ALWAYS, step(true, false, true, false, false))
        assertEquals(LocationStep.ALWAYS_DENIED, step(true, false, true, false, true))
        assertEquals(LocationStep.ALLOWED, step(true, true, true, false, true))
    }

    @Test
    fun `the note matches the cause`() {
        fun of(
            follows: Boolean = true, approximate: Boolean = true, always: Boolean = true, connected: Boolean = true,
            problem: Problem? = null, restricted: Boolean = false, unrestricted: Boolean = true,
        ) = cause(follows, approximate, always, connected, problem, restricted, unrestricted)
        assertEquals(Cause.LOCATION_OFF, of(approximate = false, connected = false))
        assertEquals(Cause.ALWAYS_MISSING, of(always = false))
        assertEquals(Cause.OFFLINE, of(connected = false, unrestricted = false))
        assertEquals(Cause.OFFLINE, of(problem = Problem.OFFLINE))
        assertEquals(Cause.NO_PLACE, of(problem = Problem.OLD_PLACE))
        assertEquals(Cause.RESTRICTED, of(restricted = true, unrestricted = false))
        assertEquals(Cause.BATTERY, of(unrestricted = false))
        assertEquals(Cause.BAD_ANSWER, of(problem = Problem.BAD_ANSWER))
        assertEquals(Cause.UNKNOWN, of())
        // A fixed city never blames location.
        assertEquals(Cause.UNKNOWN, of(follows = false, approximate = false, always = false, problem = Problem.NO_LOCATION))
    }

    @Test
    fun `2 what the last attempt ran into comes before background causes`() {
        fun of(problem: Problem?, always: Boolean = true) =
            cause(true, true, always, true, problem, false, batteryUnrestricted = false)
        assertEquals(Cause.BAD_ANSWER, of(Problem.BAD_ANSWER))
        assertEquals(Cause.OFFLINE, of(Problem.OFFLINE, always = false))
        assertEquals(Cause.NO_PLACE, of(Problem.NO_LOCATION, always = false))
        assertEquals(Cause.ALWAYS_MISSING, of(Problem.ONLY_WHILE_OPEN, always = false))
    }

    @Test
    fun `2 no background cause before a first reading`() {
        fun of(problem: Problem?) = cause(true, true, false, true, problem, true, false, hasReading = false)
        assertEquals(Cause.UNKNOWN, of(null))
        assertEquals(Cause.BAD_ANSWER, of(Problem.BAD_ANSWER))
    }

    @Test
    fun `Home turns stale at two hours`() {
        assertEquals(HomeKind.FRESH, homeKind(reading, 2 * HOUR_MS - 1, Problem.OFFLINE))
        assertEquals(HomeKind.STALE, homeKind(reading, 2 * HOUR_MS, null))
        assertEquals(HomeKind.EMPTY, homeKind(null, 0, null))
        assertEquals(HomeKind.EMPTY_PROBLEM, homeKind(null, 0, Problem.OFFLINE))
    }

    @Test
    fun `a recent reading for an old place is only pointed out when all the time would fix it`() {
        val old = reading.copy(oldPlace = true)
        assertEquals(true, leftBehind(old, follows = true, always = false))
        assertEquals(false, leftBehind(reading, follows = true, always = false))
        assertEquals(false, leftBehind(old, follows = true, always = true))
        assertEquals(false, leftBehind(old, follows = false, always = false))
        assertEquals(false, leftBehind(null, follows = true, always = false))
    }

    @Test
    fun `hours are shown on the clocks of the place`() {
        // 0:00 in Greenwich is 9:00 in Tokyo, whatever the phone is set to.
        assertEquals("09:00", reading.timeOf(0, SimpleDateFormat("HH:mm", Locale.US)))
        assertEquals("9:00 AM", reading.timeOf(0, SimpleDateFormat("h:mm a", Locale.US)))
    }

    @Test
    fun `ages`() {
        assertEquals(Age.JustNow, ageOf(59_000))
        assertEquals(Age.Minutes(12), ageOf(12 * MINUTE_MS))
        assertEquals(Age.Hours(3), ageOf(3 * HOUR_MS + MINUTE_MS))
        assertEquals(Age.Days(2), ageOf(49 * HOUR_MS))
        assertEquals(Age.Unknown, ageOf(Long.MAX_VALUE))
    }
}
