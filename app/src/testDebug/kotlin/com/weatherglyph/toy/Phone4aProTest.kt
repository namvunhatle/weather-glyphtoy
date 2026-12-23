package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.provider.Settings
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import com.nothing.ketchum.GlyphMatrixManager
import com.weatherglyph.toy.core.Device
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
class Phone4aProTest {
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
    private fun shows(text: String) = compose.onNodeWithText(text).assertExists()
    private fun silent(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    /** Both phones have the same two parts in the same order. */
    private fun toyComesFirst() {
        fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        assertTrue(top("Glyph Toy") < top("Background updates"))
    }

    private val image = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image)

    @Test
    fun `only the model A069P is a Phone (4a) Pro, and anything else a Phone (3)`() {
        ShadowBuild.setModel("A069P")
        assertEquals(Device.PHONE_4A_PRO, thisDevice())
        // The (4a) without "Pro" has another kind of Glyph.
        for (model in listOf("A024", "A069", "Pixel 9", "")) {
            ShadowBuild.setModel(model)
            assertEquals(model, Device.PHONE_3, thisDevice())
        }
    }

    @Test
    fun `the toy registers under the name of its phone`() {
        val manager = GlyphMatrixManager.getInstance(app)
        val registered = GlyphMatrixManager::class.java.getDeclaredField("mDevice").apply { isAccessible = true }
        for ((device, name) in listOf(Device.PHONE_3 to "A024", Device.PHONE_4A_PRO to "A069P")) {
            // There is no Glyph service here, so the SDK refuses, after it has noted the name.
            SdkGlyphLink(app, device).register()
            assertEquals(name, registered.get(manager))
        }
    }

    @Test
    fun `the (4a) Pro's first run, Home and Toy setup`() {
        ShadowBuild.setModel("A069P")
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // The sample on Welcome is the weather to TalkBack, not a button.
            compose.onNodeWithContentDescription("Partly cloudy, 27 degrees").assert(image).assertHasNoClickAction()
            click("Use current location")
            shows("Set Weather as always-on in Settings.")
            toyComesFirst()
            listOf(
                "Open Glyph Interface", "Open Flip to Glyph", "Open Always-on Glyph Toy", "Turn it on",
                "Choose Weather",
            ).forEach { shows(it) }
            silent("Open Glyph Toys")
            click("Open Settings")
            scenario.onActivity {
                assertEquals(Settings.ACTION_SETTINGS, shadowOf(it).nextStartedActivity.action)
            }
            click("Done")
            compose.onNodeWithContentDescription("No reading yet").assert(image).assertHasNoClickAction()
            for (dot in listOf("dot-on-0", "dot-1", "dot-2")) compose.onNodeWithTag(dot).assertDoesNotExist()
            shows("Temperature unit")
            shows("Show")
        }
    }

    @Test
    fun `the Phone (3) has no Settings step`() {
        ShadowBuild.setModel("A024")
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Use current location")
            shows("Open Glyph Toys")
            toyComesFirst()
            silent("Open Settings")
            click("Done")
            compose.onNodeWithTag("dot-on-0").assertExists()
        }
    }
}
