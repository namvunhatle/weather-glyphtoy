package com.weatherglyph.toy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Day
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.Hour
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.ui.Actions
import com.weatherglyph.toy.ui.AppState
import com.weatherglyph.toy.ui.AppTheme
import com.weatherglyph.toy.ui.HomeScreen
import com.weatherglyph.toy.ui.LocalArt
import com.weatherglyph.toy.ui.LocalPlaceNames
import com.weatherglyph.toy.ui.PlaceNames
import com.weatherglyph.toy.ui.LocationForm
import com.weatherglyph.toy.ui.LocationScreen
import com.weatherglyph.toy.ui.TurnOnScreen
import com.weatherglyph.toy.ui.WelcomeScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone

/** Draws every screen to a PNG in build/screens. SDK 35: newer ones need a newer JDK than the project. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreensTest(private val width: Int, private val fontScale: Float, private val suffix: String) {
    @get:Rule
    val compose = createComposeRule()

    private val now = 1_800_000_000_000L - 1_800_000_000_000L % HOUR_MS + 19 * MINUTE_MS

    private fun reading(age: Long, condition: Condition, temp: Double) = Reading(
        fetchedAt = now - age,
        temp = temp,
        condition = condition,
        hours = listOf(Condition.RAIN, Condition.CLOUDY, Condition.PARTLY).mapIndexed { i, c ->
            Hour(now - 19 * MINUTE_MS + (i + 1) * HOUR_MS, listOf(24.0, 23.0, 25.0)[i], c)
        },
        days = listOf(Day(Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate(), 28.0, 21.0)),
        zone = ZoneOffset.UTC,
    )

    private object Hanoi : PlaceNames {
        override fun known(place: Place) = "Hanoi"
        override suspend fun find(place: Place) = "Hanoi"
    }

    private val base = AppState(now = now, motion = false)
    private val fresh = base.copy(
        reading = reading(12 * MINUTE_MS, Condition.RAIN, 24.0),
        approximateAllowed = true, alwaysAllowed = true, readingPlace = Place.ofTenths(210, 1058),
    )
    private val tokyo = City("Tokyo", 357, 1397)
    private val leftBehind = fresh.copy(
        reading = fresh.reading!!.copy(oldPlace = true), alwaysAllowed = false, problem = Problem.ONLY_WHILE_OPEN,
    )
    private val old = fresh.copy(reading = reading(3 * HOUR_MS, Condition.CLOUDY, 22.0))

    /** Renders [content] as tall as it needs to be, so that nothing below the fold is left unchecked. */
    private fun shot(name: String, content: @Composable () -> Unit) = shot(name, null, content)

    private fun shot(name: String, tap: String?, content: @Composable () -> Unit) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        // Both phones have a 20:9 screen; large text gets extra height so the whole page is in the picture.
        val height = if (fontScale > 1) 1500 else (width * 20 + 8) / 9
        RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-xhdpi")
        val art = ArtStore(RuntimeEnvironment.getApplication().assets)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalArt provides { art[it] },
                LocalPlaceNames provides Hanoi,
            ) {
                AppTheme { content() }
            }
        }
        if (tap != null) compose.onNodeWithContentDescription(tap).performClick()
        assertNothingClipped()
        compose.onNode(isRoot()).captureRoboImage("${System.getProperty("screens.dir")}/$name-$suffix.png")
    }

    /** Every text is inside the screen's sides, fits its own box, and breaks only between words. */
    private fun assertNothingClipped() {
        val screen = compose.onNode(isRoot()).getUnclippedBoundsInRoot()
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
        repeat(texts.fetchSemanticsNodes().size) { i ->
            val bounds = texts[i].getUnclippedBoundsInRoot()
            val results = mutableListOf<TextLayoutResult>()
            texts[i].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val layout = results.single()
            val text = layout.layoutInput.text.text
            assertTrue("$text is off the side", bounds.left >= screen.left && bounds.right <= screen.right)
            assertTrue("$text is cut in height", texts[i].fetchSemanticsNode().size.height >= layout.size.height)
            repeat(layout.lineCount) { line ->
                val wide = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue("$text is too wide", wide <= layout.size.width + 1f)
                if (line < layout.lineCount - 1) {
                    val end = layout.getLineEnd(line)
                    assertTrue("$text breaks inside a word", text[end - 1] in " -.\n" || text[end] in " \n")
                }
            }
        }
    }

    private fun location(state: AppState, form: LocationForm = LocationForm()): @Composable () -> Unit =
        { LocationScreen(state, form, setup = true, {}, {}, Actions()) }

    private fun fromHome(state: AppState, form: LocationForm = LocationForm()): @Composable () -> Unit =
        { LocationScreen(state, form, setup = false, {}, {}, Actions()) }

    @Test fun welcome() = shot("1-welcome") { WelcomeScreen(base, Actions()) }

    @Test fun turnOn() = shot("2-turn-on") { TurnOnScreen(base, setup = true, Actions()) }

    @Test fun toySetup() = shot("2-toy-setup") { TurnOnScreen(base, setup = false, Actions()) }

    @Test fun toySetupOn() =
        shot("2-toy-setup-on") { TurnOnScreen(base.copy(batteryUnrestricted = true), setup = false, Actions()) }

    @Test fun home() = shot("3-home") { HomeScreen(fresh, Actions()) }

    @Test fun homeWeather() = shot("3-home-weather") { HomeScreen(fresh.copy(show = Show.WEATHER), Actions()) }

    @Test fun homeTemp() = shot("3-home-temp") { HomeScreen(fresh.copy(show = Show.TEMP), Actions()) }

    @Test fun homeNext() = shot("3-home-next", "Rain, 24 degrees") { HomeScreen(fresh, Actions()) }

    @Test fun homeCity() = shot("3-home-city") { HomeScreen(fresh.copy(city = tokyo), Actions()) }

    @Test fun stoppedOfflineNext() = shot("4-problem-offline-next", "Old reading, Cloudy, 22 degrees") {
        HomeScreen(old.copy(connected = false, problem = Problem.OFFLINE), Actions())
    }

    @Test fun homeNoReading() = shot("3-home-empty") { HomeScreen(base, Actions()) }

    @Test fun homeFirstUpdate() = shot("3-home-empty-updating") { HomeScreen(base.copy(updating = true), Actions()) }

    @Test fun stopped() = shot("4-problem-background") { HomeScreen(old, Actions()) }

    @Test fun stoppedOffline() = shot("4-problem-offline") {
        HomeScreen(old.copy(connected = false, problem = Problem.OFFLINE), Actions())
    }

    @Test fun stoppedBackgroundLocation() = shot("4-problem-background-location") {
        HomeScreen(old.copy(alwaysAllowed = false), Actions())
    }

    @Test fun leftBehind() = shot("4-problem-old-place") { HomeScreen(leftBehind, Actions()) }

    @Test fun location() = shot("5-location", location(base))

    @Test fun locationAlways() =
        shot("5-location-second-question", location(base.copy(approximateAllowed = true)))

    @Test fun locationDenied() =
        shot("5-location-denied", location(base.copy(askedApproximate = true, rationale = true)))

    @Test fun locationDeniedForGood() =
        shot("5-location-denied-for-good", location(base.copy(askedApproximate = true, deniedForGood = true)))

    @Test fun locationFromHome() = shot("5-location-from-home", fromHome(fresh))

    @Test fun locationCity() =
        shot("5-location-city-chosen", fromHome(fresh.copy(city = tokyo), LocationForm(current = false)))

    private val found = SearchState.Found(listOf(CityHit("Hanoi", "Vietnam", 21.0, 105.8)))

    @Test fun locationSearch() =
        shot("5-location-search", location(base, LocationForm(current = false, query = "Hanoi", search = found)))

    @Test fun locationCityFirstRun() =
        shot("5-location-city-first-run", location(base.copy(city = tokyo), LocationForm(current = false)))

    @Test fun locationSearchFailed() = shot(
        "5-location-search-failed",
        location(base, LocationForm(current = false, query = "Hanoi", search = SearchState.Failed)),
    )

    @Test fun testTools() = shot("6-test-tools") {
        TestToolsScreen(fresh, ToyStore(RuntimeEnvironment.getApplication()), {}, Actions())
    }

    // The Phone (4a) Pro: its own phone back and matrix, and its own way to the always-on toy.
    private val pro = base.copy(device = Device.PHONE_4A_PRO)
    private val proFresh = fresh.copy(device = Device.PHONE_4A_PRO)

    @Test fun proWelcome() = shot("4a-pro-1-welcome") { WelcomeScreen(pro, Actions()) }

    @Test fun proTurnOn() = shot("4a-pro-2-turn-on") { TurnOnScreen(pro, setup = true, Actions()) }

    @Test fun proToySetup() = shot("4a-pro-2-toy-setup") { TurnOnScreen(pro, setup = false, Actions()) }

    @Test fun proToySetupOn() = shot("4a-pro-2-toy-setup-on") {
        TurnOnScreen(pro.copy(batteryUnrestricted = true), setup = false, Actions())
    }

    @Test fun proHome() = shot("4a-pro-3-home") { HomeScreen(proFresh, Actions()) }

    @Test fun proHomeWeather() =
        shot("4a-pro-3-home-weather") { HomeScreen(proFresh.copy(show = Show.WEATHER), Actions()) }

    @Test fun proHomeTemp() = shot("4a-pro-3-home-temp") { HomeScreen(proFresh.copy(show = Show.TEMP), Actions()) }

    @Test fun proHomeEmpty() = shot("4a-pro-3-home-empty") { HomeScreen(pro, Actions()) }

    @Test fun proHomeProblem() = shot("4a-pro-4-problem-offline") {
        HomeScreen(old.copy(device = Device.PHONE_4A_PRO, connected = false, problem = Problem.OFFLINE), Actions())
    }

    @Test fun controlsOnProToySetup() = touchTargets { TurnOnScreen(pro, setup = false, Actions()) }

    @Test fun controlsOnWelcome() = touchTargets { WelcomeScreen(base, Actions()) }

    @Test fun controlsOnTurnItOn() = touchTargets { TurnOnScreen(base, setup = false, Actions()) }

    @Test fun controlsOnLocation() = touchTargets(location(base.copy(askedApproximate = true, rationale = true)))

    private fun touchTargets(content: @Composable () -> Unit) {
        compose.setContent { AppTheme { content() } }
        val buttons = compose.onAllNodes(hasClickAction())
        repeat(buttons.fetchSemanticsNodes().size) { buttons[it].assertHeightIsAtLeast(48.dp) }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{2}")
        fun sizes() = listOf(
            arrayOf<Any>(320, 1f, "320"),
            arrayOf<Any>(320, 2f, "320-font200"),
            arrayOf<Any>(360, 1f, "360"),
            arrayOf<Any>(412, 1f, "412"),
            arrayOf<Any>(360, 2f, "360-font200"),
            arrayOf<Any>(412, 2f, "412-font200"),
            arrayOf<Any>(480, 1f, "480"),
        )
    }
}
