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
        var fails = false
        override fun open(callback: DetachableCallback) {
            callbacks += callback
        }
        override fun register() = accepts
        override fun draw(frame: IntArray): Boolean {
            if (!fails) drawn += frame
            return !fails
        }
        override fun close() {
            closed++
        }
        fun connect() = callbacks.last().onConnected()
    }

    private val link = FakeLink()
    private val scheduler = ToyControllerTest.FakeScheduler()
    private var data: Weather? = sampleWeather(Condition.RAIN, 24, false)
    private var animations = true
    private var maxLed = Renderer.MAX_LED
    private val log = mutableListOf<String>()
    private var watchers = 0
    private var refreshes = 0
    private var change: () -> Unit = {}
    private val session = ToySession(
        link = link,
        newController = { draw -> ToyController(scheduler, { data }, { animations }, draw, { maxLed }) },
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

    /** A session with its still frame on the matrix and nothing left to animate. */
    private fun connectStill() {
        animations = false
        session.bind()
        link.connect()
        assertEquals(1, link.drawn.size)
    }

    @Test
    fun aMinuteTickOrSaveThatChangesNothingSendsNothing() {
        connectStill()
        change()
        change()
        assertEquals(1, link.drawn.size)

        data = sampleWeather(Condition.RAIN, 25, false)
        change()
        change()
        assertEquals(2, link.drawn.size)
        assertArrayEquals(still(), link.drawn.last())

        // Back to what was on the matrix before the last frame: that is a change too.
        data = sampleWeather(Condition.RAIN, 24, false)
        change()
        assertEquals(3, link.drawn.size)
    }

    @Test
    fun theFrameHeldAfterAnAnimationIsNotSentAgainByATick() {
        session.bind()
        link.connect()
        scheduler.advance(ToyController.ANIMATION_MS * 2)
        assertTrue(scheduler.queue.isEmpty())
        val count = link.drawn.size
        change()
        assertEquals(count, link.drawn.size)
    }

    @Test
    fun alwaysOnTicksSendTheSameFrameEveryTime() {
        connectStill()
        session.onEvent("aod")
        session.onEvent("aod")
        assertEquals(3, link.drawn.size)
        assertArrayEquals(link.drawn[0], link.drawn[2])
    }

    @Test
    fun aButtonEventSendsEvenAnIdenticalFrame() {
        // With no reading, two views can show the same dashes.
        data = null
        connectStill()
        session.onEvent("change")
        session.onEvent("change")
        session.onEvent("change")
        assertEquals(4, link.drawn.size)
        assertArrayEquals(link.drawn[0], link.drawn[3])
    }

    @Test
    fun reconnectingSendsTheFrameAgain() {
        connectStill()
        link.callbacks.single().onDisconnected()
        link.connect()
        assertEquals(2, link.drawn.size)
        assertArrayEquals(link.drawn[0], link.drawn[1])
        // Also when the system connects again without having said that it was gone.
        link.connect()
        assertEquals(3, link.drawn.size)
    }

    @Test
    fun aNewSelectionSendsTheFrameAgain() {
        connectStill()
        session.unbind()
        session.bind()
        link.connect()
        assertEquals(3, link.drawn.size)
        assertArrayEquals(blank, link.drawn[1])
        assertArrayEquals(link.drawn[0], link.drawn[2])
    }

    @Test
    fun aFailedDrawIsNotCountedAsSent() {
        link.fails = true
        animations = false
        session.bind()
        link.connect()
        assertTrue(link.drawn.isEmpty())

        link.fails = false
        change()
        assertArrayEquals(still(), link.drawn.single())
    }

    @Test
    fun afterAFailedDrawTheFrameSentBeforeItGoesOutAgain() {
        connectStill()
        val before = data
        data = sampleWeather(Condition.RAIN, 25, false)
        link.fails = true
        change()
        link.fails = false
        // The matrix may show anything now, so the old frame is not taken to be there.
        data = before
        change()
        assertEquals(2, link.drawn.size)
    }

    @Test
    fun releaseBlanksTheMatrixEvenWhenItAlreadyShouldBeBlank() {
        maxLed = 0
        connectStill()
        assertArrayEquals(blank, link.drawn.single())
        change()
        assertEquals(1, link.drawn.size)
        session.unbind()
        assertEquals(2, link.drawn.size)
        assertArrayEquals(blank, link.drawn.last())
    }

    @Test
    fun aSecondBindingSendsTheFrameAgain() {
        connectStill()
        session.bind()
        assertEquals(2, link.drawn.size)
        assertArrayEquals(link.drawn[0], link.drawn[1])
        change()
        assertEquals(2, link.drawn.size)
    }

    @Test
    fun aHeldFrameIsSentAgainEveryFifthTick() {
        connectStill()
        repeat(4) { change() }
        assertEquals(1, link.drawn.size)
        change()
        assertEquals(2, link.drawn.size)
        assertArrayEquals(link.drawn[0], link.drawn[1])
        repeat(4) { change() }
        assertEquals(2, link.drawn.size)
        change()
        assertEquals(3, link.drawn.size)
    }
}
