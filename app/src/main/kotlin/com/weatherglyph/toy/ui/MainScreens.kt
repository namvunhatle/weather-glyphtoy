package com.weatherglyph.toy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weatherglyph.toy.Age
import com.weatherglyph.toy.Cause
import com.weatherglyph.toy.HomeKind
import com.weatherglyph.toy.R
import com.weatherglyph.toy.ageOf
import com.weatherglyph.toy.cause
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.core.TempUnit
import com.weatherglyph.toy.core.View
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.homeKind
import com.weatherglyph.toy.label
import com.weatherglyph.toy.leftBehind
import com.weatherglyph.toy.testToolsPress

/** The one main screen: what the toy shows, how fresh it is, and the few things to choose. */
@Composable
fun HomeScreen(state: AppState, actions: Actions) = Page(top = 0.dp) {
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
    // Tapping the matrix is the long press on the toy. The Phone (4a) Pro has neither: only the now view.
    val views = state.device == Device.PHONE_3
    var view by rememberSaveable { mutableStateOf(View.NOW) }
    val next = View.entries[(view.ordinal + 1) % View.entries.size]
    val showNext: (() -> Unit)? = if (views) ({ view = next }) else null

    PhoneBack(state.device, Modifier.fullBleed()) { place ->
        Matrix(
            weather,
            description(weather, view, state.show),
            state.motion,
            place,
            view,
            clickLabel = if (views) stringResource(R.string.show_view, stringResource(name(next))) else null,
            onClick = showNext,
            show = state.show,
            device = state.device,
        )
    }
    if (views) ViewDots(view) else Gap(Space.m)
    val line = Modifier.fillMaxWidth()
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        if (view != View.NOW) Text(stringResource(name(view)), line, style = Type.small, textAlign = TextAlign.Center)
        if (problem != null) {
            if (view != View.NOW) Gap(Space.xs)
            ProblemLine(problemText(state, kind, problem), line)
        } else if (view == View.NOW) {
            Text(updated(state), line, style = Type.small, textAlign = TextAlign.Center)
        }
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
            Place(state)
        }
        Line(stringResource(R.string.show), padding = Space.xs) { Shows(state.show, actions.setShow) }
        Line(stringResource(R.string.temperature_unit), padding = Space.xs) { Units(state.unit, actions.setUnit) }
        Line(
            stringResource(R.string.toy_setup),
            modifier = Modifier.clickable(role = Role.Button, onClick = actions.openTurnOn),
        ) {
            Chevron()
        }
        Credit(actions.openTestTools)
    }
}

/** Which of the toy's three views the matrix shows. */
@Composable
private fun ViewDots(view: View) {
    Row(
        Modifier.fillMaxWidth().padding(top = Space.m, bottom = Space.s + Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally),
    ) {
        View.entries.forEach {
            Box(
                Modifier.size(6.dp).background(if (it == view) Palette.foreground else Palette.border, CircleShape)
                    .testTag(if (it == view) "dot-on-${it.ordinal}" else "dot-${it.ordinal}"),
            )
        }
    }
}

/** The city, or where the phone was for the reading on show. */
@Composable
private fun Place(state: AppState) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
        if (state.city == null) {
            Icon(R.drawable.ic_navigation, 14.dp, Palette.muted, stringResource(R.string.current_location_spoken))
        }
        Text(
            state.city?.name ?: placeName(state) ?: stringResource(R.string.current),
            Modifier.weight(1f, fill = false),
            style = Type.body.copy(color = Palette.muted),
            textAlign = TextAlign.End,
        )
        Chevron()
    }
}

private fun name(view: View) = when (view) {
    View.NOW -> R.string.view_now
    View.NEXT -> R.string.view_next
    View.HILO -> R.string.view_hilo
}

