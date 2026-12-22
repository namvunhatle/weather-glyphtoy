package com.weatherglyph.toy

import com.weatherglyph.toy.core.BadAnswerException
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Forecast
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.TempUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.TimeZone
import kotlin.concurrent.thread

/**
 * The answers in resources are real ones, fetched on 2026-12-23 for the centres of Tokyo, Adelaide and New
 * York. The last one is for the three days around the clock change of 1 November 2026.
 */
class OpenMeteoTest {
    private fun saved(city: String) = javaClass.getResource("/open-meteo-$city.json")!!.readText()

    private fun weather(city: String, time: String) =
        ZonedDateTime.parse(time).toInstant().toEpochMilli().let { parseReading(saved(city), it)!!.weather(it, TempUnit.CELSIUS) }

    @Test
    fun readsARealAnswer() {
        val reading = parseReading(saved("tokyo"), 7)!!
        assertEquals(7, reading.fetchedAt)
        assertEquals(3.3, reading.temp, 0.0)
        assertEquals(Condition.NIGHT, reading.condition)
        assertEquals(72, reading.hours.size)
        assertEquals(3, reading.days.size)
        assertEquals(LocalDate.of(2026, 12, 23), reading.days[0].date)
        assertEquals(ZoneId.of("Asia/Tokyo"), reading.zone)

        val now = weather("tokyo", "2026-12-23T03:15:00+09:00")
        assertEquals(listOf(3, 2, 2).map { Forecast(Condition.NIGHT, it) }, now.next)
        assertEquals(12 to 2, now.high to now.low)
        // The sun is up at 7:00.
        assertEquals(
            listOf(Condition.NIGHT, Condition.CLEAR, Condition.CLEAR),
            weather("tokyo", "2026-12-23T05:30:00+09:00").next.map { it.condition },
        )
    }

    /** The saved answers are from before cloud cover and wind were requested, like one saved by 0.3.2. */
    @Test
    fun cloudCoverAndWindRefineNowAndEachHour() {
        assertTrue("cloud_cover" !in saved("tokyo"))
        val plain = parseReading(saved("tokyo"), 0)!!
        assertTrue(plain.hours.none { it.condition == Condition.OVERCAST || it.condition == Condition.WINDY })

        val json = JSONObject(saved("tokyo"))
        json.getJSONObject("current").put("weather_code", 3).put("cloud_cover", 95).put("wind_speed_10m", 12.0)
        val hourly = json.getJSONObject("hourly")
        val count = hourly.getJSONArray("time").length()
        hourly.put("weather_code", JSONArray(List(count) { 3 }))
        // Hour 0 is windy, hour 1 overcast, hour 2 cloudy, hour 3 has no values.
        hourly.put("cloud_cover", JSONArray(listOf(0, 100, 94) + JSONObject.NULL + List(count - 4) { 0 }))
        hourly.put("wind_speed_10m", JSONArray(listOf(40.0, 39.9, 0) + JSONObject.NULL + List(count - 4) { 0 }))
        val reading = parseReading(json.toString(), 0)!!
        assertEquals(Condition.OVERCAST, reading.condition)
        assertEquals(count, reading.hours.size)
        assertEquals(
            listOf(Condition.WINDY, Condition.OVERCAST, Condition.CLOUDY, Condition.CLOUDY),
            reading.hours.take(4).map { it.condition },
        )
        json.getJSONObject("current").put("wind_speed_10m", 40.0)
        assertEquals(Condition.WINDY, parseReading(json.toString(), 0)!!.condition)
        json.getJSONObject("current").put("temperature_2m", -10.0)
        assertEquals(Condition.COLD, parseReading(json.toString(), 0)!!.condition)
    }

    @Test
    fun todayFollowsThePlaceAndNotThePhone() {
        val phone = TimeZone.getDefault()
        try {
            for (zone in listOf("America/Los_Angeles", "UTC", "Pacific/Auckland")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                assertEquals(12, weather("tokyo", "2026-12-23T23:59:59+09:00").high)
                assertEquals(15, weather("tokyo", "2026-12-24T00:00:00+09:00").high)
                // Half an hour off the usual zones.
                assertEquals(19 to 13, weather("adelaide", "2026-12-23T23:59:59+10:30").run { high to low })
                assertEquals(20 to 14, weather("adelaide", "2026-12-24T00:00:00+10:30").run { high to low })
            }
        } finally {
            TimeZone.setDefault(phone)
        }
    }

    @Test
    fun highAndLowSwitchAtTheRealMidnightAroundAClockChange() {
        // The answer uses winter time for all three days, so its 31 October runs until 1:00 on the clock.
        fun high(time: String) = weather("new-york-clock-change", time).high
        assertEquals(16, high("2026-10-31T00:30:00-04:00"))
        assertEquals(16, high("2026-10-31T23:59:59-04:00"))
        assertEquals(5, weather("new-york-clock-change", "2026-11-01T00:00:00-04:00").low)
        assertEquals(5, weather("new-york-clock-change", "2026-11-01T00:59:00-04:00").low)
        assertEquals(5, weather("new-york-clock-change", "2026-11-01T23:59:59-05:00").low)
        assertEquals(20, high("2026-11-02T00:00:00-05:00"))
    }

