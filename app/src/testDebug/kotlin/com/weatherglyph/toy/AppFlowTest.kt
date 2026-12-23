package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.content.Context
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The real activity: first open, later opens and system back. Updates only wait, so nothing is sent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private lateinit var live: LiveWeather

    private fun setInstance(value: LiveWeather?) =
        LiveWeather::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, value)

    @Before
    fun setUp() {
        live = LiveWeather(app, {})
        setInstance(live)
    }

    @After
    fun tearDown() = setInstance(null)

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun back() = compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
    private fun shows(text: String) = compose.onNodeWithText(text).assertExists()
    private fun ActivityScenario<MainActivity>.back() {
        onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `first open goes to the toy rows and later opens go to the main screen`() {
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        ActivityScenario.launch(MainActivity::class.java).use {
            shows("Weather for the Glyph Matrix")
            click("Use current location")
            shows("Glyph Toys")
            it.back()
            click("Use current location")
            click("Done")
            shows("Temperature unit")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Location")
            shows("Search for a city")
            back()
            shows("Temperature unit")
            click("Toy setup")
            shows("Glyph Toys")
            // Only the first run ends with "Done".
            compose.onNodeWithText("Done").assertDoesNotExist()
            back()
            compose.onNodeWithContentDescription("Fahrenheit").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Fahrenheit").assertIsSelected()
            compose.onNodeWithText("Weather data by Open-Meteo.com, CC BY 4.0")
                .performScrollTo().performSemanticsAction(SemanticsActions.OnLongClick)
            shows("Test tools")
            it.back()
            shows("Temperature unit")
        }
    }

    @Test
    fun `choose a city opens the search`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Choose a city")
            compose.onNode(hasSetTextAction()).assertExists()
            it.back()
            shows("Weather for the Glyph Matrix")
        }
    }

    @Test
    fun `the first run has no way back from the setup, but has from Location`() {
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Choose a city")
            back()
            click("Use current location")
            shows("Done")
            compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        }
    }

    @Test
    fun `the second location question is explained before it is asked`() {
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Allow all the time", substring = true).assertDoesNotExist()
            click("Use current location")
            compose.onNodeWithText("to keep the weather updated", substring = true).assertExists()
            it.onActivity { activity -> assertEquals(null, shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    fun `a screen that no longer exists is left out of a saved stack`() {
        live.store.onboarded = true
        val saved = android.os.Bundle().apply { putStringArrayList("stack", arrayListOf("HOME", "SETTINGS")) }
        org.robolectric.Robolectric.buildActivity(MainActivity::class.java).use {
            it.create(saved).start().resume().visible()
            shows("Temperature unit")
        }
    }

    @Test
    fun `choices saved by 0_3_2 are ignored`() {
        app.getSharedPreferences("debug", Context.MODE_PRIVATE).edit()
            .putBoolean("animate", false).putBoolean("dimOld", false).putString("unit", "FAHRENHEIT").commit()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        live.store.onboarded = true
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Fahrenheit").assertIsSelected()
        }
    }
}
