package com.weatherglyph.toy

import com.weatherglyph.toy.core.BadAnswerException
import com.weatherglyph.toy.core.Day
import com.weatherglyph.toy.core.ForecastService
import com.weatherglyph.toy.core.Hour
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.conditionOf
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** The free Open-Meteo forecast API. It needs no key or account. */
class OpenMeteo(
    private val endpoint: String = "https://api.open-meteo.com/v1/forecast",
    private val isConnected: () -> Boolean,
) : ForecastService {
    override val connected get() = isConnected()

    override fun fetch(place: Place): String {
        val connection = URL("$endpoint?latitude=${place.latitude}&longitude=${place.longitude}&$QUERY")
            .openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            // A redirect would hand the place to another address.
            connection.instanceFollowRedirects = false
            // Android's own value names the phone model and build.
            connection.setRequestProperty("User-Agent", "weather-app")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw BadAnswerException()
            val answer = connection.inputStream.use { it.readBytes().decodeToString() }
            parseReading(answer, 0) ?: throw BadAnswerException()
            return answer
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        // timezone=auto makes the days start at midnight in the place itself. Three days leave a saved
        // forecast usable for at least two.
        const val QUERY = "current=temperature_2m,weather_code,is_day,cloud_cover,wind_speed_10m" +
            "&hourly=temperature_2m,weather_code,is_day,cloud_cover,wind_speed_10m" +
            "&wind_speed_unit=kmh" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&timeformat=unixtime&forecast_days=3"
    }
}

/** Null if [answer] is not a forecast. Hours or days without a value are left out. */
fun parseReading(answer: String, fetchedAt: Long, oldPlace: Boolean = false): Reading? = try {
    val json = JSONObject(answer)
    // Every day starts at midnight by this one offset, also those on the other side of a clock change. It
    // gives the date that is meant; which date it is now follows from the time zone.
    val offset = ZoneOffset.ofTotalSeconds(json.getInt("utc_offset_seconds"))
    val current = json.getJSONObject("current")
    val hourly = Columns(json.getJSONObject("hourly"), "time", "temperature_2m", "weather_code", "is_day")
    val daily = Columns(json.getJSONObject("daily"), "time", "temperature_2m_max", "temperature_2m_min")
    // Forecasts saved by 0.3.2 and earlier have no cloud cover or wind.
    val cloud = json.getJSONObject("hourly").optJSONArray("cloud_cover")
    val wind = json.getJSONObject("hourly").optJSONArray("wind_speed_10m")
    Reading(
        fetchedAt = fetchedAt,
        temp = current.getDouble("temperature_2m"),
        condition = conditionOf(
            current.getInt("weather_code"), current.getInt("is_day") == 1, current.getDouble("temperature_2m"),
            current.optDouble("cloud_cover").known(), current.optDouble("wind_speed_10m").known(),
        ),
        hours = hourly.rows { i, (time, temp, code, day) ->
            val condition = conditionOf(
                code.toInt(), day == 1.0, temp, cloud?.optDouble(i)?.known(), wind?.optDouble(i)?.known(),
            )
            Hour(time.toLong() * 1000, temp, condition)
        },
        days = daily.rows { _, (time, high, low) ->
            Day(Instant.ofEpochSecond(time.toLong()).atOffset(offset).toLocalDate(), high, low)
        },
        zone = zoneOf(json.getString("timezone")) ?: offset,
        oldPlace = oldPlace,
    )
} catch (_: JSONException) {
    null
} catch (_: DateTimeException) {
    null
}

/** What opt returns for a value that is not there. */
private fun Double.known() = takeUnless { it.isNaN() }

/** Null for a time zone that is newer than this phone's list. */
private fun zoneOf(name: String): ZoneId? = try {
    ZoneId.of(name)
} catch (_: DateTimeException) {
    null
}

private class Columns(json: JSONObject, vararg names: String) {
    private val columns: List<JSONArray> = names.map(json::getJSONArray)

    /** [row] also gets the index, to look up columns that may be missing. */
    fun <T> rows(row: (Int, List<Double>) -> T): List<T> = (0 until columns[0].length())
        .filter { i -> columns.none { it.isNull(i) } }
        .map { i -> row(i, columns.map { it.getDouble(i) }) }
}
