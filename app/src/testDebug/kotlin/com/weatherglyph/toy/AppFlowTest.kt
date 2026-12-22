package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.provider.Settings
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The real activity: first run, later runs and system back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication()

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun shows(text: String) = compose.onNodeWithText(text).assertExists()
    private fun ActivityScenario<MainActivity>.back() {
        onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `first run goes through the three steps and later runs open Home`() {
        // Still pictures, so that the test can tell when a screen is done.
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Set up")
            click("Continue")
            shows("Put it on the Glyph Matrix")
            it.back()
            shows("Where should it show weather for?")
            click("Continue")
            click("Do the rest later")
            shows("Your area")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Settings")
            click("Location")
            click("One city")
            shows("Search for a city")
            // One letter is not searched for, so this stays off the internet.
            compose.onNode(hasSetTextAction()).performTextInput("H")
            compose.waitForIdle()
            shows("H")
            it.back()
            shows("Update every")
            // Left without saving, so the choice starts afresh.
            click("Location")
            compose.onNodeWithText("Search for a city").assertDoesNotExist()
            it.back()
            click("Temperature")
            shows("Fahrenheit")
            it.back()
            shows("Your area")
        }
    }
}
