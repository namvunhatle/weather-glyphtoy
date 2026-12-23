package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.content.pm.PackageManager.PERMISSION_DENIED
import android.net.ConnectivityManager
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.core.app.ActivityScenario
import com.sun.net.httpserver.HttpServer
import com.weatherglyph.toy.core.Attempts
import com.weatherglyph.toy.core.Fix
import com.weatherglyph.toy.core.Place
import java.net.InetSocketAddress
import com.weatherglyph.toy.core.HOUR_MS
import com.weatherglyph.toy.core.Problem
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

    private fun toLocation() = click("Location")

    @Test
    fun `1 closing the question is not a refusal for good`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            it.answer("Allow location", granted = false, rationaleAfter = false)
            shows("Ask again")
            // A real first and second refusal.
            it.answer("Ask again", granted = false, rationaleAfter = true)
            shows("Ask again")
            it.answer("Ask again", granted = false, rationaleAfter = false)
            shows("Open app settings")
            compose.onNodeWithText("Ask again").assertDoesNotExist()
        }
    }

    private val hanoi = City("Hanoi", 210, 1058)

    private fun followFromCity() {
        live.store.city = hanoi
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis(), false)
    }

    @Test
    fun `4 the saved city stays until current location is allowed, then is replaced at once`() {
        followFromCity()
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            click("Current location")
            it.answer("Allow location", granted = false, rationaleAfter = true)
            assertEquals(hanoi, live.store.city)
            it.answer("Ask again", granted = true, rationaleAfter = false)
            assertEquals(null, live.store.city)
        }
    }

    @Test
    fun `tapping current location saves it at once when it is allowed`() {
        shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)
        followFromCity()
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            assertEquals(hanoi, live.store.city)
            click("Current location")
            compose.waitForIdle()
            assertEquals(null, live.store.city)
            compose.onNodeWithText("Done").assertDoesNotExist()
        }
    }

    /** A local server stands in for the city search. */
    private fun searchFinds(scenario: ActivityScenario<MainActivity>, run: () -> Unit) {
        val body = """{"results":[{"name":"Tokyo","latitude":35.69,"longitude":139.69}],"generationtime_ms":1}"""
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") {
            it.sendResponseHeaders(200, body.length.toLong())
            it.responseBody.use { out -> out.write(body.toByteArray()) }
        }
        server.start()
        try {
            val search = CitySearch("http://127.0.0.1:${server.address.port}/search") { true }
            scenario.onActivity {
                MainActivity::class.java.getDeclaredField("search\$delegate").apply { isAccessible = true }
                    .set(it, lazyOf(search))
            }
            run()
        } finally {
            server.stop(0)
        }
    }

    private fun pickTokyo() {
        compose.onNode(hasSetTextAction()).performTextInput("Tokyo")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Tokyo") and isSelectable()).fetchSemanticsNodes().size == 1 }
        compose.onNode(hasText("Tokyo") and isSelectable()).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun `from Home a picked city is saved at once and the app goes back`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            searchFinds(it) {
                toLocation()
                pickTokyo()
                assertEquals(City("Tokyo", 357, 1397), live.store.city)
                shows("Temperature unit")
                shows("Tokyo")
            }
        }
    }

    @Test
    fun `in the first run a picked city is saved at once and Continue leads on`() {
        live.store.onboarded = false
        ActivityScenario.launch(MainActivity::class.java).use {
            searchFinds(it) {
                click("Choose a city")
                compose.onNodeWithText("Continue").assertDoesNotExist()
                pickTokyo()
                assertEquals(City("Tokyo", 357, 1397), live.store.city)
                click("Continue")
                shows("Glyph Toys")
                click("Done")
                shows("Temperature unit")
                assertEquals(City("Tokyo", 357, 1397), live.store.city)
            }
        }
    }

    @Test
    fun `the Location row names the place of the reading`() {
        live.store.place = Fix(Place.ofTenths(210, 1058), System.currentTimeMillis())
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis(), false)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("Hanoi")).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test
    fun `allowing location on the first screen replaces a city picked before`() {
        live.store.onboarded = false
        live.store.city = City("Hanoi", 210, 1058)
        ActivityScenario.launch(MainActivity::class.java).use {
            it.answer("Use current location", granted = true, rationaleAfter = false)
            assertEquals(null, live.store.city)
            compose.onNode(hasSetTextAction()).assertExists()
            shows("Not now")
        }
    }

    @Test
    fun `6 the search field reads out what was typed`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            toLocation()
            compose.onNode(hasSetTextAction()).performTextInput("H")
            compose.waitForIdle()
            val config = compose.onNode(hasSetTextAction()).fetchSemanticsNode().config
            assertFalse(SemanticsProperties.ContentDescription in config)
            assertEquals("H", config[SemanticsProperties.EditableText].text)
        }
    }

    @Test
    fun `8 an update is still running after a rotation`() {
        // A city and no network: the update ends at once, without the internet.
        shadowOf(app.getSystemService(ConnectivityManager::class.java)).setActiveNetworkInfo(null)
        live.store.city = City("Hanoi", 210, 1058)
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis() - 3 * HOUR_MS, false)
        // Just failed, so that opening the app does not start an update of its own.
        live.store.attempts = Attempts(1, System.currentTimeMillis(), Problem.OFFLINE)
        ActivityScenario.launch(MainActivity::class.java).use {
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
