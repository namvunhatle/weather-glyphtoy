package com.weatherglyph.toy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.key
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
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.locationStep

/** The sample of the first screen: there is no reading before setup. */
private val Sample = Weather(Condition.PARTLY, 27, emptyList(), null, null)

@Composable
fun WelcomeScreen(state: AppState, actions: Actions) = Page(top = 0.dp) {
    PhoneBack(state.device, Modifier.fullBleed()) { place ->
        Matrix(
            Sample, stringResource(R.string.matrix_now, stringResource(R.string.partly), Sample.temp), state.motion,
            place, device = state.device,
        )
    }
    End {
        Title(stringResource(R.string.welcome_title))
        Gap(Space.s)
        Text(stringResource(R.string.location_privacy), style = Type.small)
        Gap(Space.l)
        Cta(stringResource(R.string.use_current_location), actions.followMe)
        Gap(Space.s)
        Ghost(stringResource(R.string.choose_city), actions.chooseCity)
    }
}

/** What is chosen and typed on the Location screen. [current] is "Current location", which may not be allowed yet. */
data class LocationForm(
    val current: Boolean = true,
    val query: String = "",
    val search: SearchState = SearchState.Idle,
)

/** A choice is saved as soon as it is made. [setup] is true in the first run, where "Continue" leads on. */
@Composable
fun LocationScreen(
    state: AppState,
    form: LocationForm,
    setup: Boolean,
    onForm: (LocationForm) -> Unit,
    onRetry: () -> Unit,
    actions: Actions,
) = Page(top = Space.m) {
    TopBar(stringResource(R.string.location), actions.back)
    Gap(Space.m)
    val focus = LocalFocusManager.current
    val step = locationStep(
        state.approximateAllowed, state.alwaysAllowed, state.askedApproximate, state.rationale, state.askedAlways,
        state.deniedForGood,
    )
    Option(
        stringResource(R.string.current_location),
        // The reading on show is for a city until the choice is saved.
        if (state.city == null) placeName(state) else null,
        form.current,
    ) {
        focus.clearFocus()
        onForm(form.copy(current = true))
    }
    state.city?.let { city ->
        Gap(Space.s)
        Option(city.name, null, !form.current) {
            focus.clearFocus()
            onForm(form.copy(current = false))
            actions.pickCity(city)
        }
    }
    if (form.current) FollowNote(state, step)
    // A new field once a city is chosen, so that it is empty again.
    key(state.city) {
        CityPicker(form, state.city, onForm, onRetry) { city ->
            focus.clearFocus()
            onForm(LocationForm(current = false))
            actions.pickCity(city)
        }
    }
    End {
        val city = !form.current || form.query.isNotBlank()
        Text(stringResource(if (city) R.string.city_privacy else R.string.location_privacy), style = Type.small)
        if (form.current) {
            FollowButtons(state, step, setup, actions)
        } else if (setup && state.city != null) {
            Gap(Space.l)
            Cta(stringResource(R.string.next_step), actions.next)
        }
    }
}

