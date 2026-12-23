package com.weatherglyph.toy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weatherglyph.toy.Age
import com.weatherglyph.toy.Cause
import com.weatherglyph.toy.HomeKind
import com.weatherglyph.toy.R
import com.weatherglyph.toy.ageOf
import com.weatherglyph.toy.cause
import com.weatherglyph.toy.core.TempUnit
import com.weatherglyph.toy.core.View
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.homeKind
import com.weatherglyph.toy.label
import com.weatherglyph.toy.leftBehind
import com.weatherglyph.toy.testToolsPress

/** The one main screen: what the toy shows, how fresh it is, and the few things to choose. */
@Composable
fun HomeScreen(state: AppState, actions: Actions) = Page(top = MatrixTop) {
    val kind = homeKind(state.reading, state.now, state.problem)
    val sample = state.sample
    val weather = if (sample != null) {
        sample.weather(state.reading, state.now)
    } else {
        state.reading?.weather(state.now, state.unit)
    }
    val problem = when {
        kind == HomeKind.STALE || kind == HomeKind.EMPTY_PROBLEM -> cause(
            state.city == null, state.approximateAllowed, state.alwaysAllowed, state.connected, state.problem,
            state.restricted, state.batteryUnrestricted, hasReading = state.reading != null,
        )
        leftBehind(state.reading, state.city == null, state.alwaysAllowed) -> Cause.ALWAYS_MISSING
        else -> null
    }
    // Tapping the matrix is the long press on the toy.
    var view by rememberSaveable { mutableStateOf(View.NOW) }
    val next = View.entries[(view.ordinal + 1) % View.entries.size]

    Matrix(
        weather,
        description(weather, view, state.picture),
        state.motion,
        Modifier.fillMaxWidth(0.82f).align(Alignment.CenterHorizontally),
        view,
        clickLabel = stringResource(R.string.show_view, stringResource(name(next))),
        onClick = { view = next },
        picture = state.picture,
    )
    val line = Modifier.fillMaxWidth().padding(top = Space.l).semantics { liveRegion = LiveRegionMode.Polite }
    when {
        view != View.NOW -> Text(stringResource(name(view)), line, style = Type.small, textAlign = TextAlign.Center)
        problem != null -> ProblemLine(problemText(state, kind, problem), line)
        else -> Text(updated(state), line, style = Type.small, textAlign = TextAlign.Center)
    }
    if (problem != null) {
        Gap(Space.l)
        Fix(state, problem, actions)
    } else if (kind == HomeKind.EMPTY && !state.updating) {
        // A first update that was cut off leaves no problem behind, only nothing.
        Gap(Space.l)
        Ghost(stringResource(R.string.update_now), actions.updateNow)
    }
    End {
        Line(
            stringResource(R.string.location),
            modifier = Modifier.clickable(role = Role.Button, onClick = actions.openLocation),
            first = true,
        ) {
            Value(state.city?.name ?: stringResource(R.string.current))
        }
        Line(stringResource(R.string.weather_picture), padding = Space.xs) {
            PictureChoice(state.picture, actions.setPicture)
        }
        Line(stringResource(R.string.temperature_unit), padding = Space.xs) { Units(state.unit, actions.setUnit) }
        Line(
            stringResource(R.string.glyph_matrix),
            modifier = Modifier.clickable(role = Role.Button, onClick = actions.openTurnOn),
        ) {
            Value(stringResource(R.string.set_up))
        }
        Credit(actions.openTestTools)
    }
}

private fun name(view: View) = when (view) {
    View.NOW -> R.string.view_now
    View.NEXT -> R.string.view_next
    View.HILO -> R.string.view_hilo
}

@Composable
private fun description(weather: Weather?, view: View, picture: Boolean): String {
    if (weather == null) return stringResource(R.string.never_updated)
    val high = weather.high
    val low = weather.low
    return when {
        view == View.NOW && !picture -> stringResource(
            if (weather.old) R.string.matrix_temperature_old else R.string.matrix_temperature, weather.temp,
        )
        view == View.NOW -> stringResource(
            if (weather.old) R.string.matrix_old else R.string.matrix_now,
            stringResource(label(weather.condition)), weather.temp,
        )
        view == View.NEXT && weather.next.isNotEmpty() -> stringResource(R.string.matrix_next)
        view == View.HILO && high != null && low != null -> stringResource(R.string.matrix_hilo, high, low)
        else -> stringResource(R.string.never_updated)
    }
}

@Composable
private fun updated(state: AppState): String {
    val reading = state.reading
        ?: return stringResource(if (state.updating) R.string.updating else R.string.never_updated)
    return when (val age = ageOf(reading.age(state.now))) {
        Age.JustNow -> stringResource(R.string.updated_now)
        is Age.Minutes -> stringResource(R.string.updated_minutes, age.count)
        is Age.Hours -> stringResource(R.string.updated_hours, age.count)
        is Age.Days -> stringResource(R.string.updated_days, age.count)
        Age.Unknown -> stringResource(R.string.updated_unknown)
    }
}

