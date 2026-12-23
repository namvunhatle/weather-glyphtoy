package com.weatherglyph.toy

import android.content.Context
import android.content.SharedPreferences
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.core.TempUnit
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.core.sampleWeather

/** What the toy is told to show. [unit] and [show] are the user's; the rest is what the debug screen picked. A null condition means "no reading yet" in the sample weather. */
data class DebugChoice(
    val live: Boolean = true,
    val unit: TempUnit = TempUnit.CELSIUS,
    val condition: Condition? = Condition.RAIN,
    val temp: Int = 24,
    val old: Boolean = false,
    val maxLed: Int = Renderer.MAX_LED,
    val brightnessTest: Boolean = false,
    /** The "Show" row. */
    val show: Show = Show.BOTH,
) {
    /** What the toy shows at [now], given the last live [reading]. */
    fun weather(reading: Reading?, now: Long): Weather? =
        if (live) reading?.weather(now, unit) else condition?.let { sampleWeather(it, temp, old) }
}

/** [debug] is false in release builds, which have no test tools. A parameter so that tests can say so. */
class ToyStore(context: Context, private val debug: Boolean = BuildConfig.DEBUG) {
    private val prefs = context.applicationContext.getSharedPreferences("debug", Context.MODE_PRIVATE)

    fun load(): DebugChoice {
        val default = DebugChoice()
        val unit = TempUnit.entries.firstOrNull { it.name == prefs.getString("unit", null) } ?: default.unit
        // Up to 0.5.0 this was the switch "Weather picture", where off showed the temperature alone.
        val show = Show.entries.firstOrNull { it.name == prefs.getString("show", null) }
            ?: if (prefs.getBoolean("picture", true)) default.show else Show.TEMP
        // Everything else belongs to the test tools, which release builds do not have.
        if (!debug) return default.copy(unit = unit, show = show)
        val name = prefs.getString("condition", default.condition?.name).orEmpty()
        return DebugChoice(
            live = prefs.getBoolean("live", default.live),
            unit = unit,
            show = show,
            condition = Condition.entries.firstOrNull { it.name == name },
            temp = prefs.getInt("temp", default.temp),
            old = prefs.getBoolean("old", default.old),
            maxLed = prefs.getInt("maxLed", default.maxLed).takeIf { it in Renderer.MAX_LED_CHOICES } ?: default.maxLed,
            brightnessTest = prefs.getBoolean("brightnessTest", default.brightnessTest),
        )
    }

    fun save(choice: DebugChoice) {
        prefs.edit()
            .putBoolean("live", choice.live)
            .putString("unit", choice.unit.name)
            .putString("show", choice.show.name)
            .remove("picture")
            .putString("condition", choice.condition?.name.orEmpty())
            .putInt("temp", choice.temp)
            .putBoolean("old", choice.old)
            .putInt("maxLed", choice.maxLed)
            .putBoolean("brightnessTest", choice.brightnessTest)
            .apply()
    }

    /** Keep a reference to the listener: SharedPreferences only holds it weakly. */
    fun watch(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unwatch(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
}
