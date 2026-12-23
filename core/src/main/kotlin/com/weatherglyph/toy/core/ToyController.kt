package com.weatherglyph.toy.core

/** The part of a Handler the toy needs, so timing can be tested on the JVM. */
interface Scheduler {
    fun now(): Long
    fun post(delayMs: Long, action: () -> Unit)
    fun cancel()
}

/**
 * What the toy shows and when. Selecting it plays an intro and then holds the still frame; nothing stays
 * scheduled after that. A condition with [art] plays it once at its own speed and holds its last frame.
 * Our own drawings animate for [ANIMATION_MS], crossfading into the still frame over the last [FADE_MS].
 * With [show] at [Show.TEMP] there is only the temperature, and nothing ever moves; at [Show.WEATHER] only a
 * picture file moves, as our own icon stands in still.
 *
 * On [Device.PHONE_4A_PRO] it is always the still now view: it has no Glyph Button and only always-on toys.
 */
class ToyController(
    private val scheduler: Scheduler,
    private val weather: () -> Weather?,
    private val animationsEnabled: () -> Boolean,
    private val draw: (IntArray) -> Unit,
    private val maxLed: () -> Int = { Renderer.MAX_LED },
    private val brightnessTest: () -> Boolean = { false },
    private val art: (Condition) -> Art? = { null },
    private val show: () -> Show = { Show.BOTH },
    private val device: Device = Device.PHONE_3,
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
        if (device == Device.PHONE_4A_PRO) return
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
        if (running && (!animating || brightnessTest() || !moves(weather()))) still()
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
        if (brightnessTest() || !moves(weather()) || !animationsEnabled()) return still()
        animating = true
        tick(scheduler.now())
    }

    /** Only the current reading and the "no reading" dashes move, and a one-frame picture does not. */
    private fun moves(data: Weather?): Boolean {
        if (device != Device.PHONE_3 || show() == Show.TEMP) return false
        if (data == null) return true
        if (view != View.NOW) return false
        val art = artFor(data) ?: return show() == Show.BOTH
        return art.frames.size != 1
    }

    private fun tick(startMs: Long) {
        val elapsed = scheduler.now() - startMs
        val data = weather()
        val art = artFor(data)
        if (elapsed >= (art?.durationMs ?: ANIMATION_MS) || brightnessTest() || !moves(data)) return still()
        if (art != null) {
            val index = (elapsed / art.frameMs).toInt()
            draw(Renderer.toLed(Renderer.frame(data, view, art = art, artFrame = index, show = show()), maxLed()))
            scheduler.post((index + 1L) * art.frameMs - elapsed) { tick(startMs) }
            return
        }
        val frame = Renderer.frame(data, view, Renderer.STILL_TIME + elapsed / 1000.0, show = show())
        val fade = (elapsed - (ANIMATION_MS - FADE_MS)).toFloat() / FADE_MS
        if (fade > 0) {
            val end = Renderer.frame(data, view, Renderer.STILL_TIME, show = show())
            for (i in frame.indices) frame[i] += (end[i] - frame[i]) * fade
        }
        draw(Renderer.toLed(frame, maxLed()))
        scheduler.post(FRAME_MS) { tick(startMs) }
    }

    private fun artFor(data: Weather?) =
        if (device == Device.PHONE_3 && view == View.NOW && show() != Show.TEMP) {
            data?.let { art(it.condition) }
        } else {
            null
        }

    private fun still() {
        scheduler.cancel()
        animating = false
        draw(
            if (brightnessTest()) {
                BrightnessTest.frame(testPage, device)
            } else {
                val data = weather()
                Renderer.ledFrame(data, view, Renderer.STILL_TIME, maxLed(), artFor(data), show(), device)
            },
        )
    }

    companion object {
        const val ANIMATION_MS = 2000L
        const val FADE_MS = 300L
        const val FRAME_MS = 66L
    }
}