@Composable
private fun FollowNote(state: AppState, step: LocationStep) {
    val note = when (step) {
        // Android's first question needs no explaining.
        LocationStep.NOT_ASKED, LocationStep.ALLOWED -> null
        LocationStep.DENIED, LocationStep.DENIED_FOR_GOOD -> stringResource(R.string.location_denied)
        LocationStep.NEEDS_ALWAYS -> stringResource(R.string.location_needs_always, state.alwaysLabel)
        LocationStep.ALWAYS_DENIED -> stringResource(R.string.location_always_denied, state.alwaysLabel)
    }
    if (note != null) {
        Note(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { Text(note, style = Type.small) }
    }
}

/** What is still to be done for "Current location". From Home, nothing once it is allowed. */
@Composable
private fun FollowButtons(state: AppState, step: LocationStep, setup: Boolean, actions: Actions) {
    if (step == LocationStep.ALLOWED && !setup) return
    Gap(Space.l)
    when (step) {
        LocationStep.NOT_ASKED -> Cta(stringResource(R.string.allow_location), actions.allowLocation)
        LocationStep.DENIED -> {
            Cta(stringResource(R.string.open_app_settings), actions.openAppSettings)
            Gap(Space.s)
            Ghost(stringResource(R.string.ask_again), actions.allowLocation)
        }
        LocationStep.DENIED_FOR_GOOD -> Cta(stringResource(R.string.open_app_settings), actions.openAppSettings)
        LocationStep.NEEDS_ALWAYS -> {
            Cta(stringResource(R.string.allow_always, state.alwaysLabel), actions.allowAlways)
            Gap(Space.s)
            Ghost(stringResource(R.string.continue_without), actions.follow)
        }
        LocationStep.ALWAYS_DENIED -> {
            Cta(stringResource(R.string.open_app_settings), actions.openAppSettings)
            Gap(Space.s)
            Ghost(stringResource(R.string.continue_without), actions.follow)
        }
        LocationStep.ALLOWED -> Cta(stringResource(R.string.next_step), actions.follow)
    }
}

/** The search field and what it found. [chosen] already has its own card above. */
@Composable
private fun CityPicker(
    form: LocationForm,
    chosen: City?,
    onForm: (LocationForm) -> Unit,
    onRetry: () -> Unit,
    onPick: (City) -> Unit,
) {
    SearchField(form.query) { onForm(form.copy(query = it)) }
    val search = form.search
    (search as? SearchState.Found)?.places.orEmpty().filter { it.toCity() != chosen }.forEach { hit: CityHit ->
        Gap(Space.s)
        Option(hit.name, hit.region.ifEmpty { null }, false) { onPick(hit.toCity()) }
    }
    val message = when (search) {
        SearchState.Searching -> R.string.searching
        SearchState.Offline -> R.string.cause_offline
        SearchState.Failed -> R.string.search_failed
        is SearchState.Found -> R.string.search_none.takeIf { search.places.isEmpty() }
        SearchState.Idle -> null
    }
    if (message != null) {
        Text(
            stringResource(message),
            Modifier.padding(top = Space.m).semantics { liveRegion = LiveRegionMode.Polite },
            style = Type.small,
        )
    }
    if (search == SearchState.Offline || search == SearchState.Failed) {
        Gap(Space.l)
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
        modifier = Modifier.padding(top = Space.s).fillMaxWidth(),
        textStyle = Type.body,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Palette.foreground),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        decorator = { field ->
            Row(
                Modifier.clip(shape).background(Palette.surface)
                    .border(1.dp, if (focused) Palette.foreground else Palette.border, shape)
                    .heightIn(min = 56.dp).padding(Space.m),
                horizontalArrangement = Arrangement.spacedBy(Space.s + Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(R.drawable.ic_search, 18.dp, Palette.muted)
                Box(Modifier.weight(1f)) {
                    if (text.text.isEmpty()) Text(label, style = Type.body.copy(color = Palette.muted))
                    field()
                }
            }
        },
    )
}

/** Shown once after setup, and again from the "Toy setup" row. [setup] is the first run, which ends with "Done". */
@Composable
fun TurnOnScreen(state: AppState, setup: Boolean, actions: Actions) = Page(top = Space.m) {
    TopBar(stringResource(R.string.toy_setup), actions.back.takeUnless { setup })
    Gap(Space.l)
    when (state.device) {
        // Android cannot tell whether the toy is added or picked for always-on, so its button stays.
        Device.PHONE_3 -> {
            Step(stringResource(R.string.glyph_toys), null, stringResource(R.string.glyph_toys_sub)) {
                Out(stringResource(R.string.open_glyph_toys), actions.openToys)
            }
            StepDivider()
            Background(state, actions)
        }
        Device.PHONE_4A_PRO -> {
            Background(state, actions)
            StepDivider()
            AlwaysOn(actions)
        }
    }
    if (setup) End { Cta(stringResource(R.string.done), actions.done) }
}

@Composable
private fun StepDivider() {
    Gap(Space.l)
    Divider()
    Gap(Space.l)
}

@Composable
private fun Background(state: AppState, actions: Actions) {
    val on = state.batteryUnrestricted
    Step(
        stringResource(R.string.background_updates),
        stringResource(if (on) R.string.on else R.string.off),
        // Nothing is left to do once it is on.
        if (on) null else stringResource(R.string.background_sub),
    ) {
        if (!on) Out(stringResource(R.string.open_battery_settings), actions.openBatterySettings)
    }
}

/** The Phone (4a) Pro has no Glyph Toys screen to open, only the way there through Android's settings. */
@Composable
private fun AlwaysOn(actions: Actions) {
    Text(stringResource(R.string.always_on_toy), style = Type.body)
    Gap(Space.xs)
    Text(stringResource(R.string.in_settings), style = Type.body.copy(color = Palette.muted))
    Gap(Space.m)
    val steps = listOf(
        R.string.open_glyph_interface, R.string.open_flip_to_glyph, R.string.open_always_on_toy,
        R.string.turn_it_on, R.string.choose_weather,
    )
    steps.forEachIndexed { i, step ->
        // TalkBack reads a number with its step.
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = Space.xs)) {
            Text("${i + 1}", Modifier.widthIn(min = 28.dp), style = Type.body.copy(color = Palette.muted))
            Text(stringResource(step), Modifier.weight(1f), style = Type.body)
        }
    }
    Gap(Space.m)
    Out(stringResource(R.string.open_settings), actions.openSettings)
}

/** One thing to set up: its name and state, what to do there, and the way there. */
@Composable
private fun Step(title: String, state: String?, text: String?, button: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Text(title, Modifier.weight(1f), style = Type.body)
        if (state != null) Text(state, style = Type.body.copy(color = Palette.muted))
    }
    if (text != null) {
        Gap(Space.xs)
        Text(text, style = Type.small)
        Gap(Space.m)
    }
    button()
}
