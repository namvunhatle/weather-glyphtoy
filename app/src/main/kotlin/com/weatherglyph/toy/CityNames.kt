package com.weatherglyph.toy

import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.ui.PlaceNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The name of a saved place, from the city list inside the app (scripts/build-city-list.mjs). Nothing is
 * sent anywhere. [open] gives the list: name, latitude, longitude and population on each line.
 */
class CityNames(private val open: () -> InputStream) : PlaceNames {
    private class City(val name: String, val latitude: Double, val longitude: Double, val population: Int)

    private val cities by lazy {
        open().bufferedReader().useLines { lines ->
            lines.map { line ->
                val (name, latitude, longitude, population) = line.split('\t')
                City(name, radians(latitude.toDouble()), radians(longitude.toDouble()), population.toInt())
            }.toList()
        }
    }

    // Empty for a place with no city near it.
    private val found = ConcurrentHashMap<Place, String>()

    override fun known(place: Place) = found[place]?.ifEmpty { null }

    override suspend fun find(place: Place) = withContext(Dispatchers.Default) { name(place) }

    /** The most populous city within 15 km, else the nearest within 100 km, else null. Blocks. */
    fun name(place: Place): String? = found.getOrPut(place) { search(place) }.ifEmpty { null }

    private fun search(place: Place): String {
        val latitude = radians(place.latTenths / 10.0)
        val longitude = radians(place.lonTenths / 10.0)
        var big: City? = null
        var bigAway = 0.0
        var nearest: City? = null
        var nearestAway = FAR_KM
        for (city in cities) {
            val away = km(latitude, longitude, city.latitude, city.longitude)
            val best = big
            // Of two equally large ones, the nearer.
            if (away <= CLOSE_KM && (best == null || city.population > best.population ||
                    city.population == best.population && away < bigAway)
            ) {
                big = city
                bigAway = away
            }
            if (away <= nearestAway) {
                nearest = city
                nearestAway = away
            }
        }
        return (big ?: nearest)?.name.orEmpty()
    }

    /** Along the great circle, so that the 180 degree line and the poles need nothing special. */
    private fun km(latitude: Double, longitude: Double, toLatitude: Double, toLongitude: Double): Double {
        val north = sin((toLatitude - latitude) / 2)
        val east = sin((toLongitude - longitude) / 2)
        val chord = north * north + cos(latitude) * cos(toLatitude) * east * east
        return 2 * EARTH_KM * asin(min(1.0, sqrt(chord)))
    }

    private fun radians(degrees: Double) = degrees * PI / 180

    private companion object {
        const val CLOSE_KM = 15.0
        const val FAR_KM = 100.0
        const val EARTH_KM = 6371.0
    }
}
