package com.weatherglyph.toy.core

/** The part of a Handler the toy needs, so timing can be tested on the JVM. */
interface Scheduler {
    fun now(): Long
    fun post(delayMs: Long, action: () -> Unit)
    fun cancel()
}

/**
 * What the toy shows and when. Selecting it animates for [ANIMATION_MS] and then holds the still
 * frame, crossfading into it over the last [FADE_MS]; nothing stays scheduled after that.
 */
class ToyController(
    private val scheduler: Scheduler,
    private val weather: () -> Weather?,
    private val animationsEnabled: () -> Boolean,
    private val draw: (IntArray) -> Unit,
    private val maxLed: () -> Int = { Renderer.MAX_LED },
    private val brightnessTest: () -> Boolean = { false },
) {
    var view = View.NOW
        private set

    private var running = false
    private var animating = false
    private var stillOnStart = false
    private var testPage = 0

    fun start() {
        running = true
        if (stillOnStart) still() else play()
        stillOnStart = false
    }

    /** Long press. */
    fun nextView() {
        if (brightnessTest()) {
            testPage = (testPage + 1) % BrightnessTest.PAGES
        } else {
            view = View.entries[(view.ordinal + 1) % View.entries.size]
        }
        if (running) play()
    }

    /**
     * Always-on tick: a still frame, no animation. Always-on can bind the toy and send this before the
     * SDK connects, so it is remembered for [start].
     */
    fun aod() {
        if (running) still() else stillOnStart = true
    }

    /** The saved data changed. An animation in progress picks it up by itself. */
    fun dataChanged() {
        if (running && (!animating || brightnessTest())) still()
    }

    fun stop() {
        running = false
        animating = false
        stillOnStart = false
        testPage = 0
        view = View.NOW
        scheduler.cancel()
    }

    private fun play() {
        scheduler.cancel()
        val data = weather()
        // Only the current reading and the "no reading" dashes move.
        val moves = data == null || view == View.NOW
        if (brightnessTest() || !moves || !animationsEnabled()) return still()
        animating = true
        tick(scheduler.now())
    }

    private fun tick(startMs: Long) {
        val elapsed = scheduler.now() - startMs
        if (elapsed >= ANIMATION_MS || brightnessTest()) return still()
        val data = weather()
        val frame = Renderer.frame(data, view, Renderer.STILL_TIME + elapsed / 1000.0)
        val fade = (elapsed - (ANIMATION_MS - FADE_MS)).toFloat() / FADE_MS
        if (fade > 0) {
            val end = Renderer.frame(data, view, Renderer.STILL_TIME)
            for (i in frame.indices) frame[i] += (end[i] - frame[i]) * fade
        }
        draw(Renderer.toLed(frame, maxLed()))
        scheduler.post(FRAME_MS) { tick(startMs) }
    }

    private fun still() {
        scheduler.cancel()
        animating = false
        draw(
            if (brightnessTest()) {
                BrightnessTest.frame(testPage)
            } else {
                Renderer.ledFrame(weather(), view, Renderer.STILL_TIME, maxLed())
            },
        )
    }

    companion object {
        const val ANIMATION_MS = 2000L
        const val FADE_MS = 300L
        const val FRAME_MS = 66L
    }
}
