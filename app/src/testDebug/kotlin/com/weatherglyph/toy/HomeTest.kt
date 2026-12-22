package com.weatherglyph.toy

import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.Hour
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.ui.Actions
import com.weatherglyph.toy.ui.AppState
import com.weatherglyph.toy.ui.AppTheme
import com.weatherglyph.toy.ui.HomeScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Measures text with the real font.
@Config(sdk = [35], qualifiers = "en-rUS-w360dp-h1500dp")
class HomeTest {
    @get:Rule
    val compose = createComposeRule()

    private val phoneZone = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(phoneZone)

    // 9:41 in Tokyo.
    private val now = Instant.parse("2026-12-23T00:41:00Z").toEpochMilli()
    private val nextHour = Instant.parse("2026-12-23T01:00:00Z").toEpochMilli()
    private val reading = Reading(
        now, 20.0, Condition.RAIN, List(3) { Hour(nextHour + it * HOUR_MS, 21.0 + it, Condition.CLOUDY) }, emptyList(),
        ZoneId.of("Asia/Tokyo"),
    )
    private val state = AppState(now, reading, approximateAllowed = true, alwaysAllowed = true, motion = false)

    private fun show(state: AppState, actions: Actions = Actions(), fontScale: Float = 1f) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            AppTheme { HomeScreen(state, actions) }
        }
    }

    private fun showsHours(setting: String, vararg hours: String) {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, setting)
        show(state)
        hours.forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `hours are those of the place on a 24-hour phone`() = showsHours("24", "10:00", "11:00", "12:00")

    @Test
    fun `hours are those of the place on a 12-hour phone`() =
        showsHours("12", "10:00 AM", "11:00 AM", "12:00 PM")

    private fun settingsIsCentred(fontScale: Float, city: City? = null) {
        var opened = 0
        show(state.copy(city = city), Actions(openSettings = { opened++ }), fontScale)
        val title = compose.onNodeWithText(city?.name ?: "Your area").getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Settings")
        val bounds = button.getUnclippedBoundsInRoot()
        // Android enlarges big text less than small text, so measure the line where there is only one.
        val firstLine = if (city == null) title.bottom - title.top else 32.dp
        assertEquals((title.top + firstLine / 2).value, ((bounds.top + bounds.bottom) / 2).value, 0.6f)
        // The title stays where the design has it, and all of the target works.
        assertEquals(24f, title.top.value, 0.6f)
        button.assertHeightIsAtLeast(48.dp)
        button.performTouchInput { click(Offset(centerX, 1f)) }
        button.performTouchInput { click(Offset(centerX, height - 1f)) }
        assertEquals(2, opened)
    }

    @Test
    fun `Settings is centred on the title`() = settingsIsCentred(1f)

    @Test
    fun `Settings is centred on the title in large text`() = settingsIsCentred(2f)

    @Test
    fun `Settings is centred on the first line of a long title`() =
        settingsIsCentred(1f, City("Llanfairpwllgwyngyll by the Menai Strait", 532, -42))

    @Test
    fun `a recent reading for an old place says why and offers the way out`() {
        var asked = 0
        val left = state.copy(
            reading = reading.copy(oldPlace = true), alwaysAllowed = false, problem = Problem.ONLY_WHILE_OPEN,
        )
        show(left, Actions(allowAlways = { asked++ }))
        compose.onNodeWithText("Location is off in the background").assertExists()
        compose.onNodeWithText("10:00", substring = true).assertExists()
        compose.onNodeWithText("Allow all the time").performScrollTo().performClick()
        assertEquals(1, asked)
    }

    @Test
    fun `5 with no reading Home can ask for one`() {
        var asked = 0
        show(state.copy(reading = null), Actions(updateNow = { asked++ }))
        compose.onNodeWithText("No reading yet").assertExists()
        compose.onNodeWithText("Update now").performScrollTo().performClick()
        assertEquals(1, asked)
    }

    @Test
    fun `5 with no reading Home says that an update is running`() {
        show(state.copy(reading = null, updating = true))
        compose.onNodeWithText("Updating…").assertExists()
        compose.onNodeWithText("Update now").assertDoesNotExist()
    }

    @Test
    fun `a city never mentions location`() {
        show(state.copy(city = City("Tokyo", 357, 1397), approximateAllowed = false, alwaysAllowed = false))
        compose.onNodeWithText("Location is off in the background").assertDoesNotExist()
    }
}
