package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.content.pm.PackageManager.PERMISSION_DENIED
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.core.app.ActivityScenario
import com.weatherglyph.toy.core.HOUR_MS
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.concurrent.thread

/** Review round 1, through the real activity. Updates wait in [waiting], so nothing reaches the internet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
class ReviewFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private val waiting = mutableListOf<Runnable>()
    private lateinit var live: LiveWeather

    private fun setInstance(value: LiveWeather?) =
        LiveWeather::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, value)

    @Before
    fun setUp() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        live = LiveWeather(app, { waiting += it })
        setInstance(live)
        live.store.onboarded = true
    }

    @After
    fun tearDown() = setInstance(null)

    private fun work() {
        waiting.toList().also { waiting.clear() }.forEach { thread(block = it::run).join() }
        shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun shows(text: String) = compose.onNodeWithText(text).assertExists()

    private fun rationale(value: Boolean) =
        shadowOf(app.packageManager).setShouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION, value)

    /** Taps [button] and answers Android's question, with the rationale as it is afterwards. */
    private fun ActivityScenario<MainActivity>.answer(button: String, granted: Boolean, rationaleAfter: Boolean) {
        click(button)
        compose.waitForIdle()
        onActivity {
            // Answering through the callback leaves the framework thinking the question is still open.
            android.app.Activity::class.java.getDeclaredField("mHasCurrentPermissionsRequest")
                .apply { isAccessible = true }.set(it, false)
            val asked = shadowOf(it).lastRequestedPermission
            rationale(rationaleAfter)
            if (granted) shadowOf(app).grantPermissions(*asked.requestedPermissions)
            val result = if (granted) PERMISSION_GRANTED else PERMISSION_DENIED
            it.onRequestPermissionsResult(
                asked.requestCode, asked.requestedPermissions, IntArray(asked.requestedPermissions.size) { result },
            )
        }
        compose.waitForIdle()
    }

    private fun toLocation() {
        click("Settings")
        click("Location")
    }

    @Test
    fun `1 closing the question is not a refusal for good`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            it.answer("Allow location", granted = false, rationaleAfter = false)
            shows("Ask again")
            compose.onNodeWithText("Android won’t ask again", substring = true).assertDoesNotExist()
            // A real first and second refusal.
            it.answer("Ask again", granted = false, rationaleAfter = true)
            shows("Ask again")
            it.answer("Ask again", granted = false, rationaleAfter = false)
            compose.onNodeWithText("Android won’t ask again", substring = true).assertExists()
            compose.onNodeWithText("Ask again").assertDoesNotExist()
        }
    }

    @Test
    fun `4 allowing location keeps the saved city until Done`() {
        val hanoi = City("Hanoi", 210, 1058)
        live.store.city = hanoi
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis(), false)
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            click("Follow me")
            it.answer("Allow location", granted = true, rationaleAfter = false)
            assertEquals(hanoi, live.store.city)
        }
    }

    @Test
    fun `6 the search field reads out what was typed`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            click("One city")
            compose.onNode(hasSetTextAction()).performTextInput("H")
            compose.waitForIdle()
            val config = compose.onNode(hasSetTextAction()).fetchSemanticsNode().config
            assertFalse(SemanticsProperties.ContentDescription in config)
            assertEquals("H", config[SemanticsProperties.EditableText].text)
        }
    }

    @Test
    fun `8 an update is still running after a rotation`() {
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis() - 3 * HOUR_MS, false)
        ActivityScenario.launch(MainActivity::class.java).use {
            work()
            click("Update now")
            compose.waitForIdle()
            shows("Updating…")
            it.recreate()
            compose.waitForIdle()
            shows("Updating…")
            work()
            shows("Update now")
        }
    }
}
