package com.weatherglyph.toy.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

const val MINUTE_MS = 60_000L
const val HOUR_MS = 60 * MINUTE_MS

enum class TempUnit {
    CELSIUS, FAHRENHEIT;

    fun show(celsius: Double) = (if (this == CELSIUS) celsius else celsius * 9 / 5 + 32).roundToInt()
}

/** The illustration for a WMO weather code. */
fun conditionOf(code: Int, day: Boolean) = when (code) {
    0, 1 -> if (day) Condition.CLEAR else Condition.NIGHT
    2 -> if (day) Condition.PARTLY else Condition.PARTLY_NIGHT
    3 -> Condition.CLOUDY
    45, 48 -> Condition.FOG
    in 51..67, in 80..82 -> Condition.RAIN
    in 71..77, 85, 86 -> Condition.SNOW
    in 95..99 -> Condition.STORM
    // Open-Meteo documents no other code. If one turns up, plain cloud is the least wrong.
    else -> Condition.CLOUDY
}

data class Hour(val start: Long, val temp: Double, val condition: Condition)

/** [date] is the date where the weather is, not where the phone is. */
data class Day(val date: LocalDate, val high: Double, val low: Double)

/** One forecast as it was fetched. Times are epoch milliseconds, temperatures Celsius. */
data class Reading(
    val fetchedAt: Long,
    val temp: Double,
    val condition: Condition,
    val hours: List<Hour>,
    val days: List<Day>,
    /** Of the place, for its dates and for showing its hours. */
    val zone: ZoneId,
    /** Fetched for where the phone was before, because its own location was not to be had. */
    val oldPlace: Boolean = false,
) {
    /**
     * A small step back is the phone correcting its clock. A bigger one means the clock was changed and
     * the real age is unknown, which counts as very old.
     */
    fun age(now: Long): Long {
        val age = now - fetchedAt
        return if (age < -5 * MINUTE_MS) Long.MAX_VALUE else max(0, age)
    }

    /**
     * What to show at [now]. The current weather stays as fetched and is dimmed once it is old; the
     * next hours and today's high and low move on with the clock.
     */
    fun weather(now: Long, unit: TempUnit): Weather {
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val today = days.find { it.date == date }
        return Weather(
            condition = condition,
            temp = unit.show(temp),
            next = hours.filter { it.start > now && it.start <= now + 3 * HOUR_MS }
                .map { Forecast(it.condition, unit.show(it.temp)) },
            high = today?.let { unit.show(it.high) },
            low = today?.let { unit.show(it.low) },
            old = age(now) >= OLD_MS,
        )
    }

    companion object {
        const val OLD_MS = 2 * HOUR_MS
    }
}
