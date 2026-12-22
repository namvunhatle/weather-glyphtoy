package com.weatherglyph.toy.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.weatherglyph.toy.Age
import com.weatherglyph.toy.Cause
import com.weatherglyph.toy.HomeKind
import com.weatherglyph.toy.R
import com.weatherglyph.toy.ageOf
import com.weatherglyph.toy.cause
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.TempUnit
import com.weatherglyph.toy.core.View
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.homeKind
import com.weatherglyph.toy.label
import com.weatherglyph.toy.leftBehind
import com.weatherglyph.toy.nextHours
import com.weatherglyph.toy.timeOf

/** Home, and "when updates stop". */
@Composable
fun HomeScreen(state: AppState, actions: Actions) = Page(top = headerTop()) {
    val kind = homeKind(state.reading, state.now, state.problem)
    val weather = state.reading?.weather(state.now, state.unit)
        ?.let { if (state.dimOld) it else it.copy(old = false) }

    Header(state.city?.name ?: stringResource(R.string.your_area)) {
        TextButton(stringResource(R.string.settings), actions.openSettings, it)
    }
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        if (kind == HomeKind.STALE) {
            Box(Modifier.padding(end = 8.dp).size(8.dp).background(Palette.red, CircleShape))
        }
        Text(updated(state, kind), style = Type.small)
    }
    val condition = weather?.let { stringResource(label(it.condition)) }
    Matrix(
        weather,
        when {
            weather == null -> stringResource(R.string.matrix_none)
            kind == HomeKind.STALE -> stringResource(R.string.matrix_old, condition!!, weather.temp)
            else -> stringResource(R.string.matrix_now, condition!!, weather.temp)
        },
        Modifier.padding(top = 16.dp).fillMaxWidth(0.76f).align(Alignment.CenterHorizontally),
        animate = state.motion && kind != HomeKind.STALE,
    )
    when (kind) {
        HomeKind.STALE, HomeKind.EMPTY_PROBLEM -> {
            val cause = cause(
                state.city == null, state.approximateAllowed, state.alwaysAllowed, state.connected, state.problem,
                state.restricted, state.batteryUnrestricted, hasReading = state.reading != null,
            )
            CauseNote(state, kind, cause)
            FixButtons(state, cause, actions)
        }
        HomeKind.FRESH, HomeKind.EMPTY -> {
            val leftBehind = leftBehind(state.reading, state.city == null, state.alwaysAllowed)
            if (leftBehind) CauseNote(state, kind, Cause.ALWAYS_MISSING)
            if (weather != null) Hours(state, weather)
            Views(weather)
            if (leftBehind) FixButtons(state, Cause.ALWAYS_MISSING, actions)
            // A first update that was cut off leaves no problem behind, only nothing.
            if (kind == HomeKind.EMPTY && !state.updating) {
                End { Ghost(stringResource(R.string.update_now), actions.updateNow) }
            }
        }
    }
}

@Composable
private fun updated(state: AppState, kind: HomeKind): String {
    val reading = state.reading
        ?: return stringResource(if (state.updating) R.string.updating else R.string.never_updated)
    val stale = kind == HomeKind.STALE
    return when (val age = ageOf(reading.age(state.now))) {
        Age.JustNow -> stringResource(R.string.updated_now)
        is Age.Minutes -> stringResource(R.string.updated_minutes, age.count)
        is Age.Hours -> stringResource(if (stale) R.string.last_updated_hours else R.string.updated_hours, age.count)
        is Age.Days -> stringResource(R.string.last_updated_days, age.count)
        Age.Unknown -> stringResource(R.string.last_updated_unknown)
    }
}

