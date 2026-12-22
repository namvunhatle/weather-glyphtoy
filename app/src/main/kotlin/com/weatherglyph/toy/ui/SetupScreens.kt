package com.weatherglyph.toy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.weatherglyph.toy.City
import com.weatherglyph.toy.CityHit
import com.weatherglyph.toy.LocationStep
import com.weatherglyph.toy.R
import com.weatherglyph.toy.SearchState
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.locationStep

/** The fixed picture of the Welcome screen: there is no reading before setup. */
private val Welcome = Weather(Condition.PARTLY, 24, emptyList(), null, null)

@Composable
fun WelcomeScreen(state: AppState, actions: Actions) = Page {
    Matrix(
        Welcome,
        stringResource(R.string.matrix_now, stringResource(R.string.partly), 24),
        Modifier.fillMaxWidth(),
        animate = state.motion,
    )
    End {
        Title(stringResource(R.string.welcome_title))
        Text(stringResource(R.string.welcome_sub), Modifier.padding(top = 8.dp), style = Type.body.copy(color = Palette.muted))
        Gap(24.dp)
        Cta(stringResource(R.string.set_up), actions.setUp)
    }
}

/** What has been picked and typed on the Location screen, not saved yet. */
data class LocationForm(
    val oneCity: Boolean = false,
    val query: String = "",
    val search: SearchState = SearchState.Idle,
    val picked: City? = null,
)

/** [setup] is true in the first run, where the button leads on to the next step. */
@Composable
fun LocationScreen(
    state: AppState,
    form: LocationForm,
    setup: Boolean,
    onForm: (LocationForm) -> Unit,
    onRetry: () -> Unit,
    actions: Actions,
) = Page {
    Title(stringResource(R.string.location_title))
    Gap(12.dp)
    Option(stringResource(R.string.follow_me), stringResource(R.string.follow_me_sub), !form.oneCity) {
        onForm(form.copy(oneCity = false))
    }
    Option(stringResource(R.string.one_city), stringResource(R.string.one_city_sub), form.oneCity) {
        onForm(form.copy(oneCity = true))
    }
    if (form.oneCity) CityPicker(form, onForm, onRetry) else Follow(state, setup, actions)
    if (form.oneCity) {
        End {
            Text(stringResource(R.string.city_privacy), Modifier.padding(bottom = 16.dp), style = Type.small)
            Cta(
                stringResource(if (setup) R.string.next_step else R.string.done),
                { form.picked?.let(actions.pickCity) },
                enabled = form.picked != null,
            )
        }
    }
}

@Composable
private fun ColumnScope.Follow(state: AppState, setup: Boolean, actions: Actions) {
    val step = locationStep(
        state.approximateAllowed, state.alwaysAllowed, state.askedApproximate, state.rationale, state.askedAlways,
        state.deniedForGood,
    )
    Note(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            when (step) {
                LocationStep.NOT_ASKED -> stringResource(R.string.location_note, state.alwaysLabel)
                LocationStep.DENIED -> stringResource(R.string.location_denied)
                LocationStep.DENIED_FOR_GOOD -> stringResource(R.string.location_denied_for_good)
                LocationStep.NEEDS_ALWAYS -> stringResource(R.string.location_needs_always, state.alwaysLabel)
                LocationStep.ALWAYS_DENIED -> stringResource(R.string.location_always_denied, state.alwaysLabel)
                LocationStep.ALLOWED -> stringResource(R.string.location_allowed)
            },
            style = Type.small,
        )
    }
    End {
        Text(stringResource(R.string.location_privacy), Modifier.padding(bottom = 16.dp), style = Type.small)
        when (step) {
            LocationStep.NOT_ASKED -> Cta(stringResource(R.string.allow_location), actions.allowLocation)
            LocationStep.DENIED -> {
                Cta(stringResource(R.string.open_app_settings), actions.openAppSettings)
                Ghost(stringResource(R.string.ask_again), actions.allowLocation)
            }
            LocationStep.DENIED_FOR_GOOD -> Cta(stringResource(R.string.open_app_settings), actions.openAppSettings)
            LocationStep.NEEDS_ALWAYS -> {
                Cta(stringResource(R.string.allow_always, state.alwaysLabel), actions.allowAlways)
                Ghost(stringResource(R.string.continue_without), actions.follow)
            }
            LocationStep.ALWAYS_DENIED -> {
                Cta(stringResource(R.string.open_app_settings), actions.openAppSettings)
                Ghost(stringResource(R.string.continue_without), actions.follow)
            }
            LocationStep.ALLOWED -> Cta(stringResource(if (setup) R.string.next_step else R.string.done), actions.follow)
        }
    }
}

