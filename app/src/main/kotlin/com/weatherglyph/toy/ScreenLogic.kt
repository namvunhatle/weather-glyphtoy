package com.weatherglyph.toy

import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/** What the screens decide, without Android, so that it can be tested on the JVM. */
enum class Screen { WELCOME, LOCATION, TURN_ON, HOME, SETTINGS, TEST_TOOLS }

/** The first run starts at Welcome; after that the app opens Home. The last entry is on screen. */
fun startStack(onboarded: Boolean) = listOf(if (onboarded) Screen.HOME else Screen.WELCOME)

/** Where the Location screen stands for "Follow me". */
enum class LocationStep { NOT_ASKED, DENIED, DENIED_FOR_GOOD, NEEDS_ALWAYS, ALWAYS_DENIED, ALLOWED }

/**
 * [rationale] is Android's "should show a rationale". Its being false says nothing by itself: it is also
 * false before the first question and after one that was only closed. See [refusedForGood].
 */
fun locationStep(
    approximate: Boolean,
    always: Boolean,
    askedApproximate: Boolean,
    rationale: Boolean,
    askedAlways: Boolean,
    deniedForGood: Boolean = false,
) = when {
    approximate && always -> LocationStep.ALLOWED
    approximate -> if (askedAlways) LocationStep.ALWAYS_DENIED else LocationStep.NEEDS_ALWAYS
    rationale -> LocationStep.DENIED
    deniedForGood -> LocationStep.DENIED_FOR_GOOD
    askedApproximate -> LocationStep.DENIED
    else -> LocationStep.NOT_ASKED
}

/** Android stops asking with the refusal that turns the rationale from true to false. */
fun refusedForGood(rationaleBefore: Boolean, rationaleAfter: Boolean) = rationaleBefore && !rationaleAfter

/** Why the weather stopped updating. */
enum class Cause { LOCATION_OFF, ALWAYS_MISSING, OFFLINE, NO_PLACE, RESTRICTED, BATTERY, BAD_ANSWER, UNKNOWN }

/**
 * What the last attempt ran into comes first. What only holds back background updates is a guess, made
 * when that explains nothing, and never before a first reading.
 */
fun cause(
    follows: Boolean,
    approximate: Boolean,
    always: Boolean,
    connected: Boolean,
    problem: Problem?,
    restricted: Boolean,
    batteryUnrestricted: Boolean,
    hasReading: Boolean = true,
): Cause {
    // Without this permission nothing else matters.
    if (follows && !approximate) return Cause.LOCATION_OFF
    val recorded = when (problem) {
        Problem.OFFLINE -> Cause.OFFLINE
        Problem.BAD_ANSWER -> Cause.BAD_ANSWER
        Problem.NO_LOCATION, Problem.OLD_PLACE -> Cause.NO_PLACE.takeIf { follows }
        Problem.ONLY_WHILE_OPEN -> Cause.ALWAYS_MISSING.takeIf { follows && !always }
        // Allowed since then, or a city was picked.
        Problem.NO_PERMISSION, null -> null
    }
    return recorded ?: when {
        !connected -> Cause.OFFLINE
        !hasReading -> Cause.UNKNOWN
        follows && !always -> Cause.ALWAYS_MISSING
        restricted -> Cause.RESTRICTED
        !batteryUnrestricted -> Cause.BATTERY
        else -> Cause.UNKNOWN
    }
}

enum class HomeKind {
    FRESH,

    /** Older than 2 hours: the red dot, the note and no forecast. */
    STALE,

    /** Nothing to show yet and something went wrong: the note, without the red dot. */
    EMPTY_PROBLEM,

    EMPTY,
}

fun homeKind(reading: Reading?, now: Long, problem: Problem?) = when {
    reading == null -> if (problem == null) HomeKind.EMPTY else HomeKind.EMPTY_PROBLEM
    reading.age(now) >= Reading.OLD_MS -> HomeKind.STALE
    else -> HomeKind.FRESH
}

/**
 * Whether a recent reading is still for a place the phone may have left, because Android does not share the
 * location while the app is closed. Without this, wrong weather would look all right.
 */
fun leftBehind(reading: Reading?, follows: Boolean, always: Boolean) =
    follows && !always && reading?.oldPlace == true

sealed interface Age {
    data object JustNow : Age
    data class Minutes(val count: Int) : Age
    data class Hours(val count: Int) : Age
    data class Days(val count: Int) : Age
    data object Unknown : Age
}

/** [millis] as [Reading.age] gives it. */
fun ageOf(millis: Long): Age = when {
    millis == Long.MAX_VALUE -> Age.Unknown
    millis < MINUTE_MS -> Age.JustNow
    millis < HOUR_MS -> Age.Minutes((millis / MINUTE_MS).toInt())
    millis < 48 * HOUR_MS -> Age.Hours((millis / HOUR_MS).toInt())
    else -> Age.Days((millis / (24 * HOUR_MS)).toInt())
}

/** [time] on the clocks of the place itself. [format] has the phone's choice of 12 or 24 hours. */
fun Reading.timeOf(time: Long, format: DateFormat): String =
    format.apply { timeZone = TimeZone.getTimeZone(zone) }.format(Date(time))

/** The same next three hours as [Reading.weather], with their times. */
fun Reading.nextHours(now: Long) = hours.filter { it.start > now && it.start <= now + 3 * HOUR_MS }.take(3)
