package com.weatherglyph.toy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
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

/** The sample of the first screen: there is no reading before setup. */
private val Sample = Weather(Condition.PARTLY, 27, emptyList(), null, null)

@Composable
fun WelcomeScreen(state: AppState, actions: Actions) = Page(top = MatrixTop) {
    Matrix(
        Sample,
        stringResource(R.string.matrix_now, stringResource(R.string.partly), Sample.temp),
        state.motion,
        Modifier.fillMaxWidth(0.82f).align(Alignment.CenterHorizontally),
    )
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
    Title(stringResource(R.string.location))
    Gap(Space.l)
    Option(stringResource(R.string.current_location), null, !form.oneCity) {
        onForm(form.copy(oneCity = false))
    }
    Gap(Space.s)
    Option(stringResource(R.string.city), null, form.oneCity) {
        onForm(form.copy(oneCity = true))
    }
    if (form.oneCity) CityPicker(form, onForm, onRetry) else Follow(state, setup, actions)
    if (form.oneCity) {
        End {
            Text(stringResource(R.string.city_privacy), style = Type.small)
            Gap(Space.l)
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
    End {
        Text(stringResource(R.string.location_privacy), style = Type.small)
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
        Gap(Space.s)
        Option(it.name, null, true) { pick(it) }
    }
    listed.forEach { hit: CityHit ->
        val city = hit.toCity()
        Gap(Space.s)
        Option(hit.name, hit.region.ifEmpty { null }, form.picked == city) { pick(city) }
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
        modifier = Modifier.padding(top = Space.m).fillMaxWidth(),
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
                    .heightIn(min = 56.dp).padding(Space.m),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.text.isEmpty()) Text(label, style = Type.body.copy(color = Palette.muted))
                field()
            }
        },
    )
}

/** Shown once after setup, and again from the "Glyph Matrix" row. */
@Composable
fun TurnOnScreen(state: AppState, actions: Actions) = Page {
    Title(stringResource(R.string.glyph_matrix))
    Gap(Space.l)
    // Android cannot tell whether the toy is added or picked for always-on, so the row stays open to tap.
    Line(
        stringResource(R.string.glyph_toys),
        Modifier.clickable(role = Role.Button, onClick = actions.openToys),
        first = true,
        sub = stringResource(R.string.glyph_toys_sub),
    ) {
        Value(stringResource(R.string.open))
    }
    val allowed = state.batteryUnrestricted
    Line(
        stringResource(R.string.background_updates),
        if (allowed) {
            Modifier.semantics(mergeDescendants = true) {}
        } else {
            Modifier.clickable(role = Role.Button, onClick = actions.openBatterySettings)
        },
    ) {
        Value(stringResource(if (allowed) R.string.allowed else R.string.allow), tappable = !allowed)
    }
    End { Cta(stringResource(R.string.done), actions.done) }
}