@Composable
private fun CityPicker(form: LocationForm, onForm: (LocationForm) -> Unit, onRetry: () -> Unit) {
    SearchField(form.query) { onForm(form.copy(query = it)) }
    val focus = LocalFocusManager.current
    fun pick(city: City) {
        focus.clearFocus()
        onForm(form.copy(picked = city))
    }
    val search = form.search
    // The saved or picked city stays on show while no list holds it.
    val listed = (search as? SearchState.Found)?.places.orEmpty()
    form.picked?.takeIf { picked -> listed.none { it.toCity() == picked } }?.let {
        Option(it.name, null, true) { pick(it) }
    }
    listed.forEach { hit: CityHit ->
        val city = hit.toCity()
        Option(hit.name, hit.region.ifEmpty { null }, form.picked == city) { pick(city) }
    }
    val message = when (search) {
        SearchState.Searching -> R.string.searching
        SearchState.Offline -> R.string.search_offline
        SearchState.Failed -> R.string.search_failed
        is SearchState.Found -> R.string.search_none.takeIf { search.places.isEmpty() }
        SearchState.Idle -> null
    }
    if (message != null) {
        Text(
            stringResource(message),
            Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = Type.small,
        )
    }
    if (search == SearchState.Offline || search == SearchState.Failed) {
        Ghost(stringResource(R.string.search_retry), onRetry)
    }
}

/** In the style of an .opt row. */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    val label = stringResource(R.string.search_city)
    val text = rememberTextFieldState(query)
    val report by rememberUpdatedState(onQuery)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { report(it) }
    }
    BasicTextField(
        state = text,
        // No contentDescription: TalkBack would read it instead of what was typed.
        modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
        textStyle = Type.body,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Palette.foreground),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        decorator = { field ->
            Box(
                Modifier.clip(shape).background(Palette.surface)
                    .border(1.dp, if (focused) Palette.foreground else Palette.border, shape)
                    .heightIn(min = 56.dp).padding(17.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.text.isEmpty()) Text(label, style = Type.body.copy(color = Palette.muted))
                field()
            }
        },
    )
}

@Composable
fun TurnOnScreen(state: AppState, actions: Actions) = Page {
    Title(stringResource(R.string.turn_on_title))
    Gap(12.dp)
    // Android cannot tell whether the toy is added or picked for always-on, so both stay buttons.
    val add = stringResource(R.string.add_toy)
    Line(add, first = true, sub = stringResource(R.string.add_toy_sub)) {
        SmallButton(stringResource(R.string.open), actions.openToys, add)
    }
    val aod = stringResource(R.string.always_on)
    Line(aod, sub = stringResource(R.string.always_on_sub)) {
        SmallButton(stringResource(R.string.open), actions.openToys, aod)
    }
    val background = stringResource(R.string.background_updates)
    Line(background, sub = stringResource(R.string.background_updates_sub)) {
        if (state.batteryUnrestricted) {
            Text(stringResource(R.string.allowed), style = Type.small)
        } else {
            SmallButton(stringResource(R.string.open), actions.openBatterySettings, background)
        }
    }
    End {
        Cta(stringResource(R.string.finish), actions.finish)
        Ghost(stringResource(R.string.later), actions.finish)
    }
}
