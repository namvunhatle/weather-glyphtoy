package com.weatherglyph.toy

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.os.Message
import android.os.Messenger
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.GlyphToy
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.core.Show
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowBuild
import java.time.Duration

/** Stands in for the Glyph service, which only Nothing's phones have, and notes what reaches it. */
@Implements(GlyphMatrixManager::class)
class RecordingGlyphMatrix {
    @Implementation
    fun init(callback: GlyphMatrixManager.Callback) {
        connection = callback
    }

    @Implementation
    fun register(target: String): Boolean {
        targets += target
        return true
    }

    @Implementation
    fun setMatrixFrame(frame: IntArray) {
        frames += frame.copyOf()
    }

    @Implementation
    fun unInit() {
        closed++
    }

    companion object {
        var connection: GlyphMatrixManager.Callback? = null
        val targets = mutableListOf<String>()
        val frames = mutableListOf<IntArray>()
        var closed = 0

        fun reset() {
            connection = null
            targets.clear()
            frames.clear()
            closed = 0
        }
    }
}

/** The real service on each phone: what it registers as, and the size of everything it draws. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [RecordingGlyphMatrix::class], instrumentedPackages = ["com.nothing.ketchum"])
class WeatherToyServiceTest {
    private val app = RuntimeEnvironment.getApplication()
    private lateinit var live: LiveWeather

    private fun setInstance(value: LiveWeather?) =
        LiveWeather::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, value)

    @Before
    fun setUp() {
        RecordingGlyphMatrix.reset()
        live = LiveWeather(app, {})
        setInstance(live)
    }

    @After
    fun tearDown() = setInstance(null)

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(4))

    private fun run(model: String, device: Device, name: String) {
        ShadowBuild.setModel(model)
        val frames = RecordingGlyphMatrix.frames
        val service = Robolectric.buildService(WeatherToyService::class.java).create()
        val intent = Intent("com.nothing.glyph.TOY")
        val messenger = Messenger(service.get().onBind(intent))
        fun send(event: String) {
            val message = Message.obtain(null, GlyphToy.MSG_GLYPH_TOY)
            message.data = Bundle().apply { putString(GlyphToy.MSG_GLYPH_TOY_DATA, event) }
            messenger.send(message)
            idle()
        }

        send(GlyphToy.EVENT_AOD)
        RecordingGlyphMatrix.connection!!.onServiceConnected(ComponentName(app, "glyph"))
        idle()
        assertEquals("one still frame, with no reading yet", 1, frames.size)
        live.store.saveReading(ChosenPlaceTest.SAMPLE, System.currentTimeMillis(), false)
        idle()
        send(GlyphToy.EVENT_AOD)
        if (device == Device.PHONE_4A_PRO) {
            val weather = ToyStore(app).load().weather(live.store.reading, System.currentTimeMillis())!!
            assertArrayEquals(Renderer.ledFrame(weather, device = device), frames.last())
            val count = frames.size
            send(GlyphToy.EVENT_CHANGE)
            send(GlyphToy.EVENT_ACTION_DOWN)
            assertEquals("button events are ignored", count, frames.size)
        } else {
            send(GlyphToy.EVENT_CHANGE)
        }
        val store = ToyStore(app)
        store.save(store.load().copy(brightnessTest = true))
        idle()
        send(GlyphToy.EVENT_CHANGE)
        store.save(store.load().copy(brightnessTest = false, show = Show.TEMP))
        idle()
        service.get().onUnbind(intent)
        idle()
        service.destroy()

        assertTrue("blank on release", frames.last().all { it == 0 })
        assertEquals(setOf(device.pixels), frames.map { it.size }.toSet())
        assertEquals(listOf(name), RecordingGlyphMatrix.targets)
        assertEquals(1, RecordingGlyphMatrix.closed)
    }

    @Test
    fun `on a Phone (4a) Pro the service registers as A069P and draws 169 values`() =
        run("A069P", Device.PHONE_4A_PRO, "A069P")

    @Test
    fun `on a Phone (3) the service registers as A024 and draws 625 values`() =
        run("A024", Device.PHONE_3, "A024")
}
