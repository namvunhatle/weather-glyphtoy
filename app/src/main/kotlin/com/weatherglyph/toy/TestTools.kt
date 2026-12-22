package com.weatherglyph.toy

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.ui.Actions
import com.weatherglyph.toy.ui.AppState
import com.weatherglyph.toy.ui.Page
import com.weatherglyph.toy.ui.Title
import com.weatherglyph.toy.ui.Type
import kotlin.math.roundToInt

/** Debug builds only: sample weather for the toy, the brightness test and what the last update did. */
@Composable
fun TestToolsScreen(state: AppState, store: ToyStore, onLiveChanged: (Boolean) -> Unit, actions: Actions) = Page {
    var choice by remember { mutableStateOf(store.load()) }
    val slider = rememberSliderState(value = choice.temp.toFloat(), trackRange = -40f..130f)
    fun update(new: DebugChoice) {
        slider.value = new.temp.toFloat()
        choice = new
        store.save(new)
    }
    Title(stringResource(R.string.test_tools))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (live in listOf(true, false)) {
            FilterChip(
                selected = choice.live == live,
                onClick = {
                    update(choice.copy(live = live))
                    onLiveChanged(live)
                },
                label = { Text(stringResource(if (live) R.string.live_weather else R.string.sample_weather)) },
            )
        }
    }
    if (choice.live) Live(state, actions) else SampleSection(choice, slider, ::update)
    SwitchRow(R.string.brightness_test, choice.brightnessTest) { update(choice.copy(brightnessTest = it)) }
    Text(stringResource(R.string.brightness_test_note), style = Type.small)
    Text(stringResource(R.string.max_brightness), style = Type.body)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Renderer.MAX_LED_CHOICES.forEach { max ->
            FilterChip(
                selected = choice.maxLed == max,
                onClick = { update(choice.copy(maxLed = max)) },
                label = { Text(max.toString()) },
            )
        }
    }
}

@Composable
private fun Live(state: AppState, actions: Actions) {
    state.reading?.let {
        val time = DateUtils.formatDateTime(
            LocalContext.current, it.fetchedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
        )
        Text(time, style = Type.body)
    }
    Text(stringResource(R.string.last_error, stringResource(describe(state.problem))), style = Type.body)
    Button(onClick = actions.updateNow, enabled = !state.updating, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (state.updating) R.string.updating else R.string.update_now))
    }
}

@Composable
private fun SampleSection(choice: DebugChoice, slider: SliderState, update: (DebugChoice) -> Unit) {
    Text(stringResource(R.string.sample_note), style = Type.small)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (Condition.entries + null).forEach { condition ->
            FilterChip(
                selected = choice.condition == condition,
                onClick = { update(choice.copy(condition = condition)) },
                label = { Text(stringResource(label(condition))) },
            )
        }
    }
    Text(stringResource(R.string.temperature, choice.temp), style = Type.body)
    Slider(state = slider, onValueChange = { update(choice.copy(temp = it.roundToInt())) })
    // One degree at a time, because the slider is too coarse to hit an exact value.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { update(choice.copy(temp = (choice.temp - 1).coerceAtLeast(-40))) }) { Text("−1°") }
        Button(onClick = { update(choice.copy(temp = (choice.temp + 1).coerceAtMost(130))) }) { Text("+1°") }
    }
    SwitchRow(R.string.old_data, choice.old) { update(choice.copy(old = it)) }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = Type.body)
        Switch(checked = checked, onCheckedChange = null)
    }
}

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
    null -> R.string.no_reading
}

private fun describe(problem: Problem?) = when (problem) {
    null -> R.string.problem_none
    Problem.NO_PERMISSION -> R.string.cause_location_off
    Problem.ONLY_WHILE_OPEN -> R.string.cause_always_missing
    Problem.NO_LOCATION, Problem.OLD_PLACE -> R.string.cause_no_place
    Problem.OFFLINE -> R.string.cause_offline
    Problem.BAD_ANSWER -> R.string.cause_bad_answer
}