/** Now and the next three hours. Two to a row with large text, so that no time is cut. */
@Composable
private fun Hours(state: AppState, now: Weather) {
    val reading = state.reading ?: return
    val format = DateFormat.getTimeFormat(LocalContext.current)
    val columns = listOf(Triple(stringResource(R.string.now), now.condition, now.temp)) +
        reading.nextHours(state.now).map { Triple(reading.timeOf(it.start, format), it.condition, state.unit.show(it.temp)) }
    val perRow = if (LocalDensity.current.fontScale > 1.3f) 2 else 4
    Column(
        Modifier.padding(top = 20.dp).fillMaxWidth()
            .background(Palette.surface, RoundedCornerShape(20.dp)).padding(horizontal = 8.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        columns.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (time, condition, temp) -> Hour(time, condition, temp, Modifier.weight(1f)) }
                repeat(perRow - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Hour(time: String, condition: Condition, temp: Int, modifier: Modifier) {
    val name = stringResource(label(condition))
    // Read as one item: time, sky, temperature.
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(time, style = Type.small, textAlign = TextAlign.Center)
        MiniIcon(condition, Modifier.padding(vertical = 8.dp).width(32.dp).semantics { contentDescription = name })
        Text("$temp°", style = Type.medium)
    }
}

@Composable
private fun Views(weather: Weather?) {
    Text(stringResource(R.string.long_press_shows), Modifier.padding(top = 20.dp), style = Type.small)
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val none = stringResource(R.string.matrix_none)
        val high = weather?.high
        val low = weather?.low
        listOf(
            Triple(View.NOW, R.string.view_now, weather?.let { stringResource(R.string.matrix_now, stringResource(label(it.condition)), it.temp) }),
            Triple(View.NEXT, R.string.view_next, weather?.takeIf { it.next.isNotEmpty() }?.let { stringResource(R.string.matrix_next) }),
            Triple(View.HILO, R.string.view_hilo, if (high != null && low != null) stringResource(R.string.matrix_hilo, high, low) else null),
        ).forEach { (view, name, description) ->
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Matrix(weather, description ?: none, Modifier.fillMaxWidth(), view)
                Text(stringResource(name), style = Type.small, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CauseNote(state: AppState, kind: HomeKind, cause: Cause) {
    val why = when (cause) {
        Cause.LOCATION_OFF -> R.string.cause_location_off
        Cause.ALWAYS_MISSING -> R.string.cause_always_missing
        Cause.OFFLINE -> R.string.cause_offline
        Cause.NO_PLACE -> R.string.cause_no_place
        Cause.RESTRICTED, Cause.BATTERY -> R.string.cause_background
        Cause.BAD_ANSWER -> R.string.cause_bad_answer
        Cause.UNKNOWN -> R.string.cause_unknown
    }
    val tail = when {
        kind != HomeKind.STALE -> R.string.tail_none
        state.dimOld -> R.string.tail_dimmed
        else -> R.string.tail_last
    }
    // The background location note is complete as it is.
    val own = cause == Cause.ALWAYS_MISSING
    val title = if (own) R.string.always_missing_title else R.string.stale_title
    val text = if (own) stringResource(why) else stringResource(why) + " " + stringResource(tail)
    Note {
        Text(stringResource(title), style = Type.bold)
        Text(text, Modifier.padding(top = 4.dp), style = Type.small)
    }
}

/** The button that opens where [cause] can be put right, and "Update now". */
@Composable
private fun ColumnScope.FixButtons(state: AppState, cause: Cause, actions: Actions) {
    End {
        val fix: Pair<String, () -> Unit>? = when (cause) {
            Cause.LOCATION_OFF -> stringResource(R.string.open_app_settings) to actions.openAppSettings
            Cause.ALWAYS_MISSING -> stringResource(R.string.always_missing_button) to actions.allowAlways
            Cause.NO_PLACE -> stringResource(R.string.open_location_settings) to actions.openLocationSettings
            Cause.RESTRICTED -> stringResource(R.string.background_updates) to actions.openAppSettings
            Cause.BATTERY -> stringResource(R.string.background_updates) to actions.openBatterySettings
            Cause.OFFLINE, Cause.BAD_ANSWER, Cause.UNKNOWN -> null
        }
        val update = stringResource(if (state.updating) R.string.updating else R.string.update_now)
        if (fix == null) {
            Cta(update, actions.updateNow, enabled = !state.updating)
        } else {
            Cta(fix.first, fix.second)
            Ghost(update) { if (!state.updating) actions.updateNow() }
        }
    }
}

@Composable
fun SettingsScreen(state: AppState, actions: Actions) = Page {
    fun open(onClick: () -> Unit) = Modifier.clickable(role = Role.Button, onClick = onClick)
    Title(stringResource(R.string.settings))
    Gap(12.dp)
    Line(stringResource(R.string.location), first = true, modifier = open(actions.openLocation)) {
        Value(state.city?.name ?: stringResource(R.string.follow_me))
    }
    val celsius = state.unit == TempUnit.CELSIUS
    Line(
        stringResource(R.string.temperature_unit),
        modifier = open { actions.setUnit(if (celsius) TempUnit.FAHRENHEIT else TempUnit.CELSIUS) },
    ) {
        Value(stringResource(if (celsius) R.string.celsius else R.string.fahrenheit))
    }
    Line(stringResource(R.string.update_every), modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Value(stringResource(R.string.thirty_minutes))
    }
    SwitchLine(
        stringResource(R.string.animate_selected), stringResource(R.string.animate_selected_sub),
        state.animateToy, actions.setAnimate,
    )
    SwitchLine(stringResource(R.string.dim_old), stringResource(R.string.dim_old_sub), state.dimOld, actions.setDim)
    Line(stringResource(R.string.glyph_toys), modifier = open(actions.openToys)) {
        Value(stringResource(R.string.open))
    }
    actions.openTestTools?.let {
        Line(stringResource(R.string.test_tools), modifier = open(it)) { Value(stringResource(R.string.open)) }
    }
    End { Text(stringResource(R.string.attribution), style = Type.small) }
}