    @Test
    fun aTimeZoneThePhoneDoesNotKnowFallsBackToTheOffset() {
        val reading = parseReading(saved("tokyo").replace("Asia/Tokyo", "Asia/New_Town"), 0)!!
        assertEquals(ZoneOffset.ofHours(9), reading.zone)
    }

    @Test
    fun nextHoursCrossMidnight() {
        val next = weather("adelaide", "2026-12-23T22:30:00+10:30").next
        assertEquals(listOf(15, 15, 14), next.map { it.temp })
        assertEquals(listOf(Condition.NIGHT, Condition.NIGHT, Condition.NIGHT), next.map { it.condition })
    }

    @Test
    fun hoursWithoutAValueAreLeftOut() {
        val answer = saved("tokyo").replaceFirst("\"temperature_2m\":[3.8,", "\"temperature_2m\":[null,")
        assertEquals(71, parseReading(answer, 0)!!.hours.size)
    }

    @Test
    fun anythingElseIsNotAReading() {
        for (answer in listOf("", "<html>", "[]", "{}", """{"error":true,"reason":"x"}""", saved("tokyo").dropLast(900))) {
            assertNull(parseReading(answer, 0))
        }
        assertNull(parseReading(saved("tokyo").replace("\"temperature_2m\":3.3", "\"temperature_2m\":null"), 0))
    }

    /** Answers one request with [response] and returns what was asked, or the exception. */
    private fun ask(response: String): Pair<String, Result<String>> =
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            var request = ""
            val answering = thread {
                server.accept().use { socket ->
                    val lines = socket.getInputStream().bufferedReader()
                    request = generateSequence { lines.readLine().takeIf { !it.isNullOrEmpty() } }.joinToString("\n")
                    socket.getOutputStream().write(response.toByteArray())
                }
            }
            val url = "http://${server.inetAddress.hostAddress}:${server.localPort}/v1/forecast"
            val result = runCatching { OpenMeteo(url) { true }.fetch(Place.near(35.6812, 139.7671)) }
            answering.join()
            request to result
        }

    private fun ok(body: String) = "HTTP/1.1 200 OK\r\nContent-Length: ${body.toByteArray().size}\r\n\r\n$body"

    @Test
    fun sendsTheRoundedPlaceAndNothingAboutTheUser() {
        val (request, result) = ask(ok(saved("tokyo")))
        assertEquals(saved("tokyo"), result.getOrThrow())
        val lines = request.lines()
        assertEquals(
            "GET /v1/forecast?latitude=35.7&longitude=139.8" +
                "&current=temperature_2m,weather_code,is_day,cloud_cover,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,is_day,cloud_cover,wind_speed_10m&wind_speed_unit=kmh" +
                "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&timeformat=unixtime&forecast_days=3 HTTP/1.1",
            lines[0],
        )
        val headers = lines.drop(1).associate { it.substringBefore(": ") to it.substringAfter(": ") }
        assertEquals("weather-app", headers["User-Agent"])
        assertEquals(emptySet<String>(), headers.keys - setOf("User-Agent", "Host", "Accept", "Connection"))
    }

    @Test
    fun refusalsRedirectsAndRubbishAreBadAnswers() {
        val responses = listOf(
            "HTTP/1.1 429 Too Many Requests\r\nContent-Length: 0\r\n\r\n",
            "HTTP/1.1 500 Internal Server Error\r\nContent-Length: 0\r\n\r\n",
            "HTTP/1.1 302 Found\r\nLocation: http://127.0.0.1:1/\r\nContent-Length: 0\r\n\r\n",
            ok("<html>Log in to this Wi-Fi</html>"),
        )
        for (response in responses) assertTrue(ask(response).second.exceptionOrNull() is BadAnswerException)
    }

    @Test
    fun noServerIsAnIoException() {
        val port = ServerSocket(0).use { it.localPort }
        assertThrows(IOException::class.java) {
            OpenMeteo("http://127.0.0.1:$port/") { true }.fetch(Place.near(0.0, 0.0))
        }
    }

    /** Only on request, as it needs the internet: LIVE_API=1 ./gradlew :app:testDebugUnitTest --rerun */
    @Test
    fun realRequest() {
        assumeTrue(System.getenv("LIVE_API") == "1")
        val answer = OpenMeteo { true }.fetch(Place.near(35.6812, 139.7671))
        val now = System.currentTimeMillis()
        val weather = parseReading(answer, now)!!.weather(now, TempUnit.CELSIUS)
        println("Tokyo now: $weather")
        assertEquals(3, weather.next.size)
        assertTrue(weather.low!! <= weather.high!!)
    }
}
