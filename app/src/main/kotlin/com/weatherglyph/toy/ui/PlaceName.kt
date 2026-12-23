package com.weatherglyph.toy.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import com.weatherglyph.toy.core.Place

/** Names places. */
interface PlaceNames {
    /** The name if it has been looked up before, without waiting. */
    fun known(place: Place): String?

    /** Looks it up, off the main thread. */
    suspend fun find(place: Place): String?
}

/** None, unless the app provides its city list. */
val LocalPlaceNames = staticCompositionLocalOf<PlaceNames> {
    object : PlaceNames {
        override fun known(place: Place) = null
        override suspend fun find(place: Place) = null
    }
}

/** The name of where the reading on show is from, or null while it is not known. */
@Composable
internal fun placeName(state: AppState): String? {
    val place = state.readingPlace ?: return null
    val names = LocalPlaceNames.current
    val found by produceState(place to names.known(place), place, names) { value = place to names.find(place) }
    // Just after the place changed, the last answer is still the one for the earlier place.
    return if (found.first == place) found.second else names.known(place)
}