/** One short line: how long nothing has arrived, when the reading is old, and why. */
@Composable
private fun problemText(state: AppState, kind: HomeKind, cause: Cause): String {
    val why = when (cause) {
        Cause.LOCATION_OFF -> R.string.cause_location_off
        Cause.ALWAYS_MISSING -> R.string.cause_always_missing
        Cause.OFFLINE -> R.string.cause_offline
        Cause.NO_PLACE -> R.string.cause_no_place
        Cause.RESTRICTED, Cause.BATTERY -> R.string.cause_background
        Cause.BAD_ANSWER -> R.string.cause_bad_answer
        Cause.UNKNOWN -> null
    }?.let { stringResource(it) }
    val reading = state.reading
    val since = if (reading == null || kind != HomeKind.STALE) {
        null
    } else {
        when (val age = ageOf(reading.age(state.now))) {
            is Age.Hours -> stringResource(R.string.no_updates_hours, age.count)
            is Age.Days -> stringResource(R.string.no_updates_days, age.count)
            else -> stringResource(R.string.no_updates_unknown)
        }
    }
    return listOfNotNull(since, why).joinToString(" ").ifEmpty { stringResource(R.string.never_updated) }
}

/** With the red dot in front, which wraps along with the text. */
@Composable
private fun ProblemLine(text: String, modifier: Modifier) {
    val dot = InlineTextContent(Placeholder(13.sp, 13.sp, PlaceholderVerticalAlign.TextCenter)) {
        Box(Modifier.fillMaxSize().padding(start = 0.dp, end = 6.dp, top = 3.dp, bottom = 3.dp).background(Palette.red, CircleShape))
    }
    Text(
        buildAnnotatedString {
            appendInlineContent("dot", " ")
            append(text)
        },
        modifier,
        // Balanced, so that a second line is never one word.
        style = Type.small.copy(lineBreak = LineBreak.Heading),
        textAlign = TextAlign.Center,
        inlineContent = mapOf("dot" to dot),
    )
}

/** The one button that puts [cause] right. */
@Composable
private fun Fix(state: AppState, cause: Cause, actions: Actions) {
    val fix: Pair<Int, () -> Unit>? = when (cause) {
        Cause.LOCATION_OFF -> R.string.open_app_settings to actions.openAppSettings
        Cause.ALWAYS_MISSING -> R.string.always_missing_button to actions.fixAlways
        Cause.NO_PLACE -> R.string.open_location_settings to actions.openLocationSettings
        Cause.RESTRICTED -> R.string.allow_background to actions.openAppSettings
        Cause.BATTERY -> R.string.allow_background to actions.openBatterySettings
        Cause.OFFLINE, Cause.BAD_ANSWER, Cause.UNKNOWN -> null
    }
    if (fix != null) {
        Cta(stringResource(fix.first), fix.second)
    } else {
        Cta(
            stringResource(if (state.updating) R.string.updating else R.string.update_now),
            actions.updateNow,
            enabled = !state.updating,
        )
    }
}

@Composable
private fun PictureChoice(picture: Boolean, onChoose: (Boolean) -> Unit) = Choice(
    listOf(true, false),
    picture,
    text = { stringResource(if (it) R.string.on else R.string.off) },
    name = { stringResource(if (it) R.string.picture_on else R.string.picture_off) },
    onChoose,
)

@Composable
private fun Units(chosen: TempUnit, onChoose: (TempUnit) -> Unit) = Choice(
    TempUnit.entries,
    chosen,
    text = { if (it == TempUnit.CELSIUS) "°C" else "°F" },
    name = { stringResource(if (it == TempUnit.CELSIUS) R.string.celsius else R.string.fahrenheit) },
    onChoose,
)

/** Two values side by side, the chosen one bright. Each is its own target of at least 48. */
@Composable
private fun <T> Choice(
    options: List<T>,
    chosen: T,
    text: @Composable (T) -> String,
    name: @Composable (T) -> String,
    onChoose: (T) -> Unit,
) {
    // The empty end of the last target hangs into the page's margin, so that its text lines up with the other values.
    val width = rememberTextMeasurer().measure(text(options.last()), Type.body).size.width
    val spare = with(LocalDensity.current) { 43.dp - width.toDp() }.coerceAtLeast(5.dp)
    Row(Modifier.offset(x = spare).selectableGroup(), horizontalArrangement = Arrangement.Start) {
        options.forEachIndexed { i, option ->
            val spoken = name(option)
            Box(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .selectable(option == chosen, role = Role.RadioButton, onClick = { onChoose(option) })
                    .semantics { contentDescription = spoken }
                    .padding(horizontal = 5.dp),
                contentAlignment = if (i == 0) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Text(text(option), style = if (option == chosen) Type.medium else Type.body.copy(color = Palette.muted))
            }
        }
    }
}

/** In debug builds a long press opens the test tools. */
@Composable
private fun Credit(openTestTools: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().testToolsPress(openTestTools)) {
        Text(stringResource(R.string.attribution), Modifier.padding(top = Space.m), style = Type.small)
    }
}
