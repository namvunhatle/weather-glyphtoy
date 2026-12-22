package com.weatherglyph.toy.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToySessionTest {
    private class FakeLink : GlyphLink {
        val callbacks = mutableListOf<DetachableCallback>()
        val drawn = mutableListOf<IntArray>()
        var accepts = true
        var closed = 0
        override fun open(callback: DetachableCallback) {
            callbacks += callback
        }
        override fun register() = accepts
        override fun draw(frame: IntArray) {
            drawn += frame
        }
        override fun close() {
            closed++
        }
        fun connect() = callbacks.last().onConnected()
    }

    private val link = FakeLink()
    private val scheduler = ToyControllerTest.FakeScheduler()
    private val data = sampleWeather(Condition.RAIN, 24, false)
    private val log = mutableListOf<String>()
    private var watchers = 0
    private var refreshes = 0
    private var change: () -> Unit = {}
    private val session = ToySession(
        link = link,
        newController = { draw -> ToyController(scheduler, { data }, { true }, draw) },
        watchData = { onChange ->
            watchers++
            change = onChange
            return@ToySession { watchers-- }
        },
        log = { log += it },
        refresh = { refreshes++ },
    )

    private val blank = IntArray(625)
    private fun still(view: View = View.NOW) = Renderer.ledFrame(data, view)

    @Test
    fun twoBindingsShareOneSetUpAndTheLastUnbindReleases() {
        session.bind()
        link.connect()
        session.bind()
        assertEquals(1, link.callbacks.size)
        assertEquals(1, watchers)

        session.unbind()
        assertEquals(0, link.closed)
        assertEquals(1, watchers)
        assertFalse(link.drawn.last().contentEquals(blank))
        assertTrue(scheduler.queue.isNotEmpty())

        session.unbind()
        assertEquals(1, link.closed)
        assertEquals(0, watchers)
        assertArrayEquals(blank, link.drawn.last())
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun bindingAgainAfterReleaseSetsUpAgain() {
        session.bind()
        session.unbind()
        session.bind()
        link.connect()
        assertEquals(2, link.callbacks.size)
        assertTrue(link.drawn.isNotEmpty())
    }

    @Test
    fun destroyReleasesEveryBindingOnce() {
        session.bind()
        session.bind()
        link.connect()
        session.destroy()
        session.destroy()
        session.unbind()
        assertEquals(1, link.closed)
        assertEquals(0, watchers)
    }

    @Test
    fun releaseDetachesTheCallbackAndALateConnectionDoesNothing() {
        session.bind()
        val callback = link.callbacks.single()
        assertTrue(callback.attached)
        session.unbind()
        assertFalse(callback.attached)

        callback.onConnected()
        callback.onDisconnected()
        assertTrue(link.drawn.isEmpty())
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun longPressAndAodReachTheToy() {
        session.bind()
        link.connect()
        session.onEvent("change")
        assertArrayEquals(still(View.NEXT), link.drawn.last())
        session.onEvent("change")
        assertArrayEquals(still(View.HILO), link.drawn.last())
        val count = link.drawn.size
        session.onEvent("action_down")
        session.onEvent(null)
        assertEquals(count, link.drawn.size)
        session.onEvent("aod")
        assertEquals(count + 1, link.drawn.size)
    }

    @Test
    fun selectingAndAlwaysOnTicksAskForAnUpdateButALongPressDoesNot() {
        session.bind()
        assertEquals(1, refreshes)
        link.connect()
        session.onEvent("change")
        assertEquals(1, refreshes)
        session.onEvent("aod")
        session.bind()
        assertEquals(3, refreshes)
    }

    @Test
    fun aodBeforeTheSdkConnectsShowsOnlyTheStillFrame() {
        session.bind()
        session.onEvent("aod")
        assertTrue(link.drawn.isEmpty())
        link.connect()
        assertArrayEquals(still(), link.drawn.single())
        assertTrue(scheduler.queue.isEmpty())
    }

    @Test
    fun refusedRegistrationIsLoggedAndNothingIsDrawn() {
        link.accepts = false
        session.bind()
        link.connect()
        session.onEvent("change")
        change()
        session.unbind()
        assertTrue(link.drawn.isEmpty())
        assertTrue(scheduler.queue.isEmpty())
        assertEquals(1, log.size)
    }

    @Test
    fun disconnectStopsDrawingAndReconnectResumes() {
        session.bind()
        link.connect()
        link.callbacks.single().onDisconnected()
        assertTrue(scheduler.queue.isEmpty())
        val count = link.drawn.size
        change()
        assertEquals(count, link.drawn.size)
        link.connect()
        assertTrue(link.drawn.size > count)
    }
}
