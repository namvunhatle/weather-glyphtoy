package com.weatherglyph.toy.core

/** What the toy needs from the Glyph Matrix SDK. */
interface GlyphLink {
    fun open(callback: DetachableCallback)

    /** False if the system refused this app. */
    fun register(): Boolean

    /** False if the frame did not reach the matrix. */
    fun draw(frame: IntArray): Boolean
    fun close()
}

interface LinkCallback {
    fun onConnected()
    fun onDisconnected()
}

/**
 * The SDK is a singleton that keeps its callback after release. This is what it gets to keep:
 * [detach] drops the only reference back to the toy.
 */
class DetachableCallback(private var target: LinkCallback?) : LinkCallback {
    val attached get() = target != null

    override fun onConnected() {
        target?.onConnected()
    }

    override fun onDisconnected() {
        target?.onDisconnected()
    }

    fun detach() {
        target = null
    }
}

/**
 * The toy service's life. Set up on the first binding, released when the last one goes.
 * [watchData] reports saved changes and returns how to stop watching. [refresh] runs whenever the toy is
 * selected or gets an always-on tick; it decides itself whether the reading is old enough to update.
 */
class ToySession(
    private val link: GlyphLink,
    private val newController: (draw: (IntArray) -> Unit) -> ToyController,
    private val watchData: (onChange: () -> Unit) -> (() -> Unit),
    private val log: (String) -> Unit,
    private val refresh: () -> Unit = {},
    private val device: Device = Device.PHONE_3,
) {
    private var bindings = 0
    private var controller: ToyController? = null
    private var callback: DetachableCallback? = null
    private var unwatch: (() -> Unit)? = null
    private var connected = false

    // The last frame that reached the matrix, or null when the last attempt failed.
    private var sent: IntArray? = null

    // Frames left out since then. Nothing tells the toy when something else drew on the matrix, so after
    // [MAX_SKIPPED] the same frame goes out once more and repairs it.
    private var skipped = 0

    // Set while the saved data is being redrawn. Only then is a frame like the last one left out: on a start,
    // an always-on tick, a button event and release the system may have cleared the matrix in between.
    private var skipSame = false

    /** A new binding: Android reports each distinct Intent once. */
    fun bind() {
        bindings++
        val toy = controller
        if (toy == null) {
            setUp()
        } else {
            // Selected again while always-on still holds the toy: another toy may have drawn in between.
            sent = null
            redraw(toy)
        }
        refresh()
    }

    fun unbind() {
        if (bindings > 0) bindings--
        if (bindings == 0) release()
    }

    fun destroy() {
        bindings = 0
        release()
    }

    fun onEvent(event: String?) {
        when (event) {
            EVENT_CHANGE -> controller?.nextView()
            EVENT_AOD -> {
                controller?.aod()
                refresh()
            }
        }
    }

    private fun setUp() {
        val toy = newController(::draw)
        controller = toy
        unwatch = watchData { redraw(toy) }
        val callback = DetachableCallback(object : LinkCallback {
            override fun onConnected() {
                if (!link.register()) {
                    log("Glyph SDK refused to register this app")
                    return
                }
                connected = true
                toy.start()
            }

            override fun onDisconnected() {
                connected = false
                toy.stop()
            }
        })
        this.callback = callback
        link.open(callback)
    }

    /** After a minute tick or a change to the saved data, which often changes nothing that can be seen. */
    private fun redraw(toy: ToyController) {
        skipSame = true
        try {
            toy.dataChanged()
        } finally {
            skipSame = false
        }
    }

    private fun draw(frame: IntArray) {
        if (!connected) return
        if (skipSame && skipped < MAX_SKIPPED && frame.contentEquals(sent)) {
            skipped++
            return
        }
        skipped = 0
        sent = if (link.draw(frame)) frame.copyOf() else null
    }

    private fun release() {
        val toy = controller ?: return
        controller = null
        toy.stop()
        callback?.detach()
        callback = null
        unwatch?.invoke()
        unwatch = null
        draw(IntArray(device.pixels))
        connected = false
        link.close()
    }

    companion object {
        /** With one tick a minute, a held frame is sent about every five minutes. */
        const val MAX_SKIPPED = 4

        // Same as GlyphToy.EVENT_CHANGE and EVENT_AOD in the SDK; an app test checks that.
        const val EVENT_CHANGE = "change"
        const val EVENT_AOD = "aod"
    }
}
