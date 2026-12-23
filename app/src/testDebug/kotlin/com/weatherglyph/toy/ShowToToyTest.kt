package com.weatherglyph.toy

import android.content.ComponentName
import android.content.Intent
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import com.nothing.ketchum.GlyphMatrixManager
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.core.Show
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import kotlin.math.roundToInt

/** Stands in for the Glyph service of the phone: it connects when the test says so and keeps each frame. */
@Implements(GlyphMatrixManager::class)
class ShadowGlyphMatrix {
    @Implementation
    fun init(callback: GlyphMatrixManager.Callback) {
        Companion.callback = callback
    }

    @Implementation
    fun register(target: String) = true

    @Implementation
    fun setMatrixFrame(frame: IntArray) {
        frames += frame.copyOf()
    }

    @Implementation
    fun unInit() = Unit

    companion object {
        var callback: GlyphMatrixManager.Callback? = null
        val frames = mutableListOf<IntArray>()
    }
}

/**
 * "Show", from the row on the main screen to the dots on the back of the phone: the real activity and
 * the real toy service, with only Nothing's service stood in for.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // The matrix in the app is read back dot by dot.
@Config(
    sdk = [35], qualifiers = "w360dp-h1500dp", shadows = [ShadowGlyphMatrix::class],
    instrumentedPackages = ["com.nothing.ketchum"],
)
class ShowToToyTest {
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
        ShadowGlyphMatrix.frames.clear()
        ShadowGlyphMatrix.callback = null
        // Still frames, so that there is one right answer at any moment.
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        live.store.onboarded = true
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis(), false)
    }

    @After
    fun tearDown() = setInstance(null)

    private fun frame(show: Show): IntArray {
        val weather = ToyStore(app).load().weather(live.store.reading, System.currentTimeMillis())!!
        return Renderer.ledFrame(weather, art = ArtStore(app.assets)[weather.condition], show = show)
    }

    private fun toyShows(show: Show) {
        shadowOf(Looper.getMainLooper()).idle()
        assertArrayEquals("toy, $show", frame(show), ShadowGlyphMatrix.frames.last())
    }

    /** The grey of every dot of the matrix on the screen, as Matrix.kt paints it. */
    private fun appShows(show: Show) {
        compose.waitForIdle()
        val weather = ToyStore(app).load().weather(live.store.reading, System.currentTimeMillis())!!
        val degrees = "${weather.temp} degrees"
        val described = compose.onNodeWithContentDescription(
            if (show == Show.WEATHER) app.getString(label(weather.condition)) else degrees, substring = true,
        )
        val pixels = described.captureToImage().toPixelMap()
        val pad = pixels.width * 0.05f
        val unit = (pixels.width - 2 * pad) / Renderer.SIZE
        val expected = frame(show)
        for (y in 0 until Renderer.SIZE) for (x in 0 until Renderer.SIZE) {
            if (!Renderer.inCircle(x, y)) continue
            val level = 30 + expected[y * Renderer.SIZE + x].toFloat() / Renderer.MAX_LED * 222
            val shown = pixels[(pad + (x + 0.5f) * unit).toInt(), (pad + (y + 0.5f) * unit).toInt()].red * 255
            assertEquals("app, $show, $x,$y", level.roundToInt().toFloat(), shown, 2f)
        }
    }

    @Test
    fun `choosing in Show changes the toy and the app`() {
        val service = Robolectric.buildService(WeatherToyService::class.java).create()
        service.get().onBind(Intent("com.nothing.glyph.TOY"))
        ShadowGlyphMatrix.callback!!.onServiceConnected(ComponentName(app, WeatherToyService::class.java))
        assertEquals("the looks must differ", 3, Show.entries.map { frame(it).toList() }.toSet().size)
        toyShows(Show.BOTH)

        ActivityScenario.launch(MainActivity::class.java).use {
            appShows(Show.BOTH)
            val parts = listOf(
                compose.onNodeWithText("Both"), compose.onNodeWithText("Weather"),
                compose.onNodeWithContentDescription("Temperature"),
            )
            for (show in listOf(Show.WEATHER, Show.TEMP, Show.BOTH)) {
                parts[show.ordinal].performScrollTo().performClick()
                compose.waitForIdle()
                parts[show.ordinal].assertIsSelected()
                toyShows(show)
                appShows(show)
            }
        }
        service.destroy()
    }
}
