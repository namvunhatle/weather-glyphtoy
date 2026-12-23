package com.weatherglyph.toy

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.weatherglyph.toy.core.Art
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.core.TempUnit
import com.weatherglyph.toy.core.ToyController
import com.weatherglyph.toy.core.View
import com.weatherglyph.toy.core.Weather
import com.weatherglyph.toy.ui.Actions
import com.weatherglyph.toy.ui.AppState
import com.weatherglyph.toy.ui.AppTheme
import com.weatherglyph.toy.ui.HomeScreen
import com.weatherglyph.toy.ui.LocalArt
import com.weatherglyph.toy.ui.LocalPlaceNames
import com.weatherglyph.toy.ui.PlaceNames
import com.weatherglyph.toy.ui.toyFrame
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Measures text with the real font.
@Config(sdk = [35], qualifiers = "en-rUS-w360dp-h1500dp")
class HomeTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = 1_800_000_000_000L
    private val reading = Reading(now, 20.0, Condition.RAIN, emptyList(), emptyList(), ZoneOffset.UTC)
    private val state = AppState(
        now, reading, approximateAllowed = true, alwaysAllowed = true, batteryUnrestricted = true,
    )
    private val old = state.copy(now = now + 3 * HOUR_MS, batteryUnrestricted = false)

    private fun show(state: AppState, actions: Actions = Actions(), fontScale: Float = 1f) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            AppTheme { HomeScreen(state, actions) }
        }
    }

    private fun says(text: String) = compose.onNodeWithText(text, substring = true).assertExists()
    private fun silent(text: String) = compose.onNodeWithText(text, substring = true).assertDoesNotExist()
    private fun press(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun `tapping the matrix goes through the toy's three views and the line names them`() {
        show(state)
        says("Updated just now")
        compose.onNodeWithContentDescription("Rain, 20 degrees").performClick()
        says("Next 3 hours")
        silent("Updated just now")
        compose.onNodeWithContentDescription("No reading yet").performClick()
        says("High and low")
        compose.onNodeWithContentDescription("No reading yet").performClick()
        says("Updated just now")
    }

    @Test
    fun `an old reading has one short line and one button`() {
        var battery = 0
        show(old, Actions(openBatterySettings = { battery++ }))
        says("No updates for 3 h. Background updates are off.")
        compose.onNodeWithContentDescription("Old reading, Rain, 20 degrees").assertExists()
        silent("Update now")
        press("Allow background updates")
        assertEquals(1, battery)
    }

    @Test
    fun `a problem without a button of its own offers Update now`() {
        var asked = 0
        show(old.copy(problem = Problem.OFFLINE), Actions(updateNow = { asked++ }))
        says("No updates for 3 h. No connection.")
        press("Update now")
        assertEquals(1, asked)
    }

    @Test
    fun `a recent reading for an old place says why and offers the way out`() {
        var asked = 0
        val left = state.copy(
            reading = reading.copy(oldPlace = true), alwaysAllowed = false, problem = Problem.ONLY_WHILE_OPEN,
        )
        show(left, Actions(fixAlways = { asked++ }))
        says("Background location is off.")
        silent("No updates")
        press("Allow all the time")
        assertEquals(1, asked)
    }

    @Test
    fun `a city never mentions location`() {
        show(state.copy(city = City("Tokyo", 357, 1397), approximateAllowed = false, alwaysAllowed = false))
        silent("Location access is off")
        says("Tokyo")
    }

    @Test
    fun `with no reading Home can ask for one`() {
        var asked = 0
        show(state.copy(reading = null), Actions(updateNow = { asked++ }))
        says("No reading yet")
        press("Update now")
        assertEquals(1, asked)
    }

    @Test
    fun `with no reading Home says that an update is running`() {
        show(state.copy(reading = null, updating = true))
        says("Updating…")
        silent("Update now")
    }

    @Test
    fun `the unit is chosen in its row`() {
        var chosen: TempUnit? = null
        show(state, Actions(setUnit = { chosen = it }))
        compose.onNodeWithContentDescription("Fahrenheit").performScrollTo().performClick()
        assertEquals(TempUnit.FAHRENHEIT, chosen)
    }

    @Test
    fun `Show has three radio buttons, between Location and the unit, and the chosen one is selected`() {
        var shown by mutableStateOf(state)
        val chosen = mutableListOf<Show>()
        compose.setContent { AppTheme { HomeScreen(shown, Actions(setShow = { chosen += it })) } }
        val parts = listOf(
            compose.onNodeWithText("Both"), compose.onNodeWithText("Weather"),
            compose.onNodeWithContentDescription("Temperature"),
        )
        parts.forEach {
            it.assert(role(Role.RadioButton)).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        for (show in Show.entries) {
            shown = state.copy(show = show)
            compose.waitForIdle()
            Show.entries.forEach { if (it == show) parts[it.ordinal].assertIsSelected() else parts[it.ordinal].assertIsNotSelected() }
        }
        parts.forEach { it.performScrollTo().performClick() }
        assertEquals(Show.entries.toList(), chosen)
        val bounds = parts[0].getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom <= compose.onNodeWithText("Temperature unit").getUnclippedBoundsInRoot().top)
        assertTrue(bounds.top >= compose.onNodeWithText("Location").getUnclippedBoundsInRoot().bottom)
        compose.onNodeWithText("Weather picture").assertDoesNotExist()
    }

    @Test
    fun `the matrix is described by what it shows`() {
        var shown by mutableStateOf(state)
        compose.setContent { AppTheme { HomeScreen(shown, Actions()) } }
        fun says(both: String, weather: String, temp: String) = listOf(both, weather, temp).forEachIndexed { i, text ->
            shown = shown.copy(show = Show.entries[i])
            compose.waitForIdle()
            compose.onNodeWithContentDescription(text).assertExists()
        }
        says("Rain, 20 degrees", "Rain", "20 degrees")
        shown = old
        says("Old reading, Rain, 20 degrees", "Old reading, Rain", "Old reading, 20 degrees")
        shown = state.copy(reading = null)
        says("No reading yet", "No reading yet", "No reading yet")
    }

    /**
     * Every part of "Show" is whole, inside the page's margins and apart from the others, its text on one line. With
     * [inALine] the title and the three parts stand beside each other.
     */
    private fun showFits(fontScale: Float, inALine: Boolean) {
        show(state, fontScale = fontScale)
        val screen = compose.onNode(isRoot()).getUnclippedBoundsInRoot()
        // The page's side padding.
        val margin = 24.dp
        val parts = listOf("Both", "Weather", "Temp").map {
            val result = layout(it)
            assertEquals(it, 1, result.lineCount)
            assertTrue(it, result.getLineRight(0) - result.getLineLeft(0) <= result.size.width + 1f)
            val text = compose.onNodeWithText(it, useUnmergedTree = true)
            val bounds = text.getUnclippedBoundsInRoot()
            assertTrue("$it: $bounds", bounds.left >= screen.left + margin && bounds.right <= screen.right - margin)
            assertTrue(it, text.fetchSemanticsNode().size.width >= result.getLineRight(0) - result.getLineLeft(0) - 1f)
            assertTrue(it, text.fetchSemanticsNode().size.height >= result.size.height)
            bounds
        }
        parts.zipWithNext { a, b -> assertTrue(a.right <= b.left || a.bottom <= b.top) }
        val title = compose.onNodeWithText("Show", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(parts.all { it.left >= title.right || it.top >= title.bottom })
        if (inALine) {
            assertTrue(parts.all { it.top < title.bottom && it.bottom > title.top && it.left > title.right })
        }
    }

    @Test @Config(qualifiers = "+w320dp")
    fun `Show fits at 320dp`() = showFits(1f, inALine = false)

    @Test
    fun `Show is one line at 360dp`() = showFits(1f, inALine = true)

    @Test @Config(qualifiers = "+w412dp")
    fun `Show is one line at 412dp`() = showFits(1f, inALine = true)

    @Test @Config(qualifiers = "+w320dp")
    fun `Show is never clipped at 320dp with large text`() = showFits(2f, inALine = false)

    @Test
    fun `Show is never clipped at 360dp with large text`() = showFits(2f, inALine = false)

    @Test @Config(qualifiers = "+w412dp")
    fun `Show is never clipped at 412dp with large text`() = showFits(2f, inALine = false)

    @Test
    fun `the unit has two sides, the chosen one selected`() {
        show(state)
        compose.onNodeWithContentDescription("Celsius").assertIsSelected().assert(role(Role.RadioButton))
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Fahrenheit").assertIsNotSelected().assert(role(Role.RadioButton))
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun `Location and Toy setup are buttons, and only the current location has the pointer`() {
        var shown by mutableStateOf(state)
        var location = 0
        var setup = 0
        compose.setContent {
            AppTheme { HomeScreen(shown, Actions(openLocation = { location++ }, openTurnOn = { setup++ })) }
        }
        compose.onNodeWithContentDescription("current location", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Location").assert(role(Role.Button)).performScrollTo().performClick()
        compose.onNodeWithText("Toy setup").assert(role(Role.Button)).performScrollTo().performClick()
        assertEquals(1 to 1, location to setup)
        shown = state.copy(city = City("Tokyo", 357, 1397))
        compose.onNodeWithContentDescription("current location", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `the name follows the place of the reading, and never shows an earlier one`() {
        val hanoi = Place.ofTenths(210, 1058)
        val saigon = Place.ofTenths(108, 1067)
        val wait = CompletableDeferred<Unit>()
        val names = object : PlaceNames {
            override fun known(place: Place) = null
            override suspend fun find(place: Place): String? {
                if (place == saigon) wait.await()
                return if (place == hanoi) "Hanoi" else "Ho Chi Minh City"
            }
        }
        var shown by mutableStateOf(state)
        compose.setContent {
            CompositionLocalProvider(LocalPlaceNames provides names) { AppTheme { HomeScreen(shown, Actions()) } }
        }
        says("Current")
        shown = state.copy(readingPlace = hanoi)
        says("Hanoi")
        shown = state.copy(readingPlace = saigon)
        compose.waitForIdle()
        silent("Hanoi")
        says("Current")
        wait.complete(Unit)
        compose.waitForIdle()
        says("Ho Chi Minh City")
        shown = state
        silent("Ho Chi Minh City")
    }

    @Test
    fun `the problem and its button stay in every view`() {
        var shown by mutableStateOf(old.copy(problem = Problem.OFFLINE))
        compose.setContent { AppTheme { HomeScreen(shown, Actions()) } }
        repeat(View.entries.size) { view ->
            says("No updates for 3 h. No connection.")
            says("Update now")
            compose.onNodeWithTag("dot-on-$view").assertExists()
            compose.onNode(matrix).performClick()
        }
        compose.onNodeWithTag("dot-on-0").assertExists()
    }

    private val matrix = SemanticsMatcher("shows the next view") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label?.startsWith("show ") == true
    }

    @Test
    fun `changing what is shown redraws the matrix at once`() {
        var chosen by mutableStateOf(Show.BOTH)
        var frame = IntArray(0)
        compose.setContent {
            CompositionLocalProvider(LocalArt provides { art }) {
                frame = toyFrame(weather, View.NOW, true, chosen)
            }
        }
        for (show in listOf(Show.TEMP, Show.WEATHER, Show.BOTH)) {
            chosen = show
            compose.waitForIdle()
            assertArrayEquals(show.name, Renderer.ledFrame(weather, art = art, show = show), frame)
        }
    }

    private fun role(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Test
    fun `a long press on the credit opens the test tools`() {
        var opened = 0
        show(state, Actions(openTestTools = { opened++ }))
        val credit = compose.onNodeWithText("Weather data by", substring = true)
        credit.performClick()
        assertEquals(0, opened)
        credit.performTouchInput { longClick() }
        assertEquals(1, opened)
    }

    private fun layout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    @Test
    fun `at 360dp every row and the credit stay on one line`() {
        show(state)
        listOf(
            "Location", "Current", "Show", "Both", "Weather", "Temp", "Temperature unit", "°C", "°F", "Toy setup",
            "Weather data by Open-Meteo.com, CC BY 4.0",
        ).forEach {
            assertEquals(it, 1, layout(it).lineCount)
        }
        // Beside their titles, not below them.
        listOf("Location" to "Current", "Temperature unit" to "°C").forEach { (title, value) ->
            val a = compose.onNodeWithText(title, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val b = compose.onNodeWithText(value, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue(title, b.top < a.bottom && b.left > a.right)
        }
    }

    @Test
    fun `switching a choice moves no text`() {
        var chosen by mutableStateOf(Show.BOTH)
        var unit by mutableStateOf(TempUnit.CELSIUS)
        compose.setContent { AppTheme { HomeScreen(state.copy(show = chosen, unit = unit), Actions()) } }
        fun places() = listOf("Show", "Both", "Weather", "Temp", "Temperature unit", "°C", "°F", "Toy setup").map {
            compose.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        val before = places()
        chosen = Show.TEMP
        unit = TempUnit.FAHRENHEIT
        compose.waitForIdle()
        assertEquals(before, places())
    }

    private fun targets(fontScale: Float) {
        show(old, fontScale = fontScale)
        val controls = compose.onAllNodes(hasClickAction())
        repeat(controls.fetchSemanticsNodes().size) {
            controls[it].assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
    }

    @Test
    fun `every control is at least 48`() = targets(1f)

    @Test
    fun `every control is at least 48 with large text`() = targets(2f)

    /** A two-frame picture, so that this holds with and without local-art/. */
    private val art = Art.parse(
        "GWF2".toByteArray() + byteArrayOf(2, 1, 0, 2, 0, 100) + byteArrayOf(-1, 0, 0, -1),
    )!!
    private val weather = Weather(Condition.RAIN, 20, emptyList(), 25, 15)

    @Test
    fun `the matrix shows what the toy shows, intro and all`() {
        var frame = IntArray(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalArt provides { art }) { frame = toyFrame(weather, View.NOW, true) }
        }
        compose.mainClock.advanceTimeByFrame()
        assertArrayEquals(Renderer.toLed(Renderer.frame(weather, art = art, artFrame = 0)), frame)
        compose.mainClock.advanceTimeBy(1000)
        assertArrayEquals(Renderer.ledFrame(weather, art = art), frame)
    }

    @Test
    fun `the matrix keeps its view when the app comes back`() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        var view by mutableStateOf(View.NOW)
        var frame = IntArray(0)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { frame = toyFrame(weather, view, false) }
        }
        view = View.HILO
        compose.waitForIdle()
        assertArrayEquals(Renderer.ledFrame(weather, View.HILO), frame)
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        compose.waitForIdle()
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertArrayEquals(Renderer.ledFrame(weather, View.HILO), frame)
    }

    @Test
    fun `on the (4a) Pro the matrix is the still 13x13 view, at once`() {
        var frame = IntArray(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalArt provides { art }) {
                frame = toyFrame(weather, View.NOW, true, device = Device.PHONE_4A_PRO)
            }
        }
        compose.mainClock.advanceTimeByFrame()
        assertArrayEquals(Renderer.ledFrame(weather, device = Device.PHONE_4A_PRO), frame)
    }

    @Test
    fun `on the (4a) Pro an old reading says so and the matrix is no button`() {
        show(old.copy(device = Device.PHONE_4A_PRO))
        compose.onNodeWithContentDescription("Old reading, Rain, 20 degrees").assertHasNoClickAction()
        compose.onNodeWithTag("dot-on-0").assertDoesNotExist()
        says("No updates for 3 h. Background updates are off.")
    }

    @Test
    fun `without a picture our drawing plays once and holds still`() {
        var frame = IntArray(0)
        compose.mainClock.autoAdvance = false
        compose.setContent { frame = toyFrame(weather, View.NOW, true) }
        compose.mainClock.advanceTimeBy(ToyController.ANIMATION_MS + 500)
        assertArrayEquals(Renderer.ledFrame(weather), frame)
    }
}