@Composable
private fun description(weather: Weather?, view: View, show: Show): String {
    if (weather == null) return stringResource(R.string.never_updated)
    val high = weather.high
    val low = weather.low
    return when {
        view == View.NOW && show == Show.TEMP -> stringResource(
            if (weather.old) R.string.matrix_temperature_old else R.string.matrix_temperature, weather.temp,
        )
        view == View.NOW && show == Show.WEATHER -> stringResource(
            if (weather.old) R.string.matrix_weather_old else R.string.matrix_weather,
            stringResource(label(weather.condition)),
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

/** Which of the weather and the temperature the matrix shows. */
@Composable
private fun Shows(chosen: Show, onChoose: (Show) -> Unit) {
    val both = stringResource(R.string.show_both)
    val weather = stringResource(R.string.show_weather)
    val temp = stringResource(R.string.show_temp)
    val temperature = stringResource(R.string.show_temp_spoken)
    Segments(
        Show.entries, chosen, onChoose,
        text = { when (it) { Show.BOTH -> both; Show.WEATHER -> weather; Show.TEMP -> temp } },
        spoken = { temperature.takeIf { _ -> it == Show.TEMP } },
    )
}

@Composable
private fun Units(chosen: TempUnit, onChoose: (TempUnit) -> Unit) {
    val celsius = stringResource(R.string.celsius)
    val fahrenheit = stringResource(R.string.fahrenheit)
    Segments(
        TempUnit.entries, chosen, onChoose,
        text = { if (it == TempUnit.CELSIUS) "°C" else "°F" },
        spoken = { if (it == TempUnit.CELSIUS) celsius else fahrenheit },
    )
}

/**
 * The choices in one button, the chosen one filled. Each is its own target of at least 48, and the outline
 * drawn behind them is lower than the targets. They stand in a line, or under each other when even the whole
 * width of the screen is too narrow for that, as with very large text. [spoken] is what TalkBack says where the
 * [text] on screen is not enough.
 */
@Composable
private fun <T> Segments(
    choices: List<T>,
    chosen: T,
    onChoose: (T) -> Unit,
    text: (T) -> String,
    spoken: (T) -> String?,
) {
    var stacked by remember { mutableStateOf(false) }
    Layout(
        content = {
            choices.forEachIndexed { i, choice ->
                val said = spoken(choice)
                val start = if (stacked || i == 0) 3.dp else 0.dp
                val end = if (stacked || i == choices.lastIndex) 3.dp else 0.dp
                Box(
                    Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                        .selectable(choice == chosen, role = Role.RadioButton, onClick = { onChoose(choice) })
                        .semantics { if (said != null) contentDescription = said }
                        .padding(start = start, end = end, top = 10.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.widthIn(min = 45.dp).heightIn(min = 28.dp)
                            .background(if (choice == chosen) Palette.foreground else Color.Transparent, CircleShape)
                            .padding(horizontal = Space.s),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text(choice),
                            style = if (choice == chosen) {
                                Type.medium.copy(color = Palette.background)
                            } else {
                                Type.body.copy(color = Palette.muted)
                            },
                        )
                    }
                }
            }
        },
        modifier = Modifier.drawBehind {
            val line = 1.dp.toPx()
            val inset = 7.dp.toPx()
            val height = size.height - 2 * inset
            drawRoundRect(
                Palette.border, Offset(line / 2, inset + line / 2), Size(size.width - line, height - line),
                CornerRadius(if (stacked) 24.dp.toPx() else height / 2), style = Stroke(line),
            )
        }.selectableGroup(),
    ) { measurables, constraints ->
        val widths = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val column = widths.sum() > constraints.maxWidth
        val placed = if (column) {
            val width = widths.max().coerceAtMost(constraints.maxWidth)
            measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        } else {
            val height = measurables.indices.maxOf { measurables[it].maxIntrinsicHeight(widths[it]) }
            measurables.map { it.measure(Constraints(minHeight = height, maxHeight = height)) }
        }
        val width = if (column) placed.maxOf { it.width } else placed.sumOf { it.width }
        val height = if (column) placed.sumOf { it.height } else placed.maxOf { it.height }
        layout(width, height) {
            stacked = column
            var at = 0
            placed.forEach {
                if (column) it.place(0, at) else it.place(at, 0)
                at += if (column) it.height else it.width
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
