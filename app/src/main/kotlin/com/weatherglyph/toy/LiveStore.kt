package com.weatherglyph.toy

import android.content.Context
import android.content.SharedPreferences
import com.weatherglyph.toy.core.Attempts
import com.weatherglyph.toy.core.Fix
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.WeatherStore

/** A fixed place picked by name, rounded like any other. */
data class City(val name: String, val latTenths: Int, val lonTenths: Int) {
    val place: Place get() = Place.ofTenths(latTenths, lonTenths)
}

private const val FOLLOW = "follow"

/** Private to the app, and kept out of backups and transfers to a new phone by the manifest. */
class LiveStore(private val prefs: SharedPreferences) : WeatherStore {
    constructor(context: Context) : this(context.getSharedPreferences("live", Context.MODE_PRIVATE))

    private class Parsed(val answer: String, val fetchedAt: Long, val oldPlace: Boolean, val reading: Reading?)

    // The toy asks for the reading on every frame, so parse each saved answer only once.
    @Volatile
    private var parsed: Parsed? = null

    /** The chosen city, or null when the weather follows the phone. */
    var city: City?
        // From one copy of the preferences, so that the three values belong together.
        get() {
            val all = prefs.all
            val name = all["cityName"] as String? ?: return null
            return City(name, all["cityLat"] as Int? ?: 0, all["cityLon"] as Int? ?: 0)
        }
        set(value) {
            // A new choice does not wait out the failures of the old one.
            val edit = prefs.edit().remove("failures").remove("lastAt").remove("problem")
            if (value == null) edit.remove("cityName").remove("cityLat").remove("cityLon")
            else edit.putString("cityName", value.name).putInt("cityLat", value.latTenths).putInt("cityLon", value.lonTenths)
            edit.apply()
        }

    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(value) = prefs.edit().putBoolean("onboarded", value).apply()

    var askedApproximate: Boolean
        get() = prefs.getBoolean("askedApproximate", false)
        set(value) = prefs.edit().putBoolean("askedApproximate", value).apply()

    /** Android showed that it will not ask for approximate location again. */
    var deniedForGood: Boolean
        get() = prefs.getBoolean("deniedForGood", false)
        set(value) = prefs.edit().putBoolean("deniedForGood", value).apply()

    var askedAlways: Boolean
        get() = prefs.getBoolean("askedAlways", false)
        set(value) = prefs.edit().putBoolean("askedAlways", value).apply()

    private fun sourceOf(city: City?) = city?.let { "city:${it.latTenths},${it.lonTenths}" } ?: FOLLOW

    private val source get() = sourceOf(city)

    // What the running update is for. The choice can change while its request is still out.
    @Volatile
    private var updatingFor: String? = null

    /** Reads the choice once; until [endUpdate], places and readings are saved and looked up under it. */
    fun beginUpdate(): City? = city.also { updatingFor = sourceOf(it) }

    fun endUpdate() {
        updatingFor = null
    }

    /** A reading or place saved for another choice is hidden, so one city never shows another's weather. */
    private fun belongs(key: String, choice: String = source) = prefs.getString(key, FOLLOW) == choice

    override val reading: Reading?
        get() = shown.first

    /**
     * The reading to show and the place it was fetched for, from one copy of the preferences, so that a name
     * made from the place can never belong to another reading. The place is null for readings saved before
     * it was kept with them.
     */
    val shown: Pair<Reading?, Place?>
        get() {
            val all = prefs.all
            val city = (all["cityName"] as String?)
                ?.let { City(it, all["cityLat"] as Int? ?: 0, all["cityLon"] as Int? ?: 0) }
            if ((all["answerSource"] ?: FOLLOW) != sourceOf(city)) return null to null
            val answer = all["answer"] as String? ?: return null to null
            val fetchedAt = all["fetchedAt"] as Long? ?: 0
            val oldPlace = all["oldPlace"] as Boolean? ?: false
            val known = parsed?.takeIf { it.answer == answer && it.fetchedAt == fetchedAt && it.oldPlace == oldPlace }
                ?: Parsed(answer, fetchedAt, oldPlace, parseReading(answer, fetchedAt, oldPlace)).also { parsed = it }
            val lat = all["answerLat"] as Int?
            val lon = all["answerLon"] as Int?
            val place = if (known.reading == null || lat == null || lon == null) null else Place.ofTenths(lat, lon)
            return known.reading to place
        }

    override fun saveReading(answer: String, fetchedAt: Long, oldPlace: Boolean) {
        val edit = prefs.edit().putString("answer", answer).putLong("fetchedAt", fetchedAt)
            .putBoolean("oldPlace", oldPlace).putString("answerSource", updatingFor ?: source)
        // The update saves the place it asks for just before the answer.
        val at = place?.place
        if (at == null) edit.remove("answerLat").remove("answerLon")
        else edit.putInt("answerLat", at.latTenths).putInt("answerLon", at.lonTenths)
        edit.apply()
    }

    // A place saved by 0.3.0 has no time and counts as the oldest.
    override var place: Fix?
        get() = if (prefs.contains("lat") && belongs("placeSource", updatingFor ?: source)) {
            Fix(Place.ofTenths(prefs.getInt("lat", 0), prefs.getInt("lon", 0)), prefs.getLong("placeAt", 0))
        } else {
            null
        }
        set(value) {
            val edit = prefs.edit()
            if (value == null) edit.remove("lat").remove("lon").remove("placeAt")
            else edit.putInt("lat", value.place.latTenths).putInt("lon", value.place.lonTenths)
                .putLong("placeAt", value.at).putString("placeSource", updatingFor ?: source)
            edit.apply()
        }

    override var attempts: Attempts
        get() = Attempts(
            failures = prefs.getInt("failures", 0),
            lastAt = prefs.getLong("lastAt", 0),
            problem = Problem.entries.firstOrNull { it.name == prefs.getString("problem", null) },
        )
        set(value) = prefs.edit()
            .putInt("failures", value.failures)
            .putLong("lastAt", value.lastAt)
            .putString("problem", value.problem?.name)
            .apply()

    /** Keep a reference to the listener: SharedPreferences only holds it weakly. */
    fun watch(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unwatch(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
}
