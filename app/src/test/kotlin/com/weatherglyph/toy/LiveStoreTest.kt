package com.weatherglyph.toy

import android.content.SharedPreferences
import com.weatherglyph.toy.core.Attempts
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Fix
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class LiveStoreTest {
    internal class FakePrefs : SharedPreferences, SharedPreferences.Editor {
        val values = mutableMapOf<String, Any?>()
        override fun getAll() = values
        override fun getString(key: String, default: String?) = values[key] as String? ?: default
        override fun getStringSet(key: String, default: MutableSet<String>?) = default
        override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
        override fun getLong(key: String, default: Long) = values[key] as Long? ?: default
        override fun getFloat(key: String, default: Float) = default
        override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
        override fun contains(key: String) = key in values
        override fun edit() = this
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        private fun put(key: String, value: Any?) = apply { if (value == null) values -= key else values[key] = value }
        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, value: MutableSet<String>?) = put(key, value)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = put(key, null)
        override fun clear() = apply { values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }

    private val prefs = FakePrefs()
    private val answer = javaClass.getResource("/open-meteo-tokyo.json")!!.readText()

    @Test
    fun startsEmptyAndShowsDashes() {
        val store = LiveStore(prefs)
        assertNull(store.reading)
        assertNull(store.place)
        assertEquals(Attempts(), store.attempts)
        assertNull(DebugChoice().weather(store.reading, 0))
    }

    @Test
    fun everythingSurvivesARestart() {
        val attempts = Attempts(3, 1234, Problem.OFFLINE)
        LiveStore(prefs).run {
            saveReading(answer, 1_797_963_300_000, oldPlace = true)
            place = Fix(Place.near(-34.93, 138.6), 99)
            this.attempts = attempts
        }
        val store = LiveStore(prefs)
        assertEquals(Condition.NIGHT, store.reading!!.condition)
        assertEquals(1_797_963_300_000, store.reading!!.fetchedAt)
        assertEquals(true, store.reading!!.oldPlace)
        assertEquals(Fix(Place.near(-34.93, 138.6), 99), store.place)
        assertEquals(attempts, store.attempts)
        store.attempts = Attempts()
        assertEquals(Attempts(), LiveStore(prefs).attempts)
    }

    @Test
    fun theReadingKeepsItsOwnPlace() {
        val store = LiveStore(prefs)
        store.saveReading(answer, 1, false)
        assertNull(store.shown.second)
        store.place = Fix(Place.ofTenths(210, 1058), 1)
        store.saveReading(answer, 2, false)
        // The phone has moved, and no forecast for the new place has arrived.
        store.place = Fix(Place.ofTenths(108, 1067), 3)
        assertEquals(Place.ofTenths(210, 1058), LiveStore(prefs).shown.second)
        store.city = City("Tokyo", 357, 1397)
        assertEquals(null to null, store.shown)
    }

    @Test
    fun parsesOnceUntilTheNextReading() {
        val store = LiveStore(prefs)
        store.saveReading(answer, 1, false)
        val first = store.reading
        assertSame(first, store.reading)
        store.saveReading(answer, 2, false)
        assertEquals(2, store.reading!!.fetchedAt)
    }

    @Test
    fun aDamagedReadingCountsAsNone() {
        val store = LiveStore(prefs)
        store.saveReading("{", 1, false)
        assertNull(store.reading)
    }

    @Test
    fun liveIsTheDefaultAndSampleIgnoresTheReading() {
        val store = LiveStore(prefs)
        val now = 1_797_963_300_000
        store.saveReading(answer, now, false)
        assertEquals(3, DebugChoice().weather(store.reading, now)!!.temp)
        assertEquals(24, DebugChoice(live = false).weather(store.reading, now)!!.temp)
    }
}
