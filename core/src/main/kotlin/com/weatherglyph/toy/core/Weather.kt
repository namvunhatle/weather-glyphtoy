package com.weatherglyph.toy.core

enum class Condition {
    CLEAR, NIGHT, PARTLY, PARTLY_NIGHT, CLOUDY, OVERCAST, FOG, RAIN, STORM, SLEET, SNOW, WINDY, HOT, COLD,
}

enum class View { NOW, NEXT, HILO }

/** What the now view shows: the weather picture with the temperature, or one of the two alone. */
enum class Show { BOTH, WEATHER, TEMP }

data class Forecast(val condition: Condition, val temp: Int)

/**
 * Temperatures are already in the unit to display. [next] is the next three hours, soonest first. It is
 * shorter, and [high] and [low] are null, once a saved forecast has run out.
 */
data class Weather(
    val condition: Condition,
    val temp: Int,
    val next: List<Forecast>,
    val high: Int?,
    val low: Int?,
    val old: Boolean = false,
)

/** Made-up data for the debug screen. At 24° it matches the approved design. */
fun sampleWeather(condition: Condition, temp: Int, old: Boolean) = Weather(
    condition = condition,
    temp = temp,
    next = listOf(
        Forecast(Condition.RAIN, temp),
        Forecast(Condition.CLOUDY, temp - 1),
        Forecast(Condition.PARTLY, temp + 1),
    ),
    high = temp + 4,
    low = temp - 3,
    old = old,
)
