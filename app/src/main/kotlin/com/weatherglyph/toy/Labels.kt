package com.weatherglyph.toy

import com.weatherglyph.toy.core.Condition

/** The name of a condition, for TalkBack and the test tools. */
internal fun label(condition: Condition?) = when (condition) {
    Condition.CLEAR -> R.string.clear
    Condition.NIGHT -> R.string.night
    Condition.PARTLY -> R.string.partly
    Condition.PARTLY_NIGHT -> R.string.partly_night
    Condition.CLOUDY -> R.string.cloudy
    Condition.OVERCAST -> R.string.overcast
    Condition.RAIN -> R.string.rain
    Condition.STORM -> R.string.storm
    Condition.SNOW -> R.string.snow
    Condition.FOG -> R.string.fog
    Condition.SLEET -> R.string.sleet
    Condition.WINDY -> R.string.windy
    Condition.HOT -> R.string.hot
    Condition.COLD -> R.string.cold
    null -> R.string.never_updated
}
