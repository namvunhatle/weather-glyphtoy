package com.weatherglyph.toy

import com.weatherglyph.toy.core.Place
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One place found by name. [region] tells places with the same name apart. */
data class CityHit(val name: String, val region: String, val latitude: Double, val longitude: Double) {
    fun toCity(): City = Place.near(latitude, longitude).let { City(name, it.latTenths, it.lonTenths) }
}

sealed interface SearchState {
    /** Fewer than two letters typed. */
    data object Idle : SearchState
    data object Searching : SearchState
    data class Found(val places: List<CityHit>) : SearchState
    data object Offline : SearchState
    data object Failed : SearchState
}

/** Open-Meteo's geocoding API. Like the forecast, it needs no key or account. Blocks. */
class CitySearch(
    private val endpoint: String = "https://geocoding-api.open-meteo.com/v1/search",
    private val isConnected: () -> Boolean,
) {
    fun search(query: String): SearchState {
        if (!isConnected()) return SearchState.Offline
        return try {
            val name = URLEncoder.encode(query.trim(), "UTF-8")
            val connection = URL("$endpoint?name=$name&count=5&language=en&format=json")
                .openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", "weather-app")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return SearchState.Failed
                val answer = connection.inputStream.use { it.readBytes().decodeToString() }
                parseCities(answer)?.let { SearchState.Found(it) } ?: SearchState.Failed
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            // A time-out or a server that cannot be reached is not the phone being offline.
            if (isConnected()) SearchState.Failed else SearchState.Offline
        }
    }
}

/** Null if [answer] is not a search result. A search that finds nothing has no "results" at all. */
fun parseCities(answer: String): List<CityHit>? = try {
    val json = JSONObject(answer)
    val results = json.optJSONArray("results")
    when {
        results != null -> (0 until results.length()).map { i ->
            val hit = results.getJSONObject(i)
            CityHit(
                name = hit.getString("name"),
                region = listOf(hit.optString("admin1"), hit.optString("country"))
                    .filter { it.isNotBlank() }.distinct().joinToString(", "),
                latitude = hit.getDouble("latitude"),
                longitude = hit.getDouble("longitude"),
            )
        }
        json.has("generationtime_ms") -> emptyList()
        else -> null
    }
} catch (_: JSONException) {
    null
}
